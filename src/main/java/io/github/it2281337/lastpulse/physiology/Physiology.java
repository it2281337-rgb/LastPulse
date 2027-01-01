package io.github.it2281337.lastpulse.physiology;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.medicine.Care;
import io.github.it2281337.lastpulse.pharmacology.Condition;
import io.github.it2281337.lastpulse.pharmacology.Rules;

import java.util.ArrayList;
import java.util.EnumMap;

import static io.github.it2281337.lastpulse.anatomy.InjuryType.*;
import static io.github.it2281337.lastpulse.pharmacology.Substance.*;
import static io.github.it2281337.lastpulse.physiology.Vitals.Phase.*;

/** Fixed five-tick simulation. No world access, randomness, wall clock or deferred catch-up. */
public final class Physiology {
    public record Result(BodyState body, Vitals vitals) {}

    private Physiology() {}

    private static double externalWeight(String id) {
        if (VESSEL_TEAR.id().equals(id)) return 1.6;
        if (CUT.id().equals(id)) return 1;
        if (LACERATION.id().equals(id)) return 1.2;
        if (PUNCTURE.id().equals(id)) return 0.7;
        return 0;
    }

    private static boolean internal(String id) {
        return INTERNAL_INJURY.id().equals(id) || BRAIN_TRAUMA.id().equals(id)
                || LUNG_TRAUMA.id().equals(id) || ABDOMINAL_TRAUMA.id().equals(id);
    }

    public static boolean bleeds(TissueState tissue) {
        for (Wound wound : tissue.wounds()) {
            if (wound.severity() > 0 && (externalWeight(wound.type()) > 0
                    || internal(wound.type()))) return true;
        }
        return false;
    }

    private static double approach(double current, double target, double amount) {
        return current + Math.clamp(target - current, -amount, amount);
    }

    public static Result step(BodyState body, Vitals v, boolean fed, boolean resting, boolean drowning,
                              long tick, Rates rates) {
        return step(body, v, fed, resting, drowning, tick, rates, Condition.healthy(), Rules.DEFAULT);
    }

    public static Result step(BodyState body, Vitals v, boolean fed, boolean resting, boolean drowning,
                              long tick, Rates rates, Condition condition, Rules rules) {
        return step(body, v, fed, resting, drowning, tick, rates, condition, rules, true, true);
    }

    public static Result step(BodyState body, Vitals v, boolean fed, boolean resting, boolean drowning,
                              long tick, Rates rates, Condition condition, Rules rules,
                              boolean severeStates, boolean fainting) {
        return step(body, v, fed, resting, drowning, tick, rates, condition, rules,
                severeStates, fainting, Survival.NEUTRAL);
    }

