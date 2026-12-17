package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.core.Augment.*;

import static org.bukkit.Material.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;

import java.util.*;

/** Physical, round-scoped terrain. Each area releases only its own layer, in any expiry order. */
final class GroundEffects {
    private record Layer(Material material, int team) {
        int priority() {
            return switch (material) {
                case AIR -> 0;
                case BLUE_ICE -> 5;
                case ICE -> 4;
                case HONEY_BLOCK -> 3;
                case MOSS_BLOCK, SWEET_BERRY_BUSH -> 2;
                default -> 1;
            };
        }
    }

    private static final Layer BREACH = new Layer(AIR, 0);
    private static final Layer WALL = new Layer(BLUE_ICE, 0);

    private static final class Cell {
        final BlockData original;
        final List<Layer> layers = new ArrayList<>();
        BlockData current;

        Cell(Block b) {
            original = current = b.getBlockData();
        }
    }

    private final World world;
    private final Map<Block, Cell> cells = new HashMap<>();
    private final Map<Material, BlockData> blocks = new EnumMap<>(Material.class);
    private final Map<Block, Integer> safeTeams = new HashMap<>();
    private final Map<Block, Integer> reset = new HashMap<>();
    private final Set<Block> changed = new HashSet<>();
    private final Set<Block> recheck = new HashSet<>();

    GroundEffects(World world) {
        this.world = world;
    }

    boolean owns(Block b) {
        return cells.containsKey(b);
    }

    boolean bush(Block b) {
        return owns(b) && b.getType() == SWEET_BERRY_BUSH;
    }

    boolean safe(Block block, Fighter who) {
        return who != null && Objects.equals(safeTeams.get(block), who.team());
    }

    private BlockData data(Material type) {
        return blocks.computeIfAbsent(
                type,
                m -> {
                    BlockData result = m.createBlockData();
                    if (result instanceof Ageable plant) plant.setAge(plant.getMaximumAge());
                    return result;
                });
    }

    private void put(Block b, Layer layer) {
        Cell cell = cells.computeIfAbsent(b, Cell::new);
        cell.layers.add(layer);
        render(b, cell);
    }

    private void remove(Block b, Layer layer) {
        Cell cell = cells.get(b);
        if (cell == null || !cell.layers.remove(layer)) return;
        if (cell.layers.isEmpty()) {
            TerrainLedger.restore(b);
            cells.remove(b);
            setSafeTeam(b, null);
        } else render(b, cell);
    }

    private void render(Block b, Cell cell) {
        if (!b.getBlockData().getAsString().equals(cell.current.getAsString())) {
            setSafeTeam(b, null);
            return;
        }
        Layer top = cell.layers.getFirst();
        for (Layer layer : cell.layers) if (layer.priority() >= top.priority()) top = layer;
        Material material = top.material();
        if (cell.current.getMaterial() != material) {
            BlockData replacement = data(material);
            TerrainLedger.paint(b, replacement, cell.original);
            cell.current = replacement;
        }
        Integer team = null;
        if (material == HONEY_BLOCK || material == SWEET_BERRY_BUSH) {
            team = top.team();
            // Any hostile patch on this square must still catch the player.
            for (Layer layer : cell.layers)
                if (layer.material() == material && layer.team() != team) {
                    team = null;
                    break;
                }
        }
        setSafeTeam(b, team);
    }

    private void setSafeTeam(Block b, Integer team) {
        Integer previous = team == null ? safeTeams.remove(b) : safeTeams.put(b, team);
        if (Objects.equals(previous, team)) return;
        // An enemy can join an existing patch without changing the physical block at all.
        if (previous != null) reset.putIfAbsent(b, previous);
        changed.add(b);
    }

    boolean breach(Block b) {
        if (owns(b)
                || b.getType() != CRACKED_STONE_BRICKS
                || Terrain.block(b.getX(), b.getY() - Terrain.BASE, b.getZ())
                        != CRACKED_STONE_BRICKS) return false;
        // Melting an ice wall over a breach must reveal air. Only round end restores the brick.
        put(b, BREACH);
        return true;
    }

    private boolean open(Block b) {
        Cell cell = cells.get(b);
        return cell != null && cell.current.getMaterial() == AIR && b.isEmpty();
    }

    void wall(Block b) {
        put(b, WALL);
    }

    void meltWall(Block b) {
        remove(b, WALL);
    }

    private record Part(Block block, Layer layer) {}

