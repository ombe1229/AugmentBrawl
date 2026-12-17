package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import java.util.*;

/** Reactions run on their own branch and never re-enter an ancestor proc. */
final class OnHit {
    private final Battle g;
    private final Tuning t;
    private final Combat combat;

    OnHit(Battle g, Combat combat) {
        this.g = g;
        this.t = g.t;
        this.combat = combat;
    }

    private boolean proc(Fighter owner, Augment a, Path path) {
        return !path.contains(owner, a) && owner.trigger(a, g.now);
    }

    double heal(Fighter source, Fighter target, double base, Path path, boolean natural) {
        if (base <= 0 || !target.alive()) return 0;
        var l = target.l;
        double boosted = base * (1 + source.add(G04, "bonus") / 100);
        double applied = Math.max(0, Math.min(boosted, target.maxHealth() - l.hp));
        if (!natural && target.has(S21) && boosted > applied)
            combat.shield(
                    target,
                    target,
                    S21,
                    (boosted - applied) * t.pct(S21, "ratio"),
                    t.ticks(S21, "time"));
        if (applied <= 0) return 0;
        l.hp += applied;
        source.restored += applied;
        if (source != target && target.ally(source)) l.aid.put(source.id(), g.now);
        if (applied >= .5) g.arena.cue(Arena.Cue.HEAL, target.pos().up(1.05));
        if (source.has(G04)) source.feedback().add(g.now, "추가 치유", Math.max(0, applied - base));
        if (natural && target.has(S08) && g.now - l.lastFight < 100) {
            target.feedback().add(g.now, "숨고르기", applied);
            target.feedback().highlight(g.now, applied);
            g.arena.signal(target, S08, target.pos());
        }
        if (target.has(P18)) {
            double need = t.v(P18, "threshold");
            if (l.healing < need && l.healing + applied >= need)
                g.arena.signal(target, P18, target.pos());
            l.healing += applied;
        }
        return applied;
    }

    private boolean receivesLight(Fighter target) {
        if (target.hp() < target.maxHealth()) return true;
        if (!target.has(S21) || t.v(S21, "ratio") <= 0) return false;
        for (var s : target.l.shields)
            if (s.skill == S21 && s.owner == target && s.expires > g.now)
                return s.amount < t.v(S21, "cap");
        return t.v(S21, "cap") > 0;
    }

    private void fairy(Fighter f) {
        var life = f.l;
        if (life.fairy == null) return;
        if (g.now >= life.fairyUntil || !f.alive()) {
            g.arena.hide(life.fairyKey);
            life.fairy = null;
            return;
        }
        Fighter other = null;
        for (Fighter p : g.players) {
            if (p == f
                    || !p.alive()
                    || !f.ally(p)
                    || f.pos().distance(p.pos()) > t.v(S25, "radius")
                    || !receivesLight(p)) continue;
            if (other == null || p.hp() / p.maxHealth() < other.hp() / other.maxHealth()) other = p;
        }
        if (receivesLight(f) || other != null) {
            Path path = life.fairy;
            life.fairy = null;
            f.trigger(S25, g.now);
            g.arena.hide(life.fairyKey);
            heal(f, f, t.v(S25, "heal"), path, false);
            if (other != null)
                combat.healFrom(f, other, t.v(S25, "heal"), path, S25, f.pos().up(1.18));
            return;
        }
        if (g.now % 2 == 0) {
            Vec shoulder = f.aim().horizontal().unit().rotate(1.57).times(.62);
            g.arena.model(
                    life.fairyKey,
                    Arena.Model.FAIRY,
                    f.pos().add(shoulder).up(1.3 * f.scale() + Math.sin(g.now * .23) * .10),
                    f.aim());
        }
    }

    void attack(Fighter f, Fighter e, Combat.Hit hit, double before, double dealt) {
        int now = g.now;
        Path path = hit.path();
        var l = f.l;
        Vec impact = e.pos();
        if (dealt > 0
                && l.fairy == null
                && f.ready(S25, now)
                && !path.contains(f, S25)
                && t.v(S25, "heal") > 0) {
            l.fairy = path.child(f, S25);
            l.fairyUntil = now + t.ticks(S25, "time");
            l.fairyKey = g.nextId();
            fairy(f);
        }
        if (f.has(G17) && dealt > 0 && !path.contains(f, G17)) {
            var hits = l.storm.computeIfAbsent(e.id(), k -> new ArrayDeque<>());
            hits.addLast(new Fighter.Sample(now, dealt));
            combat.trim(hits, t.ticks(G17, "window"));
            if (hits.stream().mapToDouble(Fighter.Sample::amount).sum() >= t.v(G17, "threshold")
                    && proc(f, G17, path)) {
                hits.clear();
                Path next = path.child(f, G17);
                g.arena.cue(Arena.Cue.WARN, impact);
                double radius = t.v(G17, "radius");
                int delay = t.ticks(G17, "delay");
                g.arena.ring(G17, impact, radius);
                if (delay >= 4) g.laterLife(f, delay / 2, () -> g.arena.pulse(G17, impact, radius));
                g.laterLife(
                        f,
                        delay,
                        () -> {
                            g.arena.cue(Arena.Cue.STRIKE, impact);
                            g.in(
                                    impact,
                                    radius,
                                    other ->
                                            combat.effect(
                                                    f,
                                                    other,
                                                    G17,
                                                    t.v(G17, "damage"),
                                                    next,
                                                    false,
                                                    impact));
                        });
            }
        }
        if (before >= e.maxHealth() * .5 && e.hp() < e.maxHealth() * .5 && proc(f, G20, path)) {
            g.arena.ring(G20, f.pos(), t.v(G20, "radius"));
            g.in(
                    f.pos(),
                    t.v(G20, "radius"),
                    p -> {
                        if (f.ally(p)) {
                            p.haste(G20, now + t.ticks(G20, "time"));
                            if (f != p) g.arena.link(G20, f.pos().up(.52), p.pos().up(.36));
                        }
                    });
        }
        if (f.has(G21) && dealt > 0 && !path.contains(f, G21)) {
            l.damageWell += dealt;
            if (l.damageWell >= t.v(G21, "threshold") && proc(f, G21, path)) {
                l.damageWell -= t.v(G21, "threshold");
                g.fields.zone(f, G21, f.pos(), path.child(f, G21));
            }
        }
        Combat.Rocket rocket = hit.rocket();
        boolean firstPacket = rocket == null || !rocket.hurt;
        if (rocket != null && dealt > 0) rocket.hurt = true;
        if (f.has(P15) && firstPacket && dealt > 0 && !path.contains(f, P15)) {
            Integer prev = l.lightning.put(e.id(), now);
            if (prev != null && now - prev <= t.ticks(P15, "window") && proc(f, P15, path)) {
                l.lightning.remove(e.id());
                Path next = path.child(f, P15);
                Set<UUID> touched = new HashSet<>();
                Fighter node = e;
                Vec origin = f.pos();
                for (int hop = 0; hop < 3 && node != null; hop++) {
                    touched.add(node.id());
                    if (hop == 0) g.arena.cue(Arena.Cue.STRIKE, node.pos());
                    else g.arena.link(P15, origin.up(1), node.pos().up(1));
                    combat.effect(f, node, P15, t.v(P15, "damage"), next, false, origin);
                    origin = node.pos();
                    node = g.nearestEnemy(f, origin, t.v(P15, "radius"), touched);
                }
            }
        }
        if (f.has(P16) && dealt > 0 && !path.contains(f, P16)) {
            l.damageGolem += dealt;
            if (l.damageGolem >= t.v(P16, "threshold") && proc(f, P16, path)) {
                l.damageGolem -= t.v(P16, "threshold");
                g.fields.summon(f, P16, null, path.child(f, P16));
            }
        }
    }

