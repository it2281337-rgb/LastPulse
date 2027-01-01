package io.github.it2281337.lastpulse.anatomy;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Complete, immutable snapshot. Missing zones in older saves start healthy. */
public record BodyState(Map<ZoneId, TissueState> zones) {
    private static final BodyState HEALTHY = new BodyState(Map.of());

    public BodyState {
        var copy = new EnumMap<ZoneId, TissueState>(ZoneId.class);
        zones.forEach((zone, tissue) -> copy.put(zone, Objects.requireNonNull(tissue)));
        for (ZoneId zone : ZoneId.values()) {
            copy.putIfAbsent(zone, TissueState.healthy());
        }
        zones = Collections.unmodifiableMap(copy);
    }

    public static BodyState healthy() {
        return HEALTHY;
    }

    public BodyState withZone(ZoneId zone, TissueState tissue) {
        var next = new EnumMap<>(zones);
        next.put(zone, tissue);
        return new BodyState(next);
    }
}
