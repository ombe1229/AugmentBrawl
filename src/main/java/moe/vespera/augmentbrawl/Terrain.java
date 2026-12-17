package moe.vespera.augmentbrawl;

import static org.bukkit.Material.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.Material;

import java.util.*;

/** Rotationally balanced terraces, walkable underpasses and galleries, at local y=0. */
final class Terrain {
    private Terrain() {}

    static final int BASE = 80;

    private static int mirror(int i) {
        return i < 0 ? -1 - i : i;
    }

    static Material block(int x, int y, int z) {
        int ax = mirror(x), az = mirror(z), r = Math.max(ax, az), lo = Math.min(ax, az);
        if (r >= 44 || y < -5 || y >= 5) return AIR;
        if (y == -5) return DEEPSLATE_TILES;
        if (az >= 4 && az <= 5 && ax <= 9) {
            int floor = Math.max(-3, ax - 10);
            if (y < floor)
                return y == floor - 1
                        ? (ax % 4 == 0 ? SEA_LANTERN : POLISHED_DEEPSLATE)
                        : DEEPSLATE;
            if (y < 0 && !(y == -1 && ax <= 4)) return AIR;
        }
        if (y < 0) {
            if (y < -1) return y == -2 && az == 6 && ax % 5 == 0 ? SEA_LANTERN : DEEPSLATE_BRICKS;
            if (r <= 1) return lo == 0 && r == 1 ? SEA_LANTERN : OCHRE_FROGLIGHT;
            if (r == 3 || r == 15 || r == 23 || r == 31 || r == 39)
                return lo % 5 == 0 ? OCHRE_FROGLIGHT : WAXED_CUT_COPPER;
            if (ax == 0 || az == 0 || ax == az) return POLISHED_ANDESITE;
            if (r <= 5) return SMOOTH_STONE;
            return (ax / 4 + az / 4) % 2 == 0 ? STONE_BRICKS : POLISHED_TUFF;
        }
        // Two continuous bridges with three blocks of clearance beneath their spans.
        int band = az / 16;
        int row = az % 16;
        int col = ax % 16;
        // Foundry courtyards repeat as the host expands the square. The copper posts
        // and their approach steps remain after all exposed panels have been broken.
        if (y < 2) {
            boolean east = col == 6 && row >= 1 && row <= 3;
            boolean north = row == 6 && col >= 1 && col <= 4;
            boolean outer = col == 13 && row >= 4 && row <= 6;
            boolean flank = row == 13 && col >= 1 && col <= 3;
            if (east || north || outer || flank) {
                boolean panel =
                        east && row != 2
                                || north && (col == 2 || col == 3)
                                || outer && row == 5
                                || flank && col == 2;
                if (panel) return CRACKED_STONE_BRICKS;
                if (y == 0) return CHISELED_DEEPSLATE;
                return (east || flank) ? WAXED_OXIDIZED_COPPER : WAXED_CUT_COPPER;
            }
            if (y == 0
                    && ((col == 7 && row == 2)
                            || (row == 7 && (col == 1 || col == 4))
                            || (col == 14 && (row == 4 || row == 6))
                            || (row == 14 && (col == 1 || col == 3)))) return POLISHED_ANDESITE;
        }
        if (row >= 8 && row <= 10 && col <= 13) {
            int h = Math.min(4, 14 - col);
            if (y >= h || col < 8 && y < 3) return AIR;
            if (y == h - 1) {
                if (col == 9 && row == 9) return OCHRE_FROGLIGHT;
                return row == 9 ? WAXED_CUT_COPPER : WAXED_OXIDIZED_CUT_COPPER;
            }
            return y == 1 && col == 8 ? SEA_LANTERN : DEEPSLATE_BRICKS;
        }
        // The smaller ring presets can cut off the outside of a span.
        if (ax >= 16 && col >= 1 && col <= 3 && row >= 11 && row <= 13)
            return y < 14 - row ? (y == 13 - row ? POLISHED_ANDESITE : DEEPSLATE_BRICKS) : AIR;
        // One-block landings on both sides of the elevated walkways.
        if (col >= 8 && col <= 10 && row >= 5 && row <= 13 && !(band == 0 && row <= 5 && ax <= 9)) {
            int h = row < 8 ? row - 4 : 14 - row;
            if (y < h) return y == h - 1 ? POLISHED_ANDESITE : DEEPSLATE_BRICKS;
        }
        if ((col == 5 || col == 6) && row >= 11 && row <= 13) {
            int h = col == 6 && row != 13 ? 2 : 1;
            if (y < h) return y == 1 ? CHISELED_TUFF : TUFF_BRICKS;
        }
        if ((col == 11 || col == 12 || col == 13) && row >= 1 && row <= 2) {
            int h = col == 12 ? 2 : 1;
            if (y < h) return y == 1 ? WAXED_CUT_COPPER : POLISHED_TUFF;
        }
        if ((ax >= 16 || az >= 16) && col <= 3 && row <= 4) {
            int h = Math.min(4 - col, 5 - row);
            if (y < h)
                return y == h - 1 ? (h == 4 ? SEA_LANTERN : PRISMARINE_BRICKS) : POLISHED_DEEPSLATE;
        }
        return AIR;
    }

    static List<Vec> spots(double half) {
        int d = (int) Math.floor(half);
        List<Vec> points = new ArrayList<>();
        for (int x = -d; x < d; x++)
            for (int z = -d; z < d; z++) {
                int r = Math.max(mirror(x), mirror(z));
                if (r > half - 2 || r < half * .42 || (mirror(x) % 4 != 1 || mirror(z) % 4 != 2))
                    continue;
                int floor = 4;
                while (floor >= -4 && block(x, floor, z) == AIR) floor--;
                if (floor >= -1 && block(x, floor, z) != CRACKED_STONE_BRICKS)
                    points.add(new Vec(x + .5, floor + 1, z + .5));
            }
        return List.copyOf(points);
    }
}
