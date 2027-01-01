package io.github.it2281337.lastpulse.physiology;

/** Current exposure from the survival provider. Never persisted or depleted here. */
public record Survival(Thermal thermal, int hydration) {
    public enum Thermal { FROSTBITE, COLD, NORMAL, HOT, HEAT_STROKE }
    public static final Survival NEUTRAL = new Survival(Thermal.NORMAL, 20);

    public Survival {
        if (thermal == null) thermal = Thermal.NORMAL;
        hydration = Math.clamp(hydration, 0, 20);
    }

    double dehydration() {
        return Math.max(0, 10 - hydration) / 10.0;
    }

    // Fever amplifies heat strain, but cold never clears the underlying infection.
    double thermalLoad(int fever) {
        double heatFactor = 1 + Math.clamp(fever, 0, 100) / 400.0;
        return switch (thermal) {
            case NORMAL -> 0;
            case COLD -> .3;
            case FROSTBITE -> 1;
            case HOT -> .3 * heatFactor;
            case HEAT_STROKE -> heatFactor;
        };
    }
}
