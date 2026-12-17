package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.EffectShapes.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * Personal card and match transitions are aligned to the camera; no firework entities or timed
 * tasks.
 */
final class RoundEffects {
    private static final DustOptions SILVER = fade(0xF0FAFF, 0x7BB7E1, 1.15f),
            GOLD = fade(0xFFF3AC, 0xFF9D28, 1.32f),
            PRISM = fade(0xF5B6FF, 0x8778FF, 1.35f),
            MINT = fade(0xA4FFDE, 0x34E8C4, 1.46f),
            ALERT = fade(0xFFD37A, 0xE63C38, 1.56f);
    private static final DustOptions[] SPECTRUM = {PRISM, SILVER, MINT, GOLD};
    private final Game game;
    private final EffectAudience audience;
    private final Map<UUID, Vec> previous = new HashMap<>();
    private int epoch = -1, start;

    RoundEffects(Game game, EffectAudience audience) {
        this.game = game;
        this.audience = audience;
    }

    void clear() {
        previous.clear();
        epoch = -1;
    }

    private record Camera(Vec center, Plane plane) {
        static Camera of(Player p, double distance) {
            var eye = p.getEyeLocation();
            Vec facing = Kit.vector(eye.getDirection()).unit();
            return new Camera(Kit.feet(eye).add(facing.times(distance)), Plane.facing(facing));
        }

        Vec at(double x, double y) {
            return center.add(plane.offset(x, y));
        }
    }

    void card(Player player, Augment.Grade grade) {
        audience.only(
                player,
                v -> {
                    if (v.simple()) return;
                    Camera c = Camera.of(player, 2.15);
                    // Leave the crosshair open even for /ab give during a fight.
                    Vec mid = c.at(0, -.56);
                    int corners =
                            switch (grade) {
                                case SILVER -> 4;
                                case GOLD -> 6;
                                case PRISM -> 8;
                            };
                    var color =
                            switch (grade) {
                                case SILVER -> SILVER;
                                case GOLD -> GOLD;
                                case PRISM -> PRISM;
                            };
                    double r = .22 + .025 * corners;
                    for (int i = 0; i < corners; i++) {
                        double angle = Math.PI / 2 + TAU * i / corners;
                        DustOptions tint = grade == Augment.Grade.PRISM ? SPECTRUM[i % 4] : color;
                        Vec tip = mid.add(c.plane.polar(angle, r));
                        Vec start = mid.add(c.plane.polar(angle, .105));
                        v.streak(start, tip, tint.getColor(), 6 + i % 3);
                        v.dot(tip, tint, false);
                        if (corners >= 6)
                            v.dot(
                                    mid.add(c.plane.polar(angle + Math.PI / corners, r * .58)),
                                    SILVER,
                                    false);
                    }
                    v.particles(
                            mid,
                            grade == Augment.Grade.PRISM ? Particle.END_ROD : Particle.GLOW,
                            7,
                            .19,
                            .09,
                            .034,
                            false);
                });
    }

    void tick() {
        if (game.epoch() != epoch) {
            epoch = game.epoch();
            start = game.now();
            previous.clear();
        }
        int age = game.now() - start;
        switch (game.phase()) {
            case FIGHT, OVERTIME -> {
                boolean overtime = game.phase() == Game.Phase.OVERTIME;
                if (age == 0) arrival(overtime);
                else status();
            }
            case ROUND_END, RESULT -> {
                if (age == 0
                        || game.phase() == Game.Phase.RESULT
                                && (age == 10 || age == 22 || age == 36)) celebrate(age);
            }
            default -> {}
        }
    }

    private void arrival(boolean overtime) {
        for (Fighter f : game.players()) {
            if (!f.alive()) continue;
            Player p = PaperArena.player(f);
            if (p == null) continue;
            Vec at = f.pos().up(.12);
            audience.only(
                    p,
                    v -> {
                        if (v.simple()) return;
                        DustOptions color = overtime ? ALERT : MINT;
                        rays(v, at, 12, 1.82, .13, 0, color, 8);
                        for (int i = 0; i < 8; i++) {
                            Vec edge = at.add(radial(i * TAU / 8, 1.17));
                            v.streak(
                                    edge.up(overtime ? 2.75 : 0),
                                    edge.up(overtime ? 0 : 1.56),
                                    color.getColor(),
                                    8 + i % 3);
                        }
                        v.particles(
                                at.up(.15),
                                overtime ? Particle.FLAME : Particle.GLOW,
                                18,
                                .75,
                                .24,
                                .06,
                                false);
                    });
        }
    }

