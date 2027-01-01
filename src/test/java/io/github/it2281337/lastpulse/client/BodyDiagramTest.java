package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.anatomy.ZoneId;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BodyDiagramTest {
    @Test void allSixteenTargetsMatchTheFrontView() {
        int[][] centers={{384,108},{384,149},{384,178},{384,194},
                {421,146},{347,146},{451,149},{317,149},{489,147},{279,147},
                {399,222},{369,222},{401,250},{367,250},{401,281},{367,281}};
        assertEquals(ZoneId.values().length,centers.length);
        for(var id:ZoneId.values()) {
            int[] p=centers[id.ordinal()];
            assertEquals(id,BodyDiagram.pick(p[0],p[1]));
        }
        assertNull(BodyDiagram.pick(384,250));
        assertNull(BodyDiagram.pick(0,0));
    }
}
