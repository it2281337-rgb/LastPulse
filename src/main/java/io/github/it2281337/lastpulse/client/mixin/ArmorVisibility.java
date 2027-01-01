package io.github.it2281337.lastpulse.client.mixin;

import io.github.it2281337.lastpulse.client.ProstheticRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HumanoidArmorLayer.class)
abstract class ArmorVisibility {
    // NeoForge calls this after resetting armor visibility for each equipment slot.
    @Inject(method = "getArmorModelHook", at = @At("HEAD"), remap = false)
    private void lastpulse$armor(LivingEntity entity, ItemStack stack, EquipmentSlot slot,
                                 HumanoidModel<?> model, CallbackInfoReturnable<Model> result) {
        if (!(entity instanceof Player player)) return;
        int mask = ProstheticRenderer.appearance(player);
        if ((mask & 3) != 0) model.leftArm.visible = false;
        if ((mask & 12) != 0) model.rightArm.visible = false;
        if ((mask & 48) != 0) model.leftLeg.visible = false;
        if ((mask & 192) != 0) model.rightLeg.visible = false;
    }
}
