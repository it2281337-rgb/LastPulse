package io.github.it2281337.lastpulse.client;

import static io.github.it2281337.lastpulse.client.ConsoleArt.*;

import io.github.it2281337.lastpulse.anatomy.*;
import io.github.it2281337.lastpulse.medicine.*;
import io.github.it2281337.lastpulse.config.ServerConfig;
import io.github.it2281337.lastpulse.pharmacology.*;
import io.github.it2281337.lastpulse.network.MenuNetwork;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.github.it2281337.lastpulse.integration.LegendarySurvival;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import io.github.it2281337.lastpulse.damage.PlayerDamage;

import static org.lwjgl.glfw.GLFW.*;

public final class MedicalScreen extends Screen {
    private enum Layer { MAP, CARDS, WHEEL, MONITOR, SETTINGS }
    private Layer layer = Layer.MAP;
    private static final int PAGE = SupplyRing.SIZE;
    private boolean protection;
    private int confirmSlot, confirmTicks;
    private ItemStack confirmItem = ItemStack.EMPTY;
    private boolean first = true, moved, confirming, enterDown;
    private final List<Integer> supplies = new ArrayList<>();
    private ZoneId zone = ZoneId.CHEST;
    private int index, scroll, rows, option, mx, my, downX, downY;
    private int dragSlot = -1;
    private ItemStack drag = ItemStack.EMPTY;
    private Component hover;
    private LegendarySurvival.Reading survival;
    private ItemStack tooltip;
    private String feedback;
    private int feedbackTicks;

    private static final int PHOSPHOR=0xff4ce991;
    private int deskX,deskY;
    private float deskScale;
    private static final net.minecraft.world.entity.EquipmentSlot[] GEAR={
        net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.MAINHAND,
        net.minecraft.world.entity.EquipmentSlot.OFFHAND,net.minecraft.world.entity.EquipmentSlot.CHEST,
        net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET};
    private static final int[] GX={370,264,476,335,370,405},GY={51,100,100,300,300,300};
    private final List<ZoneId> findings=new ArrayList<>();

    private void readout(GuiGraphics g,int x,int y,int w,String name,double value,boolean inverse) {
        int n=(int)Math.round(value);
        int color=(inverse?100-n:n)<25?RED:PHOSPHOR;
        text(g,tr(name),x,y,w-24,color);
        text(g,n,x+w-font.width(""+n),y,22,color);
        g.renderOutline(x,y+10,w,6,color);
        g.fill(x+2,y+12,x+2+Math.round((w-4)*Math.clamp(n,0,100)/100f),y+14,color);
    }

    private void middle(GuiGraphics g,Component s,int center,int y,int max,int tint) {
        text(g,s,center-Math.min(max,font.width(s))/2,y,max,tint);
    }

    private boolean modalLayer() { return layer!=Layer.MAP || ClientBody.panel()!=null; }