    Runnable cover(Fighter owner, Augment skill, Vec center, double radius) {
        List<Part> section = new ArrayList<>();
        int team = owner.team();
        int deck = (int) Math.floor(center.y() + .16);
        // The contact point of a snowball can be just under the top face or at a player's chest.
        int drop =
                switch (skill) {
                    case G25, P19, G21, P23 -> 2;
                    default -> 0;
                };
        for (int x = (int) Math.floor(center.x() - radius); x <= center.x() + radius; x++) {
            for (int z = (int) Math.floor(center.z() - radius); z <= center.z() + radius; z++) {
                double dx = x + .5 - center.x(), dz = z + .5 - center.z();
                double horizontal = dx * dx + dz * dz;
                if (horizontal > radius * radius) continue;
                for (int y = deck; y >= deck - drop; y--) {
                    Material base = Terrain.block(x, y - 1, z);
                    if (base == AIR || Terrain.block(x, y, z) != AIR) continue;
                    double dy = center.y() - y;
                    if (drop > 0 && horizontal + dy * dy > radius * radius) break;
                    Block floor = world.getBlockAt(x, Terrain.BASE + y - 1, z);
                    if (open(floor)) break;
                    Block above = floor.getRelative(BlockFace.UP);
                    if (!above.isEmpty() && !bush(above)) break;
                    if (!owns(floor) && floor.getType() != base) break;
                    Layer surface = new Layer(surface(skill, horizontal, x, z), team);
                    section.add(new Part(floor, surface));
                    put(floor, surface);
                    if (skill == P19) {
                        Layer plant = new Layer(SWEET_BERRY_BUSH, team);
                        section.add(new Part(above, plant));
                        put(above, plant);
                    }
                    break;
                }
            }
        }
        return () -> {
            for (Part part : section.reversed()) remove(part.block(), part.layer());
            section.clear();
        };
    }

    private static Material surface(Augment skill, double distanceSquared, int x, int z) {
        boolean core = distanceSquared < 1;
        return switch (skill) {
            case P13 -> ICE;
            case G28 -> HONEY_BLOCK;
            case P19 -> MOSS_BLOCK;
            case G25, S29 -> SNOW_BLOCK;
            case G21 -> core ? SEA_LANTERN : PRISMARINE_BRICKS;
            case P12 -> core ? SEA_LANTERN : ((x + z) % 2 == 0 ? PRISMARINE : DARK_PRISMARINE);
            case P23 -> core ? PURPLE_CONCRETE : AMETHYST_BLOCK;
            case P30 -> core ? CRYING_OBSIDIAN : POLISHED_BLACKSTONE;
            default -> throw new IllegalArgumentException("Unknown ground effect: " + skill);
        };
    }

    // A chunk resend or a cancelled interaction can replace a player's local block view.
    void refresh(Chunk chunk) {
        for (Block b : safeTeams.keySet())
            if (b.getX() >> 4 == chunk.getX() && b.getZ() >> 4 == chunk.getZ()) changed.add(b);
    }

    void refresh(Block block) {
        if (safeTeams.containsKey(block)) changed.add(block);
    }

    /**
     * A late hit can arrive after Paper's chunk pass. Reassert only active friendly masks after the
     * next pass, deriving the view again in case the top layer changed.
     */
    void flush(Game game) {
        if (changed.isEmpty() && recheck.isEmpty()) return;
        Map<Integer, Map<Location, BlockData>> views = new HashMap<>();
        reset.forEach(
                (b, team) ->
                        views.computeIfAbsent(team, ignored -> new HashMap<>())
                                .put(b.getLocation(), b.getBlockData()));
        reset.clear();
        for (Block b : recheck) if (!changed.contains(b)) addView(views, b);
        recheck.clear();
        for (Block b : changed) {
            if (addView(views, b)) recheck.add(b);
        }
        for (Fighter who : game.players()) {
            var p = PaperArena.player(who);
            if (p == null || p.getWorld() != world) continue;
            var view = views.get(who.team());
            if (view != null) p.sendMultiBlockChange(view);
        }
        changed.clear();
    }

    private boolean addView(Map<Integer, Map<Location, BlockData>> views, Block b) {
        var team = safeTeams.get(b);
        if (team == null) return false;
        Material mask =
                switch (b.getType()) {
                    case HONEY_BLOCK -> HONEYCOMB_BLOCK;
                    case SWEET_BERRY_BUSH -> POPPY;
                    default -> null;
                };
        if (mask == null) return false;
        views.computeIfAbsent(team, ignored -> new HashMap<>()).put(b.getLocation(), data(mask));
        return true;
    }

    void clear() {
        cells.keySet().forEach(TerrainLedger::restore);
        cells.clear();
        safeTeams.clear();
        reset.clear();
        changed.clear();
        recheck.clear();
    }
}