    public static Result step(BodyState body, Vitals v, boolean fed, boolean resting, boolean drowning,
                              long tick, Rates rates, Condition condition, Rules rules,
                              boolean severeStates, boolean fainting, Survival survival) {
        if ((severeStates && v.fatal()) || tick % 5 != 0) return new Result(body, v);
        double thirst = survival.dehydration();
        double thermal = survival.thermalLoad(condition.temperature());
        if (body == BodyState.healthy() && v == Vitals.healthy() && !drowning && condition.equals(Condition.healthy())
                && thirst == 0 && thermal == 0)
            return new Result(body, v);
        double cuts = 0, internalWounds = 0, pain = 0, concussion = 0, poison = 0;
        double brainTrauma = 0, lungTrauma = 0, abdominalTrauma = 0;
        int antidote = condition.strength(VENEX);
        int toxicity = condition.toxicity(rules);
        int withdrawal = rules.withdrawal() ? condition.withdrawal() : 0;
        int stimulant = condition.strength(IMPULS), calming = condition.strength(SOMNIL);
        int relief = condition.strength(VELIN), fever = condition.temperature(), systemic = condition.systemic();
        boolean openWound = false;
        EnumMap<ZoneId, TissueState> worn = null;
        for (var entry : body.zones().entrySet()) {
            var tissue = entry.getValue();
            if (tick % 20 == 0) {
                var next = Care.wear(tissue);
                if (antidote > 0) next = clearPoison(next, Math.ceilDiv(antidote, 10));
                if (next != tissue) {
                    if (worn == null) worn = new EnumMap<>(body.zones());
                    worn.put(entry.getKey(), next);
                    tissue = next;
                }
            }
            pain += Care.effectivePain(tissue) + tissue.infection() * .1;
            for (var wound : tissue.wounds()) {
                double raw = externalWeight(wound.type()) * wound.severity();
                openWound |= raw > 0;
                cuts += raw * Care.externalFactor(tissue, wound);
                if (internal(wound.type())) internalWounds += wound.severity();
                if (BRAIN_TRAUMA.id().equals(wound.type())) brainTrauma += wound.severity();
                if (LUNG_TRAUMA.id().equals(wound.type())) lungTrauma += wound.severity();
                if (ABDOMINAL_TRAUMA.id().equals(wound.type())) abdominalTrauma += wound.severity();
                if (CONCUSSION.id().equals(wound.type())) concussion += wound.severity();
                if (POISONING.id().equals(wound.type())) poison += wound.severity();
            }
        }
        if (worn != null) body = new BodyState(worn);
        poison = Math.min(100, poison);
        pain = Math.clamp(Math.min(100, pain) + withdrawal * .35 + fever * .12 - relief * .65, 0, 100);
        double opening = 1 - v.clotting() / 100;
        double external = Math.min(12, cuts * .04 * opening * rates.bleeding());
        double internal = Math.min(12, internalWounds * .05 * Math.sqrt(opening) * rates.bleeding());
        // Temporary stabilization must not instantly clot wounds on removal.
        double clotting = !openWound && internalWounds == 0 ? 100
                : Math.min(100, v.clotting() + rates.clotting() * (resting ? 1 : .75)
                * (1 + condition.strength(COAGEL) * .025));
        double support = 1 + condition.strength(REVITA) * .025;
        double burden = Math.min(.85, abdominalTrauma * .004 + systemic * .005 + toxicity * .004
                + poison * .003 + thirst * .4 + thermal * .25);
        double recovery = fed && !drowning ? rates.recovery() * (resting ? 2 : 1) * support * (1 - burden) : 0;
        double blood = Math.max(0, v.blood() - (external + internal) / 4);
        if (tick % 20 == 0 && external + internal == 0) blood = Math.min(100, blood + .12 * recovery);

        double stress = Math.clamp((pain + (100 - blood) + (drowning ? 50 : 0) + stimulant * .6
                + fever * .4 + withdrawal * .3 - calming * .8 + thermal * 24 + thirst * 16) * rates.stress(), 0, 100);
        double adrenaline = approach(v.adrenaline(), stress, stress > v.adrenaline() ? 5 : 1);
        double targetPulse = Math.clamp(40 + pain * .25 + adrenaline * .45
                + stimulant * .35 - calming * .25 + fever * .16, 0, 100);
        double pressure = Math.clamp(blood * 1.25 - 25 + adrenaline * .08 + stimulant * .18
                - systemic * .25 - toxicity * .18 - thirst * 22 - thermal * 10, 0, 100);
        double chestDamage = 100 - body.zones().get(ZoneId.CHEST).functionality();
        // A separate respiratory reserve lets breathing recover before oxygen and consciousness.
        double capacity = Math.max(0, 100 - chestDamage * .48 - Math.min(30, lungTrauma * .30));
        if (resting) capacity = Math.max(56, capacity);
        double respiration = approach(v.respiration(), drowning ? 0 :
                Math.max(0, capacity - calming * .18 - toxicity * .14 - Math.min(10, pain * .12) - thermal * 18),
                drowning ? 12 : 6);
        // Use unpenalized pressure for exit checks so a stopped pulse cannot latch itself.
        boolean arrest = severeStates && (blood <= 10 || pressure <= 6 ||
                v.phase() == CRITICAL && v.phaseTicks() >= 40 && v.oxygen() <= 8
                        && (drowning || respiration < 12 || toxicity >= 90));
        boolean unstable = severeStates && (pressure < 40 || v.oxygen() < 35 || toxicity >= 65
                || targetPulse >= 90 || v.rhythm() != Vitals.Rhythm.REGULAR
                && (pressure < 48 || v.oxygen() < 45 || toxicity >= 50 || targetPulse >= 80));
        var rhythm = arrest ? Vitals.Rhythm.ARREST :
                unstable ? Vitals.Rhythm.IRREGULAR : Vitals.Rhythm.REGULAR;
        if (unstable) {
            targetPulse += Math.floorMod(tick, 20) < 10 ? 16 : -16;
            pressure *= .88;
        }
        double pulse = arrest ? 0 : approach(v.pulse(), Math.clamp(targetPulse, 5, 100), unstable ? 12 : 4);
        if (arrest) pressure = 0;
        double delivery = drowning ? 0 : Math.max(0, pressure * respiration / 100
                - poison * .22 - toxicity * .4 - fever * .18);
        double oxygen = approach(v.oxygen(), delivery, delivery < v.oxygen() ? 3 * rates.hypoxia() : 4);
        var organs = v.organs().withOxygen(oxygen, rates.hypoxia(), recovery, tick % 20 == 0);
        if (!severeStates && organs.brain() < 35) organs = new OrganState(35);
        double brain = organs.brain();
        double sedation = calming * .20 + Math.min(calming, relief) * .35;
        double consciousness = Math.max(0, Math.min(Math.max(0, brain - brainTrauma * .45), Math.min(pressure, oxygen))
                - Math.min(30, concussion * .3) - pain * .1 - sedation - systemic * .15 - toxicity * .22);

        Vitals.Phase phase;
        int elapsed = 0;
        if (severeStates && (arrest || blood <= 10 || oxygen <= 10 || brain <= 10)) {
            phase = CRITICAL;
            elapsed = v.phase() == CRITICAL ? v.phaseTicks() + 5 : 5;
        } else if (consciousness >= 65 && pressure >= 65) {
            phase = STABLE;
        } else if (v.phase() == CRITICAL || v.phase() == SHOCK && v.phaseTicks() == 80
                || v.phase() == FAINT && v.phaseTicks() >= 80) {
            // Latch the completed faint until stable, even if recovery requires food.
            phase = SHOCK;
            elapsed = 80;
        } else if (fainting && (consciousness < 35 || v.phase() == FAINT && consciousness < 45)) {
            phase = FAINT;
            elapsed = v.phase() == FAINT ? v.phaseTicks() + 5 : 5;
        } else {
            phase = SHOCK;
            if (v.phase() == FAINT) elapsed = 80;
        }
        var next = new Vitals(blood, external, internal, pressure, pulse, oxygen, organs, consciousness,
                pain, adrenaline, clotting, elapsed, phase, respiration, rhythm);
        if (recovery > 0 && oxygen >= 45 && clotting == 100 && tick % 100 == 0) {
            body = recover(body, tick / 100, recovery, resting);
        }
        return new Result(body, next);
    }

