package io.github.it2281337.lastpulse.medicine;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;

class CooperationTest {
    @Test void independentWoundsAndExclusiveOperations() {
        var wrap=new Procedure(CHEST,Remedy.BANDAGE,null);
        var other=new Procedure(LEFT_FOREARM,Remedy.BANDAGE,null);
        assertFalse(Treatment.conflicts(wrap,other));
        for(var b:new Procedure[]{wrap,new Procedure(CHEST,null,null),
                new Procedure(LEFT_HAND,Remedy.SURGICAL_KIT,null),
                new Procedure(HEAD,null,Product.SOAP)}) {
            assertTrue(Treatment.conflicts(wrap,b));
            assertTrue(Treatment.conflicts(b,wrap));
        }
    }
}
