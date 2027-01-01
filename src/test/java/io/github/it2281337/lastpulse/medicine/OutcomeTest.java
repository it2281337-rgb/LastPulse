package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class OutcomeTest {
    private final TissueState wound = new TissueState(65,60,55,80,40,70,0,
            List.of(new Wound(InjuryType.CUT.id(),40),new Wound(InjuryType.DISLOCATION.id(),55)),
            List.of(new ForeignBody("lastpulse:fragment",10)),List.of(),List.of());

    private TissueState use(Remedy r,int score) {
        return Outcome.improve(r,wound,Care.apply(r,ZoneId.RIGHT_FOREARM,wound),score);
    }

    @Test void boundedCostAndDelay() {
        assertEquals(32,Outcome.duration(Integer.MIN_VALUE));
        assertEquals(8,Outcome.duration(Integer.MAX_VALUE));
        for (var r : Remedy.values()) {
            assertEquals(r.isAdvanced() ? 1 : 2,Outcome.cost(r,39));
            assertEquals(1,Outcome.cost(r,40));
            assertEquals(1,Outcome.cost(r,99));
        }
    }

    @Test void noInstantCureAndOnlyApplicableEquipmentChanges() {
        assertEquals(65,use(Remedy.BANDAGE,0).dressings().getFirst().integrity());
        assertEquals(100,use(Remedy.SPLINT,100).splints().getFirst().integrity());
        assertEquals(20,use(Remedy.ANTISEPTIC,100).contamination());
        assertEquals(46,use(Remedy.ANTISEPTIC,0).contamination());
        assertTrue(use(Remedy.TWEEZERS,80).foreignBodies().isEmpty());
        assertEquals(32,use(Remedy.TWEEZERS,80).pain());
        assertEquals(wound,use(Remedy.MEDICAL_GLUE,100));
        for(var r : Remedy.values()) assertEquals(wound.wounds(),use(r,100).wounds());
    }
}
