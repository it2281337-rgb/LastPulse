package io.github.it2281337.lastpulse.simulation;

import io.github.it2281337.lastpulse.physiology.Vitals;
import org.junit.jupiter.api.Test;

import static io.github.it2281337.lastpulse.simulation.PlayerPhysiology.allowedHealing;
import static org.junit.jupiter.api.Assertions.*;

class PlayerPhysiologyTest {
    @Test void healingRespectsPhysiologyWithoutRemovingExistingHearts() {
        var hurt = new Vitals(50, 0, 0, 50, 60, 70, 90, 50, 0, 0, 100, 0, Vitals.Phase.SHOCK);
        assertEquals(1, allowedHealing(9, 20, 4, hurt));
        assertEquals(0, allowedHealing(11, 20, 4, hurt));
        assertEquals(0.5f, allowedHealing(6, 20, 0.5f, hurt));
        assertEquals(4, allowedHealing(9, 20, 4, Vitals.healthy()));
        assertEquals(2, allowedHealing(18, 40, 8, hurt));
        assertEquals(0, allowedHealing(0, 20, 4, hurt));
        assertEquals(0, allowedHealing(2, 20, Float.NaN, hurt));
    }
}
