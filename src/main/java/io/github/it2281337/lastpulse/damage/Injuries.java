package io.github.it2281337.lastpulse.damage;

import io.github.it2281337.lastpulse.anatomy.ForeignBody;
import io.github.it2281337.lastpulse.anatomy.InjuryType;
import io.github.it2281337.lastpulse.anatomy.TissueState;
import io.github.it2281337.lastpulse.anatomy.Wound;
import io.github.it2281337.lastpulse.anatomy.ZoneId;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static io.github.it2281337.lastpulse.anatomy.InjuryType.*;

/** One local impact, after protection and difficulty scaling. Never changes vanilla HP. */
public final class Injuries {
    private Injuries() {}

    public static TissueState apply(TissueState before, ZoneId zone, HitKind kind, double damage, long seed) {
        if (!Double.isFinite(damage) || damage <= 0) {
            return before;
        }
        int severity = Math.clamp((long) (damage * 5), 1, kind == HitKind.UNKNOWN ? 15 : 100);
        var random = new SplittableRandom(seed);
        var wounds = new ArrayList<>(before.wounds());
        var bodies = new ArrayList<>(before.foreignBodies());
        InjuryType primary = switch (kind) {
            case BLUNT, FALL, EXPLOSION, CRUSH, UNKNOWN -> BRUISE;
            case CUT -> CUT;
            case PUNCTURE, ARROW -> PUNCTURE;
            case TEAR -> LACERATION;
            case FIRE -> BURN;
            case FROST -> FROSTBITE;
            case POISON -> POISONING;
        };
        addWound(wounds, primary, severity);

        int skin = 0;
        int muscle = 0;
        int bone = 0;
        int dirt = 0;
        int supply = before.bloodSupply();
        switch (primary) {
            case BRUISE -> {
                muscle = severity / 2;
                if (kind != HitKind.UNKNOWN) {
                    bone = severity / 5;
                    InjuryType secondary = complication(zone, severity, before.bone(), random);
                    if (secondary != null) {
                        addWound(wounds, secondary, secondary == organ(zone) ? severity / 2 : severity);
                        if (secondary == FRACTURE) bone += severity / 2;
                        if (secondary == DISLOCATION) muscle += severity / 3;
                    }
                }
            }
            case CUT, PUNCTURE, LACERATION -> {
                skin = primary == PUNCTURE ? severity / 2 : severity;
                muscle = primary == CUT ? severity / 3 : severity / 2;
                dirt = primary == LACERATION ? severity / 3 : severity / 8;
                if (severity >= 30 && random.nextInt(100) < severity - 20 + (100 - before.muscle()) / 4) {
                    InjuryType deep = primary == PUNCTURE && severity >= 45 ? organ(zone) : null;
                    if (deep != null) addWound(wounds, deep, severity / 2);
                    else if (addWound(wounds, VESSEL_TEAR, severity / 2)) supply -= severity / 2;
                }
            }
            case BURN, FROSTBITE -> {
                skin = severity;
                muscle = severity / 4;
            }
            case POISONING -> { /* Physiology processes exposure. */ }
            default -> throw new IllegalStateException("Unexpected primary injury " + primary);
        }

        if ((kind == HitKind.ARROW || kind == HitKind.EXPLOSION) && severity >= 10
                && bodies.size() < TissueState.MAX_RECORDS && random.nextInt(100) < severity / 2) {
            bodies.add(new ForeignBody("lastpulse:fragment", severity / 2));
            if (kind == HitKind.EXPLOSION) {
                addWound(wounds, PUNCTURE, severity / 2);
                skin = severity / 4;
            }
        }
        return new TissueState(before.skin() - skin, before.muscle() - muscle, before.bone() - bone,
                supply, before.pain() + (severity + 1) / 2, before.contamination() + dirt,
                before.infection(), wounds, bodies, before.dressings(), before.splints());
    }

    private static InjuryType organ(ZoneId zone) {
        return switch (zone) {
            case HEAD -> BRAIN_TRAUMA;
            case CHEST -> LUNG_TRAUMA;
            case ABDOMEN -> ABDOMINAL_TRAUMA;
            default -> null;
        };
    }

    private static InjuryType complication(ZoneId zone, int severity, int bone, SplittableRandom random) {
        // At least 4 effective damage required, even on a previously injured limb.
        if (severity < 20 || random.nextInt(100) >= severity - 15 + (100 - bone) / 4) {
            return null;
        }
        if (severity >= 55 && organ(zone) != null) return organ(zone);
        return switch (zone) {
            case HEAD -> CONCUSSION;
            case CHEST, ABDOMEN, PELVIS -> INTERNAL_INJURY;
            default -> severity >= 35 && random.nextBoolean() ? FRACTURE : DISLOCATION;
        };
    }

    private static boolean addWound(List<Wound> wounds, InjuryType type, int severity) {
        for (int i = 0; i < wounds.size(); i++) {
            Wound existing = wounds.get(i);
            if (existing.type().equals(type.id())) {
                wounds.set(i, new Wound(type.id(), existing.severity() + severity));
                return true;
            }
        }
        // Never evict saved records, including types introduced by other versions.
        if (wounds.size() < TissueState.MAX_RECORDS) {
            wounds.add(new Wound(type.id(), severity));
            return true;
        }
        return false;
    }
}
