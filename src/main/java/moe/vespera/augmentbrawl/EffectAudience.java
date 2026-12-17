package moe.vespera.augmentbrawl;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.*;
import java.util.function.Consumer;

/** Main-thread, per-round, per-viewer limits. No effect schedules work beyond the match. */
final class EffectAudience {
    private final World world;
    private final Game game;
    private final Map<UUID, View> views = new HashMap<>();
    private final Map<Material, BlockData> fragments = new EnumMap<>(Material.class);
    private int frame = -1;

    EffectAudience(World world, Game game) {
        this.world = world;
        this.game = game;
    }

    private void refresh() {
        int now = game.now();
        if (frame == now) return;
        frame = now;
        for (Player p : world.getPlayers()) {
            Fighter f = game.player(p.getUniqueId());
            if (f != null && f.present())
                views.computeIfAbsent(p.getUniqueId(), id -> new View(p, f, fragments)).begin(now);
        }
        views.values().removeIf(v -> v.tick != now);
    }

    void near(Vec center, double range, Consumer<View> draw) {
        near(null, center, range, draw);
    }

    void near(Fighter shooter, Vec center, double range, Consumer<View> draw) {
        refresh();
        for (View view : views.values()) {
            if (view.pos.distanceSq(center) <= range * range && view.active(world))
                view.render(shooter, draw);
        }
    }

    void local(Player p, String key, float volume, float pitch, int cooldown) {
        only(p, v -> v.sound(v.pos, key, volume, pitch, cooldown, true));
    }

    void only(Player p, Consumer<View> draw) {
        refresh();
        var v = views.get(p.getUniqueId());
        if (v != null && v.active(world)) v.render(null, draw);
    }

    void playerSound(
            Vec at, Player attacker, Player victim, String key, float volume, int cooldown) {
        near(
                at,
                16,
                v -> {
                    boolean involved = v.player.equals(attacker) || v.player.equals(victim);
                    v.sound(at, key, volume, 1, cooldown, involved, SoundCategory.PLAYERS);
                });
    }

    void clear() {
        frame = -1;
        views.clear();
    }

    static final class View {
        private final Player player;
        private final Fighter fighter;
        private final Map<String, Integer> ready = new HashMap<>();
        private final Map<Material, BlockData> fragments;
        private int tick = -1, packets, particles, shared, personal;
        private int credits = 6;
        private int nextBolt, nextBurst;
        private Vec pos;
        private boolean low, warning;
        private ShotSight sight;

        View(Player player, Fighter fighter, Map<Material, BlockData> fragments) {
            this.player = player;
            this.fighter = fighter;
            this.fragments = fragments;
        }

        boolean active(World world) {
            return fighter.present() && player.getWorld() == world;
        }

        private void render(Fighter shooter, Consumer<View> draw) {
            ShotSight saved = sight;
            sight = shooter == fighter ? new ShotSight(fighter.eye(), fighter.aim()) : null;
            try {
                draw.accept(this);
            } finally {
                sight = saved;
            }
        }

        boolean obscuresAim(Vec p, double spread) {
            return sight != null && !warning && sight.covers(p, spread);
        }

        void begin(int now) {
            credits = Math.min(6, credits + now - tick);
            tick = now;
            low = Feedback.reduced(player);
            pos = Kit.feet(player.getLocation());
            packets = particles = shared = personal = 0;
        }

        // Native thunder is produced by the client and bypasses our per-player volume slider.
        boolean wantsBolt() {
            return !low && tick >= nextBolt && Feedback.volume(player) == 100;
        }

        void showBolt(Plugin plugin, LightningStrike bolt) {
            player.showEntity(plugin, bolt);
            nextBolt = tick + 6;
        }

        boolean wantsFirework() {
            return !low && tick >= nextBurst && Feedback.volume(player) == 100 && room(true) >= 4;
        }

        void showFirework(Plugin plugin, Firework rocket) {
            player.showEntity(plugin, rocket);
            player.sendEntityEffect(EntityEffect.FIREWORK_EXPLODE, rocket);
            nextBurst = tick + 5;
            packets += 4;
            particles += 45;
        }

