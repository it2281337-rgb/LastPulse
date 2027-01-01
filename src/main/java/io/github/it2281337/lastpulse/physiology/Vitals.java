package io.github.it2281337.lastpulse.physiology;

import io.github.it2281337.lastpulse.anatomy.OrganState;

import java.util.Objects;

import static io.github.it2281337.lastpulse.physiology.Vitals.Phase.*;

/** Game meters in [0,100]. External and internal measure loss per game second. */
public record Vitals(double blood, double external, double internal, double pressure, double pulse,
                     double oxygen, OrganState organs, double consciousness, double pain, double adrenaline,
                     double clotting, int phaseTicks, Phase phase, double respiration, Rhythm rhythm) {
    public enum Rhythm { REGULAR, IRREGULAR, ARREST }
    public enum Phase { STABLE, SHOCK, FAINT, CRITICAL }
    private static final Vitals HEALTHY = new Vitals(100, 0, 0, 100, 40, 100, 100, 100, 0, 0, 100, 0, STABLE);

    public Vitals(double blood, double external, double internal, double pressure, double pulse,
                  double oxygen, double brain, double consciousness, double pain, double adrenaline,
                  double clotting, int phaseTicks, Phase phase) {
        this(blood, external, internal, pressure, pulse, oxygen, new OrganState(brain),
                consciousness, pain, adrenaline, clotting, phaseTicks, phase);
    }

    public Vitals(double blood, double external, double internal, double pressure, double pulse,
                  double oxygen, OrganState organs, double consciousness, double pain, double adrenaline,
                  double clotting, int phaseTicks, Phase phase) {
        this(blood, external, internal, pressure, pulse, oxygen, organs, consciousness, pain,
                adrenaline, clotting, phaseTicks, phase, 100, Rhythm.REGULAR);
    }

    public boolean severeShock() {
        return phase == SHOCK && Math.min(pressure, consciousness) < 45;
    }

    public double brain() { return organs.brain(); }

    public boolean motorControl() { return phase != FAINT && rhythm != Rhythm.ARREST; }

    public Vitals {
        blood = meter(blood, 100);
        external = meter(external, 0);
        internal = meter(internal, 0);
        pressure = meter(pressure, 100);
        pulse = meter(pulse, 40);
        oxygen = meter(oxygen, 100);
        Objects.requireNonNull(organs);
        consciousness = meter(consciousness, 100);
        pain = meter(pain, 0);
        adrenaline = meter(adrenaline, 0);
        clotting = meter(clotting, 100);
        if (phase == null) phase = STABLE;
        respiration = meter(respiration, 100);
        if (rhythm == null || rhythm == Rhythm.ARREST && phase != CRITICAL) rhythm = Rhythm.REGULAR;
        if (rhythm == Rhythm.ARREST) pulse = pressure = consciousness = 0;
        phaseTicks = switch (phase) {
            case FAINT, SHOCK -> Math.clamp(phaseTicks, 0, 80);
            case CRITICAL -> Math.clamp(phaseTicks, 0, 100);
            default -> 0;
        };
    }

    static double meter(double value, double fallback) {
        return Double.isFinite(value) ? Math.clamp(value, 0, 100) : fallback;
    }

    public static Vitals healthy() { return HEALTHY; }

    public Vitals injured() {
        return new Vitals(blood, external, internal, pressure, pulse, oxygen, organs, consciousness,
                pain, adrenaline, 0, phaseTicks, phase, respiration, rhythm);
    }

    /** Stop active bleeding and return to a survivable state. Local wounds persist. */
    public Vitals afterTotem() {
        return new Vitals(Math.max(75, blood), 0, 0, Math.max(50, pressure), 70, Math.max(60, oxygen),
                Math.max(60, brain()), Math.max(50, consciousness), pain, 60, 100, 0, SHOCK);
    }

    public double healthFraction() {
        return Math.max(0.1, Math.min(blood, Math.min(brain(), consciousness)) / 100);
    }

    public boolean fatal() { return phase == CRITICAL && phaseTicks >= 100; }
}
