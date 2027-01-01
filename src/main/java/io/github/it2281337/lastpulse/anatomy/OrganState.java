package io.github.it2281337.lastpulse.anatomy;

/** Separate from zone damage: the brain responds to systemic oxygen supply. */
public record OrganState(double brain) {
    public OrganState {
        brain = Double.isFinite(brain) ? Math.clamp(brain, 0, 100) : 100;
    }

    public OrganState withOxygen(double oxygen, double hypoxiaRate, double recovery, boolean recoveryTick) {
        if (oxygen < 35) return new OrganState(brain - (35 - oxygen) * .04 * hypoxiaRate);
        if (oxygen >= 65 && recoveryTick) return new OrganState(brain + .25 * recovery);
        return this;
    }
}
