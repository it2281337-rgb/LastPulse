package io.github.it2281337.lastpulse.client.mixin;

import io.github.it2281337.lastpulse.client.LimpMotion;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class LimpModel {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at=@At("TAIL"))
    private void lastpulse$pose(LivingEntity entity, float walk, float amount, float age,
                                float yaw, float pitch, CallbackInfo ci) {
        if (entity instanceof Player player) LimpMotion.pose((HumanoidModel<?>)(Object)this, player, age);
    }
}
