package io.github.it2281337.lastpulse.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import static org.lwjgl.glfw.GLFW.*;
import static io.github.it2281337.lastpulse.client.ConsoleArt.*;

/** Illustrated index. Pages are local, and never affect the player's inventory. */
final class FieldGuideScreen extends Screen {
    private static final String[] ICONS={"cloth","bandage","medical_bench","medical_bag","scanner","cot","laboratory"};
    private final ItemStack[] icons=new ItemStack[ICONS.length];
    private int page, left, top;

    FieldGuideScreen() {
        super(Component.translatable("item.lastpulse.field_guide"));
        for(int i=0;i<icons.length;i++)
            icons[i]=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("lastpulse",ICONS[i])));
    }

    @Override protected void init() {
        left=(width-302)/2;
        top=(height-190)/2;
    }

    private Component content() { return Component.translatable("lastpulse.guide."+(page+1), MedicalKey.OPEN.getTranslatedKeyMessage()); }
    @Override public Component getNarrationMessage() { return title.copy().append(" ").append(content()); }
    private void select(int next) {
        page=Math.floorMod(next,icons.length);
        minecraft.getNarrator().sayNow(getNarrationMessage());
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        g.fill(0,0,width,height,0xe5000604);
        panel(g,left,top,302,190);
        g.drawString(font,title,left+10,top+9,GREEN,false);
        g.drawString(font,(page+1)+" / "+icons.length,left+261,top+9,WHITE,false);
        int hit=tab(mx,my);
        for(int i=0;i<icons.length;i++) {
            int x=left+11+i*40;
            g.fill(x,top+24,x+39,top+49,INK);
            g.renderOutline(x,top+24,39,25,i==page?GREEN:i==hit?WHITE:EDGE);
            g.renderItem(icons[i],x+11,top+28);
        }
        g.fill(left+10,top+54,left+292,top+159,INK);
        int y=top+62;
        for(var line:font.split(content(),261)) {
            g.drawString(font,line,left+19,y,y==top+62?GREEN:WHITE,false);
            y+=11;
        }
        g.drawCenteredString(font,"<",left+21,top+168,GREEN);
        g.drawCenteredString(font,Component.translatable("lastpulse.screen.back"),left+151,top+168,WHITE);
        g.drawCenteredString(font,">",left+281,top+168,GREEN);
        if(hit>=0) g.renderTooltip(font,icons[hit],mx,my);
    }

    private int tab(double x,double y) {
        return x>=left+11 && x<left+291 && y>=top+24 && y<top+49 ? (int)(x-left-11)/40 : -1;
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if(button!=0) return false;
        int hit=tab(x,y);
        if(hit>=0) select(hit);
        else if(y>=top+161 && y<top+187 && x>=left && x<left+302) {
            if(x<left+45) select(page-1);
            else if(x>left+257) select(page+1);
            else onClose();
        } else return false;
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        if(dy!=0) select(page+(dy>0?-1:1));
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        switch(key) {
            case GLFW_KEY_LEFT, GLFW_KEY_PAGE_UP -> select(page-1);
            case GLFW_KEY_RIGHT, GLFW_KEY_PAGE_DOWN -> select(page+1);
            case GLFW_KEY_ENTER, GLFW_KEY_KP_ENTER -> onClose();
            default -> { return super.keyPressed(key,scan,mods); }
        }
        return true;
    }
}
