package io.github.it2281337.lastpulse.client;

import io.github.it2281337.lastpulse.anatomy.InjuryType;
import net.minecraft.client.gui.GuiGraphics;

/** Seven rows of seven pixels per finding, inset in the nine-pixel text line. */
final class InjuryIcon {
    private InjuryIcon() {}

    static void draw(GuiGraphics g, InjuryType type, int x, int y, int color) {
        String pixels = switch (type) {
            case CUT              -> "......#/.....##/....##./...##../..##.../.##..../#......";
            case PUNCTURE         -> "...#.../.#...#./...#.../#.###.#/...#.../.#...#./...#...";
            case LACERATION       -> ".....#./.#..###/..##.#./.###.../..###../.##..#./#......";
            case BRUISE           -> "..###../.#...#./#..#..#/#.###.#/#..#..#/.#...#./..###..";
            case FRACTURE         -> ".##.##./.#####./..##.../...##../..#.#../.#####./.##.##.";
            case DISLOCATION      -> ".##..../.##..../####.../.##.##./...####/....##./....##.";
            case INTERNAL_INJURY  -> ".#####./#.....#/#.#.#.#/#..#..#/#.#.#.#/#.....#/.#####.";
            case CONCUSSION       -> "....#../...##../..##.../.#####./...##../..##.../..#....";
            case BURN             -> "...#.../...##../.#.##../.####.#/###.###/##...##/.#####.";
            case FROSTBITE        -> "...#.../.#.#.#./..###../#######/..###../.#.#.#./...#...";
            case POISONING        -> "..###../...#.../..#.#../..#.#../.#...#./#.###.#/#######";
            case LIMB_LOSS        -> "#.#.#.#/......./.#####./..#.#../..#.#../..#.#../..#.#..";
            case VESSEL_TEAR      -> ".#...#./..#.#../...#.../.#...#./...#.../..###../...#...";
            case BRAIN_TRAUMA     -> ".##.##./#..#..#/#.###.#/.#.#.#./#..#..#/#.###.#/.##.##.";
            case LUNG_TRAUMA      -> "...#.../...#.../.#.#.#./.##.##./###.###/#.#.#.#/##...##";
            case ABDOMINAL_TRAUMA -> ".#####./#.....#/#.###.#/#...#.#/#.###.#/#.....#/.#####.";
            case THROMBUS         -> "#.....#/#..#..#/#.###.#/#######/#.###.#/#..#..#/#.....#";
        };
        for (int i = 0; i < pixels.length(); i++) {
            if (pixels.charAt(i) != '#') continue;
            int left = x + 1 + i % 8;
            int top = y + 1 + i / 8;
            g.fill(left, top, left+1, top+1, color);
        }
    }
}
