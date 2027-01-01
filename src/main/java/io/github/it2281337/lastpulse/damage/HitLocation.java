package io.github.it2281337.lastpulse.damage;

import io.github.it2281337.lastpulse.anatomy.ZoneId;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class HitLocation {
    private HitLocation() {}

    public static ZoneId resolve(ServerPlayer target, DamageSource source, HitKind kind, long seed) {
        AABB box = target.getBoundingBox();
        Entity direct = source.getDirectEntity();
        Vec3 center = box.getCenter();
        Vec3 origin = source.getSourcePosition();
        Optional<Vec3> point = Optional.empty();
        if (direct instanceof Projectile projectile && kind != HitKind.EXPLOSION) {
            point = projectileHit(box, projectile.position(), projectile.getDeltaMovement());
        } else if (direct instanceof ServerPlayer attacker && attacker != target && kind != HitKind.EXPLOSION) {
            // A sweep may have hit a neighbour outside the attacker's actual sight line.
            Vec3 eye = attacker.getEyePosition();
            point = box.clip(eye, eye.add(attacker.getLookAngle().scale(eye.distanceTo(center) + box.getSize())));
        } else if (source.sourcePositionRaw() != null && kind != HitKind.EXPLOSION && box.contains(origin)) {
            point = Optional.of(origin);
        }
        if (direct != null && source.sourcePositionRaw() == null) origin = direct.getBoundingBox().getCenter();

        Vec3 offset = point.orElse(origin == null ? center : origin).subtract(center);
        double right = ZoneResolver.rightOffset(offset.x, offset.z, target.yBodyRot);
        double height = 0.5 + offset.y / box.getYsize();
        if (point.isPresent()) {
            double lateral = 2 * right / box.getXsize();
            if (Double.isFinite(lateral) && Double.isFinite(height)) {
                return ZoneResolver.atPoint(height, lateral);
            }
        }
        double horizontal = Math.hypot(offset.x, offset.z);
        double side = horizontal > 0 ? right / horizontal : 0;
        return ZoneResolver.estimate(kind, seed, side, height);
    }

    static Optional<Vec3> projectileHit(AABB box, Vec3 start, Vec3 motion) {
        // Vanilla arrows deal damage before updating their position for this tick.
        if (box.contains(start)) return Optional.of(start);
        Vec3 end = start.add(motion);
        // ProjectileUtil accepts grazing hits up to 0.3 blocks outside the actual box.
        return box.clip(start, end).or(() -> {
            AABB margin = box.inflate(0.3F);
            // clip only finds an entry face. A slow shot may already be inside the margin.
            return margin.contains(start) ? Optional.of(start) : margin.clip(start, end);
        });
    }
}
