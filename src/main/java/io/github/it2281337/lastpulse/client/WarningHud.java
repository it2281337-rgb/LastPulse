package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.LastPulse;
import io.github.it2281337.lastpulse.physiology.Vitals;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.Locale;

@EventBusSubscriber(modid = LastPulse.MOD_ID, value = Dist.CLIENT)
public final class WarningHud {
    private static final int HEIGHT = 29;
    private static final int GAP = 7;

    private WarningHud() {}

    record Warning(String title, String detail, int percent, int accent) {}

    static String phaseKey(Vitals v) {
        return "lastpulse.phase." + (v.phase() == Vitals.Phase.SHOCK && v.severeShock()
                ? "severeShock" : v.phase().name().toLowerCase(Locale.ROOT));
    }

    static Warning warning(Vitals v) {
        if (v == null) return null;
        if (v.rhythm() == Vitals.Rhythm.ARREST)
            return new Warning("lastpulse.rhythm.arrest", "oxygen", (int) Math.round(v.oxygen()), 0xffff737c);
        if (v.phase() == Vitals.Phase.STABLE) {
            if (v.respiration() < 35)
                return new Warning("lastpulse.hud.lowRespiration", "oxygen", (int) Math.round(v.oxygen()), 0xffff737c);
            if (v.rhythm() == Vitals.Rhythm.IRREGULAR)
                return new Warning("lastpulse.rhythm.irregular", "pressure", (int) Math.round(v.pressure()), 0xffffbd62);
            if (v.external() + v.internal() < 2) return null;
            return new Warning("lastpulse.hud.bleeding", "blood", (int) Math.round(v.blood()), 0xffffbd62);
        }
        var detail = "conscious";
        double level = v.consciousness();
        if (v.phase() == Vitals.Phase.CRITICAL) {
            if (v.oxygen() <= v.blood() && v.oxygen() <= v.brain()) {
                detail = "oxygen";
                level = v.oxygen();
            } else if (v.blood() <= v.brain()) {
                detail = "blood";
                level = v.blood();
            } else {
                detail = "brain";
                level = v.brain();
            }
        }
        return new Warning(phaseKey(v), detail, (int) Math.round(level),
                v.phase() == Vitals.Phase.SHOCK && !v.severeShock() ? 0xffffbd62 : 0xffff737c);
    }

    static int previewTop(Minecraft mc) {
        int corner=DisplayOptions.corner();
        if(corner>=2 || mc.player==null || !mc.player.isAlive() || mc.player.isCreative() || mc.player.isSpectator()
                || warning(ClientBody.vitals().orElse(null))==null) return 10;
        int offset=corner==1 && !mc.player.getActiveEffects().isEmpty()?52:0;
        return GAP+Math.round(HEIGHT*DisplayOptions.scale())+offset+4;
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (mc.options.hideGui || mc.screen != null || player == null || !player.isAlive()
                || player.isCreative() || player.isSpectator()) return;
        var alert = warning(ClientBody.vitals().orElse(null));
        if (alert == null) return;

        var g = event.getGuiGraphics();
        var title = Component.translatable(alert.title());
        var metric = Component.translatable("lastpulse.hud." + alert.detail());
        var value = alert.percent() + "%";
        int width = 32 + Math.max(mc.font.width(title), mc.font.width(metric) + 10 + mc.font.width("100%"));
        float scale = Math.min(DisplayOptions.scale(), (g.guiWidth() - GAP * 2f) / width);
        int corner = DisplayOptions.corner();
        boolean right = corner == 1 || corner == 2;
        boolean bottom = corner >= 2;
        int x = right ? g.guiWidth() - GAP - Math.round(width * scale) : GAP;
        int y = bottom ? g.guiHeight() - GAP - Math.round(HEIGHT * scale) : GAP;
        // Leave the bottom centre free for the hotbar and hearts at larger GUI scales.
        if (bottom && width * scale + GAP > g.guiWidth() / 2f - 94) y -= 56;
        if (right && !bottom && !player.getActiveEffects().isEmpty()) y += 52;
        g.pose().pushPose();
        try {
            g.pose().translate(x, y, 0);
            g.pose().scale(scale, scale, 1);
            g.fill(0, 0, width, HEIGHT, DisplayOptions.alpha() << 24 | 0x10251b);
            int accent = alert.accent();
            g.renderOutline(0,0,width,HEIGHT,0xff77837c);
            g.fill(0, 0, 2, HEIGHT, accent);
            g.fill(3,HEIGHT-2,3+(width-4)*Math.clamp(alert.percent(),0,100)/100,HEIGHT-1,accent);
            if (alert.title().equals("lastpulse.rhythm.arrest")) g.fill(6,14,20,15,accent);
            else pulse(g, accent);
            g.drawString(mc.font, title, 25, 4, accent);
            g.drawString(mc.font, metric, 25, 16, 0xffd0dedf);
            g.drawString(mc.font, value, width - 6 - mc.font.width(value), 16, 0xffffffff);
        } finally {
            g.pose().popPose();
        }
    }

    private static void pulse(GuiGraphics g, int color) {
        // Only the small trace moves. All signals remain readable with effects disabled.
        double phase = (Util.getMillis() % 1600) * (Math.PI * 2 / 1600);
        int peak = (int) Math.round(5 + DisplayOptions.intensity() * 2 * Math.sin(phase));
        g.fill(6, 14, 10, 15, 0xff73ffac);
        g.fill(10, 14 - peak, 12, 15, color);
        g.fill(12, 14, 14, 19, color);
        g.fill(14, 12, 16, 15, color);
        g.fill(16, 14, 20, 15, 0xff73ffac);
    }
}
