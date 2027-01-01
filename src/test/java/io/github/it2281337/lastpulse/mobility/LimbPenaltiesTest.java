package io.github.it2281337.lastpulse.mobility;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.anatomy.TissueState;
import io.github.it2281337.lastpulse.anatomy.Wound;
import io.github.it2281337.lastpulse.anatomy.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;
import static io.github.it2281337.lastpulse.anatomy.InjuryType.*;
import static org.junit.jupiter.api.Assertions.*;

class LimbPenaltiesTest {
    private static TissueState impaired(int muscle) {
        return new TissueState(100, muscle, 100, 100, 0, 0, 0, List.of(), List.of(), List.of(), List.of());
    }

    private static TissueState trauma(Wound... wounds) {
        return new TissueState(100, 100, 100, 100, 0, 0, 0, List.of(wounds), List.of(), List.of(), List.of());
    }

    @Test
    void headTraumaLimitsAimAndGaitUntilRecoveryWithoutDoubleCounting() {
        var body = BodyState.healthy().withZone(HEAD,
                trauma(new Wound(CONCUSSION.id(), 40), new Wound(BRAIN_TRAUMA.id(), 80)));
        var penalties = LimbPenalties.from(body);
        assertEquals(0.18, penalties.projectileSpeed(), 1e-9);
        assertEquals(0.21, penalties.movement(), 1e-9);
        assertEquals(penalties, LimbPenalties.from(body.withZone(LEFT_HAND, impaired(0))));
        assertEquals(LimbPenalties.NONE, LimbPenalties.from(body.withZone(HEAD, TissueState.healthy())));
    }

    @Test
    void torsoLimitsExertionButPelvisOnlyAffectsSupport() {
        var body = BodyState.healthy().withZone(CHEST, trauma(new Wound(LUNG_TRAUMA.id(), 80)))
                .withZone(ABDOMEN, trauma(new Wound(ABDOMINAL_TRAUMA.id(), 90)));
        var penalties = LimbPenalties.from(body);
        assertEquals(0.2925, penalties.mining(), 1e-9);
        assertEquals(0.20475, penalties.attackSpeed(), 1e-9);
        assertEquals(0, penalties.projectileSpeed());
        assertEquals(0.20475, penalties.movement(), 1e-9);
        var pelvic = LimbPenalties.from(body.withZone(PELVIS, trauma(new Wound(INTERNAL_INJURY.id(), 100))));
        assertEquals(penalties.mining(), pelvic.mining());
        assertEquals(0.35, pelvic.movement());
        assertEquals(0.08, pelvic.jump());
    }

    @Test
    void healthyAndNonLimbChangesGiveNoPenalty() {
        var body = BodyState.healthy();
        assertEquals(LimbPenalties.NONE, LimbPenalties.from(body));
        for (var zone : List.of(HEAD, CHEST, ABDOMEN, PELVIS)) {
            body = body.withZone(zone, impaired(0));
        }
        assertEquals(LimbPenalties.NONE, LimbPenalties.from(body));
    }

    @Test
    void eitherArmAffectsMiningAttackAndShotsOnly() {
        for (var zone : List.of(LEFT_UPPER_ARM, RIGHT_UPPER_ARM, LEFT_FOREARM, RIGHT_FOREARM, LEFT_HAND, RIGHT_HAND)) {
            var body = BodyState.healthy().withZone(zone, impaired(0));
            assertEquals(new LimbPenalties(0.25, 0.175, 0.15, 0, 0), LimbPenalties.from(body));
        }
    }

    @Test
    void eitherLegAffectsMovementAndJumpOnly() {
        for (var zone : List.of(LEFT_THIGH, RIGHT_THIGH, LEFT_SHIN, RIGHT_SHIN, LEFT_FOOT, RIGHT_FOOT)) {
            var body = BodyState.healthy().withZone(zone, impaired(0));
            assertEquals(new LimbPenalties(0, 0, 0, 0.175, 0.04), LimbPenalties.from(body));
        }
    }

    @Test
    void penaltiesAreCappedAndNeverStackOnOneLimb() {
        var body = BodyState.healthy().withZone(LEFT_HAND, impaired(20));
        var penalties = LimbPenalties.from(body);
        assertEquals(0.20, penalties.mining(), 1e-9);
        assertEquals(penalties, LimbPenalties.from(body.withZone(LEFT_UPPER_ARM, impaired(40))));
        for (var zone : ZoneId.values()) body = body.withZone(zone, impaired(0));
        assertEquals(new LimbPenalties(0.5, 0.35, 0.3, 0.35, 0.08), LimbPenalties.from(body));
    }
}
