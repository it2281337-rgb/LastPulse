package io.github.it2281337.lastpulse.network;

import io.github.it2281337.lastpulse.mobility.*;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid="lastpulse")
public record Posture(int entity, boolean down, boolean locked) implements CustomPacketPayload {
    static final Type<Posture> TYPE = new Type<>(ResourceLocation.parse("lastpulse:posture"));
    public static final StreamCodec<ByteBuf, Posture> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Posture::entity, ByteBufCodecs.BOOL, Posture::down,
            ByteBufCodecs.BOOL, Posture::locked, Posture::new);
    public Type<Posture> type() { return TYPE; }

    private static Posture of(ServerPlayer p) {
        var state = Downed.state(p);
        return new Posture(p.getId(), state != Collapse.UP && state != Collapse.DEAD, state.locked());
    }
    public static void broadcast(ServerPlayer p) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, of(p));
    }
    @SubscribeEvent public static void track(PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer p)
            PacketDistributor.sendToPlayer(viewer, of(p));
    }
    public static boolean prone(Player p) { return p.getPersistentData().getBoolean("lastpulse:down"); }
    public static boolean blocked(Player p) { return p.getPersistentData().getBoolean("lastpulse:locked"); }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, CODEC, (msg, ctx) -> {
            if (ctx.player().level().getEntity(msg.entity) instanceof Player p) {
                if (msg.down) p.setForcedPose(Pose.SWIMMING);
                else if (prone(p) && p.getForcedPose() == Pose.SWIMMING) p.setForcedPose(null);
                p.getPersistentData().putBoolean("lastpulse:down", msg.down);
                p.getPersistentData().putBoolean("lastpulse:locked", msg.locked);
            }
        });
    }
}
