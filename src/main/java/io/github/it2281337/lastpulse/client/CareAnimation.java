package io.github.it2281337.lastpulse.client;

import com.mojang.math.Axis;
import io.github.it2281337.lastpulse.medicine.MedicalItems;
import io.github.it2281337.lastpulse.medicine.Remedy;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** A 124 by 96 pixel work surface. Motion is cosmetic and never changes the stack. */
public final class CareAnimation {
    private static final int OUTLINE = 0xff06101b, SHADE = 0xff235342, FOLD = 0xff297153;
    private static final int GLOVE = 0xff48af73, LIGHT = 0xff85edaa, SHINE = 0xffc7fff2;
    private static final int PAPER = 0xffdcebed, STEEL = 0xff829dad, AMBER = 0xffffc16a;

    private CareAnimation() {}

    public static void render(GuiGraphics g, ItemStack item, int x, int y, float progress,
                              boolean pressed, float intensity, float time) {
        Remedy remedy = MedicalItems.remedy(item);
        if (remedy == null) return;
        float p = Math.clamp(progress, 0f, 1f);
        float motion = Math.clamp(intensity, 0f, 1f);
        float wave = (float) Math.sin(time * (pressed ? .44 : .095)) * motion;
        int reach = Math.round(pressed ? 4 * motion + wave * 2 : wave);
        int lift = Math.round(pressed ? 3 * motion : wave * 1.5f);
        if (remedy == Remedy.TWEEZERS) lift -= Math.round(11 * p * motion);

        var pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        // The pad rests between the palms; the upper thumbs overlap its edges.
        hand(g, 2 + reach / 2, 47 + lift / 3, false);
        hand(g, 122 - reach, 34 + lift, true);
        material(g, remedy, p, time, motion);
        thumb(g, 2 + reach / 2, 47 + lift / 3, false, pressed);
        pose.pushPose();
        pose.translate(81 - reach, 32 + lift, 0);
        pose.mulPose(Axis.ZP.rotationDegrees((pressed ? -8 : 3) * motion + wave * 4));
        pose.scale(1.75f, 1.75f, 1);
        g.renderItem(item, -8, -8);
        pose.popPose();
        pose.translate(0, 0, 200);
        thumb(g, 122 - reach, 34 + lift, true, pressed);
        pose.popPose();
    }

