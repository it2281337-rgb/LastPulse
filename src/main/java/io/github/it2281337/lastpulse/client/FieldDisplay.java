package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.progression.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid="lastpulse",value=Dist.CLIENT)
public final class FieldDisplay {
    @SubscribeEvent public static void storage(net.neoforged.neoforge.client.event.ScreenEvent.Opening e) {
        if(e.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen screen
                && screen.getClass()==net.minecraft.client.gui.screens.inventory.ContainerScreen.class
                && screen.getTitle().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr
                && java.util.Set.of("block.lastpulse.cabinet","item.lastpulse.medical_bag","item.lastpulse.first_aid_kit").contains(tr.getKey()))
            e.setNewScreen(new FieldStorageScreen(screen.getMenu(),screen.getTitle()));
    }

    @SubscribeEvent public static void read(PlayerInteractEvent.RightClickItem e) {
        if(!e.getLevel().isClientSide || !e.getItemStack().is(FieldMedicine.GUIDE.get()))return;
        Minecraft.getInstance().setScreen(new FieldGuideScreen());
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    @SubscribeEvent public static void preview(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.screen!=null || mc.level==null || mc.player==null || mc.options.hideGui)return;
        Component title,hint;
        if(mc.hitResult instanceof BlockHitResult hit && mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof Station station) {
            title=station.getName();
            hint=Component.translatable("lastpulse.field."+station.key);
        } else if(mc.player.getMainHandItem().getItem() instanceof MedicalBag) {
            title=mc.player.getMainHandItem().getHoverName();
            hint=Component.translatable("lastpulse.field.bag");
        } else return;
        var g=event.getGuiGraphics();
        int w=Math.min(226,g.guiWidth()-20), x=(g.guiWidth()-w)/2;
        var lines=mc.font.split(hint,w-18);
        int top=WarningHud.previewTop(mc);
        ConsoleArt.panel(g,x,top,w,27+lines.size()*10);
        g.drawString(mc.font,title,x+9,top+6,ConsoleArt.GREEN,false);
        int y=top+20;
        for(var part:lines){g.drawString(mc.font,part,x+9,y,ConsoleArt.WHITE,false);y+=10;}
        int dx=DisplayOptions.intensity()==0?0:(int)(mc.level.getGameTime()%(w-14));
        g.fill(x+2+dx,y+2,x+10+dx,y+3,ConsoleArt.GREEN);
    }
}
