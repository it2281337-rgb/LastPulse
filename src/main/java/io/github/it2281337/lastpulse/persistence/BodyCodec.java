package io.github.it2281337.lastpulse.persistence;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.physiology.Physiology;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.github.it2281337.lastpulse.pharmacology.*;
import net.minecraft.nbt.*;

import java.util.*;
import java.util.function.*;

public final class BodyCodec {
    private static final int SNAPSHOT_VERSION = 1;
    private static final int SAVE_VERSION = 5;

    private BodyCodec() {}

    public static CompoundTag encode(BodyState body) {
        return encode(body,false);
    }

    /** Absent entries in a full snapshot represent healthy zones, never unchanged ones. */
    public static CompoundTag networkSnapshot(BodyState body) {
        return encode(body,true);
    }

    private static CompoundTag encode(BodyState body,boolean sparse) {
        CompoundTag result = new CompoundTag();
        result.putInt("version", SNAPSHOT_VERSION);
        CompoundTag zones = new CompoundTag();
        body.zones().forEach((id, tissue) -> {
            if(!sparse || !tissue.equals(TissueState.healthy())) zones.put(id.id(),encodeZone(tissue));
        });
        result.put("zones", zones);
        return result;
    }

    public static BodyState decode(CompoundTag data) {
        int version = number(data, "version", 0);
        // Schema 0: sparse "parts" map, before the explicit version field.
        String key = switch (version) {
            case 0 -> "parts";
            case SNAPSHOT_VERSION -> "zones";
            default -> throw new IllegalArgumentException("Unsupported body version " + version);
        };
        if (!(data.get(key) instanceof CompoundTag zones) ||
                !Set.of("version", key).containsAll(data.getAllKeys())) {
            throw new IllegalArgumentException("Unexpected body structure");
        }
        return decodeZones(zones);
    }

    private static BodyState decodeZones(CompoundTag zones) {
        var tissues = new EnumMap<ZoneId, TissueState>(ZoneId.class);
        for (String name : zones.getAllKeys()) {
            ZoneId id = ZoneId.byId(name).orElseThrow(() -> new IllegalArgumentException("Unknown zone"));
            if (!(zones.get(name) instanceof CompoundTag zone)) {
                throw new IllegalArgumentException("Invalid zone");
            }
            tissues.put(id, decodeZone(zone));
        }
        return new BodyState(tissues);
    }

    // Keep the zones-only network snapshot independent of the attachment schema.
    static CompoundTag encodeStored(StoredBody body) {
        var data = encode(body.state());
        data.putInt("version", SAVE_VERSION);
        var v = body.vitals();
        var tag = new CompoundTag();
        tag.putDouble("blood", v.blood());
        tag.putDouble("external", v.external());
        tag.putDouble("internal", v.internal());
        tag.putDouble("pressure", v.pressure());
        tag.putDouble("pulse", v.pulse());
        tag.putDouble("oxygen", v.oxygen());
        tag.putDouble("respiration", v.respiration());
        tag.putString("rhythm", switch (v.rhythm()) {
            case REGULAR -> "regular";
            case IRREGULAR -> "irregular";
            case ARREST -> "arrest";
        });
        tag.putDouble("consciousness", v.consciousness());
        tag.putDouble("pain", v.pain());
        tag.putDouble("adrenaline", v.adrenaline());
        tag.putDouble("clotting", v.clotting());
        tag.putInt("phase_ticks", v.phaseTicks());
        tag.putString("phase", v.phase().name().toLowerCase(Locale.ROOT));
        data.put("vitals", tag);
        var organs = new CompoundTag();
        organs.putDouble("brain", v.organs().brain());
        data.put("organs", organs);
        data.put("condition", encodeCondition(body.condition()));
        return data;
    }

    private static CompoundTag encodeCondition(Condition c) {
        var tag = new CompoundTag();
        tag.putInt("grime", c.grime());
        tag.putInt("systemic", c.systemic());
        tag.putInt("temperature", c.temperature());
        var drugs = new CompoundTag();
        c.drugs().forEach((substance, exposure) -> {
            var entry = new CompoundTag();
            entry.putInt("level", exposure.level());
            entry.putInt("tolerance", exposure.tolerance());
            entry.putInt("withdrawal", exposure.withdrawal());
            drugs.put(substance.id(), entry);
        });
        tag.put("drugs", drugs);
        return tag;
    }

    private static int meter(CompoundTag tag, String key) {
        int value = number(tag, key, -1);
        if (value < 0 || value > 100) throw new IllegalArgumentException("Invalid condition meter " + key);
        return value;
    }

    private static Condition decodeCondition(Tag raw) {
        if (!(raw instanceof CompoundTag tag) || tag.size() != 4 ||
                !(tag.get("drugs") instanceof CompoundTag drugs)) {
            throw new IllegalArgumentException("Invalid condition structure");
        }
        var entries = new EnumMap<Substance, Exposure>(Substance.class);
        for (Substance s : Substance.values()) {
            if (!drugs.contains(s.id())) continue;
            if (!(drugs.get(s.id()) instanceof CompoundTag entry) || entry.size() != 3) {
                throw new IllegalArgumentException("Invalid exposure");
            }
            entries.put(s, new Exposure(meter(entry, "level"), meter(entry, "tolerance"), meter(entry, "withdrawal")));
        }
        if (entries.size() != drugs.size()) throw new IllegalArgumentException("Unknown substance");
        return new Condition(meter(tag, "grime"), meter(tag, "systemic"), meter(tag, "temperature"), entries);
    }

