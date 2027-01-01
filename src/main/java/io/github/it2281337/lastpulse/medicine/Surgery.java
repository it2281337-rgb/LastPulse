package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.physiology.PatientState;
import io.github.it2281337.lastpulse.physiology.Vitals;
import java.util.ArrayList;
import java.util.List;

import static io.github.it2281337.lastpulse.anatomy.ZoneId.CHEST;
import static io.github.it2281337.lastpulse.medicine.Remedy.*;

/** Abstract game actions. Only the server session commits a result and consumes an item. */
public final class Surgery {
    private Surgery() {}

    public static PatientState apply(PatientState patient, ZoneId zone, Remedy remedy, boolean amputations) {
        return apply(patient,zone,remedy,amputations,false);
    }

    public static PatientState apply(PatientState patient, ZoneId zone, Remedy remedy, boolean amputations, boolean assisted) {
        var body = patient.body();
        var tissue = body.zones().get(zone);
        var v = patient.vitals();
        if ((!assisted && !v.motorControl()) || v.fatal()) return patient;
        switch (remedy) {
            case BLOOD_PACK, INFUSION -> {
                boolean pack = remedy == BLOOD_PACK;
                if (v.blood() == 100 && (pack || v.clotting() == 100)) return patient;
                v = new Vitals(v.blood() + (pack ? 25 : 8), v.external(), v.internal(), v.pressure(), v.pulse(),
                        v.oxygen(), v.organs(), v.consciousness(), v.pain(), v.adrenaline(),
                        v.clotting() + (pack ? 0 : 20), v.phaseTicks(), v.phase(), v.respiration(), v.rhythm());
            }
            case DEFIBRILLATOR, CIRCULATION_SUPPORT -> {
                if (zone != CHEST || !tissue.splints().isEmpty()) return patient;
                if (remedy == DEFIBRILLATOR && v.rhythm() == Vitals.Rhythm.IRREGULAR) v = restart(v, false);
                else body = body.withZone(CHEST, mount(tissue, List.of(new Splint(remedy.type(), 100))));
            }
            case SURGICAL_KIT -> {
                if (!Limbs.group(zone).isEmpty()) {
                    if (!amputations || !Limbs.destroyed(tissue)) return patient;
                    body = Limbs.lose(body, zone);
                    v = v.injured();
                } else {
                    var wounds = new ArrayList<>(tissue.wounds());
                    int index = -1;
                    for (int i = 0; i < wounds.size(); i++) {
                        var w = wounds.get(i);
                        if (w.severity() > 0 && internal(w) &&
                                (index < 0 || w.severity() > wounds.get(index).severity())) index = i;
                    }
                    if (index < 0) return patient;
                    var worst = wounds.get(index);
                    if (worst.severity() <= 40) wounds.remove(index);
                    else wounds.set(index, new Wound(worst.type(), worst.severity() - 40));
                    body = body.withZone(zone, new TissueState(tissue.skin(), tissue.muscle(), tissue.bone(),
                            tissue.bloodSupply(), tissue.pain() + 10, tissue.contamination(), tissue.infection(),
                            wounds, tissue.foreignBodies(), tissue.dressings(), tissue.splints()));
                }
            }
            case MECHANICAL_PROSTHESIS, ADVANCED_PROSTHESIS -> {
                var limb = Limbs.group(zone);
                if (limb.isEmpty()) return patient;
                for (var id : limb) {
                    var t = body.zones().get(id);
                    if (!Limbs.lost(t) || t.infection() != 0 || t.wounds().size() != 1
                            || !t.dressings().isEmpty() || !t.foreignBodies().isEmpty()
                            || !t.splints().isEmpty() && Limbs.tier(t) == 0
                            || Limbs.tier(t) == 2 && remedy == MECHANICAL_PROSTHESIS) return patient;
                }
                body = Limbs.device(body, zone, remedy, 100);
            }
            default -> { return patient; }
        }
        return new PatientState(body, v, patient.condition());
    }

    private static boolean internal(Wound wound) {
        return switch (InjuryType.byId(wound.type()).orElse(null)) {
            case INTERNAL_INJURY, BRAIN_TRAUMA, LUNG_TRAUMA, ABDOMINAL_TRAUMA -> true;
            case null, default -> false;
        };
    }

    public static PatientState failure(PatientState patient, ZoneId zone, Remedy remedy) {
        var t = patient.body().zones().get(zone);
        var failed = new TissueState(t.skin(), t.muscle(), t.bone(), t.bloodSupply(), t.pain() + 12,
                t.contamination() + (remedy == SURGICAL_KIT ? 15 : 0), t.infection(),
                t.wounds(), t.foreignBodies(), t.dressings(), t.splints());
        return new PatientState(patient.body().withZone(zone, failed), patient.vitals(), patient.condition());
    }

    private static TissueState mount(TissueState t, List<Splint> devices) {
        return new TissueState(t.skin(), t.muscle(), t.bone(), t.bloodSupply(), t.pain(), t.contamination(),
                t.infection(), t.wounds(), t.foreignBodies(), t.dressings(), devices);
    }

    public static boolean armed(TissueState t) {
        if (t.splints().size() != 1) return false;
        var id = t.splints().getFirst().type();
        return id.equals(DEFIBRILLATOR.type()) || id.equals(CIRCULATION_SUPPORT.type());
    }

    // One automatic discharge. Persistent causes can immediately destabilize the next step.
    public static PatientState respond(PatientState patient, long tick) {
        var t = patient.body().zones().get(CHEST);
        if (!armed(t)) return patient;
        var part = t.splints().getFirst();
        boolean support = part.type().equals(CIRCULATION_SUPPORT.type());
        var v = patient.vitals();
        boolean fire = part.integrity() > 0 && !v.fatal() && (support ?
                v.phase() == Vitals.Phase.CRITICAL : v.rhythm() == Vitals.Rhythm.ARREST);
        if (!fire && tick % 20 != 0) return patient;
        var next = fire || part.integrity() <= 1 ? List.<Splint>of()
                : List.of(new Splint(part.type(), part.integrity() - 1));
        return new PatientState(patient.body().withZone(CHEST, mount(t, next)),
                fire ? restart(v, support) : v, patient.condition());
    }

    private static Vitals restart(Vitals v, boolean support) {
        return new Vitals(support ? Math.max(45, v.blood()) : v.blood(), v.external(), v.internal(),
                Math.max(50, v.pressure()), 55, Math.max(50, v.oxygen()), v.organs(),
                Math.max(45, v.consciousness()), v.pain(), v.adrenaline(), v.clotting(), 80,
                Vitals.Phase.SHOCK, Math.max(50, v.respiration()), Vitals.Rhythm.REGULAR);
    }
}
