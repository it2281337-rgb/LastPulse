package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.config.ServerConfig;
import io.github.it2281337.lastpulse.mobility.Downed;
import io.github.it2281337.lastpulse.network.MenuNetwork;
import io.github.it2281337.lastpulse.persistence.Bodies;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Explicit consent is scoped to live player instances. Never persist or clone it. */
public final class CareAccess {
    private static final Map<ServerPlayer,Set<ServerPlayer>> grants=new HashMap<>();
    private CareAccess() {}

    static int allow(ServerPlayer patient,ServerPlayer medic) {
        if(patient==medic || !ServerConfig.COOP.get() || patient.isSpectator() || Downed.locked(patient)) return 0;
        grants.computeIfAbsent(patient,k->new HashSet<>()).add(medic);
        patient.sendSystemMessage(Component.translatable("lastpulse.care.granted",medic.getName()));
        medic.sendSystemMessage(Component.translatable("lastpulse.care.allowed",patient.getName()));
        return 1;
    }

    static int revoke(ServerPlayer patient) {
        var helpers=grants.remove(patient);
        if(helpers!=null) for(var helper:helpers) MenuNetwork.detach(helper,patient);
        return 1;
    }

    static void leave(ServerPlayer player) {
        revoke(player);
        grants.values().removeIf(set->{set.remove(player);return set.isEmpty();});
    }

    public static boolean allowed(ServerPlayer h,ServerPlayer p) {
        return h!=p && ServerConfig.COOP.get() && grants.getOrDefault(p,Set.of()).contains(h)
                && h.isAlive() && p.isAlive() && !h.isRemoved() && !p.isRemoved()
                && h.level()==p.level() && h.distanceToSqr(p)<=9 && !h.isSpectator() && !p.isSpectator()
                && !h.isCreative() && !p.isCreative() && !(h instanceof FakePlayer) && !(p instanceof FakePlayer)
                && !Bodies.readOnly(h) && !Bodies.readOnly(p) && !Downed.locked(h) && h.hasLineOfSight(p);
    }
}
