package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.network.Posture;
import io.github.it2281337.lastpulse.mobility.Joint;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import io.github.it2281337.lastpulse.medicine.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.InteractionResult;
import java.util.WeakHashMap;

@EventBusSubscriber(modid="lastpulse", value=Dist.CLIENT)
public final class LimpMotion {
    private static final WeakHashMap<Player, LimpMotion> motions = new WeakHashMap<>();
    private final Joint[] joints = {new Joint(), new Joint(), new Joint(), new Joint()};
    private final float[] contactSpread = {1,1,1,1};
    private int tick = -1;

    @SubscribeEvent public static void input(MovementInputUpdateEvent e) {
        if (!Posture.blocked(e.getEntity())) return;
        var input = e.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    @SubscribeEvent public static void assist(PlayerInteractEvent.EntityInteract e) {
        if (!e.getLevel().isClientSide || !(e.getTarget() instanceof Player p) || !Posture.prone(p)) return;
        var r = MedicalItems.remedy(e.getItemStack());
        if (r == Remedy.BANDAGE || r == Remedy.STERILE_BANDAGE || e.getItemStack().isEmpty()) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
        }
    }

    public static void pose(HumanoidModel<?> model, Player p, float age) {
        boolean dead = p.isDeadOrDying();
        if (!dead && !Posture.prone(p) && !motions.containsKey(p)) return;
        float blend = dead ? Math.min(1, p.deathTime / 6f) : p.getSwimAmount(Math.clamp(age-p.tickCount,0f,1f));
        if (!dead && !Posture.prone(p) && (blend <= 0 || p.isSwimming())) {
            motions.remove(p);
            return;
        }
        var motion = motions.computeIfAbsent(p, key -> new LimpMotion());
        float quality = DisplayOptions.intensity();
        int range = DisplayOptions.range();
        int mask = ProstheticRenderer.appearance(p);
        float partial = Math.clamp(age-p.tickCount,0f,1f);
        var camera = Minecraft.getInstance().getCameraEntity();
        if (quality > 0 && camera != null && camera.distanceToSqr(p) < range * range) {
            if (motion.tick != p.tickCount) motion.advance(p, mask);
        } else quality = 0;
        motion.limb(model.leftArm, blend, quality, partial, 0, .38f);
        motion.limb(model.rightArm, blend, quality, partial, 1, .46f);
        motion.limb(model.leftLeg, blend, quality, partial, 2, .13f);
        motion.limb(model.rightLeg, blend, quality, partial, 3, .18f);
        model.head.xRot *= 1-blend;
        model.head.yRot += (.35f-model.head.yRot)*blend;
        model.hat.copyFrom(model.head);
    }

    private void advance(Player p, int mask) {
        tick = p.tickCount;
        var forward = Vec3.directionFromRotation(0, p.yBodyRot);
        var lateral = new Vec3(forward.z, 0, -forward.x);
        var delta = p.position().subtract(p.xo,p.yo,p.zo);
        for (int i=0; i<4; i++) {
            int code = (mask >> (2*i)) & 3;
            if (code == 1) continue;
            int side = i%2 == 0 ? 1 : -1;
            var end = p.position().add(forward.scale(i<2 ? .18 : -.72))
                    .add(lateral.scale(side * (i<2 ? .56 : .21)));
            boolean ground = !p.level().noCollision(p, AABB.ofSize(end, .18,.16,.18));
            boolean wall = !p.level().noCollision(p, AABB.ofSize(end.add(0,.23,0), .22,.22,.22));
            contactSpread[i] += ((wall ? .05f : 1f)-contactSpread[i])*.6f;
            double drive = -delta.y * (i<2 ? .8 : .42) + side * delta.dot(lateral)*.6
                    + delta.dot(forward)*(i<2 ? -.3 : .25);
            joints[i].step(drive, code >= 2, ground || wall);
        }
    }

    private void limb(ModelPart part, float blend, float quality, float partial, int index, float spread) {
        int side = index%2 == 0 ? 1 : -1;
        float swing = quality * joints[index].sample(partial);
        if (quality > 0) spread *= contactSpread[index];
        part.xRot += net.minecraft.util.Mth.wrapDegrees((swing - part.xRot)*57.29578f)*.017453293f*blend;
        part.yRot *= 1-blend;
        part.zRot += (side*(spread + swing*.18f)-part.zRot)*blend;
    }
}