        boolean simple() {
            return low;
        }

        Vec position() {
            return pos;
        }

        // A field refresh may not use the last spark and perimeter reserved for incoming lightning.
        int room(boolean important) {
            int limit = important ? (low ? 26 : 53) : (low ? 12 : 38);
            if (warning) limit = low ? 32 : 64;
            return Math.max(0, Math.min(limit - packets, remaining(important)));
        }

        // Each packet can create dozens of particles. Leave room for the danger markers
        // even if several large bursts happen in the same frame.
        private int remaining(boolean important) {
            int limit = important ? (low ? 72 : 264) : (low ? 40 : 200);
            if (warning) limit = low ? 96 : 320;
            return limit - particles;
        }

        void warning(Runnable draw) {
            warning = true;
            try {
                draw.run();
            } finally {
                warning = false;
            }
        }

        void particles(
                Vec at,
                Particle particle,
                int count,
                double spread,
                double speed,
                boolean important) {
            particles(at, particle, count, spread, spread * .7, speed, important);
        }

        void particles(
                Vec at,
                Particle particle,
                int count,
                double width,
                double height,
                double speed,
                boolean important) {
            emit(at, particle, count, width, height, speed, important, null);
        }

        private <T> void emit(
                Vec at,
                Particle particle,
                int count,
                double width,
                double height,
                double speed,
                boolean important,
                T data) {
            if (room(important) < 1) return;
            // Test before debiting the view budget. Wide or moving clouds can drift into view.
            if (obscuresAim(at, 1.5 * Math.max(width, height) + 2 * speed)) return;
            int amount = Math.min(remaining(important), low ? Math.max(1, count / 3) : count);
            packets++;
            particles += amount;
            player.spawnParticle(
                    particle,
                    at.x(),
                    at.y() + Terrain.BASE,
                    at.z(),
                    amount,
                    width,
                    height,
                    width,
                    speed,
                    data);
        }

        void dot(Vec at, Particle.DustOptions color, boolean important) {
            if (room(important) < 1) return;
            if (low && color.getSize() > 1) color = new Particle.DustOptions(color.getColor(), 1);
            Particle kind =
                    color instanceof Particle.DustTransition
                            ? Particle.DUST_COLOR_TRANSITION
                            : Particle.DUST;
            emit(at, kind, 1, 0, 0, 0, important, color);
        }

        // The client animates this segment for its whole lifetime from one packet.
        void streak(Vec from, Vec to, Color color, int ticks) {
            if (low || room(false) == 0) return;
            if (sight != null && !warning && sight.crosses(from, to)) return;
            Location end = new Location(player.getWorld(), to.x(), to.y() + Terrain.BASE, to.z());
            emit(from, Particle.TRAIL, 1, 0, 0, 0, false, new Particle.Trail(end, color, ticks));
        }

        void chips(Vec at, Material material, int count, double width, double height) {
            if (low || room(false) == 0) return;
            emit(
                    at,
                    Particle.BLOCK,
                    count,
                    width,
                    height,
                    .18,
                    false,
                    fragments.computeIfAbsent(material, m -> m.createBlockData()));
        }

        void sound(Vec at, String key, float gain, float pitch, int cooldown, boolean direct) {
            sound(at, key, gain, pitch, cooldown, direct, SoundCategory.MASTER);
        }

        void sound(
                Vec at,
                String key,
                float gain,
                float pitch,
                int cooldown,
                boolean direct,
                SoundCategory category) {
            if (tick < ready.getOrDefault(key, 0)) return;
            if (!warning && (direct ? personal >= 2 : shared >= 2 || credits < 3)) return;
            int level = Feedback.volume(player);
            if (level == 0 || pos.distanceSq(at) > 16 * 16) return;
            if (direct) personal++;
            else shared++;
            ready.put(key, tick + cooldown);
            player.playSound(
                    new Location(player.getWorld(), at.x(), Terrain.BASE + at.y(), at.z()),
                    key,
                    category,
                    gain * level * .01f,
                    pitch);
            if (!direct) credits -= 3;
        }
    }
}
