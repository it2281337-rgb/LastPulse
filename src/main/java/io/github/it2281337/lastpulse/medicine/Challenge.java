package io.github.it2281337.lastpulse.medicine;

import io.github.it2281337.lastpulse.anatomy.InjuryType;
import io.github.it2281337.lastpulse.anatomy.TissueState;

import java.util.SplittableRandom;

/** Server-timed cursor challenges. The client can recreate the targets from kind and seed alone. */
public final class Challenge {
    public enum Kind {
        WRAP(8, 1),
        SPLINT(11, 7, 42, 48, 128, 48, 214, 48),
        EXTRACT(9, 4, 128, 79, 128, 48, 128, 17),
        ALIGN(10, 4, 202, 48, 160, 48, 118, 48),
        CLEAN(13, 4, 65, 48, 128, 21, 191, 48, 128, 75),
        SURGERY(9, 6, 32, 48, 78, 25, 129, 68, 173, 25, 218, 48),
        AMPUTATION(10, 7, 31, 24, 126, 24, 221, 24, 221, 70, 126, 70, 31, 70),
        RESUSCITATION(11, 5, 32, 70, 56, 46, 80, 70, 145, 63, 209, 63),
        FITTING(10, 7, 44, 24, 210, 71, 44, 71, 210, 24, 128, 48),
        TRANSFER(9, 6, 128, 17, 128, 48, 128, 79),
        AUTO(11, 5, 92, 59, 36, 59, 164, 59, 220, 59, 128, 59);

        private final int radius, ticks;
        private final int[] points;

        Kind(int radius, int ticks, int... points) {
            this.radius = radius;
            this.ticks = ticks;
            this.points = points;
        }
    }

    private final Kind kind;
    private final int[] points;
    private int step, hold;
    private int quality = 100;
    private boolean wasPressed;
    private int lastX, lastY;

    public boolean continuous() {
        return continuousAt(step);
    }

    public boolean continuousAt(int stage) {
        if(kind==Kind.AUTO) return stage==1 || stage==3;
        if(kind==Kind.RESUSCITATION) return stage==1 || stage==2;
        return kind == Kind.TRANSFER || kind == Kind.ALIGN || kind == Kind.WRAP || kind == Kind.EXTRACT || kind == Kind.AMPUTATION;
    }

    public static Kind kind(Remedy remedy, TissueState tissue) {
        return switch (remedy) {
            case SURGICAL_KIT -> Kind.SURGERY;
            case DEFIBRILLATOR -> Kind.RESUSCITATION;
            case CIRCULATION_SUPPORT -> Kind.AUTO;
            case INFUSION, BLOOD_PACK -> Kind.TRANSFER;
            case MECHANICAL_PROSTHESIS, ADVANCED_PROSTHESIS -> Kind.FITTING;
            case SPLINT -> tissue.wounds().stream().anyMatch(w ->
                    w.severity() > 0 && w.type().equals(InjuryType.DISLOCATION.id())) ? Kind.ALIGN : Kind.SPLINT;
            case TWEEZERS -> Kind.EXTRACT;
            case ANTISEPTIC, COLD_PACK, MEDICAL_GLUE -> Kind.CLEAN;
            default -> Kind.WRAP;
        };
    }

    static Kind kind(Remedy remedy, TissueState tissue, io.github.it2281337.lastpulse.anatomy.ZoneId zone) {
        return remedy == Remedy.SURGICAL_KIT && !io.github.it2281337.lastpulse.anatomy.Limbs.group(zone).isEmpty()
                ? Kind.AMPUTATION : kind(remedy, tissue);
    }

