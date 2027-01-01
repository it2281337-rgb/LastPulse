package io.github.it2281337.lastpulse.network;

import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.anatomy.ZoneId;
import io.github.it2281337.lastpulse.client.ClientBody;
import io.github.it2281337.lastpulse.medicine.MedicalItems;
import io.github.it2281337.lastpulse.medicine.Treatment;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import io.github.it2281337.lastpulse.medicine.CareAccess;
import io.github.it2281337.lastpulse.persistence.Bodies;
import java.util.concurrent.ThreadLocalRandom;

/** The connection identifies the medic. Only OPEN can bind a patient. */
public final class MenuNetwork {
    static final int OPEN = 0, CLOSE = 1, APPLY = 2, REMOVE = 3, CANCEL = 4, PLAY = 5;
    private MenuNetwork() {}

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Exam.TYPE,Exam.CODEC,(exam,context)->{
            if(exam.generation==Client.active && exam.token==ClientBody.menuToken())
                ClientBody.exam(exam.id,exam.state.body(),exam.state.vitals(),exam.state.condition());
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player) handle(player, request);
        });
        registrar.playToClient(Status.TYPE, Status.CODEC, (status, context) -> {
            if (status.generation == Client.active) {
                ClientBody.menuStatus(status.token, status.remaining);
                if(status.token==0) ClientBody.denied();
            }
        });
        registrar.playToServer(Input.TYPE, Input.CODEC, (input, context) -> {
            if (!(context.player() instanceof ServerPlayer player) || !player.isAlive()) return;
            var session = BodyNetwork.session(player);
            if (session != null && session.menu.limit(player.getServer().getTickCount(),true) && session.menu.accept(input)) {
                Treatment.input(player, input.seed, input.x, input.y, input.pressed);
            }
        });
        registrar.playToClient(Progress.TYPE, Progress.CODEC, (progress, context) -> {
            if (progress.generation != Client.active || progress.token != ClientBody.menuToken()) return;
            var s = progress.state;
            ClientBody.challenge(progress.seed, s.kind, s.step, s.hold, s.quality, s.elapsed, s.slot);
        });
    }

    // Isolate local screen state from server state, including on an integrated server.
    private static final class Client {
        static long generation, active, sequence;

        static void send(int action, String zone, Supply supply) {
            if (active == 0 || net.minecraft.client.Minecraft.getInstance().getConnection() == null) return;
            PacketDistributor.sendToServer(new Request(active, ClientBody.menuToken(), ++sequence, action, zone, supply));
        }
    }

    public static void open(int targetId) {
        ClientBody.menuStatus(0, 0);
        Client.active = ++Client.generation;
        Client.sequence = 0;
        Client.send(OPEN, targetId==0?"":Integer.toString(targetId), Supply.NONE);
    }

    public static void close() {
        Client.send(CLOSE, "", Supply.NONE);
        Client.active = 0;
        ClientBody.menuStatus(0, 0);
    }

    public static void cancel() {
        Client.send(CANCEL, "", Supply.NONE);
    }

    public static void apply(ZoneId zone, int slot, ItemStack expected, boolean interactive) {
        var id = MedicalItems.supplyId(expected);
        if (id != null) {
            Client.send(interactive && MedicalItems.product(expected) == null ? PLAY : APPLY, zone.id(),
                    new Supply(slot, id, expected.getCount(), expected.getDamageValue()));
        }
    }

    public static void input(long seed, int x, int y, boolean pressed) {
        if (Client.active == 0 || net.minecraft.client.Minecraft.getInstance().getConnection() == null) return;
        boolean onBoard = x >= 0 && x < 256 && y >= 0 && y < 96;
        PacketDistributor.sendToServer(new Input(Client.active, ClientBody.menuToken(), ++Client.sequence,
                seed, onBoard ? x : 0, onBoard ? y : 0, onBoard && pressed));
    }

    public static void remove(ZoneId zone) {
        Client.send(REMOVE, zone.id(), Supply.NONE);
    }

    private static void handle(ServerPlayer player, Request request) {
        var session = BodyNetwork.session(player);
        if (session == null || !player.isAlive()) return;
        var window = session.menu;
        int now = player.serverLevel().getServer().getTickCount();
        if (request.action!=CLOSE && !window.limit(now,false)) return;
        if (!window.accept(request, now)) return;
        switch (request.action) {
            case OPEN -> {
                Treatment.cancelMenu(player);
                window.release();
                if(!request.zone.isEmpty()) {
                    int id=parseId(request.zone);
                    if(id<=0 || !(player.serverLevel().getEntity(id) instanceof ServerPlayer target)
                            || !CareAccess.allowed(player,target)) {
                        invalidate(player);
                        player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("lastpulse.care.denied"));
                        return;
                    }
                    window.target=target;
                    window.origin=player.position();
                    window.destination=target.position();
                } else if (session.allowRequest(now)) BodyNetwork.snapshot(player);
            }
            case CLOSE -> {
                window.release();
                Treatment.cancelMenu(player);
                return;
            }
            case CANCEL -> {
                if (Treatment.remaining(player) > 0) {
                    Treatment.cancelMenu(player);
                    return; // Cancellation already sent the updated status.
                }
            }
            case APPLY, PLAY -> ZoneId.byId(request.zone).ifPresent(zone -> {
                var s = request.supply;
                Treatment.fromMenu(player, zone, s.slot, s.remedy, s.count, s.damage, request.action == PLAY);
            });
            case REMOVE -> ZoneId.byId(request.zone).ifPresent(zone -> Treatment.removeFromMenu(player, zone));
        }
        sendStatus(player, window, Treatment.remaining(player));
        if(request.action==OPEN) watch(player);
    }

    static int parseId(String text) {
        try {
            int id=Integer.parseInt(text);
            return id>0 && Integer.toString(id).equals(text)?id:-1;
        } catch(NumberFormatException ignored) { return -1; }
    }

    public static ServerPlayer patient(ServerPlayer medic) {
        var session=BodyNetwork.session(medic);
        if(session==null || session.menu.token==0) return null;
        return session.menu.target==null?medic:session.menu.target;
    }

    public static void detach(ServerPlayer medic,ServerPlayer target) {
        var session=BodyNetwork.session(medic);
        if(session!=null && session.menu.target==target) {
            Treatment.cancelMenu(medic);
            invalidate(medic);
        }
    }

    public static void watch(ServerPlayer medic) {
        var session=BodyNetwork.session(medic);
        if(session==null || session.menu.target==null) return;
        var w=session.menu;
        var p=w.target;
        if(!CareAccess.allowed(medic,p) || medic.position().distanceToSqr(w.origin)>9
                || p.position().distanceToSqr(w.destination)>9) {
            detach(medic,p);
            return;
        }
        w.origin=medic.position();
        w.destination=p.position();
        if(w.last!=null && medic.tickCount%5!=0) return;
        var state=Bodies.patient(p);
        var next=new BodyNetwork.Snapshot(0,state.body(),VitalsCodec.rounded(state.vitals()),state.condition());
        if(next.equals(w.last)) return;
        w.last=next;
        PacketDistributor.sendToPlayer(medic,new Exam(w.generation,w.token,p.getId(),next));
    }

    record Exam(long generation,long token,int id,BodyNetwork.Snapshot state) implements CustomPacketPayload {
        static final Type<Exam> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID,"exam"));
        static final StreamCodec<ByteBuf,Exam> CODEC=StreamCodec.composite(
                ByteBufCodecs.VAR_LONG,Exam::generation,ByteBufCodecs.VAR_LONG,Exam::token,
                ByteBufCodecs.VAR_INT,Exam::id,BodyNetwork.Snapshot.CODEC,Exam::state,Exam::new);
        @Override public Type<Exam> type() { return TYPE; }
    }

    private static void sendStatus(ServerPlayer p, Window window, int remaining) {
        if (remaining == 0) window.seed = 0;
        PacketDistributor.sendToPlayer(p, new Status(window.generation, window.token, remaining));
    }

    public static void progress(ServerPlayer p, long seed, int kind, int step, int hold, int quality,
                                int elapsed, int slot, int remaining) {
        var session = BodyNetwork.session(p);
        if (session == null || session.menu.token == 0) return;
        var window = session.menu;
        window.seed = seed;
        if (remaining > 0) sendStatus(p, window, remaining);
        var state = new GameState(kind, step, hold, quality, elapsed, slot);
        PacketDistributor.sendToPlayer(p, new Progress(window.generation, window.token, seed, state));
    }

    public static void invalidate(ServerPlayer p) {
        var session = BodyNetwork.session(p);
        if (session != null && session.menu.token != 0) {
            session.menu.release();
            session.menu.token = 0;
            sendStatus(p, session.menu, 0);
        }
    }

    public static void finished(ServerPlayer p) {
        var session = BodyNetwork.session(p);
        if (session != null && session.menu.token != 0) sendStatus(p, session.menu, 0);
    }

    // A generation identifies the screen even if it is closed before the first reply.
    // The server-issued token scopes actions to that screen, and sequence numbers reject replays.
    static final class Window {
        long generation, token, lastSequence, seed;
        private Integer lastStart;
        private ServerPlayer target;
        private net.minecraft.world.phys.Vec3 origin,destination;
        private BodyNetwork.Snapshot last;
        private int tick,actions,samples;

        void release() {
            target=null;
            last=null;
            origin=destination=null;
        }

        boolean limit(int now,boolean input) {
            if(now!=tick) { tick=now; actions=samples=0; }
            return input ? ++samples<=4 : ++actions<=3;
        }

        boolean accept(Request r, int now) {
            if ((r.action==APPLY || r.action==PLAY || r.action==REMOVE) && ZoneId.byId(r.zone).isEmpty()) return false;
            if ((r.action==APPLY || r.action==PLAY) && (r.supply.slot<0 || r.supply.slot>=36 ||
                    r.supply.count<1 || r.supply.count>99 || r.supply.damage<0 || r.supply.remedy.isEmpty())) return false;
            if (r.action == OPEN) {
                if (r.generation <= generation || r.token != 0 || r.sequence != 1) return false;
                generation = r.generation;
                seed = 0;
                token = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
                lastSequence = 1;
                return true;
            }
            if (token == 0 || r.generation != generation || r.sequence <= lastSequence) return false;
            if (r.action == CLOSE && (r.token == 0 || r.token == token)) {
                token = 0;
                seed = 0;
                return true;
            }
            if (r.token != token || r.action < APPLY || r.action > PLAY) return false;
            lastSequence = r.sequence;
            if (r.action != CANCEL) {
                if (lastStart != null && lastStart == now) return false;
                lastStart = now;
            }
            return true;
        }

        boolean accept(Input sample) {
            if (token == 0 || sample.token != token || sample.generation != generation
                    || seed == 0 || sample.seed != seed || sample.sequence <= lastSequence
                    || sample.x < 0 || sample.x >= 256 || sample.y < 0 || sample.y >= 96) return false;
            lastSequence = sample.sequence;
            return true;
        }
    }

    // Five scalar fields and one cursor position. There is deliberately no client-reported score or clock.
    record Input(long generation, long token, long sequence, long seed, int x, int y, boolean pressed)
            implements CustomPacketPayload {
        static final Type<Input> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, "care_input"));
        static final StreamCodec<ByteBuf, Input> CODEC = StreamCodec.of((buf, i) -> {
            buf.writeLong(i.generation).writeLong(i.token).writeLong(i.sequence).writeLong(i.seed);
            buf.writeByte(i.x).writeByte(i.y).writeBoolean(i.pressed);
        }, buf -> new Input(buf.readLong(), buf.readLong(), buf.readLong(), buf.readLong(),
                buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readBoolean()));
        @Override public Type<Input> type() { return TYPE; }
    }

    record GameState(int kind, int step, int hold, int quality, int elapsed, int slot) {
        static final StreamCodec<ByteBuf, GameState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GameState::kind, ByteBufCodecs.VAR_INT, GameState::step,
                ByteBufCodecs.VAR_INT, GameState::hold, ByteBufCodecs.VAR_INT, GameState::quality,
                ByteBufCodecs.VAR_INT, GameState::elapsed, ByteBufCodecs.VAR_INT, GameState::slot, GameState::new);
    }

    record Progress(long generation, long token, long seed, GameState state) implements CustomPacketPayload {
        static final Type<Progress> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, "care_progress"));
        static final StreamCodec<ByteBuf, Progress> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Progress::generation, ByteBufCodecs.VAR_LONG, Progress::token,
                ByteBufCodecs.VAR_LONG, Progress::seed, GameState.CODEC, Progress::state, Progress::new);
        @Override public Type<Progress> type() { return TYPE; }
    }

    // Never decode arbitrary client-provided ItemStacks or components.
    record Supply(int slot, String remedy, int count, int damage) {
        static final Supply NONE = new Supply(-1, "", 0, 0);
        static final StreamCodec<ByteBuf, Supply> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Supply::slot, ByteBufCodecs.stringUtf8(192), Supply::remedy,
                ByteBufCodecs.VAR_INT, Supply::count, ByteBufCodecs.VAR_INT, Supply::damage, Supply::new);
    }

    record Request(long generation, long token, long sequence, int action, String zone, Supply supply)
            implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, "care_menu"));
        static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Request::generation, ByteBufCodecs.VAR_LONG, Request::token,
                ByteBufCodecs.VAR_LONG, Request::sequence, ByteBufCodecs.VAR_INT, Request::action,
                ByteBufCodecs.stringUtf8(32), Request::zone, Supply.CODEC, Request::supply, Request::new);
        @Override public Type<Request> type() { return TYPE; }
    }

    record Status(long generation, long token, int remaining) implements CustomPacketPayload {
        static final Type<Status> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LastPulse.MOD_ID, "care_status"));
        static final StreamCodec<ByteBuf, Status> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Status::generation, ByteBufCodecs.VAR_LONG, Status::token,
                ByteBufCodecs.VAR_INT, Status::remaining, Status::new);
        @Override public Type<Status> type() { return TYPE; }
    }
}

