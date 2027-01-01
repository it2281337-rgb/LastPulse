package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.physiology.Physiology;
import io.github.it2281337.lastpulse.physiology.Rates;
import io.github.it2281337.lastpulse.physiology.Vitals;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.github.it2281337.lastpulse.anatomy.InjuryType.*;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;
import static io.github.it2281337.lastpulse.medicine.Remedy.*;
import static org.junit.jupiter.api.Assertions.*;

class CareTest {
    private static TissueState wound(InjuryType type, int severity) {
        return new TissueState(45, 50, 30, 95, 30, 0, 0, List.of(new Wound(type.id(), severity)),
                List.of(), List.of(), List.of());
    }

    private static Physiology.Result step(TissueState t, Vitals v, long tick) {
        return Physiology.step(BodyState.healthy().withZone(LEFT_SHIN, t), v, true, false, false, tick, Rates.DEFAULT);
    }

    @Test void noActionOnHealthyZones() {
        var healthy = TissueState.healthy();
        for (var remedy : Remedy.values()) {
            for (var zone : ZoneId.values()) assertSame(healthy, Care.apply(remedy, zone, healthy));
        }
        assertSame(healthy, Care.remove(LEFT_SHIN, healthy));
    }

    @Test void coveringsReduceLossLocallyAndCannotStack() {
        var t = wound(PUNCTURE, 20);
        for (var entry : Map.of(CLOTH, .75, MAKESHIFT_BANDAGE, .55, BANDAGE, .35, STERILE_BANDAGE, .15,
                PLASTER, .45, GAUZE, .25, TOURNIQUET, 0.0).entrySet()) {
            var treated = Care.apply(entry.getKey(), LEFT_SHIN, t);
            assertEquals(1, treated.dressings().size());
            assertEquals(t.wounds(), treated.wounds());
            assertSame(treated, Care.apply(entry.getKey(), LEFT_SHIN, treated));
            assertSame(treated, Care.apply(BANDAGE, LEFT_SHIN, treated));
            var body = BodyState.healthy().withZone(LEFT_SHIN, treated).withZone(HEAD, wound(CUT, 10))
                    .withZone(CHEST, wound(INTERNAL_INJURY, 20));
            var result = Physiology.step(body, Vitals.healthy().injured(), false, false, false, 5, Rates.DEFAULT);
            assertEquals(.4 + .56 * entry.getValue(), result.vitals().external(), 1e-8);
            assertEquals(1, result.vitals().internal());
            assertTrue(Care.remove(LEFT_SHIN, treated).dressings().isEmpty());
        }
        var deep = wound(CUT, 21);
        assertSame(deep, Care.apply(GAUZE, LEFT_SHIN, deep));
        assertSame(deep, Care.apply(PLASTER, LEFT_SHIN, deep));
        assertSame(deep, Care.apply(TOURNIQUET, HEAD, deep));
    }

    @Test void cleaningAndFragmentRemovalDoNotHealTheWound() {
        var shard = new ForeignBody("lastpulse:fragment", 10);
        var t = new TissueState(20, 45, 60, 90, 50, 40, 0, List.of(new Wound(CUT.id(), 50)),
                List.of(shard, shard), List.of(), List.of());
        var first = Care.apply(TWEEZERS, LEFT_SHIN, t);
        assertEquals(List.of(shard), first.foreignBodies());
        var second = Care.apply(TWEEZERS, LEFT_SHIN, first);
        assertSame(second, Care.apply(TWEEZERS, LEFT_SHIN, second));
        assertSame(second, Care.apply(MEDICAL_GLUE, LEFT_SHIN, second));
        var clean = Care.apply(ANTISEPTIC, LEFT_SHIN, second);
        assertEquals(0, clean.contamination());
        var glued = Care.apply(MEDICAL_GLUE, LEFT_SHIN, clean);
        assertEquals(t.wounds(), glued.wounds());
        assertEquals(0, step(glued, Vitals.healthy().injured(), 5).vitals().external());
        assertEquals(12, Care.apply(CLOTH, LEFT_SHIN, clean).contamination());
        assertEquals(5, Care.apply(MAKESHIFT_BANDAGE, LEFT_SHIN, clean).contamination());
        assertEquals(30, Care.apply(STERILE_BANDAGE, LEFT_SHIN, t).contamination());
    }

    @Test void tourniquetDoesNotClotInstantlyAndWearsEvenWithoutFood() {
        var t = wound(CUT, 60);
        var held = Care.apply(TOURNIQUET, LEFT_SHIN, t);
        var first = step(held, Vitals.healthy().injured(), 5);
        assertEquals(0, first.vitals().external());
        assertTrue(step(Care.remove(LEFT_SHIN, held), first.vitals(), 10).vitals().external() > 0);
        var result = first;
        for (int tick = 10; tick <= 1000; tick += 5) {
            result = Physiology.step(result.body(), result.vitals(), false, false, false, tick, Rates.DEFAULT);
            if (tick == 500) {
                var old = result.body().zones().get(LEFT_SHIN);
                assertTrue(old.functionality() < t.functionality());
                assertTrue(old.pain() > t.pain());
            }
        }
        var bare = result.body().zones().get(LEFT_SHIN);
        assertTrue(bare.dressings().isEmpty());
        assertEquals(t.functionality(), bare.functionality());
    }

    @Test void splintIsRemovableAndSupportsOtherwiseBlockedRecovery() {
        var t = wound(FRACTURE, 70);
        assertSame(t, Care.apply(SPLINT, ABDOMEN, t));
        var splinted = Care.apply(SPLINT, LEFT_SHIN, t);
        assertTrue(splinted.functionality() > t.functionality());
        assertEquals(t.bone(), splinted.bone());
        assertEquals(t, Care.remove(LEFT_SHIN, splinted));
        assertSame(splinted, Care.apply(SPLINT, LEFT_SHIN, splinted));
        var next = step(splinted, Vitals.healthy(), 100).body().zones().get(LEFT_SHIN);
        assertEquals(68, next.wounds().getFirst().severity());
        assertEquals(32, next.bone());
        assertEquals(70, step(t, Vitals.healthy(), 100).body().zones().get(LEFT_SHIN).wounds().getFirst().severity());
        var both = new TissueState(40, 50, 30, 95, 30, 0, 0, List.of(new Wound(DISLOCATION.id(), 30),
                new Wound(CUT.id(), 60)), List.of(), List.of(), List.of());
        var dressed = Care.apply(BANDAGE, LEFT_SHIN, both);
        var layered = Care.apply(SPLINT, LEFT_SHIN, dressed);
        assertEquals(dressed, Care.remove(LEFT_SHIN, layered));
        assertEquals(both, Care.remove(LEFT_SHIN, dressed));
    }

    @Test void coolingIsTemporaryAndDoesNotEraseUnderlyingPain() {
        var t = wound(BURN, 40);
        var cold = Care.apply(COLD_PACK, LEFT_SHIN, t);
        assertEquals(5, step(cold, Vitals.healthy(), 5).vitals().pain());
        assertEquals(t.pain(), cold.pain());
        for (int i = 0; i < 25; i++) cold = Care.wear(cold);
        assertEquals(t, cold);
        assertEquals(30, Care.effectivePain(cold));
    }
}
