package io.github.it2281337.lastpulse.anatomy;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BodyStateTest {
    @Test
    void stableIdsAreUniqueAndUnknownValuesDoNotAliasKnownTypes() {
        assertEquals(16, ZoneId.values().length);
        assertEquals(ZoneId.RIGHT_SHIN, ZoneId.byId("right_shin").orElseThrow());
        assertEquals(InjuryType.CUT, InjuryType.byId("lastpulse:cut").orElseThrow());
        assertEquals(EffectType.PAIN, EffectType.byId("lastpulse:pain").orElseThrow());
        for (ZoneId zone : ZoneId.values()) {
            assertSame(zone, ZoneId.byId(zone.id()).orElseThrow());
        }
        for (InjuryType injury : InjuryType.values()) {
            assertSame(injury, InjuryType.byId(injury.id()).orElseThrow());
        }
        for (EffectType effect : EffectType.values()) {
            assertSame(effect, EffectType.byId(effect.id()).orElseThrow());
        }
        assertTrue(ZoneId.byId("0").isEmpty());
        assertTrue(InjuryType.byId("other:cut").isEmpty());
        assertTrue(EffectType.byId("other:pain").isEmpty());
        assertEquals("other:cut", new Wound("other:cut", 20).type());
        assertThrows(IllegalArgumentException.class, () -> new Wound("missing namespace", 1));
        assertThrows(IllegalArgumentException.class, () -> new Wound("a:" + "b".repeat(63), 1));
    }

    @Test
    void fillingAndReplacingZonesDoesNotMutatePreviousSnapshots() {
        var partial = new EnumMap<ZoneId, TissueState>(ZoneId.class);
        partial.put(ZoneId.HEAD, TissueState.healthy().withPain(7));
        BodyState body = new BodyState(partial);
        partial.clear();
        assertEquals(16, body.zones().size());
        assertEquals(7, body.zones().get(ZoneId.HEAD).pain());
        assertEquals(TissueState.healthy(), body.zones().get(ZoneId.CHEST));
        assertEquals(BodyState.healthy(), body.withZone(ZoneId.HEAD, TissueState.healthy()));
        assertEquals(7, body.zones().get(ZoneId.HEAD).pain());
        assertThrows(UnsupportedOperationException.class, () -> body.zones().clear());
        assertEquals(List.of(ZoneId.values()), List.copyOf(body.zones().keySet()));
    }

    @Test
    void metricsAndRecordsStayWithinBoundsAndFunctionIsDerived() {
        int low = Integer.MIN_VALUE;
        int high = Integer.MAX_VALUE;
        var tissue = new TissueState(low, high, 56, 64, high, low, high,
                List.of(new Wound("a:b", low)), List.of(new ForeignBody("a:b", high)),
                List.of(new Dressing("a:b", low)), List.of(new Splint("a:b", high)));
        assertEquals(0, tissue.skin());
        assertEquals(100, tissue.muscle());
        assertEquals(56, tissue.functionality());
        assertEquals(100, tissue.pain());
        assertEquals(0, tissue.contamination());
        assertEquals(100, tissue.infection());
        assertEquals(0, tissue.wounds().getFirst().severity());
        assertEquals(100, tissue.foreignBodies().getFirst().size());
        assertEquals(0, tissue.dressings().getFirst().integrity());
        assertEquals(100, tissue.splints().getFirst().integrity());
        assertEquals(tissue, tissue.withPain(low).withPain(high));
        assertEquals(100, TissueState.healthy().functionality());
    }

    @Test
    void recordListsAreImmutableAndBoundedWithoutSilentTruncation() {
        Wound wound = new Wound(InjuryType.CUT.id(), 15);
        var wounds = new ArrayList<>(Collections.nCopies(TissueState.MAX_RECORDS, wound));
        var tissue = new TissueState(90, 80, 100, 100, 0, 0, 0, wounds, List.of(), List.of(), List.of());
        wounds.add(wound);
        assertEquals(TissueState.MAX_RECORDS, tissue.wounds().size());
        assertThrows(UnsupportedOperationException.class, () -> tissue.wounds().clear());
        assertThrows(IllegalArgumentException.class, () -> new TissueState(
                90, 80, 100, 100, 0, 0, 0, wounds, List.of(), List.of(), List.of()));
    }
}
