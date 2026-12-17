package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import java.util.*;

/**
 * Round-scoped zones and cosmetic companions. Each carries the owner, life and trigger ancestry, so
 * a delayed hit cannot silently start a second chain.
 */
final class Fields {
    private final Battle g;
    private final Tuning t;
    private final List<Zone> zones = new ArrayList<>();
    private final List<Pet> pets = new ArrayList<>();
    private final List<Zone> pending = new ArrayList<>();
    private final List<Pet> incoming = new ArrayList<>();
    private boolean ticking;

    record Zone(
            Fighter owner,
            int life,
            Augment skill,
            Vec center,
            double radius,
            int start,
            int stop,
            Path path,
            Runnable release) {}

    private static final class Pet {
        final long key;
        final Fighter owner, target;
        final int life, otherLife, from, until;
        final Augment skill;
        final Path path;
        Vec pos;

        Pet(
                long key,
                Fighter owner,
                Fighter target,
                Augment skill,
                Path path,
                Vec pos,
                int start,
                int duration) {
            this.key = key;
            this.owner = owner;
            this.target = target;
            this.skill = skill;
            this.path = path;
            this.pos = pos;
            life = owner.serial;
            otherLife = target == null ? 0 : target.serial;
            from = start;
            until = start + duration;
        }
    }

    Fields(Battle g) {
        this.g = g;
        t = g.t;
    }

    void zone(Fighter f, Augment skill, Vec pos, Path path) {
        double radius =
                switch (skill) {
                    case G28 -> .92;
                    case P13 -> 1.1;
                    default -> t.v(skill, "radius");
                };
        int time = skill == P30 ? 60 : t.ticks(skill, "time");
        Runnable release = g.arena.coverGround(f, skill, pos, radius);
        Zone z = new Zone(f, f.serial, skill, pos, radius, g.now, g.now + time, path, release);
        (ticking ? pending : zones).add(z);
        g.arena.ring(skill, pos, radius);
    }

    void summon(Fighter owner, Augment skill, Fighter target, Path path) {
        Vec p =
                switch (skill) {
                    case G19 -> owner.pos().up(1.25 * owner.scale());
                    case G09 -> owner.pos().up(.35);
                    case P22 -> target.pos().add(.6, .1, 0);
                    default -> owner.pos();
                };
        if (skill == G09) target = g.nearestEnemy(owner, p, t.v(skill, "radius") + .35, Set.of());
        Pet pet = new Pet(g.nextId(), owner, target, skill, path, p, g.now, t.ticks(skill, "time"));
        (ticking ? incoming : pets).add(pet);
    }

    boolean weakened(Fighter who) {
        for (Zone z : zones)
            if (z.skill == P23
                    && !who.ally(z.owner)
                    && z.stop > g.now
                    && g.live(z.owner, z.life)
                    && z.center.distanceSq(who.pos()) <= z.radius * z.radius) return true;
        return false;
    }

    void tick() {
        ticking = true;
        try {
            for (var it = zones.iterator(); it.hasNext(); ) {
                Zone z = it.next();
                if (g.live(z.owner, z.life) && g.now <= z.stop) apply(z);
                if (!g.live(z.owner, z.life) || g.now >= z.stop) {
                    z.release.run();
                    it.remove();
                }
            }
            for (var it = pets.iterator(); it.hasNext(); ) {
                var pet = it.next();
                if (!g.live(pet.owner, pet.life)
                        || g.now > pet.until
                        || !move(pet)
                        || g.now == pet.until) {
                    g.arena.hide(pet.key);
                    it.remove();
                }
            }
        } finally {
            ticking = false;
            zones.addAll(pending);
            pending.clear();
            pets.addAll(incoming);
            incoming.clear();
        }
    }

