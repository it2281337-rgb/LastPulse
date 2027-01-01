package io.github.it2281337.lastpulse.damage;

import io.github.it2281337.lastpulse.anatomy.ZoneId;
import io.github.it2281337.lastpulse.anatomy.Limbs;
import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.config.ServerConfig;
import io.github.it2281337.lastpulse.persistence.Bodies;
import io.github.it2281337.lastpulse.simulation.PlayerPhysiology;
import io.github.it2281337.lastpulse.anatomy.InjuryType;
import io.github.it2281337.lastpulse.anatomy.TissueState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.function.Predicate;

public final class PlayerDamage {
    private PlayerDamage() {}

    // Post is emitted once per actuallyHurt, after shield, cooldown, armour, magic and absorption.
    public static void afterDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || player.isCreative() || player.isSpectator() || !player.serverLevel().getServer().isSameThread()) return;
        float loss = event.getNewDamage();
        var source = event.getSource();
        if (source.is(PlayerPhysiology.COLLAPSE)) return;
        if (!Float.isFinite(loss) || loss <= 0 || source.is(ImpactTypes.IGNORED) || Bodies.readOnly(player)) return;

        HitKind kind = ImpactTypes.of(source);
        if (kind == HitKind.FALL) io.github.it2281337.lastpulse.mobility.Downed.impact(player, loss);
        long seed = player.getUUID().getLeastSignificantBits() ^ player.level().getGameTime()
                ^ ((long) source.typeHolder().unwrapKey().map(key -> key.location().hashCode()).orElse(0) << 32);
        ZoneId zone = HitLocation.resolve(player, source, kind, seed);
        float armor = event.getReduction(DamageContainer.Reduction.ARMOR);
        var result = distribute(Bodies.get(player), zone, kind, loss, armor, ServerConfig.severity(),
                slot -> armor > 0 && covered(player, slot), ~seed, ServerConfig.AMPUTATIONS.get());
        var vitals = Bodies.vitals(player);
        Bodies.update(player, result.body(), result.reopened() ? vitals.injured() : vitals);
    }

    record Impact(BodyState body, boolean reopened) {}

    static Impact distribute(BodyState body, ZoneId zone, HitKind kind, double loss, double armor,
                             double scale, Predicate<EquipmentSlot> covered, long seed) {
        return distribute(body, zone, kind, loss, armor, scale, covered, seed, true);
    }

    static Impact distribute(BodyState body, ZoneId zone, HitKind kind, double loss, double armor,
                             double scale, Predicate<EquipmentSlot> covered, long seed, boolean amputations) {
        double budget = loss * scale;
        if (!Double.isFinite(budget) || budget <= 0) return new Impact(body, false);
        ZoneId other = switch (kind) {
            case EXPLOSION -> zone == ZoneId.CHEST ? ZoneId.ABDOMEN : ZoneId.CHEST;
            case FALL -> switch (zone) {
                case LEFT_FOOT -> ZoneId.RIGHT_FOOT;
                case RIGHT_FOOT -> ZoneId.LEFT_FOOT;
                case LEFT_SHIN -> ZoneId.RIGHT_SHIN;
                case RIGHT_SHIN -> ZoneId.LEFT_SHIN;
                case LEFT_THIGH -> ZoneId.RIGHT_THIGH;
                case RIGHT_THIGH -> ZoneId.LEFT_THIGH;
                default -> null;
            };
            default -> null;
        };
        // Split only the excess. Ignore shares too small to represent even one severity point.
        double share = other != null && budget >= 6.4 ? (budget - 6) / (2 * budget) : 0;
        boolean reopened = false;
        for (int i = 0; i < (share > 0 ? 2 : 1); i++) {
            ZoneId target = i == 0 ? zone : other;
            double fraction = i == 0 ? 1 - share : share;
            double damage = localDamage(loss, armor, covered.test(slot(target))) * scale * fraction;
            var before = body.zones().get(target);
            if (Limbs.lost(before)) {
                body = Limbs.hit(body, target, damage);
                continue;
            }
            reopened |= kind == HitKind.CUT || kind == HitKind.ARROW || kind == HitKind.PUNCTURE
                    || kind == HitKind.TEAR;
            var after = Injuries.apply(before, target, kind, damage, seed + i);
            reopened |= bleedingSeverity(after) > bleedingSeverity(before);
            body = body.withZone(target, after);
            if (amputations && !Limbs.group(target).isEmpty() && damage >= 8
                    && (kind == HitKind.EXPLOSION || kind == HitKind.CRUSH || kind == HitKind.TEAR)
                    && after.muscle() == 0 && after.bone() == 0) {
                body = Limbs.lose(body, target);
                reopened = true;
            }
        }
        return new Impact(body, reopened);
    }

    private static int bleedingSeverity(TissueState tissue) {
        int total = 0;
        for (var wound : tissue.wounds()) {
            if (wound.type().equals(InjuryType.INTERNAL_INJURY.id()) || wound.type().equals(InjuryType.PUNCTURE.id())
                    || wound.type().equals(InjuryType.VESSEL_TEAR.id()) || wound.type().equals(InjuryType.BRAIN_TRAUMA.id())
                    || wound.type().equals(InjuryType.LUNG_TRAUMA.id()) || wound.type().equals(InjuryType.ABDOMINAL_TRAUMA.id())) {
                total += wound.severity();
            }
        }
        return total;
    }

    public static EquipmentSlot slot(ZoneId zone) {
        return switch (zone) {
            case HEAD -> EquipmentSlot.HEAD;
            case CHEST, ABDOMEN, LEFT_UPPER_ARM, RIGHT_UPPER_ARM, LEFT_FOREARM, RIGHT_FOREARM,
                    LEFT_HAND, RIGHT_HAND -> EquipmentSlot.CHEST;
            case PELVIS, LEFT_THIGH, RIGHT_THIGH, LEFT_SHIN, RIGHT_SHIN -> EquipmentSlot.LEGS;
            case LEFT_FOOT, RIGHT_FOOT -> EquipmentSlot.FEET;
        };
    }

    public static boolean covered(net.minecraft.world.entity.player.Player player, EquipmentSlot slot) {
        var stack = player.getItemBySlot(slot);
        if (stack.isEmpty()) return false;
        boolean[] armor = {false};
        stack.forEachModifier(slot, (attribute, modifier) -> {
            if (attribute.equals(Attributes.ARMOR) && modifier.amount() > 0) armor[0] = true;
        });
        return armor[0];
    }

    // Covered zones retain vanilla mitigation. An uncovered zone loses a limited part
    // of the global armour benefit. Never restore damage fully blocked by another layer.
    static double localDamage(double loss, double armorReduction, boolean covered) {
        if (!Double.isFinite(loss) || loss <= 0) return 0;
        if (covered || !Double.isFinite(armorReduction) || armorReduction <= 0) return loss;
        return loss + 0.35 * Math.min(loss, armorReduction);
    }
}
