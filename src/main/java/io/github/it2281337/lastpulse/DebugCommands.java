package io.github.it2281337.lastpulse;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.it2281337.lastpulse.anatomy.ZoneId;
import io.github.it2281337.lastpulse.config.ServerConfig;
import io.github.it2281337.lastpulse.persistence.Bodies;
import io.github.it2281337.lastpulse.simulation.PlayerPhysiology;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static com.mojang.brigadier.arguments.IntegerArgumentType.*;
import static net.minecraft.commands.Commands.*;

final class DebugCommands {

    static void register(RegisterCommandsEvent event) {
        var root = literal("lastpulse").requires(source -> source.isPlayer()
                && ServerConfig.DEBUG_ENABLED.get() && source.hasPermission(ServerConfig.DEBUG_LEVEL.get()));
        var show = literal("show");
        var pain = literal("pain");
        for (ZoneId zone : ZoneId.values()) {
            show.then(literal(zone.id()).executes(ctx -> inspect(ctx, zone, false)));
            pain.then(literal(zone.id()).then(argument("value", integer(0, 100))
                    .executes(ctx -> inspect(ctx, zone, true))));
        }
        root.then(literal("vitals").executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException();
            if (Bodies.readOnly(player)) return locked(ctx.getSource());
            var v = Bodies.vitals(player);
            ctx.getSource().sendSuccess(() -> Component.translatable("lastpulse.vitals",
                    PlayerPhysiology.phaseName(v), Math.round(v.blood()), Math.round(v.pressure()),
                    Math.round(v.pulse()), Math.round(v.oxygen()), Math.round(v.brain()),
                    Math.round(v.consciousness()), Math.round(v.pain()), Math.round(v.adrenaline()),
                    Math.round(v.clotting()), String.format(java.util.Locale.ROOT, "%.2f", v.external()),
                    String.format(java.util.Locale.ROOT, "%.2f", v.internal()), Math.round(v.respiration()),
                    Component.translatable("lastpulse.rhythm." + v.rhythm().name().toLowerCase(java.util.Locale.ROOT))), false);
            return 1;
        }));
        event.getDispatcher().register(root.then(show).then(pain).then(literal("reset").executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException();
            if (Bodies.readOnly(player)) return locked(ctx.getSource());
            Bodies.reset(player);
            ctx.getSource().sendSuccess(() -> Component.translatable("lastpulse.reset"), false);
            return 1;
        })));
    }

    private static int inspect(CommandContext<CommandSourceStack> ctx, ZoneId zone, boolean edit)
            throws CommandSyntaxException {
        var player = ctx.getSource().getPlayerOrException();
        if (Bodies.readOnly(player)) return locked(ctx.getSource());
        var t = Bodies.get(player).zones().get(zone);
        if (edit) {
            Bodies.setZone(player, zone, t.withPain(getInteger(ctx, "value")));
            t = Bodies.get(player).zones().get(zone);
        }
        var message = Component.translatable("lastpulse.zone", Component.translatable("lastpulse.zone." + zone.id()),
                t.skin(), t.muscle(), t.bone(), t.bloodSupply(), t.pain(), t.contamination(), t.infection(),
                t.functionality(), t.wounds().size(), t.foreignBodies().size(), t.dressings().size(), t.splints().size());
        ctx.getSource().sendSuccess(() -> message, false);
        return 1;
    }

    private static int locked(CommandSourceStack source) {
        source.sendFailure(Component.translatable("lastpulse.locked"));
        return 0;
    }
}
