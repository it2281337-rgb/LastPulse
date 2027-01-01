package io.github.it2281337.lastpulse.mobility;

import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.persistence.Bodies;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.ICancellableEvent;

public final class LimbEffects {
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, "limb_function");
    private static final String LAUNCHED = LastPulse.MOD_ID + ":launched";

    private LimbEffects() {}

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> refreshPlayer(event));
        bus.addListener((PlayerEvent.PlayerRespawnEvent event) -> refreshPlayer(event));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> refreshPlayer(event));
        // This event fires before ServerPlayer changes mode.
        bus.addListener(EventPriority.LOWEST, (PlayerEvent.PlayerChangeGameModeEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                apply(player, event.getNewGameMode().isSurvival());
            }
        });
        bus.addListener(EventPriority.LOWEST, LimbEffects::onLaunch);
        // Zero attack speed still permits weak hits, and some blocks break instantly.
        bus.addListener(EventPriority.HIGHEST, (AttackEntityEvent event) -> checkControl(event));
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.LeftClickBlock event) -> checkControl(event));
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickBlock event) -> checkControl(event));
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickItem event) -> checkControl(event));
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.EntityInteract event) -> checkControl(event));
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.EntityInteractSpecific event) -> checkControl(event));
    }

    private static <E extends PlayerEvent & ICancellableEvent> void checkControl(E event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator()
                && Downed.locked(player)) {
            event.setCanceled(true);
        }
    }

    private static void refreshPlayer(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) refresh(player);
    }

    public static void refresh(ServerPlayer player) {
        apply(player, !player.isCreative() && !player.isSpectator());
    }

    private static void apply(ServerPlayer player, boolean active) {
        var penalties = active ? LimbPenalties.from(Bodies.get(player)) : LimbPenalties.NONE;
        if (active && Downed.locked(player)) {
            if (player.isUsingItem()) player.stopUsingItem();
            penalties = new LimbPenalties(1, 1, 1, 1, 1);
        }
        update(player.getAttribute(Attributes.BLOCK_BREAK_SPEED), penalties.mining());
        update(player.getAttribute(Attributes.ATTACK_SPEED), penalties.attackSpeed());
        update(player.getAttribute(Attributes.MOVEMENT_SPEED), penalties.movement());
        update(player.getAttribute(Attributes.JUMP_STRENGTH), penalties.jump());
    }

    // Vanilla synchronizes all four attributes. Transient modifiers never enter player saves.
    private static void update(AttributeInstance attribute, double penalty) {
        if (attribute == null) return;
        if (penalty == 0) {
            attribute.removeModifier(MODIFIER);
        } else {
            var current = attribute.getModifier(MODIFIER);
            if (current == null || current.amount() != -penalty) {
                attribute.addOrUpdateTransientModifier(new AttributeModifier(
                        MODIFIER, -penalty, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    private static void onLaunch(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()
                || !(event.getEntity() instanceof Projectile shot) || !isWeaponShot(shot)
                || !(shot.getOwner() instanceof ServerPlayer player)) return;

        // Dimension transfers can re-add the same shot. Apply once, before the spawn packet.
        var data = shot.getPersistentData();
        if (data.getBoolean(LAUNCHED)) return;
        data.putBoolean(LAUNCHED, true);
        if (player.isCreative() || player.isSpectator()) return;
        double penalty = LimbPenalties.from(Bodies.get(player)).projectileSpeed();
        if (penalty > 0) shot.setDeltaMovement(shot.getDeltaMovement().scale(1 - penalty));
    }

    private static boolean isWeaponShot(Projectile shot) {
        if (shot instanceof ThrownTrident) return true;
        if (shot instanceof FireworkRocketEntity rocket) return rocket.isShotAtAngle();
        if (!(shot instanceof AbstractArrow arrow)) return false;
        var weapon = arrow.getWeaponItem();
        return weapon != null && (weapon.getItem() instanceof BowItem || weapon.getItem() instanceof CrossbowItem);
    }
}
