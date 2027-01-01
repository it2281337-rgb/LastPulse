package io.github.it2281337.lastpulse.persistence;

import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.mobility.LimbEffects;
import io.github.it2281337.lastpulse.network.BodyNetwork;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.github.it2281337.lastpulse.physiology.PatientState;
import io.github.it2281337.lastpulse.pharmacology.Condition;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class Bodies {
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, LastPulse.MOD_ID);
    private static final Supplier<AttachmentType<StoredBody>> BODY = TYPES.register("body",
            () -> AttachmentType.builder(StoredBody::fresh).serialize(new StoredBody.Serializer()).build());

    private Bodies() {}

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((PlayerEvent.Clone event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                player.setData(BODY, event.getOriginal().getData(BODY).afterClone(event.isWasDeath()));
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> sync(event));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> sync(event));
        bus.addListener((PlayerEvent.PlayerRespawnEvent event) -> sync(event));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) BodyNetwork.logout(player);
        });
    }

    private static void sync(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) BodyNetwork.snapshot(player);
    }

    public static BodyState get(ServerPlayer player) {
        return player.getData(BODY).state();
    }

    public static PatientState patient(ServerPlayer player) {
        return player.getData(BODY).patient();
    }

    public static Vitals vitals(ServerPlayer player) {
        return player.getData(BODY).vitals();
    }

    public static Condition condition(ServerPlayer player) {
        return player.getData(BODY).condition();
    }

    public static boolean readOnly(ServerPlayer player) {
        return player.getData(BODY).unrecognized() != null;
    }

    public static void setZone(ServerPlayer player, ZoneId zone, TissueState tissue) {
        checkWrite(player);
        var body = get(player);
        if (body.zones().get(zone).equals(tissue)) return;
        update(player, body.withZone(zone, tissue), vitals(player));
    }

    public static void update(ServerPlayer player, BodyState body, Vitals vitals) {
        update(player, body, vitals, condition(player));
    }

    public static void update(ServerPlayer player, BodyState body, Vitals vitals, Condition condition) {
        checkWrite(player);
        var old = player.getData(BODY);
        boolean zonesChanged = !old.state().equals(body);
        boolean conditionChanged = !old.condition().equals(condition);
        if (!zonesChanged && !conditionChanged && old.vitals().equals(vitals)) return;
        player.setData(BODY, new StoredBody(body, vitals, condition, null));
        if (zonesChanged || old.vitals().phase() != vitals.phase()
                || old.vitals().motorControl() != vitals.motorControl()) LimbEffects.refresh(player);
        if (zonesChanged) {
            body.zones().forEach((zone, tissue) -> {
                if (!tissue.equals(old.state().zones().get(zone))) BodyNetwork.changed(player, zone);
            });
        }
        if (conditionChanged) BodyNetwork.conditionChanged(player);
    }

    public static void reset(ServerPlayer player) {
        checkWrite(player);
        player.setData(BODY, StoredBody.fresh());
        LimbEffects.refresh(player);
        BodyNetwork.snapshot(player);
    }

    private static void checkWrite(ServerPlayer player) {
        if (!player.serverLevel().getServer().isSameThread() || readOnly(player)) {
            throw new IllegalStateException("Body cannot be changed");
        }
    }
}
