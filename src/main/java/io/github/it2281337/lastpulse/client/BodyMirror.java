package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.anatomy.TissueState;
import io.github.it2281337.lastpulse.anatomy.ZoneId;
import io.github.it2281337.lastpulse.pharmacology.Condition;
import io.github.it2281337.lastpulse.physiology.Vitals;
import java.util.Optional;

/** One connection. Never display a partial body while waiting for recovery. */
final class BodyMirror {
    private long revision;
    private BodyState body;
    private Vitals vitals;
    private Condition condition;
    private int retryTicks = 40;

    Optional<BodyState> current() {
        return Optional.ofNullable(body);
    }

    Optional<Vitals> vitals() {
        return Optional.ofNullable(vitals);
    }

    Optional<Condition> condition() {
        return Optional.ofNullable(condition);
    }

    void conditionDelta(long next, Condition value) {
        if (accept(next)) condition = value;
    }

    void snapshot(long next, BodyState value, Vitals meters, Condition status) {
        if (next > revision) {
            body = value;
            vitals = meters;
            condition = status;
            revision = next;
        }
    }

    void delta(long next, ZoneId zone, TissueState tissue) {
        if (accept(next)) body = body.withZone(zone, tissue);
    }

    void vitalsDelta(long next, Vitals value) {
        if (accept(next)) vitals = value;
    }

    private boolean accept(long next) {
        if (next <= revision) return false;
        if (body != null && next != revision + 1) {
            body = null;
            vitals = null;
            condition = null;
            retryTicks = 0;
        }
        revision = next;
        return body != null;
    }

    boolean tickNeedsSnapshot() {
        if (body != null || --retryTicks > 0) {
            return false;
        }
        retryTicks = 40;
        return true;
    }
}
