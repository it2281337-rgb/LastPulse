package io.github.it2281337.lastpulse.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;

final class FieldStorageScreen extends ContainerScreen {
    FieldStorageScreen(ChestMenu menu,Component title) {
        super(menu,Minecraft.getInstance().player.getInventory(),title);
    }

    @Override protected void renderBg(GuiGraphics g,float partial,int x,int y) {
        ConsoleArt.panel(g,leftPos,topPos,imageWidth,imageHeight);
        for(var slot:menu.slots) {
            int a=leftPos+slot.x,b=topPos+slot.y;
            g.fill(a-1,b-1,a+16,b+16,ConsoleArt.INK);
            if(slot.index<menu.getRowCount()*9) g.fill(a,b+16,a+16,b+17,slot.hasItem()?ConsoleArt.GREEN:ConsoleArt.EDGE);
        }
        ConsoleArt.icon(g,1,leftPos+imageWidth-18,topPos+5,ConsoleArt.GREEN);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        int capacity=menu.getRowCount()*9;
        int occupied=0;
        for(int i=0;i<capacity;i++) if(menu.getSlot(i).hasItem()) occupied++;
        var count=occupied+"/"+capacity;
        g.drawString(font,font.plainSubstrByWidth(title.getString(),119),8,6,ConsoleArt.GREEN,false);
        g.drawString(font,count,imageWidth-22-font.width(count),6,ConsoleArt.WHITE,false);
        g.fill(8,15,imageWidth-8,16,ConsoleArt.EDGE);
        g.fill(8,15,8+(imageWidth-16)*occupied/capacity,16,ConsoleArt.GREEN);
        g.drawString(font,playerInventoryTitle,8,inventoryLabelY,ConsoleArt.SUB,false);
    }
}
