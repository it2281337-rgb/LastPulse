package io.github.it2281337.lastpulse.pharmacology;

public record Exposure(int level, int tolerance, int withdrawal) {
    public static final Exposure NONE = new Exposure(0, 0, 0);

    public Exposure {
        level = Math.clamp(level, 0, 100);
        tolerance = Math.clamp(tolerance, 0, 100);
        withdrawal = Math.clamp(withdrawal, 0, 100);
    }

    Exposure add(Rules rules) {
        int gain = level > 0 ? 15 : 0;
        return new Exposure(level + 40, rules.tolerance() ? tolerance + gain : 0, 0);
    }

    Exposure decay(Substance substance, Rules rules) {
        int next = Math.max(0, level - substance.clearance);
        int habit = rules.tolerance() ? Math.max(0, tolerance - (level == 0 ? 1 : 0)) : 0;
        int rebound = level > 0 && next == 0 && habit >= 30 ? habit : withdrawal - 1;
        return new Exposure(next, habit, rules.withdrawal() ? rebound : 0);
    }
}
