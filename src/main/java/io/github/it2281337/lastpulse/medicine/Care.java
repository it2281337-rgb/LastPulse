package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.*;
import java.util.List;

import static io.github.it2281337.lastpulse.anatomy.InjuryType.*;
import static io.github.it2281337.lastpulse.medicine.Remedy.*;

/** Pure transitions. A rejected action always returns the original snapshot. */
public final class Care {
    private Care() {}

    private static boolean limb(ZoneId zone) {
        return switch (zone) {
            case HEAD, CHEST, ABDOMEN, PELVIS -> false;
            default -> true;
        };
    }

    private static boolean open(String id) {
        return VESSEL_TEAR.id().equals(id) || CUT.id().equals(id) || PUNCTURE.id().equals(id) || LACERATION.id().equals(id);
    }

    private static boolean has(TissueState t, InjuryType type) {
        return t.wounds().stream().anyMatch(w -> w.type().equals(type.id()) && w.severity() > 0);
    }

    public static TissueState apply(Remedy remedy, ZoneId zone, TissueState t) {
        if (remedy.isAdvanced()) return t;
        if (zone == ZoneId.CHEST && Surgery.armed(t)) {
            var bare = change(t, t.pain(), t.contamination(), t.foreignBodies(), t.dressings(), List.of());
            var result = apply(remedy, zone, bare);
            return change(result, result.pain(), result.contamination(), result.foreignBodies(),
                    result.dressings(), t.splints());
        }
        if (!t.splints().isEmpty()) return t;
        if (has(t, LIMB_LOSS) && (Limbs.group(zone).isEmpty()
                || zone != Limbs.group(zone).getFirst() || remedy == SPLINT)) return t;
        if (remedy == SPLINT) {
            if (!limb(zone) || !(has(t, FRACTURE) || has(t, DISLOCATION))) return t;
            return change(t, t.pain(), t.contamination(), t.foreignBodies(), t.dressings(),
                    List.of(new Splint(SPLINT.type(), 100)));
        }
        if (!t.dressings().isEmpty()) return t;
        if (remedy == ANTISEPTIC) {
            if (t.contamination() == 0) return t;
            return change(t, t.pain(), t.contamination() - 40, t.foreignBodies(), List.of(), List.of());
        }
        if (remedy == TWEEZERS) {
            var bodies = new java.util.ArrayList<>(t.foreignBodies());
            for (int i = 0; i < bodies.size(); i++) {
                if (bodies.get(i).type().equals("lastpulse:fragment")) {
                    bodies.remove(i);
                    return change(t, t.pain(), t.contamination(), bodies, List.of(), List.of());
                }
            }
            return t;
        }
        int worst = 0;
        for (var w : t.wounds()) if (open(w.type())) worst = Math.max(worst, w.severity());
        boolean eligible = switch (remedy) {
            case CLOTH, MAKESHIFT_BANDAGE, BANDAGE, STERILE_BANDAGE -> worst > 0;
            case GAUZE -> has(t, PUNCTURE) || has(t, LACERATION);
            case PLASTER -> worst > 0 && worst <= 20;
            case TOURNIQUET -> limb(zone) && worst > 0;
            case COLD_PACK -> t.pain() > 0 && (has(t, BURN) || has(t, BRUISE));
            case MEDICAL_GLUE -> t.contamination() == 0 && t.foreignBodies().isEmpty()
                    && !has(t, VESSEL_TEAR) && has(t, CUT) && worst <= 50 && !has(t, PUNCTURE) && !has(t, LACERATION);
            default -> false;
        };
        if (!eligible) return t;
        int dirt = switch (remedy) {
            case CLOTH -> 12;
            case MAKESHIFT_BANDAGE -> 5;
            case STERILE_BANDAGE -> -10;
            default -> 0;
        };
        return change(t, t.pain(), t.contamination() + dirt, t.foreignBodies(),
                List.of(new Dressing(remedy.type(), 100)), List.of());
    }

