package io.github.it2281337.lastpulse.network;

import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.anatomy.TissueState;
import io.github.it2281337.lastpulse.anatomy.ZoneId;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.github.it2281337.lastpulse.pharmacology.*;
import java.util.EnumMap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BodyNetworkTest {
    @Test
    void limitsRequestsPerSessionAcrossTickOverflow() {
        var session = new BodyNetwork.Session();
        int start = Integer.MAX_VALUE - 10;
        assertTrue(session.allowRequest(start));
        assertFalse(session.allowRequest(start));
        assertFalse(session.allowRequest(start + 19));
        assertTrue(session.allowRequest(start + 20));
        assertTrue(new BodyNetwork.Session().allowRequest(start + 20));
    }

    @Test
    void roundTripSnapshotAndSmallerDelta() {
        var tissue = TissueState.healthy().withPain(98);
        var body = BodyState.healthy().withZone(ZoneId.LEFT_HAND, tissue);
        var drugs = new EnumMap<Substance, Exposure>(Substance.class);
        for (var s : Substance.values()) drugs.put(s, new Exposure(drugs.size() + 1, 100, 8));
        var condition = new Condition(10, 20, 30, drugs);
        int fullSize = roundTrip(BodyNetwork.Snapshot.CODEC, new BodyNetwork.Snapshot(1, body, Vitals.healthy(), condition));
        assertEquals(25, roundTrip(BodyNetwork.ConditionDelta.CODEC, new BodyNetwork.ConditionDelta(3, condition)));
        int deltaSize = roundTrip(BodyNetwork.Delta.CODEC, new BodyNetwork.Delta(2, ZoneId.LEFT_HAND, tissue));
        assertTrue(deltaSize < fullSize);
    }

    @Test
    void rejectsInvalidExposureByte() {
        var buffer = Unpooled.buffer();
        try {
            ConditionCodec.INSTANCE.encode(buffer, Condition.healthy());
            buffer.setByte(buffer.writerIndex() - 1, 101);
            assertThrows(io.netty.handler.codec.DecoderException.class, () -> ConditionCodec.INSTANCE.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    void roundedChangesOnlyConsumeRevisionsWhenVisible() {
        var session = new BodyNetwork.Session();
        assertEquals(1, session.vitalsDelta(Vitals.healthy()).revision());
        var quiet = new Vitals(99.6, 0.004, 0, 100, 40, 100, 100, 100, 0, 0, 100, 0, Vitals.Phase.STABLE);
        assertNull(session.vitalsDelta(quiet));
        var critical = new Vitals(12.1, 0.019, 1.236, 20, 33, 42, 4, 5, 6, 7, 8, 95, Vitals.Phase.CRITICAL);
        var packet = session.vitalsDelta(critical);
        assertEquals(2, packet.revision());
        assertEquals(0.02, packet.vitals().external());
        assertEquals(1.24, packet.vitals().internal());
        assertEquals(18, roundTrip(BodyNetwork.VitalsDelta.CODEC, packet));
        assertNull(session.vitalsDelta(critical));
        assertEquals(3, session.vitalsDelta(critical.afterTotem()).revision());
    }

    @Test
    void rhythmChangesTriggerDeltasAndRejectUnknownIds() {
        var session = new BodyNetwork.Session();
        for (var rhythm : Vitals.Rhythm.values()) {
            var vitals = new Vitals(30, 0, 0, 12, 0, 11, Vitals.healthy().organs(), 0, 0, 0,
                    100, 35, Vitals.Phase.CRITICAL, 24.625, rhythm);
            var packet = session.vitalsDelta(vitals);
            assertEquals(25, packet.vitals().respiration());
            assertEquals(rhythm, packet.vitals().rhythm());
            assertEquals(18, roundTrip(BodyNetwork.VitalsDelta.CODEC, packet));
        }
        var buf = Unpooled.buffer();
        try {
            VitalsCodec.INSTANCE.encode(buf, Vitals.healthy());
            buf.setByte(buf.writerIndex() - 1, 255);
            assertThrows(io.netty.handler.codec.DecoderException.class, () -> VitalsCodec.INSTANCE.decode(buf));
        } finally {
            buf.release();
        }
    }

    private static <T> int roundTrip(StreamCodec<ByteBuf, T> codec, T packet) {
        ByteBuf buffer = Unpooled.buffer();
        try {
            codec.encode(buffer, packet);
            int bytes = buffer.readableBytes();
            assertEquals(packet, codec.decode(buffer));
            assertFalse(buffer.isReadable());
            return bytes;
        } finally {
            buffer.release();
        }
    }
}
