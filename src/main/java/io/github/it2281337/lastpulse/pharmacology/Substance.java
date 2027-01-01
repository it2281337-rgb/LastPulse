package io.github.it2281337.lastpulse.pharmacology;

import java.util.Locale;

/** Fictional item effects. One update of the level meter takes twenty game ticks. */
public enum Substance {
    VELIN(1), SEPTARA(1), VENEX(1), COAGEL(1), IMPULS(2), SOMNIL(2), REVITA(1);

    private final String id = name().toLowerCase(Locale.ROOT);
    final int clearance;

    Substance(int clearance) {
        this.clearance = clearance;
    }

    public String id() { return id; }

    public int duration(int level) {
        return Math.ceilDiv(Math.clamp(level, 0, 100), clearance);
    }
}
