package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Terrain.*;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.*;

class TerrainTest {
    record Cell(int x, int y, int z) {}

    @Test
    void collisionGridMatchesGeneratedTerrainIncludingTheOuterBoundary() {
        var grid = new CollisionGrid();
        for (int x = -45; x <= 45; x++)
            for (int z = -45; z <= 45; z++)
                for (int y = -6; y <= 8; y++) {
                    boolean expected = block(x, y, z) != Material.AIR;
                    if (grid.solid(x, y, z) != expected)
                        fail("Unexpected collision at " + new Cell(x, y, z));
                }
    }

    private boolean demolished;

    boolean air(int x, int y, int z) {
        var type = block(x, y, z);
        return type == Material.AIR || demolished && type == Material.CRACKED_STONE_BRICKS;
    }

    boolean canStand(int x, int y, int z) {
        return air(x, y, z) && air(x, y + 1, z) && !air(x, y - 1, z);
    }

    @Test
    void noPlayerNeedsJumpPerksToReachAnySurfaceOrExitTunnel() {
        for (int half : new int[] {16, 24, 32, 40}) {
            var remaining = new HashSet<Cell>();
            for (int x = -half; x < half; x++)
                for (int z = -half; z < half; z++)
                    for (int y = -4; y <= 5; y++)
                        if (canStand(x, y, z)) remaining.add(new Cell(x, y, z));
            var sites = spots(half);
            assertTrue(sites.size() >= 16);
            for (var p : sites)
                assertTrue(
                        remaining.contains(
                                new Cell(
                                        (int) Math.floor(p.x()),
                                        (int) p.y(),
                                        (int) Math.floor(p.z()))));
            Deque<Cell> q = new ArrayDeque<>();
            Cell center = new Cell(0, 0, 0);
            assertTrue(remaining.remove(center));
            q.add(center);
            while (!q.isEmpty()) {
                Cell from = q.removeFirst();
                for (int[] offset : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                    for (int h = -1; h <= 1; h++) {
                        var to = new Cell(from.x + offset[0], from.y + h, from.z + offset[1]);
                        if (h > 0 && !air(from.x, from.y + 2, from.z)) continue;
                        if (h < 0 && !air(to.x, to.y + 2, to.z)) continue;
                        if (remaining.remove(to)) q.add(to);
                    }
            }
            assertTrue(
                    remaining.isEmpty(),
                    () ->
                            half * 2
                                    + " isolated "
                                    + remaining.size()
                                    + " "
                                    + remaining.stream().limit(8).toList());
        }
    }

    @Test
    void losingEveryPanelPreservesTraversabilitySafeSpawnsAndPermanentCover() {
        demolished = true;
        noPlayerNeedsJumpPerksToReachAnySurfaceOrExitTunnel();
        for (int half : new int[] {16, 24, 32, 40}) {
            int count = 0;
            int posts = 0;
            for (int x = -half; x < half; x++)
                for (int z = -half; z < half; z++) {
                    for (int y = -5; y < 5; y++) {
                        var material = block(x, y, z);
                        assertSame(material, block(-x - 1, y, -z - 1));
                        if (material != Material.CRACKED_STONE_BRICKS) continue;
                        assertTrue(y == 0 || y == 1);
                        assertTrue(canStand(x, 0, z));
                        assertTrue(air(x, 2, z));
                        assertSame(Material.CRACKED_STONE_BRICKS, block(x, 1 - y, z));
                        count++;
                    }
                    if (block(x, 0, z) == Material.CHISELED_DEEPSLATE && !air(x, 1, z)) posts++;
                }
            assertTrue(count >= 48 && count % 8 == 0, "balanced panels " + count);
            assertTrue(posts >= 24, "keep hard cover");
            for (var spot : spots(half)) {
                int x = (int) Math.floor(spot.x()), z = (int) Math.floor(spot.z());
                assertNotEquals(Material.CRACKED_STONE_BRICKS, block(x, (int) spot.y() - 1, z));
                assertTrue(canStand(x, (int) spot.y(), z));
            }
        }
    }

    @Test
    void finalRingIsFlatAndOpen() {
        for (int x = -3; x < 3; x++) for (int z = -3; z < 3; z++) assertTrue(canStand(x, 0, z));
    }
}
