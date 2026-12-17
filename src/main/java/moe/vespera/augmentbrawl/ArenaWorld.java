package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Terrain.*;

import org.bukkit.*;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Uses a dedicated, random world id and refuses to adopt an unrelated world. */
final class ArenaWorld extends ChunkGenerator {
    private final Path owner;
    private World world;

    ArenaWorld(Path data) {
        // Generated chunks must match Terrain.block. Keep the previous world for rollback.
        owner = data.resolve("arena-foundry-id");
    }

    World loaded() {
        return world;
    }

    World prepare() throws IOException {
        if (world != null) return world;
        boolean first = Files.notExists(owner);
        UUID token = first ? UUID.randomUUID() : UUID.fromString(Files.readString(owner).strip());
        String name = "brawl_" + token.toString().replace("-", "");
        Path root = Bukkit.getWorldContainer().toPath().resolve(name);
        Path flag = root.resolve(".augmentbrawl");
        if ((Files.exists(root) || Bukkit.getWorld(name) != null)
                && (first
                        || !Files.isRegularFile(flag)
                        || !Files.readString(flag).strip().equals(token.toString())))
            throw new IOException("전장 전용 월드 표시를 확인할 수 없습니다.");
        World candidate =
                new WorldCreator(name)
                        .environment(World.Environment.NORMAL)
                        .generator(this)
                        .generateStructures(false)
                        .createWorld();
        if (candidate == null) throw new IOException("전용 전장을 만들 수 없습니다.");
        LocalFiles.write(flag, token.toString());
        if (first) LocalFiles.write(owner, token.toString());
        candidate.setGameRule(GameRules.ADVANCE_TIME, false);
        candidate.setGameRule(GameRules.ADVANCE_WEATHER, false);
        candidate.setGameRule(GameRules.SPAWN_MOBS, false);
        candidate.setGameRule(GameRules.SPAWN_PATROLS, false);
        candidate.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, false);
        candidate.setGameRule(GameRules.SPAWN_PHANTOMS, false);
        candidate.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, false);
        candidate.setGameRule(GameRules.MOB_GRIEFING, false);
        candidate.setGameRule(GameRules.FALL_DAMAGE, false);
        candidate.setGameRule(GameRules.KEEP_INVENTORY, true);
        candidate.setStorm(false);
        candidate.setThundering(false);
        candidate.setTime(1500);
        candidate.setSpawnLocation(0, BASE, 0);
        for (Chunk chunk : candidate.getLoadedChunks()) TerrainLedger.repair(chunk, b -> false);
        world = candidate;
        return candidate;
    }

    @Override
    public Location getFixedSpawnLocation(World w, Random random) {
        return new Location(w, .5, BASE, .5);
    }

    @Override
    public int getBaseHeight(WorldInfo w, Random random, int x, int z, HeightMap heightMap) {
        for (int y = 4; y >= -5; y--) if (block(x, y, z) != Material.AIR) return BASE + y + 1;
        return w.getMinHeight();
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData chunk) {
        if (cx < -3 || cx > 2 || cz < -3 || cz > 2) return;
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                for (int y = -5; y <= 4; y++) {
                    Material m = block(cx * 16 + x, y, cz * 16 + z);
                    if (m != Material.AIR) chunk.setBlock(x, BASE + y, z, m);
                }
    }
}
