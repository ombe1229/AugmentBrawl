package moe.vespera.augmentbrawl;

import org.bukkit.Material;
import org.bukkit.block.Block;

import java.util.Arrays;

/** One bit per height in each column. Arenas share terrain but own their temporary walls. */
final class CollisionGrid {
    private static final int RADIUS = 44;
    private static final int WIDTH = 2 * RADIUS + 1;
    private static final int MIN_Y = -5, MAX_Y = 7;
    private static final short[] TERRAIN = terrain();
    private final short[] walls = new short[WIDTH * WIDTH];
    // A hole clears only the permanent terrain. Ice may independently cover and uncover it.
    private final short[] openings = new short[WIDTH * WIDTH];

    private static short[] terrain() {
        short[] columns = new short[WIDTH * WIDTH];
        for (int x = -RADIUS; x <= RADIUS; x++)
            for (int z = -RADIUS; z <= RADIUS; z++)
                for (int y = MIN_Y; y <= MAX_Y; y++)
                    if (Terrain.block(x, y, z) != Material.AIR)
                        columns[column(x, z)] |= 1 << (y - MIN_Y);
        return columns;
    }

    private static boolean inside(int x, int y, int z) {
        return x >= -RADIUS
                && x <= RADIUS
                && z >= -RADIUS
                && z <= RADIUS
                && y >= MIN_Y
                && y <= MAX_Y;
    }

    private static int column(int x, int z) {
        return (x + RADIUS) * WIDTH + z + RADIUS;
    }

    boolean solid(int x, int y, int z) {
        if (!inside(x, y, z)) return false;
        int i = column(x, z);
        return (((TERRAIN[i] & ~openings[i]) | walls[i]) & (1 << (y - MIN_Y))) != 0;
    }

    void open(Block block) {
        int x = block.getX(), y = block.getY() - Terrain.BASE, z = block.getZ();
        if (inside(x, y, z)) openings[column(x, z)] |= 1 << (y - MIN_Y);
    }

    void setWall(Block block, boolean present) {
        int x = block.getX(), y = block.getY() - Terrain.BASE, z = block.getZ();
        if (!inside(x, y, z)) return;
        int i = column(x, z);
        int mask = 1 << (y - MIN_Y);
        if (present) walls[i] |= mask;
        else walls[i] &= ~mask;
    }

    void clearRound() {
        Arrays.fill(walls, (short) 0);
        Arrays.fill(openings, (short) 0);
    }
}
