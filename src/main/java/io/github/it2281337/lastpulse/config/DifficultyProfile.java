package io.github.it2281337.lastpulse.config;

import io.github.it2281337.lastpulse.pharmacology.Rules;

/** Presets multiply the world's custom rates. The default preserves existing settings. */
public enum DifficultyProfile {
    EASY(.75,1.5,.4), STANDARD(1,1,1), HARDCORE(1.35,.65,1.6), CUSTOM(1,1,1);

    final double severity, recovery, infection;

    DifficultyProfile(double severity,double recovery,double infection) {
        this.severity=severity;
        this.recovery=recovery;
        this.infection=infection;
    }

    public Rules rules(double risk,boolean overdose,boolean tolerance,boolean withdrawal) {
        return new Rules(infection*risk,overdose,tolerance,withdrawal);
    }
}
