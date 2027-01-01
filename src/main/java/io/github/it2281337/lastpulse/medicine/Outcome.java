package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.*;
import java.util.List;

/** Only applied after server-side completion and a fresh compatibility check. */
public final class Outcome {
    private Outcome() {}

    public static int duration(int quality) {
        return 32 - Math.clamp(quality, 0, 100) * 24 / 100;
    }

    public static int cost(Remedy remedy, int quality) {
        return quality < 40 && remedy != null && !remedy.isAdvanced() ? 2 : 1;
    }

    public static TissueState improve(Remedy remedy, TissueState before, TissueState after, int quality) {
        if (before.equals(after)) return before;
        int score = Math.clamp(quality, 0, 100);
        int integrity = 65 + (35 * score + 50) / 100;
        var dressings = after.dressings();
        var splints = after.splints();
        int dirt = after.contamination();
        int pain = after.pain();
        switch (remedy) {
            case ANTISEPTIC -> dirt = Math.max(0, before.contamination() - (24 + score * 26 / 100));
            case TWEEZERS -> pain = Math.max(0, pain - score / 10);
            case SPLINT -> splints = List.of(new Splint(remedy.type(), integrity));
            default -> dressings = List.of(new Dressing(remedy.type(), integrity));
        }
        return new TissueState(after.skin(), after.muscle(), after.bone(), after.bloodSupply(), pain,
                dirt, after.infection(), after.wounds(), after.foreignBodies(), dressings, splints);
    }
}