    private void dashboard(GuiGraphics g,BodyState body,Vitals v,int ax,int ay) {
        var p=target==null?minecraft.player:target;
        var t=body.zones().get(zone);
        int l=46,r=579;
        panel(g,l,7,145,25);
        text(g,p.getName(),52,11,132,PHOSPHOR);
        text(g,"LAST PULSE / #"+p.getId(),52,21,132,PHOSPHOR);
        panel(g,l,30,145,187);
        middle(g,tr("title"),118,35,131,PHOSPHOR);
        icon(g,0,54,49,PHOSPHOR);
        readout(g,67,46,116,"brain",v.brain(),false);
        readout(g,54,67,61,"blood",v.blood(),false);
        readout(g,122,67,61,"pain",v.pain(),true);
        text(g,tr("loss"),54,87,75,PHOSPHOR);
        text(g,String.format(Locale.ROOT,"%.2f",v.external()+v.internal()),144,87,39,v.external()+v.internal()>0?RED:PHOSPHOR);
        readout(g,54,99,129,"mind",v.consciousness(),false);
        readout(g,54,119,61,"bp",v.pressure(),false);
        readout(g,122,119,61,"o2",v.oxygen(),false);
        if(survival!=null && survival.thirstActive())text(g,tr("hydration",survival.state().hydration()),54,140,68,PHOSPHOR);
        else if(target!=null) text(g,tr("patient"),54,140,68,PHOSPHOR);
        else text(g,tr("food",p.getFoodData().getFoodLevel()*5),54,140,68,PHOSPHOR);
        if(survival!=null && survival.temperatureActive())
            text(g,tr("thermal."+survival.state().thermal().name().toLowerCase(Locale.ROOT)),123,140,60,PHOSPHOR);
        else text(g,Component.literal("T "+conditionView().map(Condition::temperature).orElse(0)),123,140,60,PHOSPHOR);
        icon(g,2,54,155,PHOSPHOR);
        text(g,tr("respiration"),68,155,79,PHOSPHOR);
        text(g,Math.round(v.respiration()),160,155,25,PHOSPHOR);
        icon(g,1,54,169,PHOSPHOR);
        text(g,Math.round(v.pulse())+" | "+Math.round(v.pressure())+" | "+Math.round(v.oxygen())+"% O2",68,169,115,PHOSPHOR);
        trace(g,v,54,181,129,net.minecraft.Util.getMillis());
        text(g,Component.translatable("lastpulse.rhythm."+v.rhythm().name().toLowerCase(Locale.ROOT)),
                54,204,129,v.rhythm()==Vitals.Rhythm.REGULAR?PHOSPHOR:RED);
        panel(g,l,214,145,76);
        middle(g,label(zone),118,220,130,PHOSPHOR);
        readout(g,54,232,128,"muscle",t.muscle(),false);
        readout(g,54,251,128,"skin",t.skin(),false);
        text(g,tr("function"),54,272,74,PHOSPHOR);
        text(g,t.functionality(),129,272,21,PHOSPHOR);
        for(int i=0;i<Math.min(3,t.wounds().size());i++) {
            var injury=InjuryType.byId(t.wounds().get(i).type()).orElse(null);
            if(injury!=null) InjuryIcon.draw(g,injury,151+i*10,272,RED);
        }
        panel(g,190,222,28,61);
        g.fill(195,237,212,242,PHOSPHOR);
        g.fill(201,231,206,248,PHOSPHOR);
        g.renderOutline(199,260,11,14,PHOSPHOR);
        g.renderOutline(195,259,5,6,PHOSPHOR);
        g.renderOutline(209,259,5,6,PHOSPHOR);
        panel(g,r,5,144,78);
        readout(g,587,12,128,"arms",pair(body,ZoneId.LEFT_HAND,ZoneId.RIGHT_HAND),false);
        readout(g,587,35,128,"legs",pair(body,ZoneId.LEFT_FOOT,ZoneId.RIGHT_FOOT),false);
        readout(g,587,58,128,"supply",t.bloodSupply(),false);
        panel(g,587,81,128,24);
        text(g,tr("armor",p.getArmorValue()),594,85,110,PHOSPHOR);
        long seconds=p.level().getDayTime()/20;
        text(g,String.format(Locale.ROOT,"%02d:%02d:%02d | %s",seconds/3600,seconds/60%60,seconds%60,p.level().dimension().location().getPath()),594,95,115,PHOSPHOR);

        var hit=BodyDiagram.pick(ax,ay);
        var covered=java.util.EnumSet.noneOf(ZoneId.class);
        if(protection) {
            for(var id:ZoneId.values()) if(PlayerDamage.covered(p,PlayerDamage.slot(id))) covered.add(id);
            g.renderOutline(193,254,22,25,PHOSPHOR);
            var focus=hit==null?zone:hit;
            var armor=p.getItemBySlot(PlayerDamage.slot(focus));
            var part=body.zones().get(focus);
            boolean absent=Limbs.lost(part) && Limbs.tier(part)==0;
            panel(g,245,4,278,33);
            middle(g,tr("protection"),384,10,260,PHOSPHOR);
            var info=absent?tr("missingPart"):covered.contains(focus)?armor.getHoverName():tr("exposed");
            middle(g,label(focus).copy().append(" / ").append(info),384,22,262,
                    !absent && covered.contains(focus)?PHOSPHOR:GOLD);
        }
        BodyDiagram.render(g,body,zone,hit,protection?covered:null);
        for(int i=0;i<GEAR.length;i++) {
            int a=GX[i],b=GY[i];
            var gear=p.getItemBySlot(GEAR[i]);
            boolean hot=inside(ax,ay,a,b,28,28);
            g.renderOutline(a,b,28,28,hot?WHITE:0xff585957);
            if(gear.isEmpty()) {
                var sym=Component.translatable("lastpulse.screen.gear"+i);
                glyph(g,i,a+5,b+7,hot?WHITE:0xff484c4a);
                if(hot) hover=sym;
            } else {
                g.renderItem(gear,a+6,b+6);
                g.renderItemDecorations(font,gear,a+6,b+6);
                if(hot) tooltip=gear;
            }
        }
        if(hit!=null && ClientBody.panel()==null) middle(g,label(hit),384,39,180,PHOSPHOR);
        if(inside(ax,ay,46,30,145,184)) hover=tr("monitor");
        if(inside(ax,ay,54,49,10,10)) hover=label(ZoneId.HEAD);
        if(inside(ax,ay,54,155,10,24)) hover=label(ZoneId.CHEST);
        if(inside(ax,ay,46,214,172,76)) hover=tr("findings");
        if(inside(ax,ay,54,85,129,12)) hover=tr("lossHint",String.format(Locale.ROOT,"%.2f",v.external()),
                String.format(Locale.ROOT,"%.2f",v.internal()));
        if(inside(ax,ay,54,182,129,22)) hover=tr("trace");
        if(survival!=null && inside(ax,ay,54,139,129,11)) hover=tr("environmentHint");
        if(inside(ax,ay,579,5,144,100)) hover=tr("statsHint");
        if(inside(ax,ay,190,252,28,31)||inside(ax,ay,587,81,128,24)) hover=tr("protection");
        var phase=Component.translatable(WarningHud.phaseKey(v));
        if(!modalLayer()) {
            if(!protection) middle(g,feedbackTicks>0?tr(feedback):phase,384,26,303,v.phase()==Vitals.Phase.STABLE?GOLD:RED);
            if(!supplies.isEmpty()) {
                var held=stack(supplies.get(index));
                middle(g,held.getHoverName(),384,336,200,usable(t,zone,held)?GREEN:SUB);
            }
             middle(g,tr("deskKeys"),384,377,408,SUB);
        }

        findings.clear();
        for(var id:ZoneId.values())if(!body.zones().get(id).wounds().isEmpty()) findings.add(id);
        g.renderOutline(40,350,34,34,WHITE);
        g.pose().pushPose();g.pose().translate(48,358,0);g.pose().scale(2,2,1);icon(g,1,0,0,WHITE);g.pose().popPose();
        for(int i=0;i<findings.size();i++) {
            var id=findings.get(i);
            var wound=body.zones().get(id).wounds().getFirst();
            int a=89+i*25;
            for(int j=-11;j<=11;j++){
                int w=(int)Math.sqrt(121-j*j);
                g.fill(a-w,361+j,a+w+1,362+j,WHITE);
                if(w>2)g.fill(a-w+2,361+j,a+w-1,362+j,zone==id?0xff963f39:0xff382021);
            }
            var injury=InjuryType.byId(wound.type()).orElse(null);
            if(injury!=null) InjuryIcon.draw(g,injury,a-4,357,WHITE);
            if(inside(ax,ay,a-11,350,23,23)) hover=label(id).copy().append(" / ").append(Component.translatable("injury."+wound.type().replace(':','.')));
        }
        if(ClientBody.panel()!=null) return;
        String[] shortcuts={"R","V","O"};
        for(int i=0;i<3;i++) {
            int y=267+32*i;
            g.renderOutline(698,y,30,29,WHITE);
            glyph(g,6+i,704,y+3,WHITE);
            middle(g,Component.literal(shortcuts[i]),713,y+19,26,WHITE);
            if(inside(ax,ay,698,y,30,29)) hover=tr(i==0?"wheel":i==1?"monitor":"hud");
        }
        g.renderOutline(666,365,62,18,WHITE);
        middle(g,Component.literal(DisplayOptions.interactive()?"M  >>>":"M  >"),697,370,55,WHITE);
        if(inside(ax,ay,666,365,62,18)) hover=tr("modeHint");
    }

