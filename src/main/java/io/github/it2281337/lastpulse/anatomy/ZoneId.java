package io.github.it2281337.lastpulse.anatomy;

import java.util.Arrays;
import java.util.Optional;

public enum ZoneId {
    HEAD("head"), CHEST("chest"), ABDOMEN("abdomen"), PELVIS("pelvis"),
    LEFT_UPPER_ARM("left_upper_arm"), RIGHT_UPPER_ARM("right_upper_arm"),
    LEFT_FOREARM("left_forearm"), RIGHT_FOREARM("right_forearm"),
    LEFT_HAND("left_hand"), RIGHT_HAND("right_hand"),
    LEFT_THIGH("left_thigh"), RIGHT_THIGH("right_thigh"),
    LEFT_SHIN("left_shin"), RIGHT_SHIN("right_shin"),
    LEFT_FOOT("left_foot"), RIGHT_FOOT("right_foot");

    private final String id;

    ZoneId(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static Optional<ZoneId> byId(String id) {
        return Arrays.stream(values()).filter(zone -> zone.id.equals(id)).findFirst();
    }
}
