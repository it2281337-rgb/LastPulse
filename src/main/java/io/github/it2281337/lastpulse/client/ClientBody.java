package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.anatomy.TissueState;
import io.github.it2281337.lastpulse.anatomy.ZoneId;
import io.github.it2281337.lastpulse.network.BodyNetwork;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.github.it2281337.lastpulse.pharmacology.Condition;
import java.util.Optional;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = LastPulse.MOD_ID, value = Dist.CLIENT)
public final class ClientBody {
    private static BodyMirror mirror;
    private static long token;
    private static int remaining;
    private static ChallengePanel panel;

    static ChallengePanel panel() { return panel; }

    public static void challenge(long seed, int kind, int step, int hold, int quality, int elapsed, int slot) {
        if (token == 0 || kind < 0 || kind >= io.github.it2281337.lastpulse.medicine.Challenge.Kind.values().length) return;
        if (panel == null || panel.seed != seed) panel = new ChallengePanel(seed, kind, slot);
        panel.update(step, hold, quality, elapsed);
    }

    public static void exam(int id,BodyState body,Vitals vitals,Condition condition) {
        if(net.minecraft.client.Minecraft.getInstance().screen instanceof MedicalScreen map)
            map.receive(id,body,vitals,condition);
    }

    public static void denied() {
        if(net.minecraft.client.Minecraft.getInstance().screen instanceof MedicalScreen map) map.invalidateExam();
    }

    public static void menuStatus(long value, int ticks) {
        token = value;
        remaining = ticks;
        if (ticks == 0) panel = null;
    }

    public static long menuToken() { return token; }
    static int remaining() { return remaining; }

    private ClientBody() {}

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        mirror = new BodyMirror();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        mirror = null;
        menuStatus(0, 0);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (remaining > 1) remaining--;
        var mc = net.minecraft.client.Minecraft.getInstance();
        while (MedicalKey.OPEN.consumeClick()) {
            if (mc.screen == null && mc.player != null && mc.player.isAlive() && mirror != null) {
                if(net.minecraft.client.gui.screens.Screen.hasShiftDown()) {
                    if(mc.crosshairPickEntity instanceof net.minecraft.world.entity.player.Player target)
                        mc.setScreen(new MedicalScreen(target));
                    else mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable("lastpulse.care.aim"),true);
                } else mc.setScreen(new MedicalScreen());
            }
        }
        if (mirror != null && mirror.tickNeedsSnapshot()) {
            PacketDistributor.sendToServer(BodyNetwork.Resync.INSTANCE);
        }
    }

    public static Optional<BodyState> current() {
        return mirror == null ? Optional.empty() : mirror.current();
    }

    public static Optional<Vitals> vitals() {
        return mirror == null ? Optional.empty() : mirror.vitals();
    }

    public static Optional<Condition> condition() {
        return mirror == null ? Optional.empty() : mirror.condition();
    }

    public static void conditionDelta(long revision, Condition condition) {
        if (mirror != null) mirror.conditionDelta(revision, condition);
    }

    public static void snapshot(long revision, BodyState value, Vitals vitals, Condition condition) {
        if (mirror != null) {
            mirror.snapshot(revision, value, vitals, condition);
        }
    }

    public static void vitalsDelta(long revision, Vitals vitals) {
        if (mirror != null) mirror.vitalsDelta(revision, vitals);
    }

    public static void delta(long revision, ZoneId zone, TissueState tissue) {
        if (mirror != null) {
            mirror.delta(revision, zone, tissue);
        }
    }
}

