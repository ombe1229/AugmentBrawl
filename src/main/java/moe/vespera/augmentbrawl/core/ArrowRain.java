package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import java.util.*;

/** The telegraph, falling models and hits all belong to the firing life and the original volley. */
final class ArrowRain {
    private final Battle g;
    private final List<Wave> waves = new ArrayList<>();
    private static final int WAVES = 3;
    private static final double HEIGHT = 7;

    ArrowRain(Battle g) {
        this.g = g;
    }

    void start(Volley shot, Vec impact) {
        int count = g.t.count(G31, "arrows");
        int delay = g.t.ticks(G31, "delay");
        int spacing = g.t.ticks(G31, "interval");
        double radius = g.t.v(G31, "radius");
        Vec center =
                g.arena
                        .obstruction(impact.up(.08), impact.up(-3.5))
                        .map(p -> p.up(.16))
                        .orElse(impact);
        Path path = shot.path.child(shot.owner, G31);
        if (shot.rockets) path = path.child(shot.owner, P32);
        g.arena.ring(G31, center, radius);
        for (int i = 0; i < WAVES; i++) {
            int arrows = count / WAVES + (i < count % WAVES ? 1 : 0);
            waves.add(
                    new Wave(
                            shot,
                            path,
                            center,
                            radius,
                            arrows,
                            i,
                            g.now + delay + i * spacing,
                            Math.min(8, delay)));
        }
    }

    void tick() {
        for (var it = waves.iterator(); it.hasNext(); ) {
            Wave wave = it.next();
            if (!g.live(wave.owner, wave.life) || wave.tick()) {
                wave.hide();
                it.remove();
            }
        }
    }

    void clear() {
        waves.forEach(Wave::hide);
        waves.clear();
    }

    private final class Wave {
        final Fighter owner;
        final Path path;
        final int life, landing, fall;
        final Vec center;
        final double radius;
        final boolean rockets;
        final Vec[] points;
        final long[] keys;

        Wave(
                Volley volley,
                Path path,
                Vec center,
                double radius,
                int count,
                int phase,
                int landing,
                int fall) {
            owner = volley.owner;
            life = owner.serial;
            rockets = volley.rockets;
            this.path = path;
            this.center = center;
            this.radius = radius;
            this.landing = landing;
            this.fall = fall;
            points = new Vec[count];
            keys = new long[count];
            for (int i = 0; i < count; i++) {
                keys[i] = g.nextId();
                // Keep one dart on the marker. Rotate successive rings without changing combat RNG.
                double angle = phase * 1.1 + i * 2.399963;
                double spread = radius * Math.sqrt((double) i / count);
                Vec high = center.add(Math.cos(angle) * spread, HEIGHT, Math.sin(angle) * spread);
                points[i] =
                        g.arena
                                .obstruction(high, high.up(-HEIGHT - 1.6))
                                .map(p -> p.up(.16))
                                .orElse(high.up(-HEIGHT));
            }
        }

        boolean tick() {
            int left = landing - g.now;
            if (left > fall) return false;
            if (left == Math.min(fall, 4)) g.arena.signal(owner, G31, center);
            if (left > 0) {
                Vec down = new Vec(0, -1, 0);
                for (int i = 0; i < points.length; i++) {
                    Vec at = points[i].up(HEIGHT * left / fall);
                    g.arena.model(
                            keys[i],
                            rockets ? Arena.Model.RAIN_ROCKET : Arena.Model.RAIN_ARROW,
                            at,
                            down);
                    g.arena.trail(
                            owner,
                            rockets ? Arena.Model.RAIN_ROCKET : Arena.Model.RAIN_ARROW,
                            at,
                            at.up(-HEIGHT / fall));
                }
                return false;
            }
            g.arena.pulse(G31, center, radius);
            if (rockets) for (Vec point : points) g.arena.firework(owner, point.up(.25), true);
            for (Fighter enemy : g.players) {
                if (!g.live(owner, life) || !g.combat.valid(owner, enemy)) continue;
                Vec delta = enemy.pos().minus(center);
                if (delta.horizontal().length() > radius || Math.abs(delta.y()) > radius + 1.8)
                    continue;
                // A roof blocks incoming rain. A player can move out of the ring between waves.
                Vec head = enemy.eye();
                if (g.arena.obstruction(head.up(HEIGHT), head).isPresent()) continue;
                double damage = g.t.v(G31, "damage");
                if (rockets) damage *= g.t.pct(P32, "direct") + splash(enemy);
                g.combat.effect(owner, enemy, G31, damage, path, true, head.up(HEIGHT));
            }
            return true;
        }

        // Many visual rockets can overlap. A wave may contribute one splash per player.
        private double splash(Fighter enemy) {
            double reach = g.t.v(P32, "radius");
            for (Vec point : points) {
                Vec feet = enemy.pos().up(.2);
                if (point.distanceSq(feet) <= reach * reach
                        && g.arena.obstruction(point, feet).isEmpty())
                    return g.t.pct(P32, "splash");
            }
            return 0;
        }

        void hide() {
            for (long key : keys) g.arena.hide(key);
        }
    }
}
