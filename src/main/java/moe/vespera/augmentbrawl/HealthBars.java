package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Ui.*;

import moe.vespera.augmentbrawl.core.*;

import net.kyori.adventure.text.Component;

import org.bukkit.*;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.joml.Matrix4f;

import java.util.*;

/** The combat engine is authoritative. Only the trailing edge is animated. */
final class HealthBars {
    private static final int EMPTY = 0x495567;
    private static final int RANGE = 24;
    private final Plugin plugin;
    private final PaperArena arena;
    private final Map<UUID, Bar> bars = new HashMap<>();

    HealthBars(Plugin plugin, PaperArena arena) {
        this.plugin = plugin;
        this.arena = arena;
    }

    static final class Trail {
        private int lastHit;
        private double top, bottom;

        void hit(double hp, double lost, int now) {
            if (lost <= 0) return;
            top = hp <= 0 ? 0 : Math.max(edge(hp + lost, now), hp + lost);
            bottom = hp;
            lastHit = now;
        }

        double edge(double hp, int now) {
            int age = now - lastHit;
            // Hold for two ticks, then spend eight ticks catching up to the real health.
            double progress = Math.clamp((age - 2) / 8.0, 0, 1);
            double edge = top + (bottom - top) * progress;
            return Math.max(hp, edge);
        }
    }

    record Meter(int hp, int max, int shield, int cells, int filled, int trailing, int tint) {
        static Meter of(double hp, double max, double shield, double edge, int cells) {
            int filled = Math.clamp((int) Math.round(cells * hp / max), hp > 0 ? 1 : 0, cells);
            int end = Math.clamp((int) Math.round(cells * edge / max), filled, cells);
            return new Meter(
                    (int) Math.ceil(hp),
                    (int) Math.ceil(max),
                    (int) Math.ceil(shield),
                    cells,
                    filled,
                    end - filled,
                    hp < max * .3 ? RED : MINT);
        }

        Component gauge(String symbol) {
            return gauge(symbol, 0);
        }

        Component gauge(String symbol, int highlighted) {
            int lit = Math.clamp(highlighted, 0, filled);
            return Component.empty()
                    .append(txt(symbol.repeat(filled - lit), tint))
                    .append(txt(symbol.repeat(lit), WHITE))
                    .append(txt(symbol.repeat(trailing), GOLD))
                    .append(txt(symbol.repeat(cells - filled - trailing), EMPTY));
        }

        Component values() {
            Component value = txt(" " + hp + "/" + max, WHITE);
            return shield == 0 ? value : value.append(txt(" ◆" + shield, BLUE));
        }

        Component overhead() {
            return Component.empty()
                    .append(
                            gauge("|")
                                    .decorate(net.kyori.adventure.text.format.TextDecoration.BOLD))
                    .append(values());
        }
    }

    private static final class Bar {
        final Trail trail = new Trail();
        final Set<UUID> viewers = new HashSet<>();
        TextDisplay label;
        Meter previous;
        Vec position;

        void remove() {
            if (label != null) label.remove();
            viewers.clear();
        }
    }

    void damage(Fighter f, double lost, int now) {
        if (lost > 0) bars.computeIfAbsent(f.id(), key -> new Bar()).trail.hit(f.hp(), lost, now);
    }

    Meter meter(Fighter f, int now, int cells) {
        Bar bar = bars.get(f.id());
        double edge = bar == null ? f.hp() : bar.trail.edge(f.hp(), now);
        return Meter.of(f.hp(), f.maxHealth(), f.shield(), edge, cells);
    }

    private Location location(Vec at) {
        return new Location(arena.world(), at.x(), Terrain.BASE + at.y(), at.z());
    }

    private TextDisplay create(Vec at, Meter meter) {
        return arena.world()
                .spawn(
                        location(at),
                        TextDisplay.class,
                        e -> {
                            e.setVisibleByDefault(false);
                            e.setPersistent(false);
                            e.setInvulnerable(true);
                            e.setGravity(false);
                            e.setBillboard(Display.Billboard.CENTER);
                            e.setSeeThrough(false);
                            e.setBackgroundColor(Color.fromARGB(184, 10, 17, 30));
                            e.setBrightness(new Display.Brightness(15, 15));
                            e.setTeleportDuration(1);
                            e.setTransformationMatrix(new Matrix4f().scale(.62f));
                            e.text(meter.overhead());
                        });
    }

    void tick(Game game) {
        if (!game.fighting()) return;
        int now = game.now();
        var eyes = new HashMap<Player, Vec>();
        for (Player viewer : arena.world().getPlayers()) {
            var observer = game.player(viewer.getUniqueId());
            if (observer != null && observer.present())
                eyes.put(viewer, Kit.feet(viewer.getEyeLocation()));
        }
        for (Fighter f : game.players()) {
            if (!f.alive()) {
                remove(f);
                continue;
            }
            Bar bar = bars.computeIfAbsent(f.id(), key -> new Bar());
            Meter meter = meter(f, now, 24);
            Vec at =
                    f.pos().up((f.sneaking() ? 1.5 : 1.8) * f.scale() + (f.sneaking() ? .58 : .63));
            if (bar.label == null || !bar.label.isValid()) {
                bar.label = create(at, meter);
                bar.viewers.clear();
            } else {
                if (!at.equals(bar.position)) bar.label.teleport(location(at));
                if (!meter.equals(bar.previous)) bar.label.text(meter.overhead());
            }
            bar.position = at;
            bar.previous = meter;
            Vec targetEye = f.eye();
            for (var entry : eyes.entrySet()) {
                Player viewer = entry.getKey();
                UUID id = viewer.getUniqueId();
                if (id.equals(f.id())) continue;
                Vec eye = entry.getValue();
                boolean visible =
                        eye.distanceSq(targetEye) <= RANGE * RANGE
                                && arena.obstruction(eye, targetEye).isEmpty();
                if (visible && bar.viewers.add(id)) viewer.showEntity(plugin, bar.label);
                if (!visible && bar.viewers.remove(id)) viewer.hideEntity(plugin, bar.label);
            }
        }
    }

    void remove(Fighter f) {
        var bar = bars.remove(f.id());
        if (bar != null) bar.remove();
    }

    void clear() {
        bars.values().forEach(Bar::remove);
        bars.clear();
    }
}
