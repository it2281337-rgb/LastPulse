package io.github.it2281337.lastpulse.pharmacology;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import static io.github.it2281337.lastpulse.pharmacology.Substance.*;

public record Condition(int grime, int systemic, int temperature, Map<Substance, Exposure> drugs) {
    private static final Condition HEALTHY = new Condition(0, 0, 0, Map.of());

    public Condition {
        grime = Math.clamp(grime, 0, 100);
        systemic = Math.clamp(systemic, 0, 100);
        temperature = Math.clamp(temperature, 0, 100);
        if (drugs.isEmpty()) {
            drugs = Map.of();
        } else {
            var copy = new EnumMap<Substance, Exposure>(Substance.class);
            drugs.forEach((s, e) -> {
                if (!Objects.requireNonNull(e).equals(Exposure.NONE)) copy.put(s, e);
            });
            drugs = Collections.unmodifiableMap(copy);
        }
    }

    public static Condition healthy() { return HEALTHY; }
    public Exposure get(Substance substance) { return drugs.getOrDefault(substance, Exposure.NONE); }

    public Condition dose(Substance substance, Rules rules) {
        var next = new EnumMap<Substance, Exposure>(Substance.class);
        next.putAll(drugs);
        next.put(substance, get(substance).add(rules));
        return new Condition(grime, systemic, temperature, next);
    }

    /** Called once per game second, independently of screen visibility and food. */
    public Condition decay(Rules rules) {
        if (drugs.isEmpty()) return this;
        var next = new EnumMap<Substance, Exposure>(Substance.class);
        drugs.forEach((s, e) -> next.put(s, e.decay(s, rules)));
        return new Condition(grime, systemic, temperature, next);
    }

    public int strength(Substance substance) {
        var e = get(substance);
        int power = (e.level() * (200 - e.tolerance()) + 100) / 200;
        if (substance == IMPULS || substance == SOMNIL) {
            int conflict = Math.min(e.level(), get(substance == IMPULS ? SOMNIL : IMPULS).level());
            power -= conflict / 2;
        }
        return Math.max(0, power);
    }

    public int toxicity(Rules rules) {
        if (!rules.overdose() || drugs.isEmpty()) return 0;
        int load = 0;
        for (var e : drugs.values()) load += e.level();
        int conflict = Math.min(get(IMPULS).level(), get(SOMNIL).level());
        return Math.min(100, 2 * Math.max(0, load - 80) + conflict);
    }

    public int withdrawal() {
        int total = 0;
        for (var e : drugs.values()) total += e.withdrawal();
        return Math.min(100, total);
    }
}
