package io.github.it2281337.lastpulse.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SupplyRingTest {
    @Test void visibleSlotsFollowInventoryPages() {
        for(int count=0;count<=36;count++) for(int base=0;base<36;base+=12)
            for(int i=0;i<12;i++)
                assertEquals(base+i<count?base+i:-1,SupplyRing.pick(SupplyRing.x(i),SupplyRing.y(i),base,count));
    }

    @Test void gapsAndOutsideEdgesDoNotSelect() {
        assertEquals(-1,SupplyRing.pick(384,182,0,12));
        assertEquals(-1,SupplyRing.pick(404,52,0,12));
        assertEquals(0,SupplyRing.pick(364,32,0,12));
    }
}
