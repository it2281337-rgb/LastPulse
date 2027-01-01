package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.config.ServerConfig;
import io.github.it2281337.lastpulse.network.MenuNetwork;
import io.github.it2281337.lastpulse.persistence.Bodies;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import static net.minecraft.commands.Commands.literal;

/** Server-side care. No client-supplied stack, player id or completion message. */
public final class Treatment {
    private static final Map<ServerPlayer, Session> ACTIVE = new HashMap<>();
    private static final Map<ServerPlayer, ZoneId> SELECTED = new HashMap<>();
    private static final int DURATION = 40;
    private static final int INPUT_LIMIT = 400;

    private Treatment() {}

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(Treatment::commands);
        bus.addListener(Treatment::tick);
        bus.addListener((io.github.it2281337.lastpulse.simulation.PhysiologyTransition event) -> {
            if (!event.after().motorControl()) cancel(event.player());
        });
        bus.addListener((LivingDamageEvent.Post event) -> {
            if (event.getNewDamage() > 0 && event.getEntity() instanceof ServerPlayer p) interrupt(p);
        });
        bus.addListener((net.neoforged.neoforge.event.entity.EntityTeleportEvent event) -> {
            if(event.getEntity() instanceof ServerPlayer p) clear(p);
        });
        bus.addListener((LivingDeathEvent event) -> clear(event.getEntity()));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> clear(event.getEntity()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> clear(event.getEntity()));
        bus.addListener((PlayerEvent.PlayerChangeGameModeEvent event) -> clear(event.getEntity()));
        bus.addListener((PlayerEvent.Clone event) -> clear(event.getOriginal()));
    }

    private static void clear(Object entity) {
        if (entity instanceof ServerPlayer p) {
            CareAccess.leave(p);
            interrupt(p);
            SELECTED.remove(p);
            MenuNetwork.invalidate(p);
        }
    }

    private static void commands(RegisterCommandsEvent event) {
        var root = literal("care").executes(ctx -> overview(ctx.getSource().getPlayerOrException()));
        root.then(literal("allow").then(net.minecraft.commands.Commands.argument("medic",
                net.minecraft.commands.arguments.EntityArgument.player()).executes(ctx ->
                CareAccess.allow(ctx.getSource().getPlayerOrException(),
                        net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx,"medic")))));
        root.then(literal("revoke").executes(ctx -> {
            var p=ctx.getSource().getPlayerOrException();
            CareAccess.revoke(p);
            tell(p,"revoked");
            return 1;
        }));
        var select = literal("zone");
        var apply = literal("apply");
        var remove = literal("remove");
        for (ZoneId zone : ZoneId.values()) {
            select.then(literal(zone.id()).executes(ctx -> choose(ctx.getSource().getPlayerOrException(), zone)));
            apply.then(literal(zone.id()).executes(ctx ->
                    start(ctx.getSource().getPlayerOrException(), InteractionHand.MAIN_HAND, zone, false)));
            remove.then(literal(zone.id()).executes(ctx ->
                    start(ctx.getSource().getPlayerOrException(), InteractionHand.MAIN_HAND, zone, true)));
        }
        root.then(select).then(apply).then(remove).then(literal("cancel")
                .executes(ctx -> cancel(ctx.getSource().getPlayerOrException())));
        event.getDispatcher().register(root);
    }

    private static Component name(ZoneId zone) {
        return Component.translatable("lastpulse.zone." + zone.id());
    }

    private static int overview(ServerPlayer p) {
        p.sendSystemMessage(Component.translatable("lastpulse.care.help"));
        Bodies.get(p).zones().forEach((zone, t) -> {
            if (t.equals(TissueState.healthy())) return;
            var line = Component.translatable("lastpulse.care.selected", name(zone), t.wounds().size(),
                    t.dressings().size(), t.splints().size()).append(" [" + zone.id() + "]");
            for (var dressing : t.dressings()) {
                var remedy = Remedy.fromType(dressing.type());
                if (remedy != null) line.append(" • ").append(Component.translatable("item.lastpulse." + remedy.id()))
                        .append(" " + dressing.integrity() + "%");
            }
            for (var splint : t.splints()) {
                var mounted = Remedy.fromType(splint.type());
                if (mounted != null) line.append(" • ")
                        .append(Component.translatable("item.lastpulse." + mounted.id())).append(" " + splint.integrity() + "%");
            }
            p.sendSystemMessage(line);
        });
        return 1;
    }

    private static int tell(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable("lastpulse.care." + key, args), true);
        return 0;
    }

    private static int choose(ServerPlayer p, ZoneId zone) {
        if (ACTIVE.containsKey(p)) return tell(p, "busy");
        SELECTED.put(p, zone);
        var t = Bodies.get(p).zones().get(zone);
        tell(p, "selected", name(zone), t.wounds().size(), t.dressings().size(), t.splints().size());
        return 1;
    }

    public static void interrupt(ServerPlayer p) {
        cancel(p);
        for(var helper:ACTIVE.entrySet().stream().filter(e->e.getValue().target==p).map(Map.Entry::getKey).toList())
            cancel(helper);
    }

    static boolean conflicts(Procedure a, Procedure b) {
        if(a.product()!=null || b.product()!=null || a.zone()==b.zone()) return true;
        if(a.remedy()!=null && a.remedy().isAdvanced() || b.remedy()!=null && b.remedy().isAdvanced()) return true;
        return false;
    }

    private static boolean reserved(ServerPlayer target,Procedure next) {
        return ACTIVE.values().stream().anyMatch(s->s.target==target && conflicts(s.procedure,next));
    }

    public static boolean assist(ServerPlayer helper, ServerPlayer patient) {
        if(!ServerConfig.COOP.get() || helper==patient || !patient.isAlive() || helper.level()!=patient.level()
                || helper.distanceToSqr(patient)>9 || !helper.hasLineOfSight(patient)
                || io.github.it2281337.lastpulse.mobility.Downed.state(patient)==io.github.it2281337.lastpulse.mobility.Collapse.UP)
            return false;
        var stack = helper.getMainHandItem();
        var remedy = MedicalItems.remedy(stack);
        if (remedy != Remedy.BANDAGE && remedy != Remedy.STERILE_BANDAGE) return false;
        if (!eligible(helper) || ACTIVE.containsKey(helper) || Bodies.readOnly(patient)
                || helper.getCooldowns().isOnCooldown(stack.getItem())) return true;
        var body = Bodies.get(patient);
        var zone = next(body, remedy, null);
        if (zone == null) {
            tell(helper, "invalid");
            return true;
        }
        if(reserved(patient,new Procedure(zone,remedy,null))) { tell(helper,"busy"); return true; }
        var after = Care.apply(remedy, zone, body.zones().get(zone));
        Bodies.setZone(patient, zone, after);
        helper.getCooldowns().addCooldown(stack.getItem(), DURATION);
        stack.shrink(1);
        tell(helper, "done", name(zone));
        return true;
    }

    private static int cancel(ServerPlayer p) {
        var session = ACTIVE.remove(p);
        if (session == null) return 0;
        if (session.menu) MenuNetwork.finished(p);
        tell(p, "cancel");
        return 1;
    }

    static ZoneId next(BodyState body, Remedy remedy, ZoneId current) {
        var zones = ZoneId.values();
        int start = current == null ? 0 : current.ordinal() + 1;
        for (int i = 0; i < zones.length; i++) {
            var zone = zones[(start + i) % zones.length];
            var tissue = body.zones().get(zone);
            if (!Care.apply(remedy, zone, tissue).equals(tissue)) return zone;
        }
        return null;
    }

    static void use(ServerPlayer p, InteractionHand hand) {
        if (ACTIVE.containsKey(p)) {
            if (p.isShiftKeyDown()) cancel(p);
            return;
        }
        if (!(p.getItemInHand(hand).getItem() instanceof MedicalItems.Supply supply)) return;
        if (supply.remedy != null && supply.remedy.requiresBoard()) {
            tell(p, "advancedMenu");
            return;
        }
        if (supply.product != null || supply.remedy != null && supply.remedy.isAdvanced()) {
            start(p, hand, ZoneId.CHEST, false);
            return;
        }
        var zone = SELECTED.get(p);
        if (p.isShiftKeyDown() || zone == null) {
            zone = next(Bodies.get(p), supply.remedy, zone);
            if (zone == null) {
                tell(p, "invalid");
                return;
            }
            if (p.isShiftKeyDown()) {
                choose(p, zone);
                return;
            }
        }
        start(p, hand, zone, false);
    }

    private static boolean eligible(ServerPlayer p) {
        if (!p.isAlive() || p instanceof FakePlayer || p.isSpectator() || p.isCreative()
                || p.containerMenu != p.inventoryMenu || Bodies.readOnly(p)) return false;
        return !io.github.it2281337.lastpulse.mobility.Downed.locked(p);
    }

    // Samples only replace the cursor. Only PlayerTickEvent advances the server's clock and score.
    private static final class Game {
        final long seed = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        final Challenge.Kind kind;
        final Challenge challenge;
        int x, y, sampledAt, finishAt;
        boolean pressed;

        Game(Remedy remedy, TissueState tissue, ZoneId zone) {
            kind = Challenge.kind(remedy, tissue, zone);
            challenge = new Challenge(kind, seed);
        }

        void sync(ServerPlayer p, int age, int slot) {
            MenuNetwork.progress(p, seed, kind.ordinal(), challenge.step(), challenge.hold(),
                    challenge.quality(), age, slot, finishAt == 0 ? 0 : finishAt - age);
        }

        void advance(ServerPlayer p, int age, int slot) {
            if (challenge.done()) return;
            int step = challenge.step(), hold = challenge.hold(), score = challenge.quality();
            challenge.tick(x, y, pressed && p.tickCount - sampledAt <= 3);
            if (challenge.done()) finishAt = age + Outcome.duration(challenge.quality());
            if (challenge.done() || age % 5 == 0 || step != challenge.step() || hold != challenge.hold()
                    || score != challenge.quality()) sync(p, age, slot);
        }
    }

    public static void input(ServerPlayer p, long seed, int x, int y, boolean pressed) {
        var s = ACTIVE.get(p);
        if (s == null || s.game == null || seed != s.game.seed || s.game.challenge.done()) return;
        s.game.x = x;
        s.game.y = y;
        s.game.pressed = pressed;
        s.game.sampledAt = p.tickCount;
    }

    private record Session(ServerPlayer target, Procedure procedure, InteractionHand hand, ItemStack stack, ItemStack original,
                           int selected, int started, boolean menu, int inventorySlot, Game game) {
        boolean valid(ServerPlayer p) {
            var held = inventorySlot < 0 ? p.getItemInHand(hand) : p.getInventory().getItem(inventorySlot);
            return eligible(p) && (p==target || CareAccess.allowed(p,target))
                    && p.getInventory().selected == selected && held == stack
                    && ItemStack.matches(held, original)
                    && (procedure.remedy()==null || MedicalItems.remedy(held)==procedure.remedy())
                    && ((procedure.remedy() == null && procedure.product() == null) || !held.isEmpty());
        }
    }

    private static int start(ServerPlayer p, InteractionHand hand, ZoneId zone, boolean remove) {
        return start(p, hand, zone, remove, false, -1, false);
    }

    public static void fromMenu(ServerPlayer p, ZoneId zone, int slot, String expected, int count, int damage,
                                boolean interactive) {
        if (slot < 0 || slot >= 36) {
            tell(p, "missing");
            return;
        }
        var stack = p.getInventory().getItem(slot);
        var id = MedicalItems.supplyId(stack);
        if (id == null || !id.equals(expected) || stack.getCount() != count
                || stack.getDamageValue() != damage) {
            tell(p, "missing");
            return;
        }
        start(p, InteractionHand.MAIN_HAND, zone, false, true, slot, interactive);
    }

    public static void removeFromMenu(ServerPlayer p, ZoneId zone) {
        start(p, InteractionHand.MAIN_HAND, zone, true, true, -1, false);
    }

    public static void cancelMenu(ServerPlayer p) {
        var session = ACTIVE.get(p);
        if (session != null && session.menu) cancel(p);
    }

    public static int remaining(ServerPlayer p) {
        var session = ACTIVE.get(p);
        if (session == null || !session.menu) return 0;
        int target = session.game == null ? DURATION : session.game.finishAt;
        return Math.clamp(target - (p.tickCount - session.started), 1, DURATION);
    }

    private static int start(ServerPlayer p, InteractionHand hand, ZoneId zone, boolean remove, boolean menu, int slot,
                             boolean interactive) {
        if (ACTIVE.containsKey(p)) return tell(p, "busy");
        if (!eligible(p)) return tell(p, "blocked");
        var held = slot < 0 ? p.getItemInHand(hand) : p.getInventory().getItem(slot);
        var remedy = MedicalItems.remedy(held);
        var product = remove ? null : MedicalItems.product(held);
        if (!remove && remedy == null && product == null) return tell(p, "missing");
        if(menu) MenuNetwork.watch(p);
        var target=menu?MenuNetwork.patient(p):p;
        if(target==null || target!=p && !CareAccess.allowed(p,target)) return tell(p,"denied");
        var patient = Bodies.patient(target);
        var tissue = patient.body().zones().get(zone);
        if (!remove && remedy != null && remedy.requiresBoard()) {
            if (!menu) return tell(p, "advancedMenu");
            interactive = true;
        }
        var game = interactive && !remove && product == null ? new Game(remedy, tissue, zone) : null;
        var procedure = new Procedure(zone, remove ? null : remedy, product);
        if (reserved(target,procedure)) return tell(p,"busy");
        if (procedure.apply(patient, ServerConfig.rules(), ServerConfig.AMPUTATIONS.get(),target!=p).equals(patient)) {
            return tell(p, product == null ? "invalid" : "unneeded");
        }
        var session = new Session(target,procedure, hand, held, held.copy(), p.getInventory().selected,
                p.tickCount, menu, slot, game);
        if (product != null) {
            ACTIVE.put(p, session);
            tell(p, "using", held.getHoverName());
            return 1;
        }
        ACTIVE.put(p, session);
        if (game != null) game.sync(p, 0, slot);
        tell(p, remove ? "removing" : interactive ? "play" : "applying", name(zone));
        return 1;
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        MenuNetwork.watch(p);
        var s = ACTIVE.get(p);
        if (s == null) return;
        int age = p.tickCount - s.started;
        var game = s.game;
        int limit = game == null ? DURATION : game.finishAt == 0 ? INPUT_LIMIT : game.finishAt;
        if (!s.valid(p) || age < 0 || age > limit) {
            cancel(p);
            return;
        }
        if (game != null) {
            if (age == 0) return;
            game.advance(p, age, s.inventorySlot);
            if (!game.challenge.done() || age < game.finishAt) return;
        } else if (age < DURATION) return;
        // Remove before any callbacks. Recompute from the current tissue, never overwrite healing.
        ACTIVE.remove(p);
        if (s.menu) MenuNetwork.finished(p);
        var patient = Bodies.patient(s.target);
        var result = s.procedure.apply(patient, ServerConfig.rules(), ServerConfig.AMPUTATIONS.get(),s.target!=p);
        if (s.procedure.product() != null) {
            if (result.equals(patient)) {
                tell(p, "unneeded");
                return;
            }
            s.stack.shrink(1);
            Bodies.update(s.target, result.body(), result.vitals(), result.condition());
            p.level().playSound(null, s.target.blockPosition(), MedicalItems.SNAP.get(), SoundSource.PLAYERS, .6f, 1.15f);
            tell(p, "used", s.original.getHoverName());
            return;
        }
        var zone = s.procedure.zone();
        var remedy = s.procedure.remedy();
        var before = patient.body().zones().get(zone);
        var after = result.body().zones().get(zone);
        if (result.equals(patient) || game != null && Challenge.kind(remedy, before, zone) != game.kind) {
            tell(p, "invalid");
            return;
        }
        if (remedy != null && remedy.isAdvanced()) {
            boolean failed = game != null && game.challenge.quality() < 40;
            if (failed) result = Surgery.failure(patient, zone, remedy);
            s.stack.shrink(1);
            Bodies.update(s.target, result.body(), result.vitals(), result.condition());
            io.github.it2281337.lastpulse.network.BodyNetwork.vitalsChanged(s.target);
            SELECTED.remove(p);
            var cue = failed ? MedicalItems.ERROR : MedicalItems.SUCCESS;
            p.level().playSound(null, s.target.blockPosition(), cue.get(), SoundSource.PLAYERS, .65f, 1);
            if (failed) tell(p, "failed");
            else tell(p, "done", name(zone));
            return;
        }
        if (before.equals(after)) {
            tell(p, "invalid");
            return;
        }
        int cost = 1;
        if (game != null) {
            int quality = game.challenge.quality();
            cost = Outcome.cost(remedy, quality);
            int available = remedy == Remedy.TWEEZERS
                    ? s.stack.getMaxDamage() - s.stack.getDamageValue() : s.stack.getCount();
            if (available < cost) {
                tell(p, "missing");
                return;
            }
            after = Outcome.improve(remedy, before, after, quality);
        }
        if (remedy == Remedy.TWEEZERS) {
            if (s.inventorySlot >= 0 && s.inventorySlot != s.selected) {
                // A tool in the backpack must not broadcast a break animation for the held item.
                s.stack.hurtAndBreak(cost, p.serverLevel(), p, ignored -> {});
            } else {
                s.stack.hurtAndBreak(cost, p, s.hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
        } else if (remedy != null) {
            s.stack.shrink(cost);
        }
        Bodies.setZone(s.target, zone, after);
        SELECTED.remove(p);
        var sound = remedy == null ? MedicalItems.PEEL :
                remedy == Remedy.SPLINT || remedy == Remedy.TWEEZERS ? MedicalItems.SNAP : MedicalItems.WRAP;
        p.level().playSound(null, s.target.blockPosition(), sound.get(), SoundSource.PLAYERS, 0.65f, 1);
        tell(p, remedy == null ? "removed" : "done", name(zone));
    }
}