    public static TissueState remove(ZoneId zone, TissueState t) {
        if (!t.splints().isEmpty() && !Surgery.armed(t)) {
            if (!SPLINT.type().equals(t.splints().getLast().type())) return t;
            return change(t, t.pain(), t.contamination(), t.foreignBodies(), t.dressings(),
                    t.splints().subList(0, t.splints().size() - 1));
        }
        if (cover(t) == null) return t;
        return change(t, t.pain(), t.contamination(), t.foreignBodies(),
                t.dressings().subList(0, t.dressings().size() - 1), t.splints());
    }

    private static TissueState change(TissueState t, int pain, int dirt, List<ForeignBody> bodies,
                                      List<Dressing> dressings, List<Splint> splints) {
        return new TissueState(t.skin(), t.muscle(), t.bone(), t.bloodSupply(), pain, dirt,
                t.infection(), t.wounds(), bodies, dressings, splints);
    }

    private static Remedy cover(TissueState t) {
        if (t.dressings().isEmpty()) return null;
        return Remedy.fromType(t.dressings().getLast().type());
    }

    public static double externalFactor(TissueState t, Wound wound) {
        return switch (cover(t)) {
            case CLOTH -> .75;
            case MAKESHIFT_BANDAGE -> .55;
            case BANDAGE -> .35;
            case STERILE_BANDAGE -> .15;
            case GAUZE -> CUT.id().equals(wound.type()) ? 1 : .25;
            case PLASTER -> wound.severity() <= 20 ? .45 : 1;
            case TOURNIQUET -> 0;
            case MEDICAL_GLUE -> CUT.id().equals(wound.type()) && wound.severity() <= 50 ? 0 : 1;
            case null, default -> 1;
        };
    }

    public static int effectivePain(TissueState t) {
        return cover(t) == COLD_PACK ? Math.max(0, t.pain() - 25) : t.pain();
    }

    public static boolean supported(TissueState t, InjuryType injury, int severity) {
        if (injury == FRACTURE || injury == DISLOCATION) {
            return !t.splints().isEmpty() && SPLINT.type().equals(t.splints().getLast().type());
        }
        if (injury == null || !open(injury.id()) || !t.foreignBodies().isEmpty()) return false;
        return switch (cover(t)) {
            case BANDAGE, STERILE_BANDAGE -> true;
            case GAUZE -> injury != CUT;
            case PLASTER -> severity <= 20;
            case MEDICAL_GLUE -> injury == CUT && severity <= 50;
            case null, default -> false;
        };
    }

    /** Called once per game second, independently of hunger and recovery. */
    public static TissueState wear(TissueState t) {
        var dressings = t.dressings();
        var splints = t.splints();
        int pain = t.pain();
        var cover = cover(t);
        if (cover != null && dressings.size() == 1) {
            int wear = switch (cover) {
                case COLD_PACK -> 4;
                case TOURNIQUET, CLOTH -> 2;
                default -> 1;
            };
            var dressing = dressings.getFirst();
            int left = dressing.integrity() - wear;
            if (cover == TOURNIQUET && left <= 50) pain++;
            dressings = left <= 0 ? List.of() : List.of(new Dressing(dressing.type(), left));
        }
        if (splints.size() == 1 && SPLINT.type().equals(splints.getFirst().type())) {
            int left = splints.getFirst().integrity() - 1;
            splints = left <= 0 ? List.of() : List.of(new Splint(SPLINT.type(), left));
        }
        if (dressings == t.dressings() && splints == t.splints()) return t;
        var worn = change(t, pain, t.contamination(), t.foreignBodies(), dressings, splints);
        // Crossing the wear threshold once creates a local obstruction, even while starving.
        if (cover == TOURNIQUET && dressings.size() == 1 && t.dressings().getFirst().integrity() > 50
                && dressings.getFirst().integrity() <= 50
                && t.wounds().size() < TissueState.MAX_RECORDS && !has(t, THROMBUS)) {
            var wounds = new java.util.ArrayList<>(t.wounds());
            wounds.add(new Wound(THROMBUS.id(), 40));
            return new TissueState(t.skin(), t.muscle(), t.bone(), t.bloodSupply(), pain,
                    t.contamination(), t.infection(), wounds, t.foreignBodies(), dressings, splints);
        }
        return worn;
    }
}
