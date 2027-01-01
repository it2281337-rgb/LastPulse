package io.github.it2281337.lastpulse.anatomy;

public record Wound(String type, int severity) {
    public Wound {
        TissueState.validateType(type);
        severity = TissueState.percent(severity);
    }
}
