package io.github.it2281337.lastpulse.damage;

import io.github.it2281337.lastpulse.anatomy.*;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static io.github.it2281337.lastpulse.anatomy.InjuryType.*;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;
import static io.github.it2281337.lastpulse.damage.Injuries.apply;
import static org.junit.jupiter.api.Assertions.*;

class InjuriesTest {
    private static final TissueState HEALTHY = TissueState.healthy();

    @Test
    void weakHitsProduceOnlyTheExpectedPrimaryWound() {
        var types = Map.ofEntries(
                Map.entry(HitKind.BLUNT, BRUISE), Map.entry(HitKind.FALL, BRUISE),
                Map.entry(HitKind.CRUSH, BRUISE), Map.entry(HitKind.EXPLOSION, BRUISE),
                Map.entry(HitKind.UNKNOWN, BRUISE), Map.entry(HitKind.CUT, CUT),
                Map.entry(HitKind.ARROW, PUNCTURE), Map.entry(HitKind.PUNCTURE, PUNCTURE),
                Map.entry(HitKind.TEAR, LACERATION), Map.entry(HitKind.FIRE, BURN),
                Map.entry(HitKind.FROST, FROSTBITE), Map.entry(HitKind.POISON, POISONING));
        assertEquals(EnumSet.allOf(HitKind.class), types.keySet());
        types.forEach((kind, type) -> {
            for (int seed = 0; seed < 256; seed++) {
                var after = apply(HEALTHY, LEFT_HAND, kind, 1, seed);
                assertEquals(List.of(new Wound(type.id(), 5)), after.wounds());
                assertTrue(after.foreignBodies().isEmpty());
                assertTrue(after.functionality() >= 98);
            }
        });
    }

    @Test
    void impactComplicationsAreSeededAndRespectAnatomy() {
        for (ZoneId zone : ZoneId.values()) {
            var found = EnumSet.noneOf(InjuryType.class);
            for (int seed = 0; seed < 128; seed++) {
                var result = apply(HEALTHY, zone, HitKind.FALL, 10, seed);
                assertEquals(result, apply(HEALTHY, zone, HitKind.FALL, 10, seed));
                for (Wound wound : result.wounds()) {
                    found.add(InjuryType.byId(wound.type()).orElseThrow());
                }
            }
            assertEquals(switch (zone) {
                case HEAD -> EnumSet.of(BRUISE, CONCUSSION);
                case CHEST, PELVIS, ABDOMEN -> EnumSet.of(BRUISE, INTERNAL_INJURY);
                default -> EnumSet.of(BRUISE, DISLOCATION, FRACTURE);
            }, found);
        }
    }

    @Test
    void deepInjuriesDependOnAnatomyPenetrationAndPriorMuscleDamage() {
        var organs = Map.of(HEAD, BRAIN_TRAUMA, CHEST, LUNG_TRAUMA, ABDOMEN, ABDOMINAL_TRAUMA);
        for (ZoneId zone : ZoneId.values()) {
            var deep = organs.getOrDefault(zone, VESSEL_TEAR);
            int seen = 0;
            for (int seed = 0; seed < 100; seed++) {
                var hit = apply(HEALTHY, zone, HitKind.ARROW, 16, seed);
                boolean affected = hit.wounds().contains(new Wound(deep.id(), 40));
                if (affected) seen++;
                assertEquals(affected && deep == VESSEL_TEAR ? 60 : 100, hit.bloodSupply());
                if (organs.containsKey(zone)) {
                    var blunt = apply(HEALTHY, zone, HitKind.CRUSH, 20, seed);
                    assertTrue(blunt.wounds().size() == 1 || blunt.wounds().contains(new Wound(deep.id(), 50)));
                }
            }
            assertTrue(seen > 0 && seen < 100);
        }
        var weak = apply(HEALTHY, LEFT_HAND, HitKind.BLUNT, 20, 0);
        int extra = 0;
        for (int seed = 0; seed < 512; seed++) {
            int healthy = apply(HEALTHY, LEFT_HAND, HitKind.CUT, 8, seed).bloodSupply();
            int injured = apply(weak, LEFT_HAND, HitKind.CUT, 8, seed).bloodSupply();
            assertTrue(injured <= healthy);
            if (injured < healthy) extra++;
        }
        assertTrue(extra > 0);
    }

    @Test
    void zeroBlockedAndInvalidDamageDoNothingAndExtremeDamageIsBounded() {
        for (double damage : new double[]{0, -1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
            assertSame(HEALTHY, apply(HEALTHY, HEAD, HitKind.CUT, damage, 42));
        }
        assertEquals(List.of(new Wound(BRUISE.id(), 15)),
                apply(HEALTHY, HEAD, HitKind.UNKNOWN, Double.MAX_VALUE, 42).wounds());
        var cut = apply(HEALTHY, LEFT_HAND, HitKind.CUT, Double.MAX_VALUE, 42);
        assertEquals(0, cut.skin());
        assertEquals(100, cut.wounds().getFirst().severity());
    }

    @Test
    void repeatedHitsAccumulateAndPreserveUnrelatedState() {
        var before = new TissueState(90, 80, 90, 59, 19, 6, 1, List.of(), List.of(),
                List.of(new Dressing("lastpulse:bandage", 70)), List.of(new Splint("lastpulse:splint", 90)));
        var once = apply(before, RIGHT_SHIN, HitKind.TEAR, 5, 7);
        var twice = apply(once, RIGHT_SHIN, HitKind.TEAR, 5, 8);
        assertTrue(twice.functionality() < once.functionality());
        assertTrue(twice.contamination() > once.contamination());
        assertTrue(twice.skin() < once.skin());
        assertTrue(twice.pain() > once.pain());
        assertEquals(List.of(new Wound(LACERATION.id(), 50)), twice.wounds());
        assertEquals(before.bloodSupply(), twice.bloodSupply());
        assertEquals(before.infection(), twice.infection());
        assertEquals(before.dressings(), twice.dressings());
        assertEquals(before.splints(), twice.splints());
    }

    @Test
    void fragmentsAndWoundsSaturateWithoutEvictingUnknownRecords() {
        for (HitKind kind : List.of(HitKind.ARROW, HitKind.EXPLOSION)) {
            var state = HEALTHY;
            for (int seed = 0; seed < 256; seed++) {
                state = apply(state, RIGHT_THIGH, kind, 12, seed);
            }
            assertEquals(TissueState.MAX_RECORDS, state.foreignBodies().size());
            assertTrue(state.wounds().contains(new Wound(PUNCTURE.id(), 100)));
        }
        var full = new TissueState(100, 100, 100, 100, 0, 0, 0,
                Collections.nCopies(TissueState.MAX_RECORDS, new Wound("other:unknown", 9)),
                List.of(), List.of(), List.of());
        var after = apply(full, HEAD, HitKind.BLUNT, 18, 1);
        assertEquals(full.wounds(), after.wounds());
        assertTrue(after.muscle() < full.muscle());
    }
}
