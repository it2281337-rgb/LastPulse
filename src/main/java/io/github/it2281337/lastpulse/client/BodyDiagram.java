package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.anatomy.*;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import static io.github.it2281337.lastpulse.anatomy.ZoneId.*;

/** The same raster spans drive drawing and hit testing, including reflected limbs. */
final class BodyDiagram {
    private record Span(int y,int left,int right) {}
    private static final Map<ZoneId,List<Span>> PARTS=new EnumMap<>(ZoneId.class);
    static {
        shape(HEAD, 384,91,395,86,403,87,408,94,407,112,402,125,393,132,375,132,366,125,361,112,360,94,365,87,373,86);
        shape(CHEST,372,133,396,133,403,140,404,159,397,168,371,168,364,159,365,140);
        shape(ABDOMEN,370,168,398,168,404,175,405,188,363,188,364,175);
        shape(PELVIS,363,188,405,188,404,195,396,201,372,201,364,195);
        pair(LEFT_UPPER_ARM,RIGHT_UPPER_ARM,401,135,421,135,427,139,438,140,439,151,434,155,404,155);
        pair(LEFT_FOREARM,RIGHT_FOREARM,437,142,443,139,461,140,475,143,475,153,463,157,456,155,443,156,437,152);
        pair(LEFT_HAND,RIGHT_HAND,474,142,484,133,489,134,489,139,500,140,504,145,504,156,496,162,485,162,475,156);
        pair(LEFT_THIGH,RIGHT_THIGH,384,201,402,197,412,210,416,224,416,236,411,241,397,241,391,236,384,222);
        pair(LEFT_SHIN,RIGHT_SHIN,392,239,412,240,412,257,407,267,395,267,390,258);
        pair(LEFT_FOOT,RIGHT_FOOT,391,266,406,266,409,277,415,284,414,293,408,296,393,294,389,286);
    }

    private static void pair(ZoneId left, ZoneId right, int... xy) {
        shape(left,xy);
        for(int i=0;i<xy.length;i+=2) xy[i]=768-xy[i];
        shape(right,xy);
    }

    private static void shape(ZoneId id,int... xy) {
        var spans=new ArrayList<Span>();
        for(int y=85;y<297;y++) {
            int[] cross=new int[xy.length];
            int count=0;
            for(int i=0,j=xy.length-2;i<xy.length;j=i,i+=2) {
                int a=xy[i+1],b=xy[j+1];
                if((y<a)!=(y<b)) cross[count++]=Math.round(xy[i]+(xy[j]-xy[i])*(y-a)/(float)(b-a));
            }
            Arrays.sort(cross,0,count);
            for(int i=0;i<count;i+=2) spans.add(new Span(y,cross[i],cross[i+1]));
        }
        PARTS.put(id,List.copyOf(spans));
    }

    static ZoneId pick(int x,int y) {
        for(var part:PARTS.entrySet()) for(var s:part.getValue())
            if(s.y==y && x>=s.left && x<=s.right) return part.getKey();
        return null;
    }

    static void render(GuiGraphics g,BodyState body,ZoneId selected,ZoneId hot,Set<ZoneId> coverage) {
        for(var part:PARTS.entrySet()) {
            var id=part.getKey();
            var tissue=body.zones().get(id);
            int tier=Limbs.tier(tissue);
            boolean absent=Limbs.lost(tissue) && tier==0;
            int injury=100-tissue.functionality();
            for(var wound:tissue.wounds()) injury=Math.max(injury,wound.severity());
            int edge=id==hot?0xffffcd70:id==selected?0xff61ffab:absent?0xff906363:0xfff6f1ee;
            int fill=absent?0xff090708:tier==2?0xff145566:tier==1?0xff654122:0xff030303 | (injury*2<<16);
            if(coverage!=null && !absent) fill=coverage.contains(id)?0xff126451:0xff691e24;
            for(var s:part.getValue()) g.fill(s.left-2,s.y-2,s.right+3,s.y+3,edge);
            for(var s:part.getValue())
                g.fill(s.left,s.y,s.right+1,s.y+1,(tier>0 || coverage!=null && coverage.contains(id)) && s.y%7==0?edge:fill);
        }
    }
}
