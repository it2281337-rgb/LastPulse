package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.anatomy.TissueState;
import io.github.it2281337.lastpulse.anatomy.ZoneId;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.github.it2281337.lastpulse.pharmacology.Condition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BodyMirrorTest {
    private final BodyMirror mirror = new BodyMirror();
    private final BodyState healthy = BodyState.healthy();
    private final TissueState changed = TissueState.healthy().withPain(78);

    @Test
    void conditionSharesRevisionsAndResetsOnRespawn() {
        var illness = new Condition(17, 26, 40, java.util.Map.of());
        mirror.snapshot(1, healthy, Vitals.healthy(), Condition.healthy());
        mirror.conditionDelta(2, illness);
        mirror.conditionDelta(2, Condition.healthy());
        assertEquals(illness, mirror.condition().orElseThrow());
        mirror.conditionDelta(4, illness);
        assertTrue(mirror.condition().isEmpty());
        assertTrue(mirror.vitals().isEmpty());
        assertTrue(mirror.current().isEmpty());
        assertTrue(mirror.tickNeedsSnapshot());
        mirror.snapshot(5, healthy, Vitals.healthy(), illness);
        assertEquals(illness, mirror.condition().orElseThrow());
        mirror.snapshot(6, healthy, Vitals.healthy(), Condition.healthy());
        assertEquals(Condition.healthy(), mirror.condition().orElseThrow());
    }

    @Test
    void onlySuccessiveDeltasApplyAndRespawnReplacesAllZones() {
        mirror.snapshot(1, healthy, Vitals.healthy(), Condition.healthy());
        mirror.delta(2, ZoneId.CHEST, changed);
        mirror.delta(2, ZoneId.HEAD, changed);
        mirror.snapshot(1, healthy, Vitals.healthy(), Condition.healthy());
        assertEquals(healthy.withZone(ZoneId.CHEST, changed), mirror.current().orElseThrow());
        mirror.snapshot(3, healthy, Vitals.healthy(), Condition.healthy());
        assertEquals(healthy, mirror.current().orElseThrow());
        for (int i = 0; i < 100; i++) assertFalse(mirror.tickNeedsSnapshot());
    }

    @Test
    void gapHidesStaleBodyAndRetriesUntilFreshSnapshot() {
        mirror.snapshot(1, healthy, Vitals.healthy(), Condition.healthy());
        mirror.delta(3, ZoneId.CHEST, changed);
        assertTrue(mirror.current().isEmpty());
        assertTrue(mirror.tickNeedsSnapshot());
        mirror.delta(4, ZoneId.HEAD, changed);
        mirror.snapshot(2, healthy, Vitals.healthy(), Condition.healthy());
        assertTrue(mirror.current().isEmpty());
        for (int i = 1; i < 40; i++) assertFalse(mirror.tickNeedsSnapshot());
        assertTrue(mirror.tickNeedsSnapshot());
        mirror.snapshot(5, healthy, Vitals.healthy(), Condition.healthy());
        assertEquals(healthy, mirror.current().orElseThrow());
    }

    @Test
    void vitalsAndZonesShareRevisionAndRecoverTogether() {
        mirror.snapshot(1, healthy, Vitals.healthy(), Condition.healthy());
        mirror.vitalsDelta(2, Vitals.healthy().injured());
        mirror.delta(3, ZoneId.CHEST, changed);
        mirror.vitalsDelta(2, Vitals.healthy());
        assertEquals(Vitals.healthy().injured(), mirror.vitals().orElseThrow());
        assertEquals(changed, mirror.current().orElseThrow().zones().get(ZoneId.CHEST));
        mirror.vitalsDelta(5, Vitals.healthy());
        assertTrue(mirror.current().isEmpty());
        assertTrue(mirror.vitals().isEmpty());
        assertTrue(mirror.tickNeedsSnapshot());
        mirror.snapshot(6, healthy, Vitals.healthy(), Condition.healthy());
        assertEquals(Vitals.healthy(), mirror.vitals().orElseThrow());
    }

    @Test
    void reconnectNeedsInitialSnapshotEvenIfDeltaArrivesFirst() {
        mirror.delta(1, ZoneId.HEAD, changed);
        assertTrue(mirror.current().isEmpty());
        for (int i = 1; i < 40; i++) assertFalse(mirror.tickNeedsSnapshot());
        assertTrue(mirror.tickNeedsSnapshot());
        mirror.snapshot(2, healthy, Vitals.healthy(), Condition.healthy());
        assertEquals(healthy, mirror.current().orElseThrow());
    }
}
