package io.github.it2281337.lastpulse.damage;

import io.github.it2281337.lastpulse.anatomy.ZoneId;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;
import static io.github.it2281337.lastpulse.damage.ZoneResolver.*;
import static org.junit.jupiter.api.Assertions.*;

class ZoneResolverTest {
    @Test
    void allRegionsReachableAndMirrored() {
        assertEquals(HEAD, atPoint(0.9, 0));
        assertEquals(CHEST, atPoint(0.7, 0));
        assertEquals(ABDOMEN, atPoint(0.6, 0));
        assertEquals(PELVIS, atPoint(0.45, 0));
        assertEquals(LEFT_UPPER_ARM, atPoint(0.7, -0.8));
        assertEquals(RIGHT_UPPER_ARM, atPoint(0.7, 0.8));
        assertEquals(LEFT_FOREARM, atPoint(0.6, -0.8));
        assertEquals(RIGHT_FOREARM, atPoint(0.6, 0.8));
        assertEquals(LEFT_HAND, atPoint(0.45, -0.8));
        assertEquals(RIGHT_HAND, atPoint(0.45, 0.8));
        assertEquals(LEFT_THIGH, atPoint(0.3, -0.8));
        assertEquals(RIGHT_THIGH, atPoint(0.3, 0.8));
        assertEquals(LEFT_SHIN, atPoint(0.2, -0.8));
        assertEquals(RIGHT_SHIN, atPoint(0.2, 0.8));
        assertEquals(LEFT_FOOT, atPoint(0.03, -0.8));
        assertEquals(RIGHT_FOOT, atPoint(0.03, 0.8));
    }

    @Test
    void playerYawRotatesWorldDirectionIntoBodyFrame() {
        assertEquals(-1, rightOffset(1, 0, 0), 1e-8);
        assertEquals(1, rightOffset(1, 0, 180), 1e-8);
        assertEquals(-1, rightOffset(0, 1, 90), 1e-8);
        assertEquals(1, rightOffset(0, 1, -90), 1e-8);
    }

    @Test
    void usesFirstIntersectionOfThisTicksFlightAndAllowsGlancingHits() {
        var box = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3);
        Vec3 start = new Vec3(0, 2.3, -1.3);
        Vec3 motion = new Vec3(0, -2, 2);
        Vec3 hit = HitLocation.projectileHit(box, start, motion).orElseThrow();
        assertEquals(1.3, hit.y, 1e-8);
        assertEquals(CHEST, atPoint(hit.y / box.getYsize(), 0));
        assertTrue(HitLocation.projectileHit(box, start, motion.reverse()).isEmpty());
        assertTrue(HitLocation.projectileHit(box, start.add(0.4, 0, 0), motion).isPresent());
        assertTrue(HitLocation.projectileHit(box, start.add(1, 0, 0), motion).isEmpty());
        assertEquals(box.getCenter(), HitLocation.projectileHit(box, box.getCenter(), motion).orElseThrow());
    }

    @Test
    void grazingShotStartingInMarginKeepsLocationUnlessItEntersBody() {
        var box = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3);
        var start = new Vec3(0.4, 1.35, 0);
        assertEquals(start, HitLocation.projectileHit(box, start, new Vec3(0, -0.2, 0)).orElseThrow());
        var entry = HitLocation.projectileHit(box, start, new Vec3(-0.2, -0.6, 0)).orElseThrow();
        assertEquals(0.3, entry.x, 1e-8);
        assertEquals(1.05, entry.y, 1e-8);
    }

    @Test
    void unknownSourcesAreRepeatableAndDirectionalDistributionsRespectTheExposedSide() {
        var sampled = EnumSet.noneOf(ZoneId.class);
        var legs = EnumSet.of(LEFT_FOOT, LEFT_SHIN, LEFT_THIGH, RIGHT_FOOT, RIGHT_SHIN, RIGHT_THIGH);
        var extremities = EnumSet.of(LEFT_FOOT, RIGHT_FOOT, LEFT_HAND, RIGHT_HAND);
        for (long seed = 0; seed < 1000; seed++) {
            var zone = estimate(HitKind.UNKNOWN, seed, 0, 0.5);
            assertEquals(zone, estimate(HitKind.UNKNOWN, seed, Double.NaN, Double.POSITIVE_INFINITY));
            sampled.add(zone);
            assertTrue(legs.contains(estimate(HitKind.FALL, seed, 0, 0.5)));
            assertTrue(extremities.contains(estimate(HitKind.FROST, seed, 0, 0.5)));
            assertFalse(estimate(HitKind.TEAR, seed, -1, 0.5).id().startsWith("right_"));
            assertFalse(estimate(HitKind.EXPLOSION, seed, 1, 0.5).id().startsWith("left_"));
            assertEquals(ABDOMEN, estimate(HitKind.POISON, seed, 0, 0.5));
        }
        assertEquals(EnumSet.allOf(ZoneId.class), sampled);
    }
}
