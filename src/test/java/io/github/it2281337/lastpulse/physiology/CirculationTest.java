package io.github.it2281337.lastpulse.physiology;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.pharmacology.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.it2281337.lastpulse.physiology.Vitals.Rhythm.*;
import static io.github.it2281337.lastpulse.physiology.Vitals.Phase.*;

class CirculationTest {
    private static Vitals run(Vitals v, int ticks, boolean severe, boolean faint) {
        for (int i = 5; i <= ticks; i += 5) {
            v = Physiology.step(BodyState.healthy(), v, false, false, false, i,
                    Rates.DEFAULT, Condition.healthy(), Rules.DEFAULT, severe, faint).vitals();
        }
        return v;
    }

    private static Vitals initial(int blood) {
        return new Vitals(blood, 0, 0, 30, 50, 35, 100, 30, 0, 0, 100, 0, SHOCK);
    }

    @Test void shockAndLossOfControlAreDistinct() {
        var low = initial(43);
        var faint = run(low, 5, true, true);
        assertEquals(FAINT, faint.phase());
        assertEquals(IRREGULAR, faint.rhythm());
        assertFalse(faint.motorControl());
        assertTrue(run(faint, 85, true, true).motorControl());
        var awake = run(low, 5, true, false);
        assertTrue(awake.severeShock());
        assertTrue(awake.motorControl());
        assertEquals(IRREGULAR, awake.rhythm());
    }

    @Test void arrestIsBoundedAndTotemRestartsCirculation() {
        var stopped = run(initial(5), 95, true, true);
        assertEquals(ARREST, stopped.rhythm());
        assertEquals(0, stopped.pressure());
        assertEquals(0, stopped.pulse());
        assertFalse(stopped.motorControl());
        assertFalse(stopped.fatal());
        assertEquals(0, stopped.injured().clotting());
        assertEquals(ARREST, stopped.injured().rhythm());
        var fatal = run(stopped, 5, true, true);
        assertTrue(fatal.fatal());
        var alive = run(fatal.afterTotem(), 400, true, true);
        assertEquals(REGULAR, alive.rhythm());
        assertTrue(alive.motorControl());
        assertFalse(alive.fatal());
        var safe = run(fatal, 3000, false, false);
        assertFalse(safe.fatal());
        assertEquals(REGULAR, safe.rhythm());
        assertTrue(safe.motorControl());
    }

    @Test void breathingCanRestartAfterProlongedSubmersion() {
        var low = Vitals.healthy();
        for (int tick = 5; tick <= 200; tick += 5)
            low = Physiology.step(BodyState.healthy(), low, true, true, true, tick, Rates.DEFAULT).vitals();
        assertEquals(ARREST, low.rhythm());
        assertEquals(0, low.respiration());
        assertFalse(low.fatal());
        var clear = run(low, 300, true, true);
        assertEquals(REGULAR, clear.rhythm());
        assertEquals(100, clear.oxygen());
        assertTrue(clear.motorControl());
    }

    @Test void mixedDrugsDepressBreathingAndDestabilizePulse() {
        var mixed = new Condition(0, 0, 0, Map.of(Substance.IMPULS, new Exposure(80,0,0),
                Substance.SOMNIL, new Exposure(80,0,0)));
        var v = Vitals.healthy();
        for (int tick = 5; tick <= 60; tick += 5)
            v = Physiology.step(BodyState.healthy(), v, true, true, false, tick, Rates.DEFAULT,
                    mixed, Rules.DEFAULT).vitals();
        assertTrue(v.respiration() < 100);
        assertEquals(IRREGULAR, v.rhythm());
        assertTrue(v.oxygen() < 80);
        var clear = run(v, 600, true, true);
        assertEquals(REGULAR, clear.rhythm());
        assertEquals(100, clear.respiration());
    }
}
