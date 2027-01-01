package io.github.it2281337.lastpulse.pharmacology;

public record Rules(double infectionRisk, boolean overdose, boolean tolerance, boolean withdrawal) {
    public static final Rules DEFAULT = new Rules(1, true, true, true);

    public Rules {
        infectionRisk = Double.isFinite(infectionRisk) ? Math.clamp(infectionRisk, 0, 4) : 1;
    }
}
