package io.github.it2281337.lastpulse.anatomy;

public record Splint(String type, int integrity) {
    public Splint {
        TissueState.validateType(type);
        integrity = TissueState.percent(integrity);
    }
}
