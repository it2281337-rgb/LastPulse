package io.github.it2281337.lastpulse.persistence;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.github.it2281337.lastpulse.pharmacology.*;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BodyCodecTest {
    private final StoredBody.Serializer serializer = new StoredBody.Serializer();

    @Test void savedDevicesAndLostLimbsSurviveTransferButNotDeath() {
        var body = Limbs.lose(BodyState.healthy(),ZoneId.LEFT_HAND);
        body = Limbs.device(body,ZoneId.LEFT_HAND,
                io.github.it2281337.lastpulse.medicine.Remedy.ADVANCED_PROSTHESIS,58);
        body = Limbs.lose(body,ZoneId.RIGHT_FOOT);
        var armed = io.github.it2281337.lastpulse.medicine.Surgery.apply(
                new io.github.it2281337.lastpulse.physiology.PatientState(body,Vitals.healthy(),Condition.healthy()),
                ZoneId.CHEST,io.github.it2281337.lastpulse.medicine.Remedy.CIRCULATION_SUPPORT,true);
        var saved = new StoredBody(armed,null);
        var loaded = serializer.read(null,serializer.write(saved,null),null);
        assertEquals(saved,loaded.afterClone(false));
        assertEquals(StoredBody.fresh(),loaded.afterClone(true));
        assertEquals(67,io.github.it2281337.lastpulse.network.LimbAppearance.pack(loaded.state()));
    }

    @Test void everyTraumaSurvivesSaveAndReload() {
        for (var type : InjuryType.values()) {
            var t = new TissueState(65, 77, 80, 55, 22, 3, 0,
                    List.of(new Wound(type.id(), 49)), List.of(), List.of(), List.of());
            var state = BodyState.healthy().withZone(ZoneId.CHEST, t);
            var saved = serializer.write(new StoredBody(state, Vitals.healthy(), Condition.healthy(), null), null);
            assertEquals(state, serializer.read(null, saved, null).state());
        }
    }

    @Test
    void saveReloadAllZonesAndRecords() {
        BodyState body = BodyState.healthy();
        int pain = 1;
        for (ZoneId id : ZoneId.values()) {
            var tissue = new TissueState(31, 42, 53, 64, pain++, 76, 87,
                    List.of(new Wound("lastpulse:cut", 15), new Wound("other:unknown", 20)),
                    List.of(new ForeignBody("lastpulse:fragment", 39)),
                    List.of(new Dressing("lastpulse:bandage", 47)),
                    List.of(new Splint("lastpulse:splint", 58)));
            body = body.withZone(id, tissue);
        }
        var vitals = new Vitals(43.125, 1.25, 2.5, 65, 78, 71, 88, 59, 24, 13, 61.5, 35, Vitals.Phase.SHOCK);
        var condition = new Condition(7, 8, 9, Map.of(Substance.VELIN, new Exposure(99, 2, 1)));
        var saved = (CompoundTag) serializer.write(new StoredBody(body, vitals, condition, null), null);
        assertEquals(5, saved.getInt("version"));
        assertTrue(saved.getCompound("condition").getCompound("drugs").contains("velin"));
        assertEquals("shock", saved.getCompound("vitals").getString("phase"));
        assertFalse(saved.toString().contains("functionality"));
        var loaded = serializer.read(null, saved, null);
        assertEquals(body, loaded.state());
        assertEquals(saved, serializer.write(loaded, null));
        assertEquals(new StoredBody(body, vitals, condition, null), loaded.afterClone(false));
        assertEquals(StoredBody.fresh(), loaded.afterClone(true));
        assertFalse(BodyCodec.encode(body).contains("vitals"));
        saved.putInt("version", 4);
        saved.getCompound("vitals").remove("respiration");
        saved.getCompound("vitals").remove("rhythm");
        assertEquals(loaded, serializer.read(null, saved, null));
        saved.putInt("version", 2);
        saved.remove("condition");
        saved.getCompound("vitals").putDouble("brain", saved.getCompound("organs").getDouble("brain"));
        saved.remove("organs");
        assertEquals(new StoredBody(body, vitals, Condition.healthy(), null), serializer.read(null, saved, null));
    }

    @Test
    void loadVersionThreeWithActiveTreatmentAndComplications() throws Exception {
        try (var in = getClass().getResourceAsStream("/body-v3.snbt")) {
            assertNotNull(in);
            var old = TagParser.parseTag(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            var loaded = serializer.read(null, old, null);
            assertNull(loaded.unrecognized());
            var hand = new TissueState(48, 63, 100, 78, 37, 22, 18,
                    List.of(new Wound("lastpulse:cut", 40)), List.of(),
                    List.of(new Dressing("lastpulse:bandage", 72)), List.of());
            assertEquals(BodyState.healthy().withZone(ZoneId.LEFT_HAND, hand), loaded.state());
            assertEquals(new Vitals(63.5, 1.25, 0, 70, 98, 86, 91, 82, 37, 12, 60, 20,
                    Vitals.Phase.SHOCK), loaded.vitals());
            assertEquals(new Condition(28, 9, 12, Map.of(Substance.VELIN, new Exposure(31, 16, 4))),
                    loaded.condition());
            var migrated = (CompoundTag) serializer.write(loaded, null);
            assertEquals(5, migrated.getInt("version"));
            assertEquals(91, migrated.getCompound("organs").getDouble("brain"));
            assertFalse(migrated.getCompound("vitals").contains("brain"));
            assertEquals(loaded, serializer.read(null, migrated, null));
        }
    }

    @Test
    void migrateSparseFixture() throws Exception {
        try (var in = getClass().getResourceAsStream("/body-v0.snbt")) {
            var old = TagParser.parseTag(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            var loaded = serializer.read(null, old, null);
            assertNull(loaded.unrecognized());
            assertEquals(5, ((CompoundTag) serializer.write(loaded, null)).getInt("version"));
            assertEquals(Condition.healthy(), loaded.condition());
            var body = loaded.state();
            assertEquals(16, body.zones().size());
            assertEquals(34, body.zones().get(ZoneId.HEAD).pain());
            assertEquals(72, body.zones().get(ZoneId.HEAD).skin());
            assertEquals(59, body.zones().get(ZoneId.LEFT_FOOT).functionality());
            assertEquals(TissueState.healthy(), body.zones().get(ZoneId.CHEST));
            assertEquals(1, BodyCodec.encode(body).getInt("version"));
            assertEquals(body, BodyCodec.decode(BodyCodec.encode(body)));
        }
    }

    @Test
    void migrateV1StartsClottingOnlyForBleedingWounds() throws Exception {
        var old = TagParser.parseTag("{version:1,zones:{chest:{wounds:[{type:'lastpulse:cut',value:25}]}}}");
        var loaded = serializer.read(null, old, null);
        assertNull(loaded.unrecognized());
        assertEquals(Vitals.healthy().injured(), loaded.vitals());
        var saved = serializer.write(loaded, null);
        assertEquals(loaded, serializer.read(null, saved, null));
        assertEquals(StoredBody.fresh(), serializer.read(null, BodyCodec.encode(BodyState.healthy()), null));
    }

    @Test
    void invalidConditionIsPreservedAcrossDeath() {
        for (String key : List.of("condition", "systemic", "grime", "temperature", "unknown", "velin")) {
            var data = BodyCodec.encodeStored(StoredBody.fresh());
            var condition = data.getCompound("condition");
            switch (key) {
                case "condition" -> data.remove(key);
                case "systemic" -> condition.putInt(key, -1);
                case "grime" -> condition.putInt(key, 101);
                case "temperature" -> condition.putDouble(key, Double.NaN);
                default -> condition.getCompound("drugs").put(key, new CompoundTag());
            }
            var loaded = serializer.read(null, data, null);
            assertNotNull(loaded.unrecognized());
            assertEquals(Condition.healthy(), loaded.condition());
            assertEquals(data, serializer.write(loaded.afterClone(true), null));
        }
    }

    @Test
    void saveRhythmAndRespirationWithoutLosingPrecision() {
        for (var rhythm : Vitals.Rhythm.values()) {
            var vitals = new Vitals(30, 0, 0, 12, 0, 11, new OrganState(55), 0, 0, 0, 100,
                    35, Vitals.Phase.CRITICAL, 24.625, rhythm);
            var patient = new StoredBody(BodyState.healthy(), vitals, Condition.healthy(), null);
            var data = BodyCodec.encodeStored(patient);
            assertEquals(patient, BodyCodec.decodeStored(data));
        }
    }

    @Test
    void malformedVitalsRemainReadOnlyAcrossDeath() {
        for (String key : List.of("phase", "blood", "external", "brain", "phase_ticks", "future", "rhythm", "respiration")) {
            var data = BodyCodec.encodeStored(StoredBody.fresh());
            var v = data.getCompound("vitals");
            switch (key) {
                case "phase" -> v.putString(key, "future_state");
                case "blood" -> v.putDouble(key, Double.NaN);
                case "external" -> v.putDouble(key, Double.POSITIVE_INFINITY);
                case "brain" -> data.getCompound("organs").remove(key);
                default -> v.putString(key, "unexpected");
            }
            var loaded = serializer.read(null, data, null);
            assertNotNull(loaded.unrecognized());
            assertEquals(Vitals.healthy(), loaded.vitals());
            assertEquals(data, serializer.write(loaded.afterClone(true), null));
        }
    }

    @Test
    void invalidAndFutureDataSurviveSaveAndDeath() throws Exception {
        for (String raw : List.of("{version:4,zones:{}}", "{version:3,zones:{}}", "{version:2,zones:{}}", "{version:1,zones:{tail:{}}}",
                "{parts:{head:{unknown:1}}}", "{parts:{head:{wounds:[1]}}}", "{parts:{head:{pain:1.2d}}}")) {
            var tag = TagParser.parseTag(raw);
            var loaded = serializer.read(null, tag, null);
            assertEquals(BodyState.healthy(), loaded.state());
            assertEquals(tag, serializer.write(loaded.afterClone(true), null));
        }
    }

    @Test
    void enforceBoundsOnLoad() {
        var zone = new CompoundTag();
        zone.putInt("bone", Integer.MAX_VALUE);
        zone.putInt("pain", Integer.MIN_VALUE);
        assertEquals(TissueState.healthy(), BodyCodec.decodeZone(zone));
        zone.putFloat("pain", Float.NaN);
        assertThrows(IllegalArgumentException.class, () -> BodyCodec.decodeZone(zone));
        zone.remove("pain");
        var list = new ListTag();
        for (int i = 0; i <= TissueState.MAX_RECORDS; i++) {
            var entry = new CompoundTag();
            entry.putString("type", "lastpulse:cut");
            entry.putInt("value", 20);
            list.add(entry);
        }
        zone.put("wounds", list);
        assertThrows(IllegalArgumentException.class, () -> BodyCodec.decodeZone(zone));
    }
}
