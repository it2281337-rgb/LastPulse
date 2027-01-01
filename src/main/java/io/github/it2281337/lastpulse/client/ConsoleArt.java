package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.physiology.Vitals;
import net.minecraft.client.gui.GuiGraphics;

final class ConsoleArt {
    static final int INK=0xff0a1310, CARD=0xff14271f, EDGE=0xff305142,
            WHITE=0xffeff8e6, SUB=0xffb0cab7, GREEN=0xff73ffac, RED=0xffff7972, GOLD=0xffffcd70;
    private static final String[][] ICONS = {
        {"  ## ##  "," # # # # ","# ## ## #","## # # ##","#  # #  #"," ##   ## ","#  # #  #"," ##   ## "},
        {" ##   ## ","#### ####","#########","#########"," ####### ","  #####  ","   ###   ","    #    "},
        {"    #    ","    #    ","  # # #  "," ## # ## "," ## # ## ","###   ###","###   ###","##     ##"}
    };

    static void icon(GuiGraphics g,int i,int x,int y,int tint) {
        for(int j=0;j<8;j++) for(int k=0;k<9;k++)
            if(ICONS[i][j].charAt(k)=='#') g.fill(x+k,y+j,x+k+1,y+j+1,tint);
    }

    private static final String[] GLYPHS={
        "001111100/011111110/111111111/111111111/110000011/110000011/010000010",
        "001010100/001010101/101111101/111111111/011111110/001111100/001111100",
        "001010100/101010100/101111101/111111111/011111110/001111100/001111100",
        "011000110/111101111/111111111/101111101/001111100/001111100/001111100",
        "011111110/011111110/011111110/011101110/011101110/011101110/011101110",
        "011000110/011000110/011000110/011000110/111101111/111101111/111101111",
        "010000010/111000111/010000010/000111000/001111100/011111110/001111100",
        "000010000/010111010/111101111/110000011/111101111/010111010/000010000",
        "000010000/001111100/011000110/110010011/011000110/001111100/000010000"
    };
    static void glyph(GuiGraphics g,int i,int x,int y,int tint) {
        for(int j=0;j<7;j++)for(int k=0;k<9;k++)
            if(GLYPHS[i].charAt(j*10+k)=='1')g.fill(x+2*k,y+2*j,x+2*k+2,y+2*j+2,tint);
    }

    static void panel(GuiGraphics g,int x,int y,int w,int h) {
        g.fill(x,y,x+w,y+h,0xff353736);
        g.renderOutline(x+1,y+1,w-2,h-2,0xff828481);
        g.fillGradient(x+3,y+3,x+w-3,y+h-3,0xff263431,0xff172522);
        for(int i=9;i<w-3;i+=9)g.fill(x+i,y+3,x+i+1,y+h-3,0x25000000);
        for(int i=9;i<h-3;i+=9)g.fill(x+3,y+i,x+w-3,y+i+1,0x25000000);
    }

    static void grid(GuiGraphics g,int x,int y,int w,int h) {
        g.fill(x,y,x+w,y+h,INK);
        for(int i=4;i<w;i+=8) g.fill(x+i,y,x+i+1,y+h,0xff1b3025);
        for(int i=4;i<h;i+=8) g.fill(x,y+i,x+w,y+i+1,0xff1b3025);
    }

    // Stylized rhythm indicator, not measured electrical activity.
    static void trace(GuiGraphics g,Vitals v,int x,int y,int w,long millis) {
        grid(g,x,y,w,24);
        int period = Math.clamp(60-(int)(v.pulse()*.45),20,56);
        int phase = DisplayOptions.intensity()==0 ? 0 : (int)(millis/32% (period*2));
        int prev=13;
        for(int i=0;i<w;i++) {
            int t=(i+phase)%(period*2);
            boolean gap=v.rhythm()==Vitals.Rhythm.IRREGULAR && t>=period;
            int n=v.rhythm()==Vitals.Rhythm.ARREST || v.pulse()==0 || gap ? 13 : switch(t%period) {
                case 3,4,13,16 -> 12;
                case 7,10 -> 16;
                case 8 -> 3;
                case 9 -> 19;
                case 14,15 -> 10;
                default -> 13;
            };
            g.fill(x+i,y+Math.min(prev,n),x+i+1,y+Math.max(prev,n)+1,
                    v.rhythm()==Vitals.Rhythm.REGULAR ? GREEN : RED);
            prev=n;
        }
    }
}
