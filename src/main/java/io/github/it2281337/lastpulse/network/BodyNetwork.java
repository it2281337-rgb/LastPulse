package io.github.it2281337.lastpulse.network;

import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.anatomy.TissueState;
import io.github.it2281337.lastpulse.anatomy.ZoneId;
import io.github.it2281337.lastpulse.client.ClientBody;
import io.github.it2281337.lastpulse.persistence.Bodies;
import io.github.it2281337.lastpulse.persistence.BodyCodec;
import io.github.it2281337.lastpulse.pharmacology.Condition;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class BodyNetwork {
    // Main server thread only. Revisions survive player replacement, but not logout.
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private BodyNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("13");
        MenuNetwork.register(registrar);
        LimbAppearance.register(registrar);
        Posture.register(registrar);
        // Defer all client class access until dispatch of a clientbound message.
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC,
                (packet, context) -> ClientBody.snapshot(packet.revision(), packet.body(), packet.vitals(), packet.condition()));
        registrar.playToClient(ConditionDelta.TYPE, ConditionDelta.CODEC,
                (packet, context) -> ClientBody.conditionDelta(packet.revision(), packet.condition()));
        registrar.playToClient(VitalsDelta.TYPE, VitalsDelta.CODEC,
                (packet, context) -> ClientBody.vitalsDelta(packet.revision(), packet.vitals()));
        registrar.playToClient(Delta.TYPE, Delta.CODEC,
                (packet, context) -> ClientBody.delta(packet.revision(), packet.zone(), packet.tissue()));
        registrar.playToServer(Resync.TYPE, StreamCodec.unit(Resync.INSTANCE), (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                Session session = SESSIONS.get(player.getUUID());
                if (session != null && session.allowRequest(player.serverLevel().getServer().getTickCount())) {
                    snapshot(player);
                }
            }
        });
    }

    public static void snapshot(ServerPlayer player) {
        Session session = SESSIONS.computeIfAbsent(player.getUUID(), ignored -> new Session());
        var patient = Bodies.patient(player);
        session.lastVitals = VitalsCodec.rounded(patient.vitals());
        LimbAppearance.update(player, patient.body(), session);
        PacketDistributor.sendToPlayer(player, new Snapshot(++session.revision, patient.body(),
                session.lastVitals, patient.condition()));
    }

    public static void conditionChanged(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            snapshot(player);
            return;
        }
        PacketDistributor.sendToPlayer(player, new ConditionDelta(++session.revision, Bodies.condition(player)));
    }

    public static void vitalsChanged(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            snapshot(player);
            return;
        }
        var packet = session.vitalsDelta(Bodies.vitals(player));
        if (packet != null) PacketDistributor.sendToPlayer(player, packet);
    }

    public static void changed(ServerPlayer player, ZoneId zone) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            snapshot(player);
            return;
        }
        var state = Bodies.get(player);
        LimbAppearance.update(player, state, session);
        PacketDistributor.sendToPlayer(player, new Delta(++session.revision, zone, state.zones().get(zone)));
    }

    public static void logout(ServerPlayer player) {
        SESSIONS.remove(player.getUUID());
    }

    static Session session(ServerPlayer player) {
        return SESSIONS.get(player.getUUID());
    }

    static final class Session {
        final MenuNetwork.Window menu = new MenuNetwork.Window();
        int appearance;
        private long revision;
        private Integer lastRequest;
        private Vitals lastVitals;

        VitalsDelta vitalsDelta(Vitals value) {
            var next = VitalsCodec.rounded(value);
            if (next.equals(lastVitals)) return null;
            lastVitals = next;
            return new VitalsDelta(++revision, next);
        }

        boolean allowRequest(int tick) {
            if (lastRequest != null && Integer.compareUnsigned(tick - lastRequest, 20) < 0) {
                return false;
            }
            lastRequest = tick;
            return true;
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, name));
    }

    record Snapshot(long revision, BodyState body, Vitals vitals, Condition condition) implements CustomPacketPayload {
        static final Type<Snapshot> TYPE = id("body_snapshot");
        static final StreamCodec<ByteBuf, Snapshot> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Snapshot::revision,
                ByteBufCodecs.COMPOUND_TAG.map(BodyCodec::decode, BodyCodec::networkSnapshot), Snapshot::body,
                VitalsCodec.INSTANCE, Snapshot::vitals,
                ConditionCodec.INSTANCE, Snapshot::condition,
                Snapshot::new);

        @Override
        public Type<Snapshot> type() { return TYPE; }
    }

    record ConditionDelta(long revision, Condition condition) implements CustomPacketPayload {
        static final Type<ConditionDelta> TYPE = id("condition_delta");
        static final StreamCodec<ByteBuf, ConditionDelta> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, ConditionDelta::revision, ConditionCodec.INSTANCE, ConditionDelta::condition,
                ConditionDelta::new);

        @Override
        public Type<ConditionDelta> type() { return TYPE; }
    }

    record VitalsDelta(long revision, Vitals vitals) implements CustomPacketPayload {
        static final Type<VitalsDelta> TYPE = id("vitals_delta");
        static final StreamCodec<ByteBuf, VitalsDelta> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, VitalsDelta::revision, VitalsCodec.INSTANCE, VitalsDelta::vitals,
                VitalsDelta::new);

        @Override
        public Type<VitalsDelta> type() { return TYPE; }
    }

    record Delta(long revision, ZoneId zone, TissueState tissue) implements CustomPacketPayload {
        static final Type<Delta> TYPE = id("body_delta");
        static final StreamCodec<ByteBuf, Delta> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Delta::revision,
                ByteBufCodecs.stringUtf8(32).map(key -> ZoneId.byId(key).orElseThrow(), ZoneId::id), Delta::zone,
                ByteBufCodecs.COMPOUND_TAG.map(BodyCodec::decodeZone, BodyCodec::encodeZone), Delta::tissue,
                Delta::new);

        @Override
        public Type<Delta> type() { return TYPE; }
    }

    // No target, revision or body data is accepted from a client.
    public enum Resync implements CustomPacketPayload {
        INSTANCE;

        static final Type<Resync> TYPE = id("body_resync");

        @Override
        public Type<Resync> type() { return TYPE; }
    }
}
