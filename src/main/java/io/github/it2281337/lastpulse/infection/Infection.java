package io.github.it2281337.lastpulse.infection;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.medicine.Remedy;
import io.github.it2281337.lastpulse.pharmacology.Condition;
import io.github.it2281337.lastpulse.pharmacology.Rules;
import io.github.it2281337.lastpulse.pharmacology.Substance;

import java.util.EnumMap;

import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;

/** Discrete game meters only. Contagion reads the previous snapshot, never this step's writes. */
public final class Infection {
    public record Result(BodyState body, Condition condition) {}

    private Infection() {}

    // One edge for each non-root zone. Both directions are considered for transfer.
    private static ZoneId parent(ZoneId zone) {
        return switch (zone) {
            case CHEST -> null;
            case HEAD, ABDOMEN, LEFT_UPPER_ARM, RIGHT_UPPER_ARM -> CHEST;
            case PELVIS -> ABDOMEN;
            case LEFT_THIGH, RIGHT_THIGH -> PELVIS;
            case LEFT_FOREARM -> LEFT_UPPER_ARM;
            case RIGHT_FOREARM -> RIGHT_UPPER_ARM;
            case LEFT_HAND -> LEFT_FOREARM;
            case RIGHT_HAND -> RIGHT_FOREARM;
            case LEFT_SHIN -> LEFT_THIGH;
            case RIGHT_SHIN -> RIGHT_THIGH;
            case LEFT_FOOT -> LEFT_SHIN;
            case RIGHT_FOOT -> RIGHT_SHIN;
        };
    }

    /** At most one neighbouring zone per 20 seconds, biased toward the largest difference. */
    private static ZoneId transfer(BodyState body) {
        ZoneId target = null;
        int best = 19;
        for (var entry : body.zones().entrySet()) {
            ZoneId zone = entry.getKey(), other = parent(zone);
            if (other == null) continue;
            int local = entry.getValue().infection(), remote = body.zones().get(other).infection();
            int gap = Math.abs(local - remote);
            if (Math.max(local, remote) >= 65 && gap > best) {
                best = gap;
                target = local > remote ? other : zone;
            }
        }
        return target;
    }

    private static int exposed(TissueState t) {
        int severity = Limbs.lost(t) ? 0 : 100 - t.skin();
        for (var w : t.wounds()) {
            String id = w.type();
            if (InjuryType.VESSEL_TEAR.id().equals(id) || InjuryType.CUT.id().equals(id) || InjuryType.PUNCTURE.id().equals(id)
                    || InjuryType.LACERATION.id().equals(id) || InjuryType.BURN.id().equals(id)
                    || InjuryType.FROSTBITE.id().equals(id)) severity = Math.max(severity, w.severity());
        }
        return t.foreignBodies().isEmpty() ? severity : Math.max(severity, 25);
    }

    private static TissueState local(TissueState t, int dirt, int infection) {
        dirt = Math.clamp(dirt, 0, 100);
        infection = Math.clamp(infection, 0, 100);
        if (dirt == t.contamination() && infection == t.infection()) return t;
        return new TissueState(t.skin(), t.muscle(), t.bone(), t.bloodSupply(), t.pain(), dirt, infection,
                t.wounds(), t.foreignBodies(), t.dressings(), t.splints());
    }

    /** Fractional growth remains reproducible after logout, including on the easy profile. */
    private static int scaled(int points, double risk, long tick) {
        double rate = points * risk;
        int interval = Math.floorMod(tick / 100, 10000);
        return (int)Math.floor((interval + 1) * rate) - (int)Math.floor(interval * rate);
    }

