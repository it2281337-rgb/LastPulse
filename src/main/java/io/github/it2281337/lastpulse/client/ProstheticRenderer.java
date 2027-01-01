package io.github.it2281337.lastpulse.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.network.LimbAppearance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = LastPulse.MOD_ID, value = Dist.CLIENT)
public final class ProstheticRenderer {
    private ProstheticRenderer() {}

    @EventBusSubscriber(modid = LastPulse.MOD_ID, value = Dist.CLIENT)
    public static final class Layers {
        @SubscribeEvent public static void add(EntityRenderersEvent.AddLayers event) {
            for (var skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer player) player.addLayer(new Layer(player));
            }
        }
    }

    public static int appearance(Player player) {
        return player == Minecraft.getInstance().player
                ? ClientBody.current().map(LimbAppearance::pack).orElse(0) : LimbAppearance.remote(player);
    }

    public static int arm(Player player, HumanoidArm side) {
        return (appearance(player) >> (side == HumanoidArm.LEFT ? 0 : 2)) & 3;
    }

    // Player models are shared between entities. Record only the flags we actually change.
    private static final ArrayDeque<List<ModelPart>> HIDDEN = new ArrayDeque<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderPlayerEvent.Pre event) {
        int mask = appearance(event.getEntity());
        if (mask == 0) {
            HIDDEN.push(List.of());
            return;
        }
        var model = event.getRenderer().getModel();
        var hidden = new ArrayList<ModelPart>(8);
        for (int i = 0; i < 4; i++) {
            if (((mask >> (i * 2)) & 3) == 0) continue;
            hide(hidden, part(model, i));
            hide(hidden, switch (i) {
                case 0 -> model.leftSleeve;
                case 1 -> model.rightSleeve;
                case 2 -> model.leftPants;
                default -> model.rightPants;
            });
        }
        HIDDEN.push(hidden);
    }

    private static void hide(List<ModelPart> hidden, ModelPart part) {
        if (!part.skipDraw) {
            part.skipDraw = true;
            hidden.add(part);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(RenderPlayerEvent.Post event) {
        if (!HIDDEN.isEmpty()) for (var part : HIDDEN.pop()) part.skipDraw = false;
    }

    @SubscribeEvent public static void hand(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var side = player.getMainArm();
        if (event.getHand() == InteractionHand.OFF_HAND) side = side.getOpposite();
        if (io.github.it2281337.lastpulse.network.Posture.prone(player) || arm(player, side) == 1) event.setCanceled(true);
    }

    @SubscribeEvent public static void firstPerson(RenderArmEvent event) {
        int code = arm(event.getPlayer(), event.getArm());
        if (code == 0) return;
        event.setCanceled(true);
        if (code == 1 || event.getPlayer().isInvisible()) return;
        var pose = event.getPoseStack();
        boolean slim = event.getPlayer().getSkin().model() == PlayerSkin.Model.SLIM;
        int sign = event.getArm() == HumanoidArm.LEFT ? 1 : -1;
        pose.pushPose();
        try {
            pose.translate(sign * 5f / 16, (slim ? 2.5f : 2f) / 16, 0);
            draw(pose, event.getMultiBufferSource(), event.getPackedLight(), code, true, sign, slim);
        } finally {
            pose.popPose();
        }
    }

    private static ModelPart part(PlayerModel<?> model, int index) {
        return switch (index) {
            case 0 -> model.leftArm;
            case 1 -> model.rightArm;
            case 2 -> model.leftLeg;
            default -> model.rightLeg;
        };
    }

    private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        Layer(PlayerRenderer parent) { super(parent); }

        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light,
                                     AbstractClientPlayer player, float stride, float speed, float time,
                                     float age, float yaw, float pitch) {
            if (player.isInvisible() || player.isSpectator()) return;
            int mask = appearance(player);
            for (int i = 0; i < 4; i++) {
                int code = (mask >> (i * 2)) & 3;
                if (code < 2) continue;
                pose.pushPose();
                try {
                    part(getParentModel(), i).translateAndRotate(pose);
                    draw(pose, buffers, light, code, i < 2, i % 2 == 0 ? 1 : -1,
                            player.getSkin().model() == PlayerSkin.Model.SLIM);
                } finally {
                    pose.popPose();
                }
            }
        }
    }

    private static ResourceLocation metal;
    private static ResourceLocation metal() {
        if (metal == null) {
            var image = new NativeImage(16, 16, false);
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
                int tone = 255 - ((x * 3 + y * 5) & 7) * 3;
                image.setPixelRGBA(x, y, 0xff000000 | tone * 0x010101);
            }
            metal = Minecraft.getInstance().getTextureManager().register("lastpulse_metal", new DynamicTexture(image));
        }
        return metal;
    }

    // Dimensions in skin pixels. The three shells share the animated vanilla shoulder/hip pivot.
    private static final ModelPart CORE = bake(CubeListBuilder.create()
            .addBox(-1, 0, -1, 2, 11, 2).addBox(-1.7f, 4, -1.6f, 3.4f, 2, 3.2f));
    private static final ModelPart BRASS = bake(CubeListBuilder.create()
            .addBox(-1.9f, 0, -1.9f, 3.8f, 3, 3.8f)
            .addBox(-1.6f, 6, -1.6f, 3.2f, 3, 3.2f)
            .addBox(-2, 4.4f, -.65f, 4, 1.2f, 1.3f));
    private static final ModelPart CERAMIC = bake(CubeListBuilder.create()
            .addBox(-1.9f, 0, -2, 3.8f, 4, 4)
            .addBox(-1.9f, 6, -2, 3.8f, 4, 4));
    private static final ModelPart TRIM = bake(CubeListBuilder.create()
            .addBox(-1.95f, 1, -2.05f, 3.9f, .6f, 4.1f)
            .addBox(-.4f, 6.4f, -2.05f, .8f, 2.8f, .3f));
    private static final ModelPart HAND = bake(CubeListBuilder.create()
            .addBox(-1.55f, 10, -1.7f, 3.1f, 1, 3.4f)
            .addBox(-1.55f, 11, -1.7f, 1, 1, 3.4f)
            .addBox(.55f, 11, -1.7f, 1, 1, 3.4f));
    private static final ModelPart FOOT = bake(CubeListBuilder.create()
            .addBox(-1.8f, 10, -2.8f, 3.6f, 2, 4.7f));

    private static ModelPart bake(CubeListBuilder boxes) {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("metal", boxes, PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, int light, int code,
                             boolean arm, int sign, boolean slim) {
        if (arm) {
            pose.translate(sign * (slim ? .5f : 1f) / 16, -2f / 16, 0);
            if (slim) pose.scale(.8f, 1, 1);
        }
        boolean tech = code == 3;
        var vertices = buffers.getBuffer(RenderType.entitySolid(metal()));
        int overlay = OverlayTexture.NO_OVERLAY;
        CORE.render(pose, vertices, light, overlay, 0xff344052);
        (tech ? CERAMIC : BRASS).render(pose, vertices, light, overlay, tech ? 0xffc2d8e2 : 0xffb87540);
        TRIM.render(pose, vertices, light, overlay, tech ? 0xff40ebce : 0xffffc461);
        (arm ? HAND : FOOT).render(pose, vertices, light, overlay, 0xff52647a);
    }
}
