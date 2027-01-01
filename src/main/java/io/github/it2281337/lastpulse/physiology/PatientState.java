package io.github.it2281337.lastpulse.physiology;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.pharmacology.Condition;

import java.util.Objects;

/** Immutable state consumed by the server simulation and projected for the medical screen. */
public record PatientState(BodyState body, Vitals vitals, Condition condition) {
    public PatientState {
        Objects.requireNonNull(body);
        Objects.requireNonNull(vitals);
        Objects.requireNonNull(condition);
    }

    public static PatientState healthy() {
        return new PatientState(BodyState.healthy(), Vitals.healthy(), Condition.healthy());
    }
}
