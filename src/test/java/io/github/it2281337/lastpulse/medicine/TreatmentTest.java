package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.damage.HitKind;
import io.github.it2281337.lastpulse.damage.Injuries;
import org.junit.jupiter.api.Test;

import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;
import static org.junit.jupiter.api.Assertions.*;

class TreatmentTest {
    @Test void cyclingWrapsAndSkipsCoveredOrIncompatibleZones() {
        var wound = Injuries.apply(TissueState.healthy(), LEFT_HAND, HitKind.PUNCTURE, 4, 3);
        var body = BodyState.healthy().withZone(LEFT_HAND, wound).withZone(RIGHT_FOOT, wound);
        assertEquals(LEFT_HAND, Treatment.next(body, Remedy.BANDAGE, null));
        assertEquals(RIGHT_FOOT, Treatment.next(body, Remedy.BANDAGE, LEFT_HAND));
        assertEquals(LEFT_HAND, Treatment.next(body, Remedy.BANDAGE, RIGHT_FOOT));
        var covered = body.withZone(LEFT_HAND, Care.apply(Remedy.GAUZE, LEFT_HAND, wound));
        assertEquals(RIGHT_FOOT, Treatment.next(covered, Remedy.BANDAGE, RIGHT_FOOT));
        assertNull(Treatment.next(covered, Remedy.SPLINT, null));
        assertNull(Treatment.next(BodyState.healthy(), Remedy.CLOTH, null));
    }
}
