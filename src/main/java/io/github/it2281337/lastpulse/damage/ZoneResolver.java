package io.github.it2281337.lastpulse.damage;

import io.github.it2281337.lastpulse.anatomy.ZoneId;
import java.util.SplittableRandom;

import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;

final class ZoneResolver {
    private ZoneResolver() {}

    static double rightOffset(double dx, double dz, double bodyYaw) {
        double yaw = Math.toRadians(bodyYaw);
        return -dx * Math.cos(yaw) - dz * Math.sin(yaw);
    }

    // Relative to the player's current hitbox. Height runs from feet (0) to crown (1),
    // lateral displacement from left (-1) through the centre (0) to right (+1).
    static ZoneId atPoint(double height, double lateral) {
        boolean right = lateral > 0;
        if (height >= 0.81) return HEAD;
        if (height < 0.09) return right ? RIGHT_FOOT : LEFT_FOOT;
        if (height < 0.24) return right ? RIGHT_SHIN : LEFT_SHIN;
        if (height < 0.40) return right ? RIGHT_THIGH : LEFT_THIGH;
        if (Math.abs(lateral) > 0.62) {
            if (height < 0.50) return right ? RIGHT_HAND : LEFT_HAND;
            if (height < 0.65) return right ? RIGHT_FOREARM : LEFT_FOREARM;
            return right ? RIGHT_UPPER_ARM : LEFT_UPPER_ARM;
        }
        if (height < 0.50) return PELVIS;
        return height < 0.63 ? ABDOMEN : CHEST;
    }

    // Sample an impact, not an enum ordinal. Direction favours exposed limbs.
    static ZoneId estimate(HitKind kind, long seed, double side, double sourceHeight) {
        if (kind == HitKind.POISON) return ABDOMEN;
        var random = new SplittableRandom(seed);
        double lateral = random.nextDouble(-1, 1);
        if (Double.isFinite(side) && Math.abs(side) > 0.5) {
            lateral = Math.copySign(random.nextDouble(0.45, 1), side);
        }
        double height = switch (kind) {
            case FALL -> random.nextDouble(0.40);
            case CRUSH -> random.nextDouble(0.65, 1);
            case FROST -> random.nextBoolean() ? 0.05 : 0.45;
            case FIRE -> random.nextDouble();
            default -> {
                double elevation = Double.isFinite(sourceHeight) ? Math.clamp(sourceHeight, 0, 1) : 0.5;
                yield 0.90 * random.nextDouble() + 0.10 * elevation;
            }
        };
        if (kind == HitKind.FROST) lateral = Math.copySign(1, lateral);
        return atPoint(height, lateral);
    }
}
