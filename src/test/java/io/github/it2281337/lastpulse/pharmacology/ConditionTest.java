package io.github.it2281337.lastpulse.pharmacology;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.physiology.*;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static io.github.it2281337.lastpulse.anatomy.InjuryType.*;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.CHEST;
import static io.github.it2281337.lastpulse.pharmacology.Substance.*;
import static org.junit.jupiter.api.Assertions.*;

class ConditionTest {
    private static final Rules DEFAULT = Rules.DEFAULT;
    private static final Condition EMPTY = Condition.healthy();

    @Test void boundedAndImmutableEvenWithExtremeValues() {
        var input = new EnumMap<Substance, Exposure>(Substance.class);
        input.put(SEPTARA, new Exposure(Integer.MAX_VALUE, Integer.MIN_VALUE, 101));
        input.put(VELIN, Exposure.NONE);
        var state = new Condition(Integer.MAX_VALUE, -1, 200, input);
        input.clear();
        assertEquals(new Condition(100, 0, 100, Map.of(SEPTARA, new Exposure(100, 0, 100))), state);
        assertThrows(UnsupportedOperationException.class, state.drugs()::clear);
        assertEquals(1, new Rules(Double.NaN, false, false, false).infectionRisk());
        assertEquals(4, new Rules(20, false, false, false).infectionRisk());
        assertEquals(0, new Rules(-1, false, false, false).infectionRisk());
        for (int i = 0; i < 1000; i++) {
            for (var substance : Substance.values()) state = state.dose(substance, DEFAULT);
        }
        assertEquals(100, state.toxicity(DEFAULT));
        assertEquals(100, state.get(VELIN).level());
        assertEquals(100, state.get(VELIN).tolerance());
        assertEquals(50, state.strength(VELIN));
    }

    @Test void everySubstanceExpiresAndReturnsToBaseline() {
        for (var s : Substance.values()) {
            var state = EMPTY.dose(s, DEFAULT);
            int duration = s.duration(state.get(s).level());
            assertEquals(s == IMPULS || s == SOMNIL ? 20 : 40, duration);
            for (int i = duration; i > 0; i--) {
                assertEquals(i, s.duration(state.get(s).level()));
                assertTrue(state.strength(s) > 0);
                state = state.decay(DEFAULT);
            }
            assertEquals(EMPTY, state);
        }
    }

    @Test void repeatedUseToleranceWithdrawalAndSwitches() {
        var state = EMPTY.dose(VELIN, DEFAULT).dose(VELIN, DEFAULT).dose(VELIN, DEFAULT);
        assertEquals(30, state.get(VELIN).tolerance());
        assertEquals(85, state.strength(VELIN));
        assertEquals(40, state.toxicity(DEFAULT));
        assertEquals(0, state.toxicity(new Rules(1, false, true, true)));
        assertEquals(0, state.decay(new Rules(1, true, false, true)).get(VELIN).tolerance());
        for (int i = 0; i < 100; i++) state = state.decay(DEFAULT);
        assertEquals(0, state.strength(VELIN));
        assertEquals(30, state.withdrawal());
        assertEquals(0, state.decay(new Rules(1, true, true, false)).withdrawal());
        assertTrue(simulate(BodyState.healthy(), state, 5).vitals().pain() > 0);
        for (int i = 0; i < 30; i++) state = state.decay(DEFAULT);
        assertEquals(EMPTY, state);
    }

    private static Physiology.Result simulate(BodyState body, Condition state, int tick) {
        return Physiology.step(body, Vitals.healthy().injured(), true, false, false, tick,
                Rates.DEFAULT, state, DEFAULT);
    }

    @Test void conflictingEffectsAndComplicationsAffectVitals() {
        var stim = EMPTY.dose(IMPULS, DEFAULT);
        var sedative = EMPTY.dose(SOMNIL, DEFAULT);
        var combo = stim.dose(SOMNIL, DEFAULT);
        assertEquals(20, combo.strength(IMPULS));
        assertEquals(20, combo.strength(SOMNIL));
        assertEquals(40, combo.toxicity(DEFAULT));
        var body = BodyState.healthy();
        assertTrue(simulate(body, stim, 5).vitals().pulse() > 40);
        assertTrue(simulate(body, sedative, 5).vitals().pulse() < 40);
        assertTrue(simulate(body, combo, 5).vitals().pressure() < 100);
        assertTrue(simulate(body, sedative.dose(VELIN, DEFAULT), 5).vitals().consciousness()
                < simulate(body, sedative, 5).vitals().consciousness());
        var illness = new Condition(0, 100, 100, Map.of());
        var sick = Physiology.step(body, Vitals.healthy(), true, true, false, 5, Rates.DEFAULT, illness, DEFAULT);
        assertTrue(sick.vitals().pressure() < 100);
        assertTrue(sick.vitals().oxygen() < 100);
        assertTrue(sick.vitals().consciousness() < 65);
    }

    @Test void targetEffectsPreserveOtherWoundsAndDoNotBypassTheHealingCycle() {
        var cut = new Wound(CUT.id(), 32);
        var tissue = new TissueState(60, 100, 100, 100, 50, 0, 20, List.of(cut, new Wound(POISONING.id(), 4)),
                List.of(), List.of(), List.of());
        var body = BodyState.healthy().withZone(CHEST, tissue);
        var baseline = simulate(body, EMPTY, 20);
        assertEquals(52, baseline.vitals().pain());
        assertEquals(26, simulate(body, EMPTY.dose(VELIN, DEFAULT), 20).vitals().pain());
        var cleared = simulate(body, EMPTY.dose(VENEX, DEFAULT), 20).body().zones().get(CHEST);
        assertEquals(List.of(cut), cleared.wounds());
        assertEquals(tissue.infection(), cleared.infection());
        assertEquals(body, simulate(body, EMPTY.dose(VENEX, DEFAULT), 15).body());
        assertTrue(simulate(body, EMPTY.dose(COAGEL, DEFAULT), 20).vitals().clotting() > baseline.vitals().clotting());
        var recovering = BodyState.healthy().withZone(CHEST, new TissueState(60, 100, 100, 100,
                50, 0, 0, List.of(new Wound(BRUISE.id(), 10)), List.of(), List.of(), List.of()));
        var boosted = EMPTY.dose(REVITA, DEFAULT);
        assertEquals(recovering, simulate(recovering, boosted, 95).body());
        assertEquals(62, simulate(recovering, boosted, 100).body().zones().get(CHEST).skin());
        assertEquals(61, simulate(recovering, EMPTY, 100).body().zones().get(CHEST).skin());
    }
}
