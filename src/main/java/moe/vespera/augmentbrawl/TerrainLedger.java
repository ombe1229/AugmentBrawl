package moe.vespera.augmentbrawl;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.persistence.PersistentDataType;

import java.util.Arrays;
import java.util.Set;
import java.util.function.Predicate;

/** Each temporary block keeps its original state in the same chunk as the change. */
final class TerrainLedger {
    private static final NamespacedKey KEY = new NamespacedKey("augmentbrawl", "ice-v1");

    private static final String FLOOR = "ice-floor-";

    private static final String COVER = "cover-v1-";

    private TerrainLedger() {}

    private static int encode(Block b) {
        return (b.getY() << 8) | ((b.getX() & 15) << 4) | (b.getZ() & 15);
    }

    private static int[] entries(Chunk chunk) {
        return chunk.getPersistentDataContainer().get(KEY, PersistentDataType.INTEGER_ARRAY);
    }

    private static void update(Chunk chunk, int[] values) {
        if (values.length == 0) chunk.getPersistentDataContainer().remove(KEY);
        else chunk.getPersistentDataContainer().set(KEY, PersistentDataType.INTEGER_ARRAY, values);
    }

    private static NamespacedKey coverKey(Block b) {
        return new NamespacedKey("augmentbrawl", COVER + encode(b));
    }

    static void paint(Block block, BlockData replacement, BlockData original) {
        block.getChunk()
                .getPersistentDataContainer()
                .set(
                        coverKey(block),
                        PersistentDataType.STRING,
                        replacement.getAsString() + "|" + original.getAsString());
        block.setBlockData(replacement, false);
    }

    // A later edit by an operator or another plugin has priority over our saved surface.
    static void restore(Block block) {
        var data = block.getChunk().getPersistentDataContainer();
        var key = coverKey(block);
        String saved = data.get(key, PersistentDataType.STRING);
        if (saved == null) return;
        int split = saved.indexOf('|');
        if (split > 0 && saved.substring(0, split).equals(block.getBlockData().getAsString()))
            block.setBlockData(Bukkit.createBlockData(saved.substring(split + 1)), false);
        data.remove(key);
    }

    private static void restoreLegacyIce(Block b, NamespacedKey key) {
        var data = b.getChunk().getPersistentDataContainer();
        String original = data.get(key, PersistentDataType.STRING);
        if (original == null) return;
        if (b.getType() == Material.ICE) b.setBlockData(Bukkit.createBlockData(original), false);
        data.remove(key);
    }

    static void repair(Chunk chunk, Predicate<Block> active) {
        for (var key : Set.copyOf(chunk.getPersistentDataContainer().getKeys())) {
            if (!key.getNamespace().equals("augmentbrawl")) continue;
            boolean legacy = key.getKey().startsWith(FLOOR);
            if (!legacy && !key.getKey().startsWith(COVER)) continue;
            int packed;
            try {
                packed =
                        Integer.parseInt(
                                key.getKey().substring(legacy ? FLOOR.length() : COVER.length()));
            } catch (NumberFormatException ignored) {
                continue;
            }
            int y = packed >> 8;
            if (y < Terrain.BASE - 5 || y > Terrain.BASE + 7) continue;
            Block b = chunk.getBlock((packed >> 4) & 15, y, packed & 15);
            if (active.test(b)) continue;
            if (legacy) restoreLegacyIce(b, key);
            else restore(b);
        }
        int[] stored = entries(chunk);
        if (stored == null) return;
        int keep = 0;
        for (int packed : stored) {
            int y = packed >> 8;
            if (y < Terrain.BASE - 4 || y > Terrain.BASE + 7) continue;
            Block b = chunk.getBlock((packed >> 4) & 15, y, packed & 15);
            if (active.test(b)) stored[keep++] = packed;
            else if (b.getType() == Material.BLUE_ICE) b.setType(Material.AIR, false);
        }
        update(chunk, Arrays.copyOf(stored, keep));
    }
}
