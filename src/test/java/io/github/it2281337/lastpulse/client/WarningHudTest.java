package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.physiology.Vitals;
import org.junit.jupiter.api.Test;

import static io.github.it2281337.lastpulse.physiology.Vitals.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

class WarningHudTest {
    private static WarningHud.Warning warn(Vitals.Phase phase, double blood, double oxygen,
                                           double brain, double external, double internal) {
        return WarningHud.warning(new Vitals(blood, external, internal, 50, 50, oxygen, brain, 17,
                0, 0, 0, 0, phase));
    }

    @Test void noPersistentPanelWhenStableOrAwaitingSnapshot() {
        assertNull(WarningHud.warning(null));
        assertNull(WarningHud.warning(Vitals.healthy()));
        assertNull(warn(STABLE, 90, 90, 90, 0.6, 0.5));
        assertEquals("lastpulse.hud.bleeding", warn(STABLE, 90, 90, 90, 1, 1).title());
    }

    @Test void reportsCriticalCauseAndConsciousness() {
        assertEquals("blood", warn(CRITICAL, 9, 20, 33, 4, 2).detail());
        assertEquals("oxygen", warn(CRITICAL, 87, 0, 79, 0, 0).detail());
        assertEquals("brain", warn(CRITICAL, 51, 30, 8, 0, 0).detail());
        assertEquals("lastpulse.phase.severeShock", warn(SHOCK, 51, 30, 8, 0, 0).title());
        assertEquals(17, warn(FAINT, 55, 20, 99, 2, 0).percent());
    }

    @Test void newWarningsRespectPriority() {
        var organs = Vitals.healthy().organs();
        var shock = new Vitals(65,0,0,55,50,80,organs,50,0,0,100,0,SHOCK);
        assertEquals("lastpulse.phase.shock", WarningHud.warning(shock).title());
        var arrest = new Vitals(50,0,0,0,0,30,organs,0,0,0,100,5,CRITICAL,20,Vitals.Rhythm.ARREST);
        assertEquals("lastpulse.rhythm.arrest", WarningHud.warning(arrest).title());
        var rhythm = new Vitals(80,0,0,75,65,90,organs,75,0,0,100,0,STABLE,80,Vitals.Rhythm.IRREGULAR);
        assertEquals("lastpulse.rhythm.irregular", WarningHud.warning(rhythm).title());
        var weak = new Vitals(80,0,0,75,65,90,organs,75,0,0,100,0,STABLE,20,Vitals.Rhythm.IRREGULAR);
        assertEquals("lastpulse.hud.lowRespiration", WarningHud.warning(weak).title());
    }
}
