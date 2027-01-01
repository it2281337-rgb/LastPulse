package io.github.it2281337.lastpulse.mobility;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.medicine.Remedy;
import io.github.it2281337.lastpulse.network.Posture;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;
import static io.github.it2281337.lastpulse.mobility.Collapse.*;

class CollapseTest {
    private static final BodyState NORMAL = BodyState.healthy();
    private static final Vitals OK = Vitals.healthy();

    @Test void priorityAndRelease() {
        for (var phase : Vitals.Phase.values()) {
            var v = new Vitals(100,0,0,100,40,100,100,100,0,0,100,0,phase);
            assertEquals(DEAD, resolve(false,false,v,NORMAL,30));
            assertEquals(UP, resolve(true,true,v,NORMAL,30));
            assertEquals(switch (phase) {
                case CRITICAL -> CRITICAL;
                case FAINT -> FAINT;
                default -> IMPACT;
            }, resolve(true,false,v,NORMAL,1));
        }
        assertEquals(UP, resolve(true,false,OK,NORMAL,0));
        assertTrue(FAINT.locked() && CRITICAL.locked() && IMPACT.locked());
        assertFalse(UNSUPPORTED.locked());
    }

    @Test void supportTracksWear() {
        var single = Limbs.lose(NORMAL, LEFT_FOOT);
        assertEquals(UP, resolve(true,false,OK,single,0));
        var both = Limbs.lose(single, RIGHT_SHIN);
        assertEquals(UNSUPPORTED, resolve(true,false,OK,both,0));
        for (var type : new Remedy[]{Remedy.MECHANICAL_PROSTHESIS,Remedy.ADVANCED_PROSTHESIS}) {
            var fixed = Limbs.device(both, LEFT_THIGH,type,100);
            assertEquals(UP, resolve(true,false,OK,fixed,0));
            assertEquals(UNSUPPORTED, resolve(true,false,OK,Limbs.device(fixed,LEFT_THIGH,type,0),0));
        }
    }

    @Test void wire() {
        var buf = Unpooled.buffer();
        try {
            for (var state : Collapse.values()) {
                var msg = new Posture(12537,state != UP && state != DEAD,state.locked());
                Posture.CODEC.encode(buf,msg);
                assertEquals(msg, Posture.CODEC.decode(buf));
                assertFalse(buf.isReadable());
            }
        } finally { buf.release(); }
    }

    @Test void stressAndSettle() {
        var joint = new Joint();
        var start = System.nanoTime();
        for (int i=0;i<1000000;i++) {
            joint.step(i%13==0 ? Double.NaN : (i%7)-3, i%2==0,i%5==0);
            assertTrue(Math.abs(joint.sample(.5f)) <= .721f);
        }
        System.out.println("R13 joint 1M ns "+(System.nanoTime()-start));
        for (int i=0;i<100;i++) joint.step(0,false,true);
        assertEquals(0,joint.sample(1),.001);
    }
}