    private static TissueState clearPoison(TissueState t, int gain) {
        if (t.wounds().isEmpty()) return t;
        ArrayList<Wound> remaining = null;
        for (int i = 0; i < t.wounds().size(); i++) {
            var wound = t.wounds().get(i);
            if (POISONING.id().equals(wound.type())) {
                if (remaining == null) remaining = new ArrayList<>(t.wounds().subList(0, i));
                if (wound.severity() > gain) remaining.add(new Wound(wound.type(), wound.severity() - gain));
            } else if (remaining != null) remaining.add(wound);
        }
        return remaining == null ? t : new TissueState(t.skin(), t.muscle(), t.bone(), t.bloodSupply(), t.pain(),
                t.contamination(), t.infection(), remaining, t.foreignBodies(), t.dressings(), t.splints());
    }

    private static BodyState recover(BodyState body, long interval, double multiplier, boolean resting) {
        // Integer tissue points are awarded on a fixed schedule, never by rounding each small delta.
        double position = Math.floorMod(interval, 1_000_000L) * multiplier;
        int gain = (int) Math.floor(position) - (int) Math.floor(position - multiplier);
        if (gain == 0) return body;
        EnumMap<ZoneId, TissueState> changed = null;
        for (var entry : body.zones().entrySet()) {
            var tissue = entry.getValue();
            if (tissue.equals(TissueState.healthy())) continue;
            boolean severe = !tissue.foreignBodies().isEmpty();
            boolean assisted = false;
            var wounds = new ArrayList<Wound>();
            for (var wound : tissue.wounds()) {
                var type = InjuryType.byId(wound.type()).orElse(null);
                boolean supported = Care.supported(tissue, type, wound.severity());
                assisted |= supported;
                int progress = supported ? gain * 2 : gain;
                boolean obstructed = type == THROMBUS && tissue.dressings().stream()
                        .anyMatch(d -> d.type().equals(io.github.it2281337.lastpulse.medicine.Remedy.TOURNIQUET.type()));
                boolean needsRest = internal(wound.type()) || type == THROMBUS || wound.severity() >= 60;
                boolean requiresCare = type == null || type == FRACTURE || type == DISLOCATION
                        || type == LIMB_LOSS || type == VESSEL_TEAR || externalWeight(wound.type()) > 0 && wound.severity() >= 60;
                if (!supported && (requiresCare || obstructed || needsRest && !resting)) {
                    severe = true;
                    wounds.add(wound);
                } else if (wound.severity() > progress) {
                    wounds.add(new Wound(wound.type(), wound.severity() - progress));
                }
            }
            int repair = severe ? 0 : assisted ? gain * 2 : gain;
            var healed = new TissueState(tissue.skin() + repair, tissue.muscle() + repair, tissue.bone() + repair,
                    tissue.bloodSupply() + repair, tissue.pain() - gain, tissue.contamination(), tissue.infection(),
                    wounds, tissue.foreignBodies(), tissue.dressings(), tissue.splints());
            if (!healed.equals(tissue)) {
                if (changed == null) changed = new EnumMap<>(body.zones());
                changed.put(entry.getKey(), healed);
            }
        }
        return changed == null ? body : new BodyState(changed);
    }
}
