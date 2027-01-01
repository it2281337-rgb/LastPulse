package io.github.it2281337.lastpulse.client;

import static io.github.it2281337.lastpulse.client.ConsoleArt.*;

import io.github.it2281337.lastpulse.medicine.*;
import io.github.it2281337.lastpulse.network.MenuNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.Locale;

import static org.lwjgl.glfw.GLFW.*;

/** Local input and drawing only. The server owns every checkpoint and the final score. */
final class ChallengePanel {
    private static final int X=58, Y=96;
    private int missUntil;
    final long seed;
    private final Challenge board;
    private final Challenge.Kind kind;
    private final ItemStack item;
    private int x=128, y=48, step, hold, score=100, elapsed, ticks;
    private boolean mouse, space, left, right, up, down;

    ChallengePanel(long seed,int kind,int slot) {
        this.seed=seed;
        this.kind=Challenge.Kind.values()[kind];
        board=new Challenge(this.kind,seed);
        item=Minecraft.getInstance().player.getInventory().getItem(slot).copy();
    }

    void update(int step,int hold,int score,int elapsed) {
        if(score<this.score) missUntil=ticks+10;
        if(step>this.step || score<this.score) {
            var sound=step>this.step ? MedicalItems.STEP : MedicalItems.SLIP;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound.get(),1f,.55f));
        }
        this.step=step;
        this.hold=hold;
        this.score=score;
        this.elapsed=elapsed;
    }

    private boolean done() { return step>=board.steps(); }
    void tick() {
        ticks++;
        if(done()) return;
        x=Math.clamp(x+(right?4:0)-(left?4:0),0,255);
        y=Math.clamp(y+(down?4:0)-(up?4:0),0,95);
        MenuNetwork.input(seed,x,y,space||mouse);
    }
    void move(int px,int py) {
        if(mouse || inside(px,py)) {
            x=Math.clamp(128+Math.round((px-256)/zoom()),0,255);
            y=Math.clamp(48+Math.round((py-129)/zoom()),0,95);
        }
    }
    private boolean inside(int px,int py) {
        return Math.abs(px-256)<(kind==Challenge.Kind.WRAP?105:158) && Math.abs(py-129)<(kind==Challenge.Kind.WRAP?101:59);
    }
    void click(int px,int py,int button) {
        if(button!=0) return;
        if(px>=336 && px<414 && py>=266 && py<287) MenuNetwork.cancel();
        else if(inside(px,py)) {
            mouse=true;
            move(px,py);
        }
    }
    void release(int button) { if(button==0) mouse=false; }
    void key(int key,boolean pressed) {
        switch(key) {
            case GLFW_KEY_ESCAPE -> { if(pressed) MenuNetwork.cancel(); }
            case GLFW_KEY_LEFT -> left=pressed;
            case GLFW_KEY_RIGHT -> right=pressed;
            case GLFW_KEY_UP -> up=pressed;
            case GLFW_KEY_DOWN -> down=pressed;
            case GLFW_KEY_SPACE -> space=pressed;
        }
    }

    private static Component tr(String id,Object... args) {
        return Component.translatable("lastpulse.task."+id,args);
    }
    private static void line(GuiGraphics g,int x1,int y1,int x2,int y2,int color,boolean dotted) {
        int n=Math.max(Math.abs(x2-x1),Math.abs(y2-y1));
        for(int i=0;i<n;i++) {
            if(dotted && i%6>2) continue;
            int px=x1+(x2-x1)*i/n,py=y1+(y2-y1)*i/n;
            g.fill(px,py,px+2,py+2,color);
        }
    }

    private void surface(GuiGraphics g) {
        grid(g,X,Y,256,96);
        int tissue=0xff502d29, rim=0xff975043;
        switch(kind) {
            case CLEAN -> {
                for(int i=step;i<board.steps();i++) for(int j=i==step?hold*4:0;j<18;j++) {
                    int a=X+board.x(i)+(j*13%35)-17, b=Y+board.y(i)+(j*7%33)-16;
                    g.fill(a,b,a+3,b+3,rim);
                }
            }
            case SPLINT, FITTING -> {
                if(kind==Challenge.Kind.SPLINT) {
                    int h=Y+board.y(0);
                    g.fill(X+12,h-11,X+244,h+12,tissue);
                    for(int j:new int[]{-7,5}) g.fill(X+17,h+j,X+239,h+j+3,0xffdbaa62);
                }
                for(int i=0;i<board.steps();i++) {
                    int a=X+board.x(i), b=Y+board.y(i);
                    g.renderOutline(a-15,b-15,31,31,i<step?GREEN:EDGE);
                    g.fill(a-3,b-16,a+4,b-14,GOLD);
                }
            }
            case RESUSCITATION, AUTO -> instrument(g);
            case ALIGN -> {
                int a=X+board.x(2), b=X+(step==0?board.x(0):done()?board.x(2):Math.clamp(x,board.x(2),board.x(0)));
                g.fill(X+12,Y+42,a-12,Y+54,WHITE);
                g.renderOutline(a-9,Y+36,50,24,GREEN);
                g.fill(b-8,Y+38,b+9,Y+58,WHITE);
                g.fill(b,Y+43,b+39,Y+53,WHITE);
            }
            case EXTRACT, TRANSFER -> {
                int a=X+board.x(0);
                g.fill(X,Y+70,X+256,Y+96,tissue);
                g.fill(X,Y+68,X+256,Y+70,rim);
                int b=Y+(step==0?board.y(0):done()?board.y(2):Math.clamp(y,17,79));
                if(kind==Challenge.Kind.EXTRACT) {
                    for(int i=0;i<22;i++) g.fill(a-7+i/3,b+i,a+8-i/3,b+i,GOLD);
                } else {
                    g.renderOutline(a-7,b-24,15,28,WHITE);
                    g.fill(a-5,b-19+step*6,a+6,b+1,RED);
                    g.fill(a-11,b-24,a+12,b-22,WHITE);
                }
            }
            case AMPUTATION, SURGERY -> {
                for(int i=1;i<board.steps();i++) {
                    int a=X+board.x(i-1),b=Y+board.y(i-1),c=X+board.x(i),d=Y+board.y(i);
                    for(int j=-7;j<=7;j+=2) line(g,a,b+j,c,d+j,i<step?EDGE:j==-7?rim:tissue,false);
                }
            }
        }
        g.renderOutline(X-1,Y-1,258,98,ticks<missUntil?RED:EDGE);
    }

    private java.util.Optional<io.github.it2281337.lastpulse.physiology.Vitals> patientVitals() {
        return Minecraft.getInstance().screen instanceof MedicalScreen map ? map.vitalView() : ClientBody.vitals();
    }

    private void instrument(GuiGraphics g) {
        panel(g,X-2,Y-2,260,100);
        g.fill(X+6,Y+5,X+250,Y+33,0xff060b10);
        patientVitals().ifPresent(v->{
            trace(g,v,X+9,Y+7,139,net.minecraft.Util.getMillis());
            var f=Minecraft.getInstance().font;
            icon(g,1,X+154,Y+10,GREEN);
            g.drawString(f,""+Math.round(v.pulse()),X+168,Y+11,GREEN,false);
            g.drawString(f,Math.round(v.oxygen())+"% O2",X+198,Y+11,WHITE,false);
            g.drawString(f,Component.translatable("lastpulse.screen.bp").getString()+" "+Math.round(v.pressure()),X+168,Y+22,SUB,false);
        });
        if(kind==Challenge.Kind.RESUSCITATION) {
            for(int i=0;i<180;i+=6) {
                double a=i*Math.PI/180;
                line(g,X+56+(int)(26*Math.cos(a)),Y+70-(int)(26*Math.sin(a)),
                       X+56+(int)(30*Math.cos(a)),Y+70-(int)(30*Math.sin(a)),SUB,false);
            }
            int target=Math.min(step,2);
            int dx=board.x(target)-56,dy=board.y(target)-70;
            if(step<3 && (mouse || space) && Math.hypot(x-56,y-70)>3) {
                double length=Math.hypot(x-56,y-70);
                dx=(int)((x-56)*23/length);
                dy=(int)((y-70)*23/length);
            }
            line(g,X+56,Y+70,X+56+dx,Y+70+dy,WHITE,false);
            g.fill(X+52,Y+66,X+61,Y+75,GOLD);
            for(int i=0;i<6;i++) g.fill(X+102+i*6,Y+38,X+106+i*6,Y+42,
                    step>3 || step==3 && hold>i?GREEN:EDGE);
        } else {
            for(int i=0;i<2;i++) {
                int source=i*2;
                boolean docked=step>source+1;
                int dest=board.x(source+1);
                int a=X+(docked?dest:step==source+1?x:board.x(source));
                int b=Y+(step==source+1?y:board.y(source));
                g.renderOutline(X+dest-16,Y+42,33,35,docked?GREEN:SUB);
                line(g,X+128,Y+34,a,b-14,WHITE,false);
                g.fill(a-13,b-14,a+14,b+15,0xff788c93);
                g.fill(a-10,b-11,a+11,b+12,docked?0xff135c49:INK);
                for(int j=0;j<5;j++) g.fill(a-9+j*4,b+8,a-7+j*4,b+11,docked?GREEN:SUB);
            }
        }
        int first=kind==Challenge.Kind.AUTO?4:3;
        for(int i=first;i<board.steps();i++) {
            int a=X+board.x(i), b=Y+board.y(i);
            g.fill(a-18,b-17,a+19,b+18,i<step?0xff125344:INK);
            g.renderOutline(a-18,b-17,37,35,i==step?GOLD:SUB);
            if(i==3) {
                g.renderOutline(a-7,b-4,14,9,WHITE);
                g.fill(a+7,b-2,a+9,b+3,WHITE);
                g.fill(a-5,b-2,a-5+(i<step?10:hold*10/board.required()),b+3,GREEN);
            } else {
                line(g,a+3,b-8,a-5,b+1,GOLD,false);
                line(g,a-5,b+1,a+4,b-1,GOLD,false);
                line(g,a+4,b-1,a-3,b+8,GOLD,false);
            }
        }
    }

    private void targets(GuiGraphics g,float time) {
        int r=board.radius();
        for(int i=0;i<board.steps();i++) {
            int a=X+board.x(i),b=Y+board.y(i);
            int color=i==step?GOLD:i<step?GREEN:SUB;
            if(i>0 && (board.continuousAt(i) || kind==Challenge.Kind.FITTING || kind==Challenge.Kind.SURGERY))
                line(g,X+board.x(i-1),Y+board.y(i-1),a,b,i<step?GREEN:SUB,i>=step);
            switch(kind) {
                case CLEAN -> {
                    if(i>=step) for(int j=i==step?hold*3:0;j<14;j++) {
                        int u=a+j*13%25-12,v=b+j*7%25-12;
                        g.fill(u,v,u+3,v+3,0xffe6ad58);
                    }
                }
                case SPLINT -> {
                    g.fill(a-5,b-17,a+6,b+18,i<step?0xffcadad4:0xff70503a);
                    g.renderOutline(a-7,b-6,15,12,color);
                    g.fill(a-3,b-2,a+4,b+2,INK);
                }
                case FITTING -> {
                    g.renderOutline(a-10,b-10,21,21,color);
                    g.fill(a-6,b-6,a+7,b+7,INK);
                    int d=i<step?6:i==step?hold*6/board.required():0;
                    line(g,a-5+d,b-d,a+5-d,b+d,color,false);
                }
                case SURGERY -> {
                    line(g,a-5,b-8,a+5,b+8,color,false);
                    if(i<step) line(g,a-5,b+8,a+5,b-8,WHITE,false);
                }
                case AMPUTATION -> {
                    g.fill(a-2,b-5,a+3,b+6,i<step?INK:color);
                    if(i>0 && i<step) line(g,X+board.x(i-1),Y+board.y(i-1),a,b,INK,false);
                }
                case TRANSFER, EXTRACT -> {
                    g.fill(a+16,b,a+30,b+2,color);
                    for(int k=1;k<5 && i<2;k++) {
                        int v=b+(board.y(i+1)-board.y(i))*k/5;
                        g.fill(a+16,v,a+21,v+1,SUB);
                    }
                }
                case AUTO, ALIGN, RESUSCITATION -> {
                    if(i<step || kind==Challenge.Kind.RESUSCITATION && i<3)
                        g.fill(a-3,b-3,a+4,b+4,color);
                }
                default -> {}
            }
            if(i!=step) continue;
            int edge=r+1+Math.round(DisplayOptions.intensity()*(1+(float)Math.sin(time*.25)));
            for(int sx:new int[]{-1,1}) for(int sy:new int[]{-1,1}) {
                int u=a+sx*edge,v=b+sy*edge;
                line(g,u,v,u-sx*6,v,GOLD,false);
                line(g,u,v,u,v-sy*6,GOLD,false);
            }
            g.fill(a-r,b+r+4,a+r,b+r+6,INK);
            g.fill(a-r,b+r+4,a-r+hold*2*r/board.required(),b+r+6,GREEN);
        }
        if(done()) return;
        int a=X+x,b=Y+y;
        switch(kind) {
            case AMPUTATION -> {
                for(int i=0;i<8;i++) g.fill(a+i*3,b-i*2,a+3+i*3,b+3-i*2,WHITE);
                line(g,a+17,b-16,a+26,b-22,GOLD,false);
                g.renderOutline(a+23,b-28,14,10,GOLD);
            }
            case EXTRACT -> {
                int gap=mouse||space?2:6;
                for(int i:new int[]{-1,1}) line(g,a+gap*i,b,a+2*i,b-26,WHITE,false);
            }
            case SURGERY -> {
                line(g,a,b,a+18,b-18,WHITE,false);
                line(g,a+16,b-16,a+25,b-25,GOLD,false);
            }
            case CLEAN -> {
                g.fill(a-8,b-8,a+9,b+9,0xa0e7faff);
                g.renderOutline(a-8,b-8,17,17,WHITE);
            }
            default -> {}
        }
        g.renderOutline(a-3,b-3,7,7,INK);
        g.renderOutline(a-2,b-2,5,5,space||mouse?GREEN:WHITE);
    }

    private float zoom() { return kind==Challenge.Kind.WRAP?2.5f:1.2f; }

    private void loop(GuiGraphics g) {
        int cx=X+128,cy=Y+48;
        int previousX=0,previousY=0;
        for(int i=0;i<=120;i++) {
            double a=Math.atan2(board.y(0)-48,board.x(0)-128);
            int direction=(board.x(0)-128)*(board.y(1)-48)-(board.y(0)-48)*(board.x(1)-128);
            a+=Math.signum(direction)*i*Math.PI/60;
            int u=cx+(int)Math.round(32*Math.cos(a)), v=cy+(int)Math.round(32*Math.sin(a));
            int tint=i<=step*10?0xffe6eadf:0xff666764;
            g.fill(u-3,v-3,u+4,v+4,tint);
            if(i%10==0 && i>0 && step==i/10-1)line(g,previousX,previousY,u,v,GOLD,false);
            if(i%10==0){ previousX=u; previousY=v; }
        }
        int a=X+board.x(step),b=Y+board.y(step);
        if(!done()) {
            g.renderOutline(a-5,b-5,11,11,GOLD);
            int nx=X+board.x(step+1),ny=Y+board.y(step+1);
            g.fill(nx-1,ny-1,nx+2,ny+2,GOLD);
        }
        icon(g,1,cx-4,cy-4,RED);
        g.renderOutline(X+x-3,Y+y-3,7,7,WHITE);
    }

    private void glove(GuiGraphics g,int a,int b) {
        double pain=patientVitals().map(v->v.pain()).orElse(0.0);
        int tint=ticks<missUntil?RED:0xffe4e6dd-0x101*(int)Math.clamp(pain,0,100);
        int[] outline={-2,0,3,-3,9,0,12,8,18,3,23,4,26,13,31,9,36,13,38,28,34,41,59,114,17,114,9,53,-7,42,-17,24,-14,19,-9,21,0,28,-5,9,-2,0};
        for(int i=2;i<outline.length;i+=2)
            line(g,a+outline[i-2],b+outline[i-1],a+outline[i],b+outline[i+1],tint,false);
    }

    private void centered(GuiGraphics g,Font f,Component msg,int y,int tint) {
        g.drawString(f,msg,256-f.width(msg)/2,y,tint,false);
    }

    void render(GuiGraphics g,Font f,int mx,int my,float partial) {
        String id=kind.name().toLowerCase(Locale.ROOT);
        float time=ticks+partial;
        float progress=(step+(float)hold/board.required())/board.steps();
        g.pose().pushPose();
        g.pose().translate(0,0,355);
        g.fill(83,-44,429,298,0xe6000000);
        centered(g,f,tr(id),-23,GOLD);
        int hintY=-7;
        for(var part:f.split(tr(id+".hint"),330)) {
            g.drawString(f,part,256-f.width(part)/2,hintY,WHITE,false);
            hintY+=10;
        }
        if(ticks<missUntil) centered(g,f,tr("slip"),18,RED);
        else centered(g,f,done()?tr("finish"):tr("step",step+1,board.steps(),Math.max(0,400-elapsed+19)/20),18,SUB);
        g.pose().pushPose();
        g.pose().translate(256,129,0);
        g.pose().scale(zoom(),zoom(),1);
        g.pose().translate(-X-128,-Y-48,0);
        if(kind==Challenge.Kind.WRAP) loop(g);
        else {
            surface(g);
            targets(g,time);
        }
        g.pose().popPose();
        if(!done()) {
            g.enableScissor(0,0,512,242);
            g.pose().pushPose();
            g.pose().translate(Math.round(256+(x-128)*zoom()),Math.round(129+(y-48)*zoom()),0);
            float size=kind==Challenge.Kind.WRAP?1f:.67f;
            g.pose().scale(x>180?-size:size,size,1);
            glove(g,0,0);
            g.pose().popPose();
            g.disableScissor();
        }
        if(kind!=Challenge.Kind.WRAP) {
            g.pose().pushPose();
            g.pose().translate(113,181,0);
            g.pose().scale(.6f,.6f,1);
            CareAnimation.render(g,item,0,0,progress,mouse||space,DisplayOptions.intensity(),time);
            g.pose().popPose();
        }
        g.fill(96,242,414,289,0xe0000000);
        g.fill(99,242,413,245,EDGE);
        g.fill(99,242,99+(int)(314*progress),245,ticks<missUntil?RED:GREEN);
        var remedy=MedicalItems.remedy(item);
        int cost=Outcome.cost(remedy,score);
        int available=item.isDamageableItem()?item.getMaxDamage()-item.getDamageValue():item.getCount();
        g.drawString(f,tr("score",score,Outcome.duration(score)/20.0),100,251,score<40?RED:GREEN,false);
        Component resource=available<cost?tr("short"):tr(item.isDamageableItem()?"wear":"cost",cost,available);
        g.drawString(f,resource,412-f.width(resource),251,available<cost?RED:GOLD,false);
        g.drawString(f,tr("keys"),100,272,SUB,false);
        g.renderOutline(336,266,78,21,mx>=336 && mx<414 && my>=266 && my<287?GOLD:WHITE);
        var cancel=Component.translatable("lastpulse.screen.cancel");
        g.drawString(f,cancel,375-f.width(cancel)/2,272,WHITE,false);
        g.pose().popPose();
    }
}


