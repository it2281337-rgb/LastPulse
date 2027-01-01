package io.github.it2281337.lastpulse.simulation;

import io.github.it2281337.lastpulse.physiology.Vitals;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/** Server notification after a phase, shock severity or rhythm transition. */
public final class PhysiologyTransition extends Event {
    private final ServerPlayer player;
    private final Vitals before;
    private final Vitals after;

    PhysiologyTransition(ServerPlayer player, Vitals before, Vitals after) {
        this.player = player;
        this.before = before;
        this.after = after;
    }

    public ServerPlayer player() { return player; }
    public Vitals before() { return before; }
    public Vitals after() { return after; }

    static boolean changed(Vitals before, Vitals after) {
        return before.phase() != after.phase() || before.rhythm() != after.rhythm()
                || before.severeShock() != after.severeShock();
    }
}
