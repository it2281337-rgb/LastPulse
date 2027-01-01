package io.github.it2281337.lastpulse.physiology;

import io.github.it2281337.lastpulse.anatomy.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import io.github.it2281337.lastpulse.medicine.Care;
import io.github.it2281337.lastpulse.medicine.Remedy;

import static io.github.it2281337.lastpulse.anatomy.InjuryType.*;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;
import static io.github.it2281337.lastpulse.physiology.Vitals.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

class PhysiologyTest {
    @Test void severeClosedDamageRecoversAtRestButTornVesselNeedsCare() {
        for (var type : List.of(BURN, FROSTBITE, BRUISE, CONCUSSION, INTERNAL_INJURY)) {
            var body = wounded(HEAD, type, 65);
            assertEquals(65, run(body, Vitals.healthy(), 300, true, false, false, 5)
                    .body().zones().get(HEAD).wounds().getFirst().severity());
            assertEquals(BodyState.healthy(), run(body, Vitals.healthy(), 5000, true, true, false, 5).body());
        }
        var torn = wounded(LEFT_HAND, VESSEL_TEAR, 30);
        assertEquals(30, run(torn, Vitals.healthy(), 500, true, true, false, 5)
                .body().zones().get(LEFT_HAND).wounds().getFirst().severity());
    }

    @Test void organsInteractAndRequireRest() {
        var head = wounded(HEAD, BRAIN_TRAUMA, 50);
        var chest = wounded(CHEST, LUNG_TRAUMA, 40);
        var abdomen = wounded(ABDOMEN, ABDOMINAL_TRAUMA, 40);
        var combined = head.withZone(CHEST, chest.zones().get(CHEST))
                .withZone(ABDOMEN, abdomen.zones().get(ABDOMEN));
        var v = Vitals.healthy().injured();
        var result = run(combined, v, 5, true, true, false, 5).vitals();
        assertTrue(result.internal() > run(head, v, 5, true, true, false, 5).vitals().internal());
        assertTrue(result.consciousness() < 80);
        assertTrue(run(chest, Vitals.healthy(), 100, true, false, false, 5).vitals().oxygen() < 75);
        assertEquals(50, run(combined, Vitals.healthy(), 500, true, false, false, 5)
                .body().zones().get(HEAD).wounds().getFirst().severity());
        assertEquals(BodyState.healthy(), run(combined, Vitals.healthy(), 8000, true, true, false, 5).body());
    }

    @Test void prolongedTourniquetProducesOneReversibleObstruction() {
        var body = wounded(LEFT_HAND, VESSEL_TEAR, 25);
        var tissue = body.zones().get(LEFT_HAND);
        var tied = Care.apply(Remedy.TOURNIQUET, LEFT_HAND, tissue);
        assertEquals(0, Care.externalFactor(tied, tied.wounds().getFirst()));
        for (int i = 0; i < 30; i++) tied = Care.wear(tied);
        assertEquals(2, tied.wounds().size());
        assertEquals(THROMBUS.id(), tied.wounds().getLast().type());
        assertTrue(tied.functionality() < tissue.functionality());
        var dressed = Care.apply(Remedy.BANDAGE, LEFT_HAND, Care.remove(LEFT_HAND, tied));
        assertEquals(BodyState.healthy(), run(body.withZone(LEFT_HAND, dressed),
                Vitals.healthy(), 5000, true, true, false, 5).body());
    }

    private static BodyState wounded(ZoneId zone, InjuryType type, int severity) {
        return BodyState.healthy().withZone(zone, new TissueState(100 - severity, 100 - severity,
                100, 100, severity / 2, 0, 0, List.of(new Wound(type.id(), severity)),
                List.of(), List.of(), List.of()));
    }

    private static Physiology.Result run(BodyState body, Vitals v, int ticks, boolean fed, boolean rest,
                                         boolean drowning, int stride) {
        var result = new Physiology.Result(body, v);
        for (int tick = stride; tick <= ticks; tick += stride) {
            result = Physiology.step(result.body(), result.vitals(), fed, rest, drowning, tick, Rates.DEFAULT);
        }
        return result;
    }

    @Test
    void healthyLongRunAndInvalidNumbers() {
        var v = new Vitals(Double.NaN, Double.POSITIVE_INFINITY, -10, 200, Double.NaN, 110, Double.NaN,
                500, -100, Double.NEGATIVE_INFINITY, 112, Integer.MAX_VALUE, null);
        assertEquals(Vitals.healthy(), v);
        assertEquals(new Rates(.25, 4, 1, 1, 1), new Rates(-1, Double.MAX_VALUE,
                Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY));
        assertEquals(v, run(new BodyState(java.util.Map.of()), v, 500_000, false, false, false, 5).vitals());
        var edge = Physiology.step(wounded(HEAD, CUT, 100), v.injured(), true, true, false,
                Long.MAX_VALUE - 7, new Rates(4, 4, 4, 4, 4));
        assertTrue(edge.vitals().blood() >= 0);
    }