    private void injuryCards(GuiGraphics g,BodyState body,int a,int b) {
        g.pose().pushPose();
        panel(g,199,55,370,278);
        
        middle(g,tr("findings"),384,64,320,WHITE);
        if(findings.isEmpty()) middle(g,tr("clear"),384,178,320,GREEN);
        for(int i=0;i<findings.size();i++) {
            int x=204+(i%4)*90,y=81+(i/4)*61;
            var id=findings.get(i);
            var tissue=body.zones().get(id);
            var w=tissue.wounds().getFirst();
            boolean hot=inside(a,b,x,y,87,58);
            g.fill(x,y,x+87,y+58,hot?EDGE:0xff14201c);
            middle(g,label(id),x+43,y+5,82,WHITE);
            var injury=InjuryType.byId(w.type()).orElse(null);
            if(injury!=null) {
                g.pose().pushPose();g.pose().translate(x+6,y+20,0);g.pose().scale(2,2,1);
                InjuryIcon.draw(g,injury,0,0,RED);g.pose().popPose();
            }
            text(g,w.severity()+"%",x+32,y+23,48,GOLD);
            var supply=Arrays.stream(Remedy.values()).filter(r->applicable(r,id,tissue)).findFirst();
            text(g,supply.map(r->treatment(r.type())).orElse(tr("none")),x+4,y+43,80,GREEN);
            if(hot) hover=Component.translatableWithFallback("injury."+w.type().replace(':','.'),w.type());
        }
        g.pose().popPose();
    }

    private static int pair(BodyState b,ZoneId a,ZoneId c) {
        return (b.zones().get(a).functionality()+b.zones().get(c).functionality())/2;
    }
    private static boolean inside(int x,int y,int a,int b,int w,int h) {
        return x>=a && x<a+w && y>=b && y<b+h;
    }

    private final net.minecraft.world.entity.player.Player target;
    private io.github.it2281337.lastpulse.physiology.PatientState exam;
    private boolean denied;

