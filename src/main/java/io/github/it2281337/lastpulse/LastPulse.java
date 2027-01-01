package io.github.it2281337.lastpulse;

import io.github.it2281337.lastpulse.config.ServerConfig;
import io.github.it2281337.lastpulse.damage.PlayerDamage;
import io.github.it2281337.lastpulse.mobility.LimbEffects;
import io.github.it2281337.lastpulse.medicine.MedicalItems;
import io.github.it2281337.lastpulse.medicine.Treatment;
import io.github.it2281337.lastpulse.network.BodyNetwork;
import io.github.it2281337.lastpulse.persistence.Bodies;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(LastPulse.MOD_ID)
public final class LastPulse {
    public static final String MOD_ID = "lastpulse";

    public LastPulse(IEventBus bus, ModContainer container) {
        io.github.it2281337.lastpulse.integration.LegendarySurvival.register(bus);
        Bodies.register(bus);
        MedicalItems.register(bus);
        io.github.it2281337.lastpulse.progression.FieldMedicine.register(bus);
        Treatment.register();
        io.github.it2281337.lastpulse.simulation.PlayerPhysiology.register();
        LimbEffects.register();
        NeoForge.EVENT_BUS.addListener(PlayerDamage::afterDamage);
        bus.addListener(BodyNetwork::register);
        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        NeoForge.EVENT_BUS.addListener(DebugCommands::register);
    }
}