    @Test
    void slowRecoveryNeedsFoodAndRestAcceleratesIt() {
        var body = wounded(LEFT_HAND, CUT, 20);
        var v = Vitals.healthy().injured();
        var still = run(body, v, 1200, true, true, false, 5);
        var moving = run(body, v, 1200, true, false, false, 5);
        var hungry = run(body, v, 1200, false, true, false, 5);
        assertEquals(body, hungry.body());
        assertTrue(still.vitals().blood() > hungry.vitals().blood());
        assertTrue(still.body().zones().get(LEFT_HAND).skin() > moving.body().zones().get(LEFT_HAND).skin());
        assertEquals(0, moving.vitals().external());
        assertEquals(moving, run(body, v, 1200, true, false, false, 1));
        var healed = run(body, v, 6000, true, true, false, 5);
        assertEquals(BodyState.healthy(), healed.body());
        assertEquals(Vitals.healthy(), healed.vitals());
    }

    @Test
    void majorWoundsSurviveFoodAndTotemButCanBleedAgain() {
        var body = wounded(LEFT_THIGH, LACERATION, 80);
        var revived = Vitals.healthy().injured().afterTotem();
        var result = run(body, revived, 12000, true, true, false, 5);
        var leg = result.body().zones().get(LEFT_THIGH);
        assertTrue(Physiology.bleeds(leg));
        assertEquals(80, leg.wounds().getFirst().severity());
        assertEquals(20, leg.skin());
        assertEquals(0, result.vitals().external());
        assertTrue(run(body, revived.injured(), 10, true, true, false, 5).vitals().external() > 0);
        assertFalse(Physiology.bleeds(wounded(LEFT_FOOT, BRUISE, 10).zones().get(LEFT_FOOT)));
    }

    @Test
    void internalAndExternalLossCascadeAndTotemRescues() {
        var body = wounded(CHEST, INTERNAL_INJURY, 100).withZone(LEFT_THIGH,
                wounded(LEFT_THIGH, CUT, 100).zones().get(LEFT_THIGH));
        var initial = Vitals.healthy().injured();
        var v = run(body, initial, 60, false, false, false, 5).vitals();
        assertTrue(v.external() > 0 && v.internal() > 0);
        assertTrue(v.pressure() < 100 && v.oxygen() < 100 && v.consciousness() < 100);
        assertTrue(v.pulse() > 40 && v.adrenaline() > 0);
        assertTrue(v.healthFraction() < 1);
        var dying = run(body, initial, 800, false, false, false, 5).vitals();
        assertTrue(dying.fatal());
        assertTrue(dying.brain() < 100);
        assertEquals(CRITICAL, dying.phase());
        assertFalse(run(body, dying.afterTotem(), 600, true, true, false, 5).vitals().fatal());
    }

    @Test
    void chestTraumaAffectsDeliveryEvenWithoutBleeding() {
        var chest = run(wounded(CHEST, BRUISE, 80), Vitals.healthy(), 120, false, false, false, 5);
        var leg = run(wounded(LEFT_SHIN, BRUISE, 80), Vitals.healthy(), 120, false, false, false, 5);
        assertEquals(100, chest.vitals().blood());
        assertTrue(chest.vitals().oxygen() < leg.vitals().oxygen());
        assertEquals(SHOCK, chest.vitals().phase());
    }

    @Test
    void faintIsBoundedEvenIfPlayerCannotEatUntilAwake() {
        var low = new Vitals(43, 0, 0, 29, 60, 33, 100, 33, 0, 0, 100, 0, SHOCK);
        var body = BodyState.healthy();
        assertEquals(FAINT, run(body, low, 5, false, false, false, 5).vitals().phase());
        assertEquals(SHOCK, run(body, low, 85, false, false, false, 5).vitals().phase());
        assertEquals(SHOCK, run(body, low, 200, false, false, false, 5).vitals().phase());
    }

    @Test
    void drowningCanBeInterruptedBeforeFatalThreshold() {
        var body = BodyState.healthy();
        var low = run(body, Vitals.healthy(), 160, true, true, true, 5).vitals();
        assertEquals(CRITICAL, low.phase());
        assertFalse(low.fatal());
        assertTrue(run(body, low, 100, true, true, true, 5).vitals().fatal());
        var recovered = run(body, low, 5000, true, true, false, 5).vitals();
        assertEquals(Vitals.healthy(), recovered);
    }
}
