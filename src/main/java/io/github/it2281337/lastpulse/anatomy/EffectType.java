package io.github.it2281337.lastpulse.anatomy;

import java.util.Arrays;
import java.util.Optional;

public enum EffectType {
    EXTERNAL_BLEEDING("external_bleeding"),
    INTERNAL_BLEEDING("internal_bleeding"),
    PAIN("pain"),
    INFECTION("infection"),
    IMPAIRED_BREATHING("impaired_breathing");

    private final String id;

    EffectType(String path) {
        this.id = "lastpulse:" + path;
    }

    public String id() {
        return id;
    }

    public static Optional<EffectType> byId(String id) {
        return Arrays.stream(values()).filter(type -> type.id.equals(id)).findFirst();
    }
}
