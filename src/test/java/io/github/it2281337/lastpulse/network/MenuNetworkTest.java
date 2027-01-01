package io.github.it2281337.lastpulse.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;

import static io.github.it2281337.lastpulse.network.MenuNetwork.*;
import static org.junit.jupiter.api.Assertions.*;

class MenuNetworkTest {
    private static final Supply SUPPLY = new Supply(35, "sterile_bandage", 16, 0);

    private static Request request(long generation, long token, long sequence, int action) {
        return new Request(generation, token, sequence, action, "left_hand", SUPPLY);
    }

    @Test void rejectsStaleReplayedAndUnissuedActions() {
        var window = new Window();
        assertFalse(window.accept(request(1, 0, 1, APPLY), 0));
        assertTrue(window.accept(request(1, 0, 1, OPEN), 1));
        long token = window.token;
        assertTrue(token > 0);
        assertFalse(window.accept(request(1, token + 1, 2, APPLY), 1));
        assertTrue(window.accept(request(1, token, 2, APPLY), 1));
        assertFalse(window.accept(request(1, token, 3, APPLY), 1));
        assertTrue(window.accept(request(1, token, 4, CANCEL), 1));
        assertFalse(window.accept(request(1, token, 2, APPLY), 45));
        assertTrue(window.accept(request(1, token, 5, CLOSE), 46));
        assertFalse(window.accept(request(1, token, 6, REMOVE), 47));
        assertFalse(window.accept(request(1, 0, 1, OPEN), 48));
    }

    @Test void closeBeforeAckAndRapidReopeningCannotAffectNextScreen() {
        var window = new Window();
        assertTrue(window.accept(request(1, 0, 1, OPEN), 100));
        assertTrue(window.accept(request(1, 0, 2, CLOSE), 100));
        assertTrue(window.accept(request(2, 0, 1, OPEN), 100));
        assertFalse(window.accept(request(1, 0, 3, CLOSE), 100));
        assertFalse(window.accept(request(2, 0, 2, APPLY), 100));
        assertTrue(window.accept(request(2, window.token, 2, REMOVE), 100));
    }

    @Test void roundTripWithoutStackOrPlayerData() {
        check(Request.CODEC, request(3, Long.MAX_VALUE, 2, APPLY));
        check(Request.CODEC, request(3, Long.MAX_VALUE, 3, PLAY));
        check(Input.CODEC, new Input(3, Long.MAX_VALUE, 4, 17, 255, 95, true));
        check(Progress.CODEC, new Progress(3, Long.MAX_VALUE, 17, new GameState(2, 4, 0, 94, 400, 35)));
        check(Request.CODEC, new Request(4, 0, 1, OPEN, "", Supply.NONE));
        check(Status.CODEC, new Status(3, Long.MAX_VALUE, 40));
    }

    @Test void inputRequiresCurrentScreenAndActiveChallenge() {
        var window = new Window();
        assertTrue(window.accept(request(1, 0, 1, OPEN), 1));
        long token = window.token;
        assertTrue(window.accept(request(1, token, 2, PLAY), 2));
        var sample = new Input(1, token, 3, 42, 0, 0, true);
        assertFalse(window.accept(sample));
        window.seed = 42;
        assertFalse(window.accept(new Input(2, token, 3, 42, 0, 0, true)));
        assertFalse(window.accept(new Input(1, token + 1, 3, 42, 0, 0, true)));
        assertFalse(window.accept(new Input(1, token, 3, 43, 0, 0, true)));
        assertFalse(window.accept(new Input(1, token, 3, 42, 0, 96, true)));
        assertFalse(window.accept(new Input(1, token, 3, 42, 256, 0, true)));
        assertTrue(window.accept(sample));
        assertFalse(window.accept(sample));
        assertFalse(window.accept(request(1, token, 3, CANCEL), 3));
        assertTrue(window.accept(request(1, token, 4, CLOSE), 3));
        assertFalse(window.accept(new Input(1, token, 5, 42, 30, 30, false)));
    }

    @Test void clientCanOnlySendCursorAndPressNotScoreOrCompletion() {
        assertArrayEquals(new String[]{"generation","token","sequence","seed","x","y","pressed"},
                java.util.Arrays.stream(Input.class.getRecordComponents())
                        .map(java.lang.reflect.RecordComponent::getName).toArray(String[]::new));
        var window = new Window();
        assertTrue(window.accept(request(1, 0, 1, OPEN), 1));
        assertFalse(window.accept(request(1, window.token, 2, PLAY + 1), 2));
    }

    private static <T> void check(StreamCodec<ByteBuf, T> codec, T packet) {
        ByteBuf buffer = Unpooled.buffer();
        try {
            codec.encode(buffer, packet);
            assertTrue(buffer.readableBytes() < 96);
            assertEquals(packet, codec.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }
}
