package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import java.util.*;

final class Defenses {
    private final Battle g;
    private final Tuning t;
    private final Combat combat;

    Defenses(Battle g, Combat combat) {
        this.g = g;
        this.combat = combat;
        t = g.t;
    }

    double reduce(Fighter from, Fighter e, Combat.Hit hit, double raw) {
        int now = g.now;
        var l = e.l;
        double bellDamage = raw;
        if (hit.rocket() != null) {
            if (hit.type() == Combat.Type.ARROW) hit.rocket().raw = raw;
            else bellDamage += hit.rocket().raw;
        }
        if (bellDamage >= t.v(G22, "threshold")
                && (hit.rocket() == null || !hit.rocket().rang)
                && !hit.path().contains(e, G22)
                && e.trigger(G22, now)) {
            if (hit.rocket() != null) hit.rocket().rang = true;
            Path next = hit.path().child(e, G22);
            Vec at = e.pos();
            g.arena.ring(G22, at, t.v(G22, "radius"));
            g.in(
                    at,
                    t.v(G22, "radius"),
                    foe -> {
                        if (!e.ally(foe)) {
                            combat.slow(e, foe, G22);
                            combat.effect(e, foe, G22, t.v(G22, "damage"), next, false, at);
                        }
                    });
        }
        double weakened = g.fields.weakened(from) ? 1 - t.pct(P23, "reduction") : 1;
        double amount = hit.firedFrom() == null ? raw : g.flights.screen(e, hit.firedFrom(), raw);
        if (g.rules.get(WEAKEN_FIRST) == 0) amount *= weakened;
        if (e.ready(P27, now) && l.helmetUntil <= now && e.trigger(P27, now)) {
            g.arena.cue(Arena.Cue.GUARD, e.pos().up(1.45));
            l.helmetUntil = now + t.ticks(P27, "time");
            l.helmet = 0;
        }
        if (l.helmetUntil > now) {
            double stopped = amount * t.pct(P27, "reduction");
            l.helmet += stopped;
            e.feedback().add(now, "안전모", stopped);
            amount -= stopped;
        }
        Vec incoming = hit.origin().minus(e.pos()).horizontal();
        if (incoming.length() < .05) incoming = from.pos().minus(e.pos()).horizontal();
        boolean facing = e.aim().horizontal().dot(incoming) > 0;
        if (facing && e.trigger(G26, now)) {
            l.shellUntil = now + t.ticks(G26, "time");
            g.arena.cue(Arena.Cue.GUARD, e.pos().up(1).add(e.aim().times(.4)));
        }
        if (facing && l.shellUntil > now) amount *= 1 - t.pct(G26, "reduction");
        if (l.narrowUntil > now) amount *= 1 - t.pct(G14, "reduction");
        if (l.wolfUntil > now) amount *= 1 - t.pct(P22, "reduction");
        if (!e.grounded && e.has(G06)) amount = guard(e, G06, amount, "공중 방어");
        if (e.has(S07) && hit.projectile()) amount = guard(e, S07, amount, "깃털 방어");
        if (e.has(S28)) {
            Integer last = l.repeat.put(from.id(), now);
            if (last != null && now - last < t.ticks(S28, "window"))
                amount = guard(e, S28, amount, "양털 방어");
        }
        if (g.rules.get(ARMOR) == 1) amount *= .9;
        if (g.rules.get(ARMOR) == 2) {
            int kit = g.rules.get(KIT);
            int points =
                    switch (kit) {
                        case 1 -> 15;
                        case 2 -> 20;
                        default -> 7;
                    };
            int toughness = kit == 2 ? 8 : 0;
            double effective =
                    Math.min(20, Math.max(points * .2, points - amount / (2 + toughness / 4.0)));
            amount *= 1 - effective / 25;
        }
        if (g.rules.get(WEAKEN_FIRST) != 0) amount *= weakened;
        return Math.max(0, amount);
    }

    private double guard(Fighter f, Augment a, double damage, String name) {
        double stopped = damage * t.pct(a, "reduction");
        if (stopped > 0) {
            if (f.feedback().add(g.now, name, stopped)) g.arena.signal(f, a, f.pos().up(.8));
        }
        return damage - stopped;
    }

