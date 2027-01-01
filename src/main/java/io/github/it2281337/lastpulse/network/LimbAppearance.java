package io.github.it2281337.lastpulse.network;

import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.anatomy.Limbs;
import io.github.it2281337.lastpulse.anatomy.ZoneId;
import io.github.it2281337.lastpulse.persistence.Bodies;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;

/** Observers receive only the four silhouettes, never another player's medical data. */
@EventBusSubscriber(modid = LastPulse.MOD_ID)
public final class LimbAppearance {
    private static final String CLIENT_KEY = "lastpulse:appearance";
    private LimbAppearance() {}

    // Two bits per limb: natural, absent, mechanical, advanced.
    public static int pack(BodyState body) {
        return code(body, LEFT_UPPER_ARM) | code(body, RIGHT_UPPER_ARM) << 2
                | code(body, LEFT_THIGH) << 4 | code(body, RIGHT_THIGH) << 6;
    }

    private static int code(BodyState body, ZoneId zone) {
        var tissue = body.zones().get(zone);
        return Limbs.lost(tissue) ? 1 + Limbs.tier(tissue) : 0;
    }

    public static int remote(Player player) {
        return player.getPersistentData().getByte(CLIENT_KEY) & 255;
    }

    @SubscribeEvent
    public static void onTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
            var mask = pack(Bodies.get(target));
            if (mask != 0) PacketDistributor.sendToPlayer(viewer, new Look(target.getId(), (byte) mask));
        }
    }

    static void update(ServerPlayer player, BodyState state, BodyNetwork.Session session) {
        int mask = pack(state);
        if (mask == session.appearance) return;
        session.appearance = mask;
        PacketDistributor.sendToPlayersTrackingEntity(player, new Look(player.getId(), (byte) mask));
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Look.TYPE, Look.CODEC, (packet, context) -> {
            var observer = context.player();
            if (observer.level().getEntity(packet.entity) instanceof Player target && target != observer)
                target.getPersistentData().putByte(CLIENT_KEY, packet.mask);
        });
    }

    private record Look(int entity, byte mask) implements CustomPacketPayload {
        static final Type<Look> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, "limb_look"));
        static final StreamCodec<ByteBuf, Look> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Look::entity, ByteBufCodecs.BYTE, Look::mask, Look::new);
        @Override public Type<Look> type() { return TYPE; }
    }
}