    static StoredBody decodeStored(CompoundTag data) {
        int version = number(data, "version", 0);
        if (version < 2 || version > SAVE_VERSION) {
            var body = decode(data); // Only schemas 0 and 1 are accepted.
            var v = Vitals.healthy();
            if (body.zones().values().stream().anyMatch(Physiology::bleeds)) v = v.injured();
            return new StoredBody(body, v, Condition.healthy(), null);
        }
        boolean separateOrgans = version >= 4;
        boolean hasRhythm = version >= 5;
        int vitalCount = hasRhythm ? 14 : separateOrgans ? 12 : 13;
        if (data.size() != (separateOrgans ? 5 : version + 1) || !(data.get("zones") instanceof CompoundTag zones)
                || !(data.get("vitals") instanceof CompoundTag tag) || tag.size() != vitalCount
                || !tag.contains("phase_ticks", Tag.TAG_INT) || !tag.contains("phase", Tag.TAG_STRING)) {
            throw new IllegalArgumentException("Invalid body or vitals structure");
        }
        CompoundTag organData = tag;
        if (separateOrgans) {
            if (!(data.get("organs") instanceof CompoundTag organs) || organs.size() != 1) {
                throw new IllegalArgumentException("Invalid organ structure");
            }
            organData = organs;
        }
        var phase = Vitals.Phase.valueOf(tag.getString("phase").toUpperCase(Locale.ROOT));
        var rhythm = !hasRhythm ? Vitals.Rhythm.REGULAR : switch (tag.getString("rhythm")) {
            case "regular" -> Vitals.Rhythm.REGULAR;
            case "irregular" -> Vitals.Rhythm.IRREGULAR;
            case "arrest" -> Vitals.Rhythm.ARREST;
            default -> throw new IllegalArgumentException("Invalid rhythm");
        };
        var vitals = new Vitals(value(tag, "blood"), value(tag, "external"), value(tag, "internal"),
                value(tag, "pressure"), value(tag, "pulse"), value(tag, "oxygen"), new OrganState(value(organData, "brain")),
                value(tag, "consciousness"), value(tag, "pain"), value(tag, "adrenaline"),
                value(tag, "clotting"), tag.getInt("phase_ticks"), phase,
                hasRhythm ? value(tag, "respiration") : 100, rhythm);
        var condition = version == 2 ? Condition.healthy() : decodeCondition(data.get("condition"));
        return new StoredBody(decodeZones(zones), vitals, condition, null);
    }

    private static double value(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_DOUBLE) || !Double.isFinite(tag.getDouble(key))) {
            throw new IllegalArgumentException("Invalid vital " + key);
        }
        return tag.getDouble(key);
    }

    public static CompoundTag encodeZone(TissueState t) {
        CompoundTag zone = new CompoundTag();
        zone.putInt("skin", t.skin());
        zone.putInt("muscle", t.muscle());
        zone.putInt("bone", t.bone());
        zone.putInt("blood_supply", t.bloodSupply());
        zone.putInt("pain", t.pain());
        zone.putInt("contamination", t.contamination());
        zone.putInt("infection", t.infection());
        write(zone, "wounds", t.wounds(), Wound::type, Wound::severity);
        write(zone, "foreign_bodies", t.foreignBodies(), ForeignBody::type, ForeignBody::size);
        write(zone, "dressings", t.dressings(), Dressing::type, Dressing::integrity);
        write(zone, "splints", t.splints(), Splint::type, Splint::integrity);
        return zone;
    }

    private static final Set<String> FIELDS = Set.of("skin", "muscle", "bone", "blood_supply",
            "pain", "contamination", "infection", "wounds", "foreign_bodies", "dressings", "splints");

    public static TissueState decodeZone(CompoundTag zone) {
        if (!FIELDS.containsAll(zone.getAllKeys())) throw new IllegalArgumentException("Unknown tissue field");
        return new TissueState(number(zone, "skin", 100), number(zone, "muscle", 100),
                number(zone, "bone", 100), number(zone, "blood_supply", 100),
                number(zone, "pain", 0), number(zone, "contamination", 0), number(zone, "infection", 0),
                read(zone, "wounds", Wound::new), read(zone, "foreign_bodies", ForeignBody::new),
                read(zone, "dressings", Dressing::new), read(zone, "splints", Splint::new));
    }

    private static int number(CompoundTag tag, String key, int fallback) {
        if (!tag.contains(key)) return fallback;
        if (!tag.contains(key, Tag.TAG_INT)) throw new IllegalArgumentException("Invalid integer " + key);
        return tag.getInt(key);
    }

    private static <T> void write(CompoundTag zone, String key, List<T> entries,
                                  Function<T, String> type, ToIntFunction<T> value) {
        if (entries.isEmpty()) return;
        ListTag list = new ListTag();
        for (T entry : entries) {
            CompoundTag tag = new CompoundTag();
            tag.putString("type", type.apply(entry));
            tag.putInt("value", value.applyAsInt(entry));
            list.add(tag);
        }
        zone.put(key, list);
    }

    private static <T> List<T> read(CompoundTag zone, String key, BiFunction<String, Integer, T> factory) {
        if (!zone.contains(key)) return List.of();
        if (!(zone.get(key) instanceof ListTag list) || list.size() > TissueState.MAX_RECORDS) {
            throw new IllegalArgumentException("Invalid list " + key);
        }
        List<T> entries = new ArrayList<>(list.size());
        for (Tag element : list) {
            if (!(element instanceof CompoundTag tag) || tag.size() != 2 ||
                    !tag.contains("type", Tag.TAG_STRING) || !tag.contains("value", Tag.TAG_INT)) {
                throw new IllegalArgumentException("Invalid entry in " + key);
            }
            entries.add(factory.apply(tag.getString("type"), tag.getInt("value")));
        }
        return entries;
    }
}