    private void apply(Zone z) {
        int elapsed = g.now - z.start;
        var id = z.skill;
        boolean trail = id == P13 || id == G28;
        if (elapsed > 0 && elapsed % (trail ? 12 : id == P30 ? 4 : 7) == 0 && g.now < z.stop)
            g.arena.pulse(id, z.center, z.radius);
        if (id == P30 && elapsed > 0 && elapsed % 20 == 0) g.arena.cue(Arena.Cue.PULL, z.center);
        if (id == P30 && elapsed > 0 && elapsed < 20 && elapsed % 5 == 0)
            g.arena.signal(z.owner, P30, z.center);
        if (id == P23 && elapsed % 10 == 0)
            g.in(
                    z.center,
                    z.radius,
                    other -> {
                        if (other.alive() && !other.ally(z.owner) && g.now < z.stop) {
                            g.arena.signal(other, P23, other.eye().up(.51));
                            other.feedback().notice(g.now, "약화 · 주는 피해 감소", 10);
                        }
                    });
        if (id == P23 || elapsed <= 0) return;
        boolean pulse = elapsed % 20 == 0;
        if (!pulse && (id == P12 || id == G21 || id == P30)) return;
        if (!pulse && elapsed % 2 != 0 && elapsed != 1) return;
        g.in(
                z.center,
                z.radius,
                other -> {
                    Fighter src = z.owner;
                    boolean friend = src.ally(other);
                    boolean valid = g.combat.valid(src, other);
                    switch (id) {
                        case G21, P12 -> {
                            if (friend)
                                g.combat.healFrom(
                                        src, other, t.v(id, "heal"), z.path, id, z.center.up(.28));
                        }
                        case G25, S29 -> {
                            if (valid) g.combat.slow(src, other, t.pct(id, "slow"), 5);
                        }
                        case P19 -> {
                            if (valid) {
                                g.combat.slow(src, other, t.pct(id, "slow"), 5);
                                if (pulse)
                                    g.combat.effect(
                                            src,
                                            other,
                                            id,
                                            t.v(id, "damage"),
                                            z.path,
                                            false,
                                            z.center);
                            }
                        }
                        case P13 -> {
                            if (friend) other.haste(id, g.now + 4);
                            else if (valid) g.combat.slow(src, other, t.pct(id, "slow"), 5);
                        }
                        case G28 -> {
                            if (!valid && !friend) return;
                            if (src.honeyReady.getOrDefault(other.id(), 0) > g.now) return;
                            src.honeyReady.put(other.id(), g.now + t.cd(id));
                            if (friend)
                                g.combat.healFrom(
                                        src, other, t.v(id, "heal"), z.path, id, z.center.up(.18));
                            else
                                g.combat.slow(
                                        src, other, t.pct(id, "slow"), t.ticks(id, "duration"));
                        }
                        case P30 -> {
                            if (valid) {
                                Vec pull = z.center.minus(other.pos()).horizontal();
                                if (pull.length() > .1) {
                                    double distance = Math.min(t.v(id, "push"), pull.length());
                                    g.arena.velocity(
                                            other,
                                            pull.unit().times(.31 * distance).up(.1),
                                            Arena.Motion.HORIZONTAL);
                                    g.combat.cc(src, other);
                                }
                                g.combat.effect(
                                        src, other, id, t.v(id, "damage"), z.path, false, z.center);
                            }
                        }
                        default -> {}
                    }
                });
    }

    boolean swat(Fighter defender) {
        for (var it = pets.iterator(); it.hasNext(); ) {
            Pet p = it.next();
            if (p.skill != G19
                    || p.target != defender
                    || !g.live(p.owner, p.life)
                    || !g.live(defender, p.otherLife)) continue;
            Vec delta = p.pos.minus(defender.eye());
            if (delta.length() > defender.reach()
                    || delta.unit().dot(defender.aim()) < .5
                    || g.arena.obstruction(defender.eye(), p.pos).isPresent()) continue;
            it.remove();
            g.arena.hide(p.key);
            g.arena.signal(defender, G19, p.pos);
            return true;
        }
        return false;
    }

    private boolean move(Pet p) {
        var f = p.owner;
        var id = p.skill;
        int age = g.now - p.from;
        switch (id) {
            case P16 -> {
                Fighter nearest = g.nearestEnemy(f, p.pos, t.v(P16, "radius"), Set.of());
                Vec direction = nearest == null ? f.aim() : nearest.pos().minus(p.pos).unit();
                g.arena.model(p.key, Arena.Model.GOLEM, p.pos, direction);
                if (nearest != null && age % Math.max(1, t.ticks(id, "interval")) == 0)
                    g.flights.golem(f, p.pos.up(1.55), nearest, p.path);
            }
            case P22 -> {
                if (!g.live(p.target, p.otherLife)) return false;
                p.pos = p.target.pos().add(.72, .04, .4);
                g.arena.model(p.key, Arena.Model.WOLF, p.pos, p.target.aim());
                if (age % 20 == 0)
                    g.combat.healFrom(f, p.target, t.v(id, "heal"), p.path, id, p.pos.up(.56));
            }
            case G19, G09 -> {
                Fighter to = p.target;
                if (to == null || !g.live(to, p.otherLife)) return false;
                Vec delta = to.pos().up(id == G09 ? .4 : 1.25).minus(p.pos);
                if (id == G19 && age <= t.ticks(G19, "delay")) {
                    g.arena.model(
                            p.key,
                            Arena.Model.BEE,
                            p.pos.up(Math.sin(age * .5) * .12),
                            delta.unit());
                    if (age == 1) g.arena.signal(f, G19, p.pos);
                    return true;
                }
                double speed = id == G19 ? .37 : .47;
                if (delta.length() <= speed + .45) {
                    g.combat.effect(f, to, id, t.v(id, "damage"), p.path, false, p.pos);
                    return false;
                }
                Vec next = p.pos.add(delta.unit().times(speed));
                if (g.arena.solid(next)) {
                    if (g.arena.solid(next.up(.8))) return false;
                    next = next.up(.8);
                }
                p.pos = next;
                double bounce =
                        id == G09
                                ? Math.sin(Math.min(1, age / 14.0) * Math.PI) * 1.15
                                : Math.sin(age * .4) * .09;
                g.arena.model(
                        p.key,
                        id == G19 ? Arena.Model.BEE : Arena.Model.SLIME,
                        p.pos.up(bounce),
                        delta.unit());
            }
            default -> throw new IllegalArgumentException("Not a companion: " + id);
        }
        return true;
    }

    void clear() {
        for (Pet pet : pets) g.arena.hide(pet.key);
        pets.clear();
        for (Zone z : zones) z.release.run();
        for (Zone z : pending) z.release.run();
        zones.clear();
        incoming.clear();
        pending.clear();
    }
}
