package io.github.it2281337.lastpulse.mobility;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.anatomy.InjuryType;
import io.github.it2281337.lastpulse.anatomy.ZoneId;

import static io.github.it2281337.lastpulse.anatomy.InjuryType.*;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;

record LimbPenalties(double mining, double attackSpeed, double projectileSpeed, double movement, double jump) {
    static final LimbPenalties NONE = new LimbPenalties(0, 0, 0, 0, 0);

    static LimbPenalties from(BodyState body) {
        // One limiting segment per limb. The opposite limb still provides support.
        double arms = (loss(body, LEFT_UPPER_ARM, LEFT_FOREARM, LEFT_HAND)
                + loss(body, RIGHT_UPPER_ARM, RIGHT_FOREARM, RIGHT_HAND)) / 200.0;
        double legs = (loss(body, LEFT_THIGH, LEFT_SHIN, LEFT_FOOT)
                + loss(body, RIGHT_THIGH, RIGHT_SHIN, RIGHT_FOOT)) / 200.0;
        // Coordination affects aim and gait. Exertion also depends on the torso.
        // Keep the strongest limit per action, including with repeated trauma.
        double coordination = 0.75 * strongest(body, HEAD, BRAIN_TRAUMA, CONCUSSION);
        double exertion = 0.65 * Math.max(strongest(body, CHEST, LUNG_TRAUMA, INTERNAL_INJURY),
                strongest(body, ABDOMEN, ABDOMINAL_TRAUMA, INTERNAL_INJURY));
        double aim = Math.max(arms, coordination);
        double work = Math.max(aim, exertion);
        double support = Math.max(legs, strongest(body, PELVIS, INTERNAL_INJURY, VESSEL_TEAR));
        double gait = Math.max(support, Math.max(coordination, exertion));
        return new LimbPenalties(0.50 * work, 0.35 * work, 0.30 * aim, 0.35 * gait, 0.08 * gait);
    }

    private static double strongest(BodyState body, ZoneId zone, InjuryType first, InjuryType second) {
        int severity = 0;
        for (var wound : body.zones().get(zone).wounds()) {
            if (first.id().equals(wound.type()) || second.id().equals(wound.type())) {
                severity = Math.max(severity, wound.severity());
            }
        }
        return severity / 100.0;
    }

    static int loss(BodyState body, ZoneId proximal, ZoneId middle, ZoneId distal) {
        var zones = body.zones();
        return 100 - Math.min(zones.get(proximal).functionality(),
                Math.min(zones.get(middle).functionality(), zones.get(distal).functionality()));
    }
}
