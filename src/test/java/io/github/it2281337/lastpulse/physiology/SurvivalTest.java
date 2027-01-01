package io.github.it2281337.lastpulse.physiology;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.pharmacology.Condition;
import io.github.it2281337.lastpulse.pharmacology.Rules;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.github.it2281337.lastpulse.physiology.Survival.Thermal.*;
import static org.junit.jupiter.api.Assertions.*;

class SurvivalTest {
    private static Vitals run(Vitals v, Survival environment, Condition condition, int ticks, boolean severe) {
        for (int tick = 5; tick <= ticks; tick += 5) {
            v = Physiology.step(BodyState.healthy(), v, true, true, false, tick, Rates.DEFAULT,
                    condition, Rules.DEFAULT, severe, true, environment).vitals();
        }
        return v;
    }

    @Test void neutralAndBounds() {
        assertEquals(Survival.NEUTRAL, new Survival(null, Integer.MAX_VALUE));
        assertEquals(0, new Survival(COLD, Integer.MIN_VALUE).hydration());
        var healthy = Vitals.healthy();
        assertSame(healthy, run(healthy, new Survival(NORMAL, 10), Condition.healthy(), 100, true));
    }

    @Test void thermalBandsAndInfectionInteract() {
        var healthy = Vitals.healthy();
        var cold = run(healthy, new Survival(COLD, 20), Condition.healthy(), 100, true);
        var frozen = run(healthy, new Survival(FROSTBITE, 20), Condition.healthy(), 100, true);
        assertTrue(frozen.respiration() < cold.respiration() && cold.respiration() < 100);
        var fever = new Condition(0, 0, 80, Map.of());
        var hot = run(healthy, new Survival(HOT, 20), fever, 100, true);
        var extreme = run(healthy, new Survival(HEAT_STROKE, 20), fever, 100, true);
        assertTrue(extreme.consciousness() < hot.consciousness());
        assertTrue(new Survival(HEAT_STROKE, 20).thermalLoad(80) > 1);
        assertEquals(80, fever.temperature());
    }

    @Test void dryHeatReducesRecoveryWithoutTakingBloodAndShelterRestoresIt() {
        var low = new Vitals(90, 0, 0, 90, 40, 100, 100, 100, 0, 0, 100, 0, Vitals.Phase.STABLE);
        var hot = run(low, new Survival(HEAT_STROKE, 20), Condition.healthy(), 100, true);
        var dry = run(low, new Survival(HEAT_STROKE, 0), Condition.healthy(), 100, true);
        assertTrue(dry.blood() > 90 && dry.blood() < hot.blood());
        assertTrue(dry.pressure() < hot.pressure() && dry.oxygen() < hot.oxygen());
        assertEquals(Vitals.healthy(), run(dry, Survival.NEUTRAL, Condition.healthy(), 2000, true));
    }

    @Test void combinedStressUsesExistingCriticalPathAndCanBeDisabled() {
        var low = new Vitals(40, 0, 0, 25, 50, 40, 100, 25, 0, 0, 100, 0, Vitals.Phase.SHOCK);
        var exposure = new Survival(FROSTBITE, 0);
        var critical = run(low, exposure, Condition.healthy(), 100, true);
        assertEquals(Vitals.Rhythm.ARREST, critical.rhythm());
        assertTrue(critical.fatal());
        var safe = run(low, exposure, Condition.healthy(), 200, false);
        assertTrue(safe.motorControl());
        assertFalse(safe.fatal());
        assertEquals(Vitals.Rhythm.REGULAR, safe.rhythm());
    }
}