    void shield(Fighter source, Fighter target, Augment id, double amount, int duration) {
        if (amount <= 0 || duration <= 0 || !target.alive()) return;
        var layers = target.l.shields;
        int expires = g.now + duration;
        if (id == G18) target.feedback().add(g.now, "단추 보호막", amount);
        if (id == S21) {
            for (var layer : layers)
                if (layer.skill == id && layer.owner == source) {
                    double old = layer.amount;
                    layer.amount = Math.min(t.v(S21, "cap"), layer.amount + amount);
                    target.feedback().add(g.now, "저금통", layer.amount - old);
                    layer.expires = expires;
                    layers.sort(Comparator.comparingInt(s -> s.expires));
                    return;
                }
            amount = Math.min(amount, t.v(S21, "cap"));
        }
        if (amount <= 0) return;
        if (id == S21 || id == S24 || id == P27)
            target.feedback().add(g.now, id == S21 ? "저금통" : id == S24 ? "호두막" : "안전모 보호막", amount);
        layers.add(new Fighter.Shield(source, id, amount, expires));
        layers.sort(Comparator.comparingInt(s -> s.expires));
        if (source != target && id == G13) g.arena.link(id, source.pos().up(1), target.pos().up(1));
        g.arena.cue(Arena.Cue.SHIELD, target.pos().up(.9));
    }

    double absorb(Fighter target, Path path, double damage) {
        var l = target.l;
        double absorbed = 0;
        boolean broken = false;
        for (var iter = l.shields.iterator(); iter.hasNext() && absorbed < damage; ) {
            var s = iter.next();
            if (s.expires <= g.now) {
                iter.remove();
                continue;
            }
            double used = Math.min(damage - absorbed, s.amount);
            if (used > 0 && s.owner != target && s.owner.ally(target))
                l.aid.put(s.owner.id(), g.now);
            s.amount -= used;
            absorbed += used;
            if (s.amount < .000001) {
                if (s.skill == S24) g.arena.signal(target, S24, target.pos().up(1));
                broken = true;
                iter.remove();
            }
        }
        if (broken) {
            g.arena.cue(Arena.Cue.BREAK, target.pos().up(1));
            if (!path.contains(target, P17) && target.trigger(P17, g.now)) {
                g.arena.signal(target, P17, target.pos().up(.88));
                Path next = path.child(target, P17);
                Vec at = target.pos();
                g.arena.ring(P17, at, t.v(P17, "radius"));
                g.in(
                        at,
                        t.v(P17, "radius"),
                        foe ->
                                combat.effect(
                                        target, foe, P17, t.v(P17, "damage"), next, false, at));
            }
        }
        return absorbed;
    }

    void after(Fighter e, double total, boolean hadBarrier, Path path) {
        var l = e.l;
        int now = g.now;
        if (e.has(P28) && total > 0) {
            boolean empty = l.echoExpire <= now || l.saved <= 0;
            l.saved =
                    Math.min(
                            t.v(P28, "cap"),
                            (l.echoExpire > now ? l.saved : 0) + total * t.pct(P28, "ratio"));
            l.echoExpire = now + t.ticks(P28, "time");
            if (empty && l.saved > 0) g.arena.cue(Arena.Cue.CHARGE, e.pos().up(.84));
        }
        if (!hadBarrier
                && l.hp <= e.maxHealth() * t.pct(G18, "threshold")
                && !path.contains(e, G18)
                && e.trigger(G18, now)) shield(e, e, G18, t.v(G18, "shield"), t.ticks(G18, "time"));
        if (!path.contains(e, S24) && e.trigger(S24, now))
            shield(e, e, S24, t.v(S24, "shield"), t.ticks(S24, "time"));
    }

    void tick(Fighter f) {
        if (f.l.helmetUntil != 0 && f.l.helmetUntil <= g.now) {
            f.l.helmetUntil = 0;
            shield(f, f, P27, Math.min(f.l.helmet * .5, t.v(P27, "cap")), t.ticks(P27, "duration"));
            f.l.helmet = 0;
        }
    }
}