    public MedicalScreen() { this(null); }
    MedicalScreen(net.minecraft.world.entity.player.Player target) {
        super(tr("title"));
        this.target=target;
    }
    void invalidateExam() { if(target!=null) { denied=true; exam=null; } }
    void receive(int id,BodyState body,Vitals v,Condition condition) {
        if(target!=null && target.getId()==id && !denied)
            exam=new io.github.it2281337.lastpulse.physiology.PatientState(body,v,condition);
    }
    private java.util.Optional<BodyState> bodyView() {
        return target==null?ClientBody.current():java.util.Optional.ofNullable(exam).map(e->e.body());
    }
    java.util.Optional<Vitals> vitalView() {
        return target==null?ClientBody.vitals():java.util.Optional.ofNullable(exam).map(e->e.vitals());
    }
    private java.util.Optional<Condition> conditionView() {
        return target==null?ClientBody.condition():java.util.Optional.ofNullable(exam).map(e->e.condition());
    }
    private static Component tr(String id, Object... args) {
        return Component.translatable("lastpulse.screen." + id, args);
    }
    private static Component label(ZoneId id) { return Component.translatable("lastpulse.zone." + id.id()); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void added() { MenuNetwork.open(target==null?0:target.getId()); }
    @Override public void removed() {
        if (minecraft.getConnection() != null) MenuNetwork.close();
        ClientBody.menuStatus(0, 0);
    }
    @Override protected void init() {
        deskScale=Math.min(width/768f,height/388f);
        deskX=Math.round((width-768*deskScale)/2);
        deskY=Math.round((height-388*deskScale)/2);
        refresh();
    }
    private int x(double px) { return Mth.floor((px-deskX)/deskScale); }
    private int y(double py) { return Mth.floor((py-deskY)/deskScale); }
    @Override public void tick() {
        if(confirming && --confirmTicks<=0) confirming=false;
        if (minecraft.player == null || !minecraft.player.isAlive()) { onClose(); return; }
        if(denied || target!=null && (target.isRemoved() || !target.isAlive())) { onClose(); return; }
        survival = target!=null?null:LegendarySurvival.inspect(minecraft.player).orElse(null);
        if (feedbackTicks > 0) feedbackTicks--;
        if (ClientBody.panel() != null) {
            stopDrag();
            layer=Layer.MAP;
            ClientBody.panel().tick();
        }
        refresh();
    }
    private void refresh() {
        supplies.clear();
        if (minecraft.player == null) return;
        for (int i = 0; i < 36; i++) if (MedicalItems.supplyId(stack(i)) != null) supplies.add(i);
        index = Math.clamp(index, 0, Math.max(0, supplies.size() - 1));
        if(confirming && (supplies.isEmpty() || supplies.get(index)!=confirmSlot
                || !ItemStack.matches(chosen(),confirmItem))) confirming=false;
    }
    private ItemStack stack(int slot) { return minecraft.player.getInventory().getItem(slot); }
    private boolean over(int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
    private void text(GuiGraphics g, Object value, int x, int y, int max, int tint) {
        String s = value instanceof Component c ? c.getString() : value.toString();
        if (font.width(s) > max) {
            if (over(x, y, max, 10)) hover = Component.literal(s);
            s = font.plainSubstrByWidth(s, max - font.width("…")) + "…";
        }
        g.drawString(font, s, x, y, tint, false);
    }
    private void button(GuiGraphics g, int x, int y, int w, int h, Component c, boolean enabled, boolean accent) {
        boolean hot = over(x,y,w,h);
        int color = !enabled ? 0xff202d27 : accent ? hot ? 0xffb7ffca : GREEN : hot ? 0xff416e52 : EDGE;
        g.fill(x,y,x+w,y+h,color);
        g.fill(x,y,x+w,y+1,hot && enabled ? WHITE : 0x448ecc9e);
        g.fill(x,y+h-1,x+w,y+h,0x77030605);
        if(hot && enabled) g.fill(x,y+2,x+2,y+h-2,accent ? INK : GREEN);
        text(g,c,x+Math.max(3,(w-font.width(c))/2),y+(h-8)/2,w-5,!enabled ? 0xff8699a2 : accent ? INK : WHITE);
    }
    private void choose(ZoneId id) {
        confirming=false;
        zone = id;
        scroll = 0;
        feedbackTicks = 0;
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (minecraft.player == null) return;
        mx=x(mouseX); my=y(mouseY);
        hover=null; tooltip=null;
        g.fill(0,0,width,height,0xfa000000);
        if(bodyView().isEmpty() || vitalView().isEmpty()) {
            g.drawCenteredString(font,tr("locked"),width/2,height/2,PHOSPHOR);
            return;
        }
        var patient=bodyView().orElseThrow();
        if(first) {
            for(var id:ZoneId.values()) if(!patient.zones().get(id).wounds().isEmpty()) { zone=id; break; }
            first=false;
        }
        g.pose().pushPose();
        g.pose().translate(deskX,deskY,0);
        g.pose().scale(deskScale,deskScale,1);
        boolean modal=modalLayer();
        dashboard(g,patient,vitalView().orElseThrow(),modal?-1:mx,modal?-1:my);
        if(ClientBody.panel()==null) details(g,patient.zones().get(zone));
        if(modal) {
            hover=null;
            tooltip=null;
            g.pose().translate(0,0,300);
            if(ClientBody.panel()!=null) {
                g.pose().translate(128,44,0);
                ClientBody.panel().render(g,font,mx-128,my-44,partial);
            } else {
                g.fill(0,0,768,388,0x99000000);
                switch(layer) {
                    case CARDS -> injuryCards(g,patient,mx,my);
                    case WHEEL -> wheel(g);
                    case SETTINGS -> options(g);
                    case MONITOR -> conditionView().ifPresent(c->monitor(g,c));
                }
                button(g,365,356,38,16,Component.literal("Esc"),true,false);
            }
        } else if(moved && !drag.isEmpty()) {
            g.pose().translate(0,0,300);
            g.renderItem(drag,mx-8,my-8);
            tooltip=null;
            hover=null;
        }
        g.pose().popPose();
        if(tooltip!=null) g.renderTooltip(font,tooltip,mouseX,mouseY);
        else if(hover!=null) g.renderTooltip(font,font.split(hover,Math.min(220,width-24)),mouseX,mouseY);
    }

    private static String interaction(Condition c) {
        if (c.get(Substance.SOMNIL).level()>0) {
            if (c.get(Substance.IMPULS).level()>0) return "conflict";
            if (c.get(Substance.VELIN).level()>0) return "drowsy";
        }
        return null;
    }

    private void monitor(GuiGraphics g, Condition c) {
        panel(g,187,35,394,313);
        middle(g,tr("monitor"),384,44,310,PHOSPHOR);
        int tox=c.toxicity(ServerConfig.rules());
        int[] values={c.grime(),c.systemic(),c.temperature(),tox};
        String[] keys={"grime","systemic","heat","toxicity"};
        for(int i=0;i<4;i++) readout(g,197+95*i,60,89,keys[i],values[i],true);
        String[] fields={"level","power","time","tolerance","withdrawal"};
        var selected=MedicalItems.product(chosen());
        int y=84;
        for(var s:Substance.values()) {
            var e=c.get(s);
            boolean hot=selected!=null && selected.substance==s;
            g.fill(196,y,572,y+30,hot || over(196,y,376,30)?EDGE:0xff101e19);
            String key="item.lastpulse."+s.id();
            text(g,Component.translatable(key),201,y+5,84,e.level()>0?PHOSPHOR:WHITE);
            if(over(196,y,90,30)) hover=Component.translatable(key+".hint");
            g.fill(201,y+20,201+Math.clamp(e.level(),0,100)*80/100,y+23,PHOSPHOR);
            int[] row={e.level(),c.strength(s),s.duration(e.level()),e.tolerance(),e.withdrawal()};
            for(int i=0;i<row.length;i++) {
                int x=315+57*i;
                middle(g,tr(fields[i]),x,y+4,55,SUB);
                middle(g,Component.literal(row[i]==0?"–":""+row[i]),x,y+17,42,row[i]==0?SUB:i>=3?GOLD:GREEN);
            }
            y+=34;
        }
        String warning=interaction(c);
        middle(g,warning!=null?tr(warning):tox>0?tr("toxic"):c.withdrawal()>0?tr("rebound"):tr("units"),
                384,329,318,warning!=null||tox>0?RED:c.withdrawal()>0?GOLD:SUB);
    }

    private record Row(Component label,int value,int color) {}
    private Component treatment(String type) {
        return Component.translatableWithFallback("item."+type.replace(':','.'),type);
    }
    private void details(GuiGraphics g, TissueState t) {
        panel(g,523,111,200,146);
        button(g,529,117,16,16,Component.literal("<"),true,false);
        button(g,701,117,16,16,Component.literal(">"),true,false);
        middle(g,label(zone),623,121,146,PHOSPHOR);
        readout(g,531,138,88,"bone",t.bone(),false);
        readout(g,627,138,88,"pain",t.pain(),true);
        List<Row> lines=new ArrayList<>();
        t.wounds().forEach(w -> lines.add(new Row(Component.translatableWithFallback(
                "injury."+w.type().replace(':','.'),w.type()),w.severity(),w.severity()>=60 ? RED : GOLD)));
        t.foreignBodies().forEach(f -> lines.add(new Row(tr("fragment"),f.size(),GOLD)));
        t.dressings().forEach(d -> lines.add(new Row(treatment(d.type()),d.integrity(),GREEN)));
        t.splints().forEach(s -> lines.add(new Row(treatment(s.type()),s.integrity(),GREEN)));
        if(t.pain()>0) lines.add(new Row(tr("pain"),t.pain(),GOLD));
        if(t.infection()>0) lines.add(new Row(tr("infection"),t.infection(),RED));
        if(t.contamination()>0) lines.add(new Row(tr("dirt"),t.contamination(),GOLD));
        rows=lines.size();
        scroll=Math.clamp(scroll,0,Math.max(0,rows-4));
        g.fill(531,159,715,160,EDGE);
        text(g,tr("findings"),531,166,135,SUB);
        if(rows>4) text(g,(scroll+1)+"-"+(scroll+4)+"/"+rows,668,166,50,SUB);
        if(rows==0) text(g,tr("clear"),531,184,182,GREEN);
        for(int i=0;i<4 && scroll+i<rows;i++){
            Row r=lines.get(scroll+i);
            int y=180+i*12;
            int row = scroll+i;
            InjuryType injury = row < t.wounds().size() ? InjuryType.byId(t.wounds().get(row).type()).orElse(null) : null;
            if (over(529,y-1,186,11)) g.fill(528,y-2,717,y+10,EDGE);
            if (injury != null) {
                InjuryIcon.draw(g, injury, 531, y, r.color);
                if (over(529,y-1,186,11)) {
                    hover = tr("diagnosis",r.label,r.value).copy()
                            .append("\n").append(Component.translatable("injury."+injury.id().replace(':','.')+".hint"));
                }
            } else g.fill(531,y+2,535,y+6,r.color);
            text(g,r.label,543,y,141,WHITE);
            text(g,r.value,712-font.width(""+r.value),y,20,r.color);
        }
        var allowed = new ArrayList<String>();
        for(var remedy:Remedy.values()) if(applicable(remedy,zone,t))
            allowed.add(treatment(remedy.type()).getString());
        if (!Care.remove(zone,t).equals(t)) allowed.add(0,tr("remove").getString());
        String hint=allowed.isEmpty() ? tr("none").getString() : String.join(", ",allowed);
        text(g,hint,531,234,182,allowed.isEmpty()?SUB:GREEN);
        controls(g,t);
    }

    private boolean ready() { return ClientBody.menuToken()>0 && ClientBody.remaining()==0
            && bodyView().isPresent() && !minecraft.player.isCreative() && !minecraft.player.isSpectator()
            && !io.github.it2281337.lastpulse.network.Posture.blocked(minecraft.player)
            && ClientBody.vitals().map(Vitals::motorControl).orElse(false); }
    private boolean usable(TissueState t, ZoneId id, ItemStack item) {
        var product=MedicalItems.product(item);
        if(product!=null) {
            var body=bodyView().orElseThrow();
            return conditionView().map(c -> product.apply(body,c,ServerConfig.rules()).changed(body,c)).orElse(false);
        }
        Remedy r=MedicalItems.remedy(item);
        return r!=null && applicable(r,id,t);
    }
    private boolean applicable(Remedy remedy, ZoneId id, TissueState tissue) {
        if (!remedy.isAdvanced()) return !Care.apply(remedy,id,tissue).equals(tissue);
        if (vitalView().isEmpty() || conditionView().isEmpty()) return false;
        var patient = new io.github.it2281337.lastpulse.physiology.PatientState(bodyView().orElseThrow(),
                vitalView().orElseThrow(), conditionView().orElseThrow());
        return !Surgery.apply(patient,id,remedy,ServerConfig.AMPUTATIONS.get(),target!=null).equals(patient);
    }

    private ItemStack chosen() { return supplies.isEmpty()?ItemStack.EMPTY:stack(supplies.get(index)); }
    private void controls(GuiGraphics g,TissueState t) {
        panel(g,523,261,168,99);
        var chosen=chosen();
        boolean valid=usable(t,zone,chosen);
        boolean active=ClientBody.remaining()>0;
        boolean removable=!Care.remove(zone,t).equals(t);
        Component status=active ? tr("progress") : !ready() ? tr("locked") : removable && !valid ? tr("covered") :
                valid ? tr("suitable") : chosen.isEmpty() ? tr("empty") : tr("mismatch");
        if(feedbackTicks>0 && !active) status=tr(feedback);
        int tint=valid||active?GREEN:SUB;
        var product=MedicalItems.product(chosen);
        if(valid && !active && ready() && product!=null && product.substance!=null) {
            var rules=ServerConfig.rules();
            var next=conditionView().orElseThrow().dose(product.substance,rules);
            String warning=interaction(next);
            int risk=next.toxicity(rules);
            if(warning!=null || risk>0) {
                status=tr(warning==null?"risk":warning+"Risk",risk);
                tint=RED;
            }
        }
        if (valid && MedicalItems.remedy(chosen)==Remedy.SURGICAL_KIT && !Limbs.group(zone).isEmpty()) {
            status=tr(confirming?"confirmLoss":"amputation");
            tint=RED;
        }
        g.renderOutline(531,269,24,24,PHOSPHOR);
        if(!chosen.isEmpty()) {
            g.renderItem(chosen,535,273);
            g.renderItemDecorations(font,chosen,535,273);
            if(over(531,269,24,24)) tooltip=chosen;
        }
        text(g,chosen.isEmpty()?tr("wheel"):chosen.getHoverName(),560,271,122,WHITE);
        text(g,"R  /  TAB   "+(supplies.isEmpty()?0:index+1)+" / "+supplies.size(),560,283,122,PHOSPHOR);
        text(g,status,531,298,152,tint);
        if(active) g.fill(531,310,531+Math.clamp(40-ClientBody.remaining(),0,40)*152/40,313,GREEN);
        button(g,531,317,86,20,tr(active?"cancel":confirming?"confirmAction":"apply"),active||ready()&&valid,true);
        button(g,621,317,62,20,tr("remove"),ready()&&removable,false);
        middle(g,tr(DisplayOptions.interactive()?"taskMode":"quickMode"),607,342,153,PHOSPHOR);
    }

    private void wheel(GuiGraphics g) {
        int base=index/PAGE*PAGE;
        int hit=SupplyRing.pick(mx,my,base,supplies.size());
        for(int i=0;i<PAGE;i++) {
            int x=SupplyRing.x(i), y=SupplyRing.y(i);
            panel(g,x-20,y-20,40,40);
            if(base+i>=supplies.size()) continue;
            var item=stack(supplies.get(base+i));
            if(hit==base+i || index==base+i) g.renderOutline(x-19,y-19,38,38,hit==base+i?WHITE:PHOSPHOR);
            g.pose().pushPose();
            g.pose().translate(x-12,y-12,0);
            g.pose().scale(1.5f,1.5f,1);
            g.renderItem(item,0,0);
            g.renderItemDecorations(font,item,0,0);
            g.pose().popPose();
            if(hit==base+i) tooltip=item;
        }
        panel(g,285,150,198,84);
        middle(g,tr("wheel"),384,159,180,PHOSPHOR);
        var item=hit<0?chosen():stack(supplies.get(hit));
        middle(g,item.isEmpty()?tr("empty"):item.getHoverName(),384,178,180,WHITE);
        middle(g,label(zone),384,192,180,SUB);
        button(g,298,208,22,17,Component.literal("<"),base>0,false);
        button(g,448,208,22,17,Component.literal(">"),base+PAGE<supplies.size(),false);
        middle(g,Component.literal((supplies.isEmpty()?0:index+1)+" / "+supplies.size()),384,212,100,PHOSPHOR);
        middle(g,tr("wheelKeys"),384,338,326,WHITE);
    }

    private void options(GuiGraphics g) {
        panel(g,254,96,260,197);
        middle(g,tr("settings"),384,108,235,PHOSPHOR);
        for(int i=0;i<5;i++){
            int y=128+25*i;
            button(g,266,y,22,20,Component.literal("-"),true,false);
            button(g,480,y,22,20,Component.literal("+"),true,false);
            middle(g,DisplayOptions.label(i),384,y+6,186,option==i?PHOSPHOR:WHITE);
        }
        button(g,266,259,236,22,tr("back"),true,true);
    }

    private void toggle(Layer next) {
        stopDrag();
        confirming=false;
        layer=layer==next?Layer.MAP:next;
    }
    private void startDrag() {
        if(supplies.isEmpty() || ClientBody.remaining()>0) return;
        dragSlot=supplies.get(index);
        drag=stack(dragSlot).copy();
        downX=mx;
        downY=my;
    }
    private void stopDrag() {
        moved=false;
        drag=ItemStack.EMPTY;
        dragSlot=-1;
    }
    private void select(int delta) {
        var all=ZoneId.values();
        choose(all[Math.floorMod(zone.ordinal()+delta,all.length)]);
    }
    private void cycle(int delta) {
        confirming=false;
        if(!supplies.isEmpty()) index=Math.floorMod(index+delta,supplies.size());
    }
    private void apply(int slot, ItemStack expected) {
        var body=bodyView().orElse(null);
        if(ready() && body!=null && ItemStack.matches(stack(slot),expected)
                && usable(body.zones().get(zone),zone,expected)) {
            if(MedicalItems.remedy(expected)==Remedy.SURGICAL_KIT && !Limbs.group(zone).isEmpty() && (!confirming
                    || slot!=confirmSlot || !ItemStack.matches(expected,confirmItem))) {
                confirmSlot=slot;
                confirmItem=expected.copy();
                confirmTicks=60;
                confirming=true;
                return;
            }
            confirming=false;
            MenuNetwork.apply(zone,slot,expected,DisplayOptions.interactive());
        } else {
            confirming=false;
            feedback="mismatch";
            feedbackTicks=30;
        }
    }
    private void action() {
        if(ClientBody.remaining()>0) MenuNetwork.cancel();
        else if(!supplies.isEmpty()) {
            int slot=supplies.get(index);
            apply(slot,stack(slot).copy());
        }
    }
    private void removeLayer() {
        if(!ready()) return;
        var tissue=bodyView().orElseThrow().zones().get(zone);
        if(!Care.remove(zone,tissue).equals(tissue)) MenuNetwork.remove(zone);
    }

    @Override public boolean mouseClicked(double px,double py,int button) {
        mx=x(px); my=y(py);
        if(ClientBody.panel()!=null) { ClientBody.panel().click(mx-128,my-44,button); return true; }
        if(bodyView().isEmpty() || vitalView().isEmpty()) return true;
        if(layer!=Layer.MAP && (button!=0 || over(365,356,38,16))) {
            toggle(Layer.MAP);
            return true;
        }
        switch(layer) {
            case MAP -> homeClick(mx,my,button);
            case MONITOR -> toggle(Layer.MAP);
            case CARDS -> {
                toggle(Layer.MAP);
                for(int i=0;i<findings.size();i++) if(over(204+i%4*90,81+i/4*61,87,58)) choose(findings.get(i));
            }
            case SETTINGS -> {
                if(over(266,259,236,22) || !over(254,96,260,197)) toggle(Layer.MAP);
                for(int i=0;i<5;i++) if(over(266,128+25*i,236,20)) {
                    option=i;
                    DisplayOptions.cycle(i,mx<288?-1:1);
                }
            }
            case WHEEL -> {
                int base=index/PAGE*PAGE;
                if(over(298,208,22,17)) { if(base>0) index=base-PAGE; }
                else if(over(448,208,22,17)) {
                    if(base+PAGE<supplies.size()) index=base+PAGE;
                } else {
                    int hit=SupplyRing.pick(mx,my,base,supplies.size());
                    toggle(Layer.MAP);
                    if(hit>=0) { index=hit; startDrag(); }
                }
            }
        }
        return true;
    }

    private void homeClick(int a,int b,int button) {
        var hit=BodyDiagram.pick(a,b);
        if(hit!=null) choose(hit);
        else if(button!=0) return;
        else if(over(529,117,16,16)) select(-1);
        else if(over(701,117,16,16)) select(1);
        else if(over(531,317,86,20)) action();
        else if(over(621,317,62,20)) removeLayer();
        else if(over(531,269,24,24) && !supplies.isEmpty()) startDrag();
        else if(over(190,252,28,31)||over(587,81,128,24)) protection=!protection;
        else if(over(40,350,34,34)||over(46,214,172,76)) toggle(Layer.CARDS);
        else if(over(54,49,10,10)) choose(ZoneId.HEAD);
        else if(over(54,155,10,24)) choose(ZoneId.CHEST);
        else if(over(46,30,145,184)||over(698,299,30,29)||over(579,5,144,100)) toggle(Layer.MONITOR);
        else if(over(698,331,30,29)) toggle(Layer.SETTINGS);
        else if((over(698,267,30,29)||over(280,331,208,19)||over(531,269,152,24)) && ClientBody.remaining()==0) toggle(Layer.WHEEL);
        else if((over(666,365,62,18)||over(531,340,152,13)) && ClientBody.remaining()==0) DisplayOptions.cycle(5,1);
        else if(over(78,350,25*findings.size(),23)) choose(findings.get((a-78)/25));
        else for(int i=0;i<GEAR.length;i++) if(inside(a,b,GX[i],GY[i],28,28)) {
            choose(switch(i) {
                case 0 -> ZoneId.HEAD;
                case 1 -> (target==null?minecraft.player:target).getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?ZoneId.RIGHT_HAND:ZoneId.LEFT_HAND;
                case 2 -> (target==null?minecraft.player:target).getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?ZoneId.LEFT_HAND:ZoneId.RIGHT_HAND;
                case 3 -> ZoneId.CHEST;
                case 4 -> ZoneId.PELVIS;
                default -> ZoneId.LEFT_FOOT;
            });
        }
    }


    @Override public boolean mouseDragged(double px,double py,int button,double dx,double dy) {
        if(ClientBody.panel()!=null) ClientBody.panel().move(x(px)-128,y(py)-44);
        else if(Math.abs(x(px)-downX)+Math.abs(y(py)-downY)>2) moved=true;
        return true;
    }
    @Override public boolean mouseReleased(double px,double py,int button) {
        if(ClientBody.panel()!=null) { ClientBody.panel().release(button); return true; }
        var hit=BodyDiagram.pick(x(px),y(py));
        if(moved && dragSlot>=0 && hit!=null && button==0) {
            choose(hit);
            apply(dragSlot,drag);
        }
        stopDrag();
        return true;
    }
    @Override public boolean mouseScrolled(double px,double py,double dx,double dy) {
        if(ClientBody.panel()!=null || dy==0) return true;
        int d=dy>0?-1:1;
        if(layer==Layer.WHEEL || layer==Layer.MAP && inside(x(px),y(py),523,261,168,99)) cycle(d);
        else if(layer==Layer.MAP) scroll=Math.clamp(scroll+d,0,Math.max(0,rows-4));
        return true;
    }
    @Override public void mouseMoved(double px,double py) {
        if(ClientBody.panel()!=null) ClientBody.panel().move(x(px)-128,y(py)-44);
    }
    @Override public boolean keyReleased(int key,int scan,int mods) {
        if(key==GLFW_KEY_ENTER || key==GLFW_KEY_KP_ENTER) enterDown=false;
        if(ClientBody.panel()!=null) { ClientBody.panel().key(key,false); return true; }
        return super.keyReleased(key,scan,mods);
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(MedicalKey.OPEN.matches(key,scan)) { onClose(); return true; }
        if(ClientBody.panel()!=null) { ClientBody.panel().key(key,true); return true; }
        if(key==GLFW_KEY_ENTER || key==GLFW_KEY_KP_ENTER) {
            if(enterDown) return true;
            enterDown=true;
        }
        if(key==GLFW_KEY_ESCAPE && layer!=Layer.MAP) { toggle(Layer.MAP); return true; }
        switch(key) {
            case GLFW_KEY_I -> toggle(Layer.CARDS);
            case GLFW_KEY_V -> toggle(Layer.MONITOR);
            case GLFW_KEY_O -> toggle(Layer.SETTINGS);
            case GLFW_KEY_R -> { if(ClientBody.remaining()==0) toggle(Layer.WHEEL); }
            default -> { return layerKey(key,scan,mods); }
        }
        return true;
    }

    private boolean layerKey(int key,int scan,int mods) {
        if(layer==Layer.SETTINGS) {
            switch(key) {
                case GLFW_KEY_ENTER -> toggle(Layer.MAP);
                case GLFW_KEY_DOWN, GLFW_KEY_TAB -> option=(option+1)%5;
                case GLFW_KEY_UP -> option=(option+4)%5;
                case GLFW_KEY_LEFT, GLFW_KEY_RIGHT -> DisplayOptions.cycle(option,key==GLFW_KEY_LEFT?-1:1);
            }
        } else if(layer==Layer.WHEEL) {
            switch(key) {
                case GLFW_KEY_ENTER, GLFW_KEY_KP_ENTER -> toggle(Layer.MAP);
                case GLFW_KEY_TAB, GLFW_KEY_RIGHT, GLFW_KEY_DOWN -> cycle(1);
                case GLFW_KEY_LEFT, GLFW_KEY_UP -> cycle(-1);
            }
        } else if(layer==Layer.MAP) {
            switch(key) {
                case GLFW_KEY_P -> protection=!protection;
                case GLFW_KEY_M -> { if(ClientBody.remaining()==0) DisplayOptions.cycle(5,1); }
                case GLFW_KEY_LEFT, GLFW_KEY_A -> select(-1);
                case GLFW_KEY_RIGHT, GLFW_KEY_D -> select(1);
                case GLFW_KEY_TAB -> cycle(hasShiftDown()?-1:1);
                case GLFW_KEY_DOWN, GLFW_KEY_UP -> scroll=Math.clamp(scroll+(key==GLFW_KEY_UP?-1:1),0,Math.max(0,rows-4));
                case GLFW_KEY_ENTER, GLFW_KEY_KP_ENTER -> action();
                case GLFW_KEY_DELETE -> removeLayer();
                default -> { return super.keyPressed(key,scan,mods); }
            }
        } else if(key==GLFW_KEY_ENTER) toggle(Layer.MAP);
        return true;
    }
}

