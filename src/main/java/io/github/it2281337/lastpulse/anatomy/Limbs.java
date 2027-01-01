package io.github.it2281337.lastpulse.anatomy;

import io.github.it2281337.lastpulse.medicine.Remedy;
import java.util.EnumMap;
import java.util.List;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;

/** A fitted device shares one integrity value across the three segments of a limb. */
public final class Limbs {
    private static final List<ZoneId> LEFT_ARM = List.of(LEFT_UPPER_ARM, LEFT_FOREARM, LEFT_HAND);
    private static final List<ZoneId> RIGHT_ARM = List.of(RIGHT_UPPER_ARM, RIGHT_FOREARM, RIGHT_HAND);
    private static final List<ZoneId> LEFT_LEG = List.of(LEFT_THIGH, LEFT_SHIN, LEFT_FOOT);
    private static final List<ZoneId> RIGHT_LEG = List.of(RIGHT_THIGH, RIGHT_SHIN, RIGHT_FOOT);

    private Limbs() {}

    public static List<ZoneId> group(ZoneId zone) {
        return switch (zone) {
            case LEFT_UPPER_ARM, LEFT_FOREARM, LEFT_HAND -> LEFT_ARM;
            case RIGHT_UPPER_ARM, RIGHT_FOREARM, RIGHT_HAND -> RIGHT_ARM;
            case LEFT_THIGH, LEFT_SHIN, LEFT_FOOT -> LEFT_LEG;
            case RIGHT_THIGH, RIGHT_SHIN, RIGHT_FOOT -> RIGHT_LEG;
            default -> List.of();
        };
    }

    public static boolean lost(TissueState t) {
        for (var w : t.wounds()) if (InjuryType.LIMB_LOSS.id().equals(w.type()) && w.severity() > 0) return true;
        return false;
    }

    public static int tier(TissueState t) {
        if (t.splints().size() != 1 || !lost(t)) return 0;
        var part = t.splints().getFirst();
        if (part.integrity() == 0) return 0;
        if (part.type().equals(Remedy.ADVANCED_PROSTHESIS.type())) return 2;
        return part.type().equals(Remedy.MECHANICAL_PROSTHESIS.type()) ? 1 : 0;
    }

    static int function(TissueState t) {
        int tier = tier(t);
        if (tier == 0) return 0;
        return (tier == 1 ? 60 : 90) * t.splints().getFirst().integrity() / 100;
    }

    public static boolean destroyed(TissueState t) {
        return !lost(t) && ((t.muscle() == 0 || t.bone() == 0) && t.bloodSupply() <= 25
                || t.infection() >= 90 && t.muscle() <= 20 || t.muscle() == 0 && t.bone() == 0);
    }

    public static BodyState lose(BodyState body, ZoneId zone) {
        var limb = group(zone);
        if (limb.isEmpty()) return body;
        var zones = new EnumMap<>(body.zones());
        var loss = new Wound(InjuryType.LIMB_LOSS.id(), 100);
        for (var id : limb) {
            boolean root = id == limb.getFirst();
            zones.put(id, new TissueState(0, 0, 0, 0, root ? 65 : 0, root ? 15 : 0,
                    root ? zones.get(id).infection() : 0,
                    root ? List.of(loss, new Wound(InjuryType.LACERATION.id(), 60)) : List.of(loss),
                    List.of(), List.of(), List.of()));
        }
        return new BodyState(zones);
    }

    public static BodyState device(BodyState body, ZoneId zone, Remedy remedy, int integrity) {
        var parts = integrity <= 0 ? List.<Splint>of() : List.of(new Splint(remedy.type(), integrity));
        var zones = new EnumMap<>(body.zones());
        for (var id : group(zone)) {
            var t = zones.get(id);
            if (!lost(t)) return body;
            zones.put(id, new TissueState(t.skin(), t.muscle(), t.bone(), t.bloodSupply(), t.pain(),
                    t.contamination(), t.infection(), t.wounds(), t.foreignBodies(), t.dressings(), parts));
        }
        return new BodyState(zones);
    }

    public static BodyState hit(BodyState body, ZoneId zone, double damage) {
        var t = body.zones().get(zone);
        int tier = tier(t);
        if (tier == 0 || damage <= 0 || !Double.isFinite(damage)) return body;
        int cost = Math.clamp((long)Math.ceil(damage * (tier == 2 ? 2 : 4)), 1, 100);
        return device(body, zone, tier == 2 ? Remedy.ADVANCED_PROSTHESIS : Remedy.MECHANICAL_PROSTHESIS,
                t.splints().getFirst().integrity() - cost);
    }
}
