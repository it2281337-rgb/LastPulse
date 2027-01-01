package io.github.it2281337.lastpulse.integration;

import io.github.it2281337.lastpulse.physiology.Survival;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/** Optional LSO 2.4.7.2 bridge. Never writes LSO files, attachments or network packets. */
public final class LegendarySurvival {
    private static final String ID = "legendarysurvivaloverhaul";
    private static final String ROOT = "sfiomn." + ID + ".";
    private static volatile LegendarySurvival provider;

    private final Field[] conflicts;
    private final Field naturalRegeneration;
    private final Field temperatureEnabled;
    private final Field thirstEnabled;
    private final Supplier<?> temperature;
    private final Supplier<?> thirst;
    private final Method thermalBand;
    private final Method hydration;
    private final Method thirstActive;

    private LegendarySurvival() throws ReflectiveOperationException {
        var config = Class.forName(ROOT + "config.Config$Baked");
        conflicts = new Field[] {config.getField("localizedBodyDamageEnabled"),
                config.getField("healthOverhaulEnabled"), config.getField("customHealthRegenEnabled"),
                config.getField("absorptionEffectOverride"),
                // LSO 2.4.7.2 requests an absent blobs2 post shader at low hydration.
                config.getField("lowHydrationEffect")};
        naturalRegeneration = config.getField("naturalRegenerationEnabled");
        temperatureEnabled = config.getField("temperatureEnabled");
        thirstEnabled = config.getField("thirstEnabled");
        var attachments = Class.forName(ROOT + "common.attachments.ModAttachments");
        temperature = (Supplier<?>) attachments.getField("TEMPERATURE").get(null);
        thirst = (Supplier<?>) attachments.getField("THIRST").get(null);
        thermalBand = Class.forName(ROOT + "api.temperature.ITemperatureAttachment").getMethod("getTemperatureEnum");
        hydration = Class.forName(ROOT + "api.thirst.IThirstAttachment").getMethod("getHydrationLevel");
        thirstActive = Class.forName(ROOT + "api.thirst.ThirstUtil").getMethod("isThirstActive", Player.class);
    }

    public static void register(IEventBus bus) {
        ModList.get().getModContainerById(ID).ifPresent(mod -> {
            try {
                var bridge = new LegendarySurvival();
                provider = bridge;
                // The provider bakes its common config on its own mod bus.
                var events = mod.getEventBus();
                events.addListener(EventPriority.LOWEST, (ModConfigEvent.Loading e) -> bridge.isolate());
                events.addListener(EventPriority.LOWEST, (ModConfigEvent.Reloading e) -> bridge.isolate());
                bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(bridge::isolate));
                NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> bridge.isolate());
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Incompatible Legendary Survival Overhaul API", ex);
            }
        });
    }

    private void isolate() {
        try {
            for (var field : conflicts) field.setBoolean(null, false);
            // Allow vanilla healing through the Last Pulse ceiling; do not edit the game rule.
            naturalRegeneration.setBoolean(null, true);
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException("Cannot isolate LSO health systems", ex);
        }
    }

    public record Reading(Survival state, boolean temperatureActive, boolean thirstActive) {}

    public static Optional<Survival> read(Player player) {
        return inspect(player).map(Reading::state);
    }

    public static Optional<Reading> inspect(Player player) {
        var bridge = provider;
        if (bridge == null || player == null) return Optional.empty();
        try {
            boolean heat = bridge.temperatureEnabled.getBoolean(null);
            boolean water = bridge.thirstEnabled.getBoolean(null)
                    && (boolean) bridge.thirstActive.invoke(null, player);
            if (!heat && !water) return Optional.empty();
            var band = Survival.Thermal.NORMAL;
            if (heat) {
                var data = player.getData((AttachmentType<?>) bridge.temperature.get());
                var value = (Enum<?>) bridge.thermalBand.invoke(data);
                if (value != null) band = Survival.Thermal.valueOf(value.name());
            }
            int level = water ? (int) bridge.hydration.invoke(
                    player.getData((AttachmentType<?>) bridge.thirst.get())) : 20;
            return Optional.of(new Reading(new Survival(band, level), heat, water));
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot read LSO survival state", ex);
        }
    }
}