    /** Low-frequency, staggered accents follow the current state and stop immediately on death. */
    private void status() {
        int now = game.now();
        int slot = 0;
        for (Fighter f : game.players()) {
            int beat = now + slot++;
            if (!f.alive()) {
                previous.remove(f.id());
                continue;
            }
            Vec at = f.pos();
            Vec prev = previous.put(f.id(), at);
            boolean shield = beat % 5 == 0 && f.shield() > 0;
            boolean bound = beat % 3 == 0 && f.rooted(now);
            boolean run =
                    beat % 3 == 0
                            && f.hasted(now)
                            && prev != null
                            && prev.distanceSq(at) < 2.25
                            && prev.minus(at).horizontal().length() > .07;
            if (!shield && !bound && !run) continue;
            audience.near(
                    at,
                    16,
                    v -> {
                        if (v.simple() || v.room(false) < 3) return;
                        if (shield) {
                            for (int i = 0; i < 3; i++) {
                                double angle = now * .14 + i * TAU / 3;
                                Vec shard =
                                        at.add(radial(angle, .69))
                                                .up(.74 + .22 * Math.sin(angle * 2));
                                v.streak(
                                        shard,
                                        at.add(radial(angle + .59, .69)).up(1.02),
                                        SILVER.getColor(),
                                        5);
                            }
                        }
                        if (bound)
                            for (int i = 0; i < 4; i++)
                                v.dot(
                                        at.add(radial(i * TAU / 4 + now * .28, .58)).up(.24),
                                        ALERT,
                                        false);
                        if (run) {
                            Vec dir = at.minus(prev).horizontal().unit();
                            Vec side = new Vec(-dir.z(), 0, dir.x()).times(.24);
                            Vec root = prev.up(.19);
                            v.streak(
                                    root.add(side),
                                    root.add(side).minus(dir.times(.89)),
                                    MINT.getColor(),
                                    5);
                            v.streak(
                                    root.minus(side),
                                    root.minus(side).minus(dir.times(.68)),
                                    SILVER.getColor(),
                                    4);
                        }
                    });
        }
    }

    private void celebrate(int age) {
        boolean result = game.phase() == Game.Phase.RESULT;
        Set<Integer> winners = game.winners();
        for (Fighter f : game.players()) {
            Player p = PaperArena.player(f);
            if (p == null) continue;
            boolean won = winners.contains(f.team());
            audience.only(
                    p,
                    v -> {
                        if (v.simple()) return;
                        Camera c = Camera.of(p, 6);
                        if (age == 0) {
                            for (int i = 0; i < 12; i++) {
                                double x = (i < 6 ? -1 : 1) * (1.5 + i % 6 * .32);
                                v.streak(
                                        c.at(x, -1.85),
                                        c.at(x * 1.2, .8 + i % 3 * .36),
                                        (won ? GOLD : MINT).getColor(),
                                        12 + i % 4);
                            }
                        } else if (result && won) {
                            double x = age == 36 ? 0 : age == 10 ? -2.25 : 2.25;
                            Vec center = c.at(x, age == 36 ? 1.5 : .72);
                            int n = age == 36 ? 18 : 12;
                            for (int i = 0; i < n; i++) {
                                double angle = i * TAU / n + .22;
                                Vec ray = c.plane.polar(angle, (i % 2 == 0 ? 1.36 : .75));
                                v.streak(
                                        center,
                                        center.add(ray),
                                        SPECTRUM[i % 4].getColor(),
                                        10 + i % 3);
                                v.dot(center.add(ray), i % 2 == 0 ? GOLD : PRISM, false);
                            }
                            v.particles(center, Particle.FIREWORK, 22, .42, .32, .095, false);
                            v.particles(center, Particle.CHERRY_LEAVES, 12, .78, .55, .055, false);
                            v.sound(
                                    center,
                                    "entity.firework_rocket.twinkle",
                                    .32f,
                                    age == 36 ? 1.4f : 1.16f,
                                    8,
                                    true);
                        }
                    });
        }
    }
}
