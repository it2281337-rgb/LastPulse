package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.LastPulse;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = LastPulse.MOD_ID, value = Dist.CLIENT)
public final class MedicalKey {
    static final KeyMapping OPEN = new KeyMapping("key.lastpulse.medical", GLFW.GLFW_KEY_H, "key.categories.lastpulse");
    private MedicalKey() {}

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(OPEN);
    }
}
