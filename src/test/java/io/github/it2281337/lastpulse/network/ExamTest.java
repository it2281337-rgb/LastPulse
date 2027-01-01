package io.github.it2281337.lastpulse.network;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.it2281337.lastpulse.network.MenuNetwork.*;

class ExamTest {
    @Test void sparseSnapshotResetsOldInjuriesAndPreservesChangedZones() {
        var healthy=io.github.it2281337.lastpulse.anatomy.BodyState.healthy();
        var id=io.github.it2281337.lastpulse.anatomy.ZoneId.CHEST;
        var injured=healthy.withZone(id,healthy.zones().get(id).withPain(21));
        for(var body:java.util.List.of(healthy,injured)) {
            var data=io.github.it2281337.lastpulse.persistence.BodyCodec.networkSnapshot(body);
            assertEquals(body==healthy?0:1,data.getCompound("zones").size());
            assertEquals(body,io.github.it2281337.lastpulse.persistence.BodyCodec.decode(data));
        }
    }

    @Test void boundedCanonicalTarget() {
        for(var bad:new String[]{"","-1","0","01"," 1","+1","1.0","2147483648","chest"})
            assertEquals(-1,parseId(bad));
        assertEquals(123,parseId("123"));
    }

    @Test void limitIsPerTickAndDoesNotStarveCursor() {
        var window=new Window();
        for(int tick:new int[]{0,1,Integer.MAX_VALUE,Integer.MIN_VALUE}) {
            for(int i=1;i<=12;i++) assertEquals(i<=3,window.limit(tick,false));
            for(int i=1;i<=12;i++) assertEquals(i<=4,window.limit(tick,true));
        }
    }

    @Test void actionsCannotRebindTargetOrSupplyInvalidStacks() {
        var w=new Window();
        assertTrue(w.accept(new Request(1,0,1,OPEN,"77",Supply.NONE),0));
        var real=new Supply(0,"bandage",1,0);
        assertFalse(w.accept(new Request(1,w.token,2,PLAY,"78",real),1));
        for(var s:new Supply[]{new Supply(36,"bandage",1,0),new Supply(-1,"bandage",1,0),
                new Supply(0,"bandage",-1,0),new Supply(0,"bandage",Integer.MAX_VALUE,0),
                new Supply(0,"bandage",1,-1),new Supply(0,"",1,0)})
            assertFalse(w.accept(new Request(1,w.token,2,PLAY,"chest",s),1));
        assertTrue(w.accept(new Request(1,w.token,2,PLAY,"chest",real),1));
        assertFalse(w.accept(new Request(1,w.token,2,PLAY,"chest",real),2));
    }
}
