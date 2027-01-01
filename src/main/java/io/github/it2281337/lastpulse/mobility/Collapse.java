package io.github.it2281337.lastpulse.mobility;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.physiology.Vitals;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;

public enum Collapse {
    UP, IMPACT, UNSUPPORTED, CRITICAL, FAINT, DEAD;

    public boolean locked() { return this != UP && this != UNSUPPORTED; }

    public static Collapse resolve(boolean alive, boolean exempt, Vitals v, BodyState body, int remaining) {
        if (!alive) return DEAD;
        if (exempt) return UP;
        if (!v.motorControl()) return FAINT;
        if (v.phase() == Vitals.Phase.CRITICAL) return CRITICAL;
        if (remaining > 0) return IMPACT;
        return LimbPenalties.loss(body, LEFT_THIGH, LEFT_SHIN, LEFT_FOOT) >= 90
            && LimbPenalties.loss(body, RIGHT_THIGH, RIGHT_SHIN, RIGHT_FOOT) >= 90 ? UNSUPPORTED : UP;
    }
}
