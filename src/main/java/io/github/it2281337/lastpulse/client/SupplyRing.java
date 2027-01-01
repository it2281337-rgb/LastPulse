package io.github.it2281337.lastpulse.client;

final class SupplyRing {
    static final int SIZE=12;
    private static double angle(int i) { return i*2*Math.PI/SIZE; }
    static int x(int i) { return 384+(int)Math.round(150*Math.sin(angle(i))); }
    static int y(int i) { return 182-(int)Math.round(130*Math.cos(angle(i))); }

    static int pick(int x,int y,int base,int count) {
        for(int i=0;i<SIZE && base+i<count;i++) {
            int dx=x-x(i), dy=y-y(i);
            if(dx>=-20 && dx<20 && dy>=-20 && dy<20) return base+i;
        }
        return -1;
    }
}
