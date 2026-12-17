package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Ui.*;
import static moe.vespera.augmentbrawl.core.Arena.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.joml.Matrix4f;

import java.util.*;

/** Cosmetic entities never deal damage or run vanilla AI. */
final class Visuals {
    private final Plugin plugin;
    private final World world;
    private final Map<Long, Entity> entities = new HashMap<>();
    private final Map<UUID, UUID> proxies = new HashMap<>();
    private final Map<UUID, Mannequin> training = new HashMap<>();

    private record Tag(int team, UUID target) {}

    private record Mark(Mannequin mask, Fighter player, int expiry) {}

    private final Map<Tag, Mark> outlines = new HashMap<>();

    Visuals(Plugin plugin, World world) {
        this.plugin = plugin;
        this.world = world;
    }

    Location loc(Vec p) {
        return new Location(world, p.x(), p.y() + Terrain.BASE, p.z());
    }

    UUID target(Entity e) {
        return proxies.getOrDefault(e.getUniqueId(), e.getUniqueId());
    }

    private static void tame(Entity e) {
        e.setSilent(true);
        e.setGravity(false);
        e.setInvulnerable(true);
        e.setPersistent(false);
        if (e instanceof LivingEntity l) {
            l.setAI(false);
            l.setCollidable(false);
            if (l instanceof Mob mob) mob.setAware(false);
        }
    }

    void mannequin(Fighter f) {
        deleteMannequin(f);
        var man =
                world.spawn(
                        loc(f.pos()),
                        Mannequin.class,
                        m -> {
                            tame(m);
                            m.setImmovable(true);
                            m.customName(txt(f.name(), GOLD));
                            m.setCustomNameVisible(true);
                            m.setDescription(null);
                        });
        training.put(f.id(), man);
        proxies.put(man.getUniqueId(), f.id());
    }

    void deleteMannequin(Fighter f) {
        Mannequin obj = training.remove(f.id());
        if (obj != null) {
            obj.remove();
            proxies.remove(obj.getUniqueId());
        }
    }

    void mark(Game game, Fighter source, Fighter f, int ticks) {
        var key = new Tag(source.team(), f.id());
        var old = outlines.get(key);
        Mannequin mask =
                old != null
                        ? old.mask
                        : world.spawn(
                                loc(f.pos()),
                                Mannequin.class,
                                m -> {
                                    tame(m);
                                    m.setImmovable(true);
                                    m.setVisibleByDefault(false);
                                    m.setDescription(null);
                                    m.setInvisible(true);
                                    m.setGlowing(true);
                                });
        var scale = mask.getAttribute(org.bukkit.attribute.Attribute.SCALE);
        if (scale != null) scale.setBaseValue(f.scale());
        if (old == null)
            for (Fighter viewer : game.players()) {
                if (!viewer.present() || !source.ally(viewer)) continue;
                Player p = Bukkit.getPlayer(viewer.id());
                if (p != null) p.showEntity(plugin, mask);
            }
        proxies.put(mask.getUniqueId(), f.id());
        outlines.put(key, new Mark(mask, f, game.now() + ticks));
    }

    void tick(int now) {
        outlines.values()
                .removeIf(
                        o -> {
                            if (now >= o.expiry || !o.player.alive()) {
                                proxies.remove(o.mask.getUniqueId());
                                o.mask.remove();
                                return true;
                            }
                            o.mask.teleport(
                                    loc(o.player.pos()).setDirection(Kit.vector(o.player.aim())));
                            return false;
                        });
    }

    boolean move(long key, Model type, Vec pos, Vec dir) {
        Location l = loc(pos);
        if (dir.length() > .001) l.setDirection(Kit.vector(dir));
        Entity obj = entities.get(key);
        if (obj != null && obj.isValid()) {
            obj.teleport(l);
            return false;
        }
        Entity spawned =
                switch (type) {
                    case SLIME ->
                            world.spawn(
                                    l,
                                    Slime.class,
                                    e -> {
                                        tame(e);
                                        e.setSize(1);
                                    });
                    case GOLEM -> world.spawn(l, Snowman.class, Visuals::tame);
                    case BEE -> world.spawn(l, Bee.class, Visuals::tame);
                    case FAIRY ->
                            world.spawn(
                                    l,
                                    Allay.class,
                                    m -> {
                                        tame(m);
                                        var size =
                                                m.getAttribute(
                                                        org.bukkit.attribute.Attribute.SCALE);
                                        if (size != null) size.setBaseValue(.56);
                                        m.setCanPickupItems(false);
                                    });
                    case WOLF -> world.spawn(l, Wolf.class, Visuals::tame);
                    default ->
                            world.spawn(
                                    l,
                                    ItemDisplay.class,
                                    e -> {
                                        tame(e);
                                        e.setItemStack(
                                                ItemStack.of(
                                                        switch (type) {
                                                            case ARROW, RAIN_ARROW ->
                                                                    Material.ARROW;
                                                            case ROCKET, RAIN_ROCKET ->
                                                                    Material.FIREWORK_ROCKET;
                                                            case SNOW -> Material.SNOWBALL;
                                                            case PEARL -> Material.ENDER_PEARL;
                                                            default -> Material.PRISMARINE_CRYSTALS;
                                                        }));
                                        e.setTeleportDuration(1);
                                        e.setBillboard(Display.Billboard.CENTER);
                                        e.setBrightness(new Display.Brightness(15, 15));
                                        var transform = new Matrix4f();
                                        switch (type) {
                                            case RAIN_ARROW ->
                                                    transform
                                                            .rotateZ((float) Math.PI / 4)
                                                            .scale(1.32f);
                                            case RAIN_ROCKET ->
                                                    transform.rotateZ((float) Math.PI).scale(1.15f);
                                            case ROCKET -> transform.scale(1.28f);
                                            case ARROW -> transform.scale(1.15f);
                                            case SHARD -> transform.scale(.64f);
                                            default -> transform.scale(.86f);
                                        }
                                        e.setTransformationMatrix(transform);
                                    });
                };
        entities.put(key, spawned);
        return true;
    }

    void hide(long id) {
        var e = entities.remove(id);
        if (e != null) e.remove();
    }

    void clear() {
        entities.values().forEach(Entity::remove);
        entities.clear();
        training.values().forEach(Entity::remove);
        training.clear();
        outlines.values().forEach(m -> m.mask.remove());
        outlines.clear();
        proxies.clear();
    }
}
