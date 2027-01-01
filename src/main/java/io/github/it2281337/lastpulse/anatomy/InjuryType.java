package io.github.it2281337.lastpulse.anatomy;

import java.util.Arrays;
import java.util.Optional;

public enum InjuryType {
    CUT("cut"),
    PUNCTURE("puncture"),
    LACERATION("laceration"),
    BRUISE("bruise"),
    FRACTURE("fracture"),
    DISLOCATION("dislocation"),
    INTERNAL_INJURY("internal_injury"),
    CONCUSSION("concussion"),
    BURN("burn"),
    FROSTBITE("frostbite"),
    POISONING("poisoning"),
    VESSEL_TEAR("vessel_tear"),
    BRAIN_TRAUMA("brain_trauma"),
    LUNG_TRAUMA("lung_trauma"),
    ABDOMINAL_TRAUMA("abdominal_trauma"),
    THROMBUS("thrombus"),
    LIMB_LOSS("limb_loss");

    private final String id;

    InjuryType(String path) {
        this.id = "lastpulse:" + path;
    }

    public String id() {
        return id;
    }

    public static Optional<InjuryType> byId(String id) {
        return Arrays.stream(values()).filter(type -> type.id.equals(id)).findFirst();
    }
}
