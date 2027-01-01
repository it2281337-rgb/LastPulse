package io.github.it2281337.lastpulse.medicine;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Stable item paths and matching attachment IDs. */
public enum Remedy {
    CLOTH, MAKESHIFT_BANDAGE, BANDAGE, STERILE_BANDAGE, GAUZE, PLASTER,
    TOURNIQUET, SPLINT, ANTISEPTIC, COLD_PACK, TWEEZERS, MEDICAL_GLUE,
    BLOOD_PACK, INFUSION, DEFIBRILLATOR, CIRCULATION_SUPPORT, SURGICAL_KIT,
    MECHANICAL_PROSTHESIS, ADVANCED_PROSTHESIS;

    public boolean isAdvanced() {
        return switch (this) {
            case BLOOD_PACK, INFUSION, DEFIBRILLATOR, CIRCULATION_SUPPORT, SURGICAL_KIT,
                    MECHANICAL_PROSTHESIS, ADVANCED_PROSTHESIS -> true;
            default -> false;
        };
    }

    public boolean requiresBoard() {
        return isAdvanced() && this != BLOOD_PACK && this != INFUSION;
    }

    private final String id = name().toLowerCase(Locale.ROOT);
    private final String type = "lastpulse:" + id;
    private static final Map<String, Remedy> TYPES = new HashMap<>();

    static {
        for (var remedy : values()) TYPES.put(remedy.type, remedy);
    }

    public String id() { return id; }
    public String type() { return type; }

    static Remedy fromType(String type) { return TYPES.get(type); }
}