    void defend(Fighter attacker, Fighter f, Combat.Hit hit, double lost, double oldHp) {
        int now = g.now;
        Path path = hit.path();
        var l = f.l;
        if (l.hp <= f.maxHealth() * t.pct(S19, "threshold")
                && oldHp > f.maxHealth() * t.pct(S19, "threshold")
                && proc(f, S19, path)) {
            int ticks = t.ticks(S19, "time");
            int parts = Math.max(1, ticks / 20);
            Path next = path.child(f, S19);
            for (int i = 1; i <= parts; i++)
                g.laterLife(
                        f,
                        ticks * i / parts,
                        () -> heal(f, f, t.v(S19, "heal") / parts, next, false));
        }
        if (proc(f, S22, path)) {
            f.haste(S22, now + t.ticks(S22, "time"));
            g.arena.cue(Arena.Cue.HASTE, f.pos());
        }
        if (attacker.alive() && proc(f, G19, path))
            g.fields.summon(f, G19, attacker, path.child(f, G19));
        if (f.has(P19) && lost > 0 && !path.contains(f, P19)) {
            l.damageStorm += lost;
            if (l.damageStorm >= t.v(P19, "threshold") && proc(f, P19, path)) {
                l.damageStorm -= t.v(P19, "threshold");
                g.fields.zone(f, P19, f.pos(), path.child(f, P19));
            }
        }
        double low = f.maxHealth() * t.pct(P22, "threshold");
        if (l.hp < low && oldHp >= low) {
            g.in(
                    f.pos(),
                    t.v(P22, "radius"),
                    p -> {
                        if (f.ally(p) && proc(p, P22, path)) {
                            l.wolfUntil = now + t.ticks(P22, "time");
                            g.fields.summon(p, P22, f, path.child(p, P22));
                        }
                    });
        }
    }

    void tick(Fighter f) {
        int now = g.now;
        var l = f.l;
        fairy(f);
        // Dealing damage affects regeneration, but only health loss interrupts G10.
        if (f.has(G10)
                && now - l.lastHealthLoss >= t.ticks(G10, "wait")
                && !l.haste.containsKey(G10)) {
            f.haste(G10, Integer.MAX_VALUE);
            g.arena.cue(Arena.Cue.HASTE, f.pos());
        }
        int quiet = now - l.lastFight;
        int delay = f.regenerationDelay();
        if (quiet >= 100) l.engaged = false;
        if (f.has(S18) && quiet >= t.ticks(S18, "wait")) l.firstSnow = true;
        if (quiet >= delay) {
            if (!l.regenStarted) {
                l.regenStarted = true;
                if (f.has(S21)) combat.shield(f, f, S21, t.v(S21, "shield"), t.ticks(S21, "time"));
            }
            if ((quiet - delay) % 20 == 0 && l.hp < f.maxHealth())
                heal(f, f, f.maxHealth() * .05, g.path(), true);
        }
        if (f.has(P06) && (now - l.born) % 20 == 0) {
            double applied =
                    heal(f, f, f.maxHealth() * t.pct(P06, "regen"), g.path().child(f, P06), false);
            f.feedback().add(now, "재생", applied);
        }
        if (!l.hibernateUsed && quiet >= t.ticks(P20, "wait") && f.trigger(P20, now)) {
            l.hibernateUsed = true;
            heal(f, f, t.v(P20, "heal"), g.path().child(f, P20), false);
            combat.shield(f, f, P20, t.v(P20, "shield"), t.ticks(P20, "time"));
        }
        if (l.snow < f.snowCap() && l.snowAt > 0 && l.snowAt <= now) {
            l.snow++;
            l.snowAt = l.snow == f.snowCap() ? 0 : now + f.snowInterval();
        }
    }
}
