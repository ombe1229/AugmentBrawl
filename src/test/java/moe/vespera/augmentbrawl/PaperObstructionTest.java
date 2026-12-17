package moe.vespera.augmentbrawl;

import static org.junit.jupiter.api.Assertions.*;

import moe.vespera.augmentbrawl.core.Arena;
import moe.vespera.augmentbrawl.core.Vec;

import org.junit.jupiter.api.Test;

import java.util.Random;

class PaperObstructionTest {
    // Without temporary walls, collision checks use only the static terrain.
    private final PaperArena arena = new PaperArena(null, null, null);
    private final Arena reference =
            new Arena() {
                @Override
                public boolean solid(Vec pos) {
                    return arena.solid(pos);
                }
            };

    private void compare(Vec start, Vec end) {
        assertEquals(
                reference.obstruction(start, end),
                arena.obstruction(start, end),
                () -> start + " -> " + end);
    }

    @Test
    void preservesFirstSampleAtAndAcrossBlockBoundaries() {
        Vec floor = new Vec(-.5, -.5, -.5);
        Vec air = new Vec(-.5, 0, -.5);
        compare(floor, floor);
        compare(air, air);
        compare(air.up(-.05), air);
        compare(air, air.up(-.05));
        compare(floor, air.up(4));
        compare(new Vec(0, 3.5, 0), new Vec(0, 3.5, 8));
        compare(new Vec(-.5, 3.5, 14), new Vec(-.5, 3.5, -14));
        compare(new Vec(-.5, 3.5, -14), new Vec(-.5, 3.5, 14));
        compare(new Vec(-.5, 1.5, -12), new Vec(-.5, 1.5, 12));
    }

    @Test
    void matchesDefaultSamplerAcrossTerracesAndOutsideArena() {
        var random = new Random(1729);
        for (int i = 0; i < 1000; i++) {
            Vec start = new Vec(random.nextInt(97) - 48, 6, random.nextInt(97) - 48);
            Vec end =
                    start.add(
                            random.nextDouble(-24, 24),
                            random.nextDouble(-13, 2),
                            random.nextDouble(-24, 24));
            compare(start, end);
        }
    }
}