    // Mirror coordinates instead of reversing quad winding with a negative scale.
    private record Glove(GuiGraphics graphics, boolean right) {
        void fill(int left, int top, int end, int bottom, int color) {
            graphics.fill(right ? -end : left, top, right ? -left : end, bottom, color);
        }
    }
    private static void hand(GuiGraphics g, int x, int y, boolean right) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        var glove = new Glove(g, right);
        int end = 96 - y;
        // Sleeve, ribbed cuff and a single luminous seam.
        glove.fill(2, 28, 29, end, OUTLINE);
        glove.fill(4, 30, 27, end, 0xff233c51);
        glove.fill(6, 32, 11, end, 0xff345771);
        glove.fill(22, 32, 27, end, 0xff172c42);
        glove.fill(1, 26, 31, 35, OUTLINE);
        glove.fill(3, 28, 29, 33, SHADE);
        glove.fill(3, 29, 29, 31, LIGHT);
        // Four staggered fingers and a shaded palm, mirrored about the work surface.
        for (int i = 0; i < 4; i++) {
            int fx = 5 + i * 6, fy = switch (i) { case 0 -> 9; case 1 -> 2; case 2 -> -3; default -> -5; };
            glove.fill(fx, fy, fx + 8, 21, OUTLINE);
            glove.fill(fx + 1, fy + 1, fx + 7, 20, FOLD);
            glove.fill(fx + 2, fy + 1, fx + 6, fy + 8, GLOVE);
            glove.fill(fx + 2, fy + 1, fx + 6, fy + 3, LIGHT);
        }
        glove.fill(4, 17, 33, 27, OUTLINE);
        glove.fill(6, 15, 31, 26, FOLD);
        glove.fill(8, 13, 30, 23, GLOVE);
        glove.fill(9, 15, 13, 21, LIGHT);
        glove.fill(21, 21, 29, 24, FOLD);
        glove.fill(7, 25, 28, 28, SHADE);
        pose.popPose();
    }

    private static void thumb(GuiGraphics g, int x, int y, boolean right, boolean pressed) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        var glove = new Glove(g, right);
        for (int i = 0; i < 5; i++) {
            int u = 22 + i * 3, v = 13 - i * 3 + (pressed && i >= 3 ? 2 : 0);
            glove.fill(u, v, u + 10, v + 10, OUTLINE);
            glove.fill(u, v + 1, u + 9, v + 9, FOLD);
            glove.fill(u, v + 1, u + 7, v + 7, GLOVE);
            glove.fill(u, v + 1, u + 4, v + 3, LIGHT);
        }
        glove.fill(36, pressed ? 5 : 3, 40, pressed ? 7 : 5, SHINE);
        pose.popPose();
    }

    private static void material(GuiGraphics g, Remedy r, float p, float time, float motion) {
        g.fill(33, 36, 90, 63, OUTLINE);
        g.fill(35, 38, 88, 61, 0xff305063);
        g.fill(36, 38, 87, 40, STEEL);
        g.fill(36, 58, 87, 61, 0xff193347);
        switch (r) {
            case MECHANICAL_PROSTHESIS, ADVANCED_PROSTHESIS -> {
                int metal = r == Remedy.ADVANCED_PROSTHESIS ? LIGHT : AMBER;
                int gap = Math.round(9 * (1 - p));
                for (int i = 0; i < 4; i++) {
                    int left = 43 + 10 * i;
                    int y = 40 + (i % 2 == 0 ? gap : -gap);
                    g.fill(left, y, left + 9, y + 18, STEEL);
                    g.fill(left + 1, y + 1, left + 8, y + 15, metal);
                    g.fill(left + 3, y + 5, left + 6, y + 12, SHADE);
                }
                g.fill(41, 47, 41 + Math.round(43 * p), 50, PAPER);
            }
            case SURGICAL_KIT -> {
                for (int i = 0; i < 6; i++) {
                    int x = 39 + 8 * i;
                    int d = p * 6 >= i + 1 ? 0 : 6;
                    g.fill(x, 41 - d, x + 5, 48 - d, d == 0 ? LIGHT : STEEL);
                    g.fill(x, 49 + d, x + 5, 56 + d, d == 0 ? LIGHT : STEEL);
                }
            }
            case DEFIBRILLATOR, CIRCULATION_SUPPORT, BLOOD_PACK, INFUSION -> {
                g.fill(36, 36, 87, 60, OUTLINE);
                int active = r == Remedy.BLOOD_PACK ? 0xffff796f : LIGHT;
                for (int i = 0; i < 45; i++) {
                    int y = 48 - Math.round(8 * (float)Math.sin(i * .44) * (1 - Math.abs(22 - i)/23f));
                    g.fill(39 + i, y, 40 + i, y + 3, i < p * 45 ? active : SHADE);
                }
            }
            case SPLINT -> {
                int gap = Math.round(5 * (1 - p));
                for (int offset : new int[]{-1, 1}) {
                    int row = 46 + offset * (4 + gap);
                    g.fill(39, row, 85, row + 6, 0xff9f6744);
                    g.fill(39, row, 85, row + 3, AMBER);
                }
                for (int i = 0; i < Math.round(3 * p); i++) {
                    int left = 44 + 14 * i;
                    g.fill(left, 39, left + 6, 59, PAPER);
                    g.fill(left, 46, left + 6, 50, GLOVE);
                }
            }
            case TWEEZERS -> {
                g.fill(46, 42, 75, 56, SHADE);
                g.fill(49, 44, 72, 54, OUTLINE);
                int row = 46 - Math.round(11 * p * motion);
                if (p < 1) {
                    g.fill(61, row, 68, row + 6, 0xffc06d45);
                    g.fill(63, row - 2, 68, row + 4, AMBER);
                    g.fill(64, row - 2, 67, row, PAPER);
                }
            }
            case ANTISEPTIC, COLD_PACK, MEDICAL_GLUE -> {
                int hue = r == Remedy.COLD_PACK ? 0xff72ceff : r == Remedy.MEDICAL_GLUE ? PAPER : LIGHT;
                for (int i = 0; i < 5; i++) {
                    int u = 40 + i * 9;
                    int rise = Math.round(motion * (float) Math.sin(time * .3f + i));
                    g.fill(u, 43 + rise, u + 7, 55 + rise, p * 5 >= i + 1 ? hue : SHADE);
                    g.fill(u + 1, 44 + rise, u + 5, 46 + rise, p * 5 >= i + 1 ? SHINE : STEEL);
                }
            }
            default -> {
                int tint = switch (r) {
                    case CLOTH, MAKESHIFT_BANDAGE, PLASTER -> AMBER;
                    case TOURNIQUET -> 0xffff796f;
                    case STERILE_BANDAGE -> LIGHT;
                    default -> PAPER;
                };
                int edge = 45 + Math.round(39 * p);
                g.fill(38, 40, edge, 58, STEEL);
                g.fill(38, 40, edge, 55, tint);
                for (int i = 42; i < edge; i += 6) g.fill(i, 41, i + 1, 55, 0x4f122735);
                g.fill(edge - 2, 38, edge + 2, 59, PAPER);
            }
        }
    }
}