    private static TissueState advance(TissueState t, int grime, boolean dirty, boolean washing,
                                       boolean transfer, int antibiotic, double risk, long tick) {
        if (Limbs.lost(t) && t.wounds().size() == 1) {
            return local(t, t.contamination() - 1, t.infection() - 1 - antibiotic / 12);
        }
        int severity = exposed(t);
        var cover = t.dressings().isEmpty() ? null : t.dressings().getLast();
        int shield = 0;
        if (cover != null && cover.integrity() > 0) {
            String type = cover.type();
            if (type.equals(Remedy.STERILE_BANDAGE.type()) || type.equals(Remedy.MEDICAL_GLUE.type())) shield = 3;
            else if (type.equals(Remedy.BANDAGE.type()) || type.equals(Remedy.GAUZE.type())
                    || type.equals(Remedy.PLASTER.type())) shield = 2;
            else if (type.equals(Remedy.MAKESHIFT_BANDAGE.type())) shield = 1;
            if (cover.integrity() < 25) shield = Math.max(0, shield - 1);
        }

        int dirt = t.contamination();
        if (washing && cover == null) dirt -= 5;
        else if (severity == 0) dirt--;
        else if (dirty || grime >= 50) dirt += Math.max(0, (dirty ? 3 : 1) - shield);
        else if (shield == 3 || (grime < 20 && severity <= 20)) dirt--;
        dirt = Math.clamp(dirt, 0, 100);

        int pressure = dirt + severity / 3 + grime / 5 + (dirty ? 12 : 0)
                + (t.foreignBodies().isEmpty() ? 0 : 14) - shield * 12;
        int gain = severity == 0 || pressure < 28 ? 0 : 1 + (pressure - 28) / 24;
        int delta = gain == 0 || risk == 0 ? -1 : scaled(gain, risk, tick);
        if (transfer) delta += Math.max(0, (int)Math.round(6 * risk) - 2 * shield);
        if (antibiotic > 0) delta -= 4 + antibiotic / 12;
        return local(t, dirt, t.infection() + delta);
    }

    /** Called with world game time, not wall time. Dirty exposure takes priority over washing. */
    public static Result step(BodyState body, Condition c, Rules rules, boolean dirty, boolean washing, long tick) {
        if (tick % 20 != 0) return new Result(body, c);
        int grime = Math.clamp(c.grime() + (dirty ? 2 : washing ? -5 : tick % 100 == 0 ? -1 : 0), 0, 100);
        if (tick % 100 != 0) return result(body, c, grime, c.systemic(), c.temperature());
        int antibiotic = c.strength(Substance.SEPTARA);
        double risk = rules.infectionRisk();
        ZoneId target = tick % 400 == 0 && risk > 0 && antibiotic == 0 ? transfer(body) : null;
        EnumMap<ZoneId, TissueState> changed = null;
        int peak = 0, severe = 0;
        for (var entry : body.zones().entrySet()) {
            ZoneId zone = entry.getKey();
            TissueState old = entry.getValue();
            if (target != zone && old.equals(TissueState.healthy())) continue;
            var next = advance(old, grime, dirty, washing && !dirty, target == zone, antibiotic, risk, tick);
            if (next != old) {
                if (changed == null) changed = new EnumMap<>(body.zones());
                changed.put(zone, next);
            }
            peak = Math.max(peak, next.infection());
            if (next.infection() > 40) severe++;
        }
        int systemic = c.systemic() + (antibiotic > 0 ? -6 : severe == 0 || risk == 0 ? -2
                : Math.min(5, severe + (peak - 40) / 20));
        systemic = Math.clamp(systemic, 0, 100);
        int heat = Math.min(100, systemic + peak / 4);
        int temperature = c.temperature() + Math.clamp(heat - c.temperature(), -5, 5);
        return result(changed == null ? body : new BodyState(changed), c, grime, systemic, temperature);
    }

    public static Result wash(BodyState body, Condition c) {
        EnumMap<ZoneId, TissueState> changed = null;
        for (var entry : body.zones().entrySet()) {
            var t = entry.getValue();
            if (t.dressings().isEmpty() && t.contamination() > 0) {
                if (changed == null) changed = new EnumMap<>(body.zones());
                changed.put(entry.getKey(), local(t, t.contamination() - 25, t.infection()));
            }
        }
        return result(changed == null ? body : new BodyState(changed), c, Math.max(0, c.grime() - 50),
                c.systemic(), c.temperature());
    }

    private static Result result(BodyState body, Condition c, int grime, int systemic, int temperature) {
        if (c.grime() != grime || c.systemic() != systemic || c.temperature() != temperature) {
            c = new Condition(grime, systemic, temperature, c.drugs());
        }
        return new Result(body, c);
    }
}
