package io.github.it2281337.lastpulse.physiology;

/** Dimensionless game balance multipliers. */
public record Rates(double bleeding, double clotting, double recovery, double hypoxia, double stress) {
    public static final Rates DEFAULT = new Rates(1, 1, 1, 1, 1);

    public Rates {
        bleeding = limit(bleeding);
        clotting = limit(clotting);
        recovery = limit(recovery);
        hypoxia = limit(hypoxia);
        stress = limit(stress);
    }

    private static double limit(double value) {
        return Double.isFinite(value) ? Math.clamp(value, 0.25, 4) : 1;
    }
}
