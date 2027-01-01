package io.github.it2281337.lastpulse.anatomy;

public record Dressing(String type, int integrity) {
    public Dressing {
        TissueState.validateType(type);
        integrity = TissueState.percent(integrity);
    }
}
