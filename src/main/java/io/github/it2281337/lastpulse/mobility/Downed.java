package io.github.it2281337.lastpulse.mobility;

import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.persistence.Bodies;
import io.github.it2281337.lastpulse.network.Posture;
import io.github.it2281337.lastpulse.medicine.Treatment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;

@EventBusSubscriber(modid = LastPulse.MOD_ID)
public final class Downed {
    private static final Map<ServerPlayer, Collapse> states = new HashMap<>();
    private static final Map<ServerPlayer, Integer> impacts = new HashMap<>();
    private static final Map<ServerPlayer, ServerPlayer> carriers = new HashMap<>();

    public static void impact(ServerPlayer player, float damage) {
        if (Float.isFinite(damage) && damage >= 4)
            impacts.merge(player, player.tickCount + Math.clamp((int)(damage * 4), 12, 50), Math::max);
    }

    public static Collapse state(ServerPlayer p) { return states.getOrDefault(p, Collapse.UP); }
    public static boolean locked(ServerPlayer p) {
        return state(p).locked() || !Bodies.vitals(p).motorControl();
    }

    private static void clear(ServerPlayer p) {
        carriers.remove(p);
        carriers.values().removeIf(p::equals);
        impacts.remove(p);
        if (states.remove(p) != null && p.getForcedPose() == Pose.SWIMMING) p.setForcedPose(null);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) clear(p);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        if (e.getOriginal() instanceof ServerPlayer old) clear(old);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            clear(p);
            Posture.broadcast(p);
        }
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        int left = impacts.getOrDefault(p, 0) - p.tickCount;
        if (left <= 0) impacts.remove(p);
        var next = Collapse.resolve(p.isAlive(), p.isCreative() || p.isSpectator(),
                Bodies.vitals(p), Bodies.get(p), left);
        if (next != state(p)) {
            if (next == Collapse.UP || next == Collapse.DEAD) clear(p);
            if (next != Collapse.UP) carriers.values().removeIf(p::equals);
            if (next != Collapse.UP) states.put(p, next);
            if (next.locked()) Treatment.interrupt(p);
            LimbEffects.refresh(p);
            Posture.broadcast(p);
        }
        if (next == Collapse.UP || next == Collapse.DEAD) return;
        if (p.isFallFlying()) p.stopFallFlying();
        if (p.isPassenger()) p.stopRiding();
        if (p.isSleeping()) p.stopSleepInBed(true, true);
        p.setForcedPose(Pose.SWIMMING);
        if (next.locked()) {
            p.setSprinting(false);
            if (p.isUsingItem()) p.stopUsingItem();
        }
        var helper = carriers.get(p);
        if (helper == null) return;
        if (next != Collapse.FAINT || !near(helper, p) || !helper.isShiftKeyDown()
                || !helper.getMainHandItem().isEmpty() || helper.isPassenger()) {
            carriers.remove(p);
            return;
        }
        // Pull through vanilla collision resolution. Never snap to the helper's coordinates.
        var delta = helper.position().subtract(p.position());
        if (delta.length() > 1.15) {
            var step = delta.normalize().scale(.16);
            var before = p.position();
            p.move(net.minecraft.world.entity.MoverType.SELF, step);
            if (before.equals(p.position())) return;
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot());
        }
    }

    private static boolean near(ServerPlayer h, ServerPlayer p) {
        return io.github.it2281337.lastpulse.config.ServerConfig.COOP.get() && h != p && h.isAlive() && !h.isSpectator() && h.level() == p.level()
                && state(h) == Collapse.UP && !locked(h) && h.distanceToSqr(p) <= 9 && h.hasLineOfSight(p);
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof ServerPlayer h)
                || e.getHand() != InteractionHand.MAIN_HAND || !p.isAlive() || state(p) == Collapse.UP
                || !near(h, p)) return;
        if (h.isShiftKeyDown() && h.getMainHandItem().isEmpty() && state(p) == Collapse.FAINT) {
            if (!carriers.containsValue(h)) carriers.putIfAbsent(p, h);
        } else if (!Treatment.assist(h, p)) return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }
}
