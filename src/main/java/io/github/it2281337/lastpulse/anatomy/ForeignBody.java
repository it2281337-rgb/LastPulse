package io.github.it2281337.lastpulse.anatomy;

public record ForeignBody(String type, int size) {
    public ForeignBody {
        TissueState.validateType(type);
        size = TissueState.percent(size);
    }
}
