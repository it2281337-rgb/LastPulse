package io.github.it2281337.lastpulse.anatomy;

import io.github.it2281337.lastpulse.medicine.Remedy;
import java.util.List;
import java.util.regex.Pattern;

public record TissueState(int skin, int muscle, int bone, int bloodSupply,
                          int pain, int contamination, int infection,
                          List<Wound> wounds, List<ForeignBody> foreignBodies,
                          List<Dressing> dressings, List<Splint> splints) {
    public static final int MAX_RECORDS = 16;
    public static final int MAX_ID_LENGTH = 64;
    private static final Pattern TYPE_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final TissueState HEALTHY = new TissueState(
            100, 100, 100, 100, 0, 0, 0, List.of(), List.of(), List.of(), List.of());

    public TissueState {
        skin = percent(skin);
        muscle = percent(muscle);
        bone = percent(bone);
        bloodSupply = percent(bloodSupply);
        pain = percent(pain);
        contamination = percent(contamination);
        infection = percent(infection);
        wounds = boundedCopy(wounds);
        foreignBodies = boundedCopy(foreignBodies);
        dressings = boundedCopy(dressings);
        splints = boundedCopy(splints);
    }

    public static TissueState healthy() {
        return HEALTHY;
    }

    /** Temporary support never mutates the saved structural metrics. */
    public int functionality() {
        if (Limbs.lost(this)) return Limbs.function(this);
        int structural = Math.min(muscle, bone);
        if (!splints.isEmpty() && splints.getLast().type().equals(Remedy.SPLINT.type())
                && splints.getLast().integrity() > 0
                && wounds.stream().anyMatch(w -> w.severity() > 0 &&
                (w.type().equals(InjuryType.FRACTURE.id()) || w.type().equals(InjuryType.DISLOCATION.id())))) {
            structural += (100 - structural) / 2;
        }
        int function = Math.min(structural, bloodSupply);
        for (var wound : wounds) {
            if (wound.type().equals(InjuryType.THROMBUS.id())) {
                function = Math.min(function, 100 - wound.severity());
            }
        }
        if (!dressings.isEmpty()) {
            var cover = dressings.getLast();
            if (cover.type().equals(Remedy.TOURNIQUET.type()) && cover.integrity() <= 50
                    && cover.integrity() > 0) function /= 2;
        }
        return function;
    }

    public TissueState withPain(int value) {
        return new TissueState(skin, muscle, bone, bloodSupply, value, contamination, infection,
                wounds, foreignBodies, dressings, splints);
    }

    static int percent(int value) {
        return Math.clamp(value, 0, 100);
    }

    // Keep well-formed IDs from newer/absent registries intact for round trips.
    static void validateType(String type) {
        if (type == null || type.length() > MAX_ID_LENGTH || !TYPE_ID.matcher(type).matches()) {
            throw new IllegalArgumentException("Invalid anatomy type ID");
        }
    }

    private static <T> List<T> boundedCopy(List<T> records) {
        if (records.size() > MAX_RECORDS) {
            throw new IllegalArgumentException("Too many anatomy records");
        }
        return List.copyOf(records);
    }
}