    public Challenge(Kind kind, long seed) {
        this.kind = kind;
        var rng = new SplittableRandom(seed);
        boolean flipX = rng.nextBoolean();
        boolean flipY = rng.nextBoolean();
        if (kind == Kind.WRAP) {
            points = new int[26];
            int start = rng.nextInt(12);
            for (int i = 0; i <= 12; i++) {
                double angle = (start + (flipX ? i : -i)) * Math.PI / 6;
                points[2*i] = 128 + (int)Math.round(32*Math.cos(angle));
                points[2*i+1] = 48 + (int)Math.round(32*Math.sin(angle));
            }
            return;
        }
        points = kind.points.clone();
        if (kind==Kind.RESUSCITATION) {
            if(flipX) { points[0]=80; points[4]=32; }
            return;
        }
        if (kind==Kind.TRANSFER || kind==Kind.EXTRACT || kind==Kind.ALIGN || kind==Kind.AUTO) {
            int offset=rng.nextInt(-17,18);
            for (int i=0;i<points.length;i+=2) points[i]+=offset;
            return;
        }
        int railY = rng.nextInt(26, 70);
        for (int i = 0; i < points.length; i += 2) {
            int x = points[i] + rng.nextInt(-5, 6);
            int y = kind == Kind.SPLINT ? railY : points[i + 1] + rng.nextInt(-5, 6);
            points[i] = flipX ? 255 - x : x;
            points[i + 1] = flipY ? 95 - y : y;
        }
    }

    public int x() { return x(step); }
    public int y() { return y(step); }
    public int x(int index) { return points[Math.clamp(index, 0, steps() - 1) * 2]; }
    public int y(int index) { return points[Math.clamp(index, 0, steps() - 1) * 2 + 1]; }
    public int step() { return step; }
    public int steps() { return points.length / 2; }
    public int radius() { return kind.radius; }
    public int hold() { return hold; }
    public int required() { return kind.ticks; }
    public int quality() { return quality; }
    public boolean done() { return step == steps(); }

    /** Called exactly once per server tick. Packet volume cannot advance a hold. */
    public void tick(int x, int y, boolean pressed) {
        if (done()) return;
        if (!pressed) {
            if (continuous() && step > 0) {
                resetGesture();
            } else if (hold > 0) {
                penalize(3);
            }
            hold = 0;
            wasPressed = false;
            return;
        }

        // Check the board before subtracting/squaring potentially untrusted coordinates.
        boolean onBoard = x >= 0 && x < 256 && y >= 0 && y < 96;
        if (kind == Kind.WRAP && step > 0) {
            int radial = onBoard ? square(x-128)+square(y-48) : 0;
            if (radial < square(18) || radial > square(46)
                    || square(lastX-x)+square(lastY-y) > square(28)) {
                resetGesture();
                return;
            }
        }
        if (kind!=Kind.WRAP && continuous() && step > 0 && (!onBoard
                || (kind!=Kind.EXTRACT && square(lastX-x)+square(lastY-y)>square(36)) || !inCorridor(x,y))) {
            resetGesture();
            return;
        }
        lastX = x;
        lastY = y;
        int distance = onBoard ? square(x - x()) + square(y - y()) : Integer.MAX_VALUE;
        if (distance > square(radius())) {
            // Travelling between targets while holding the button costs nothing.
            if (hold > 0 || !wasPressed) penalize(4);
            hold = 0;
        } else if (++hold == required()) {
            if (kind != Kind.WRAP && distance > square(radius() * 3 / 4)) penalize(3);
            step++;
            hold = 0;
        }
        wasPressed = true;
    }

    private void resetGesture() {
        step = kind==Kind.AUTO && step==3 ? 2 : 0;
        hold = 0;
        penalize(6);
    }

    private boolean inCorridor(int px, int py) {
        int ax=x(step-1), ay=y(step-1), dx=x()-ax, dy=y()-ay;
        double t=Math.clamp(((px-ax)*dx+(py-ay)*dy)/(double)(dx*dx+dy*dy),0,1);
        return Math.hypot(px-ax-t*dx,py-ay-t*dy)<=16;
    }

    private static int square(int value) { return value * value; }
    private void penalize(int amount) { quality = Math.max(0, quality - amount); }
}
