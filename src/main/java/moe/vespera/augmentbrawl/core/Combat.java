package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Arena.Cue.*;
import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import java.util.*;

/** One damage gateway for native input, delayed damage, projectiles and area effects. */
public final class Combat {
    public enum Type {
        SWORD,
        ARROW,
        ECHO,
        EFFECT,
        PROJECTILE,
        BORDER
    }

    public enum SwordStrike {
        WEAK,
        STRONG,
        SPRINT
    }

    /** Sharing is local to the first direct hit and explosion of one physical rocket. */
    static final class Rocket {
        final Fighter victim;
        double raw;
        boolean hurt, rang;

        Rocket(Fighter f) {
            victim = f;
        }
    }

    public record Hit(
            Type type,
            Augment skill,
            Path path,
            Vec origin,
            SwordStrike swordStrike,
            Rocket rocket,
            Vec firedFrom) {
        public Hit(Type type, Augment skill, Path path, Vec origin, SwordStrike strike) {
            this(type, skill, path, origin, strike, null, null);
        }

        Hit(Type type, Augment skill, Path path, Vec origin) {
            this(type, skill, path, origin, null);
        }

        public boolean projectile() {
            return type == Type.ARROW || type == Type.PROJECTILE;
        }

        public boolean melee() {
            return type == Type.SWORD || type == Type.ECHO;
        }
    }

    private final Battle g;
    private final Tuning t;
    private final Defenses defense;
    private final OnHit effects;

    Combat(Battle g) {
        this.g = g;
        t = g.t;
        defense = new Defenses(g, this);
        effects = new OnHit(g, this);
    }

    boolean valid(Fighter from, Fighter to) {
        return from != null
                && from.playing()
                && to.alive()
                && !from.ally(to)
                && !to.protectedFromHits(g.now);
    }

    private static final UUID GLOBAL = new UUID(0, 0);

    private boolean acceptDirect(Fighter from, Fighter to, boolean sword) {
        if (!valid(from, to) || !from.alive()) return false;
        int mode = g.rules.get(IMMUNITY);
        int duration = mode == 2 ? 0 : g.rules.get(HIT_TICKS);
        UUID id = mode == 1 ? GLOBAL : from.id();
        if (to.l.immune.getOrDefault(id, 0) > g.now) return false;
        if (sword && from.has(P24)) {
            var old = to.l.fast.get(from.id());
            if (old != null && old.readyAt() > g.now) return false;
            // Credit the rounding fraction only on the first legal tick. Waiting never banks hits.
            double start = old != null && old.readyAt() == g.now ? old.deadline() : g.now;
            to.l.fast.put(
                    from.id(), new Fighter.SwordLock(g.now, start + from.fastIntervalTicks()));
        }
        if (duration > 0) to.l.immune.put(id, g.now + duration);
        return true;
    }

    public boolean breakCover(Fighter f, Vec block, double charge) {
        if (!f.alive()
                || !f.swordInHand
                || f.sleeping(g.now)
                || !Double.isFinite(charge)
                || charge < .999
                || !f.ready(S02, g.now)
                || block.distance(f.eye()) > 5.5
                || !block.inside(g.half())) return false;
        Vec first = g.arena.obstruction(f.eye(), block).orElse(null);
        if (first == null
                || Math.floor(first.x()) != Math.floor(block.x())
                || Math.floor(first.y()) != Math.floor(block.y())
                || Math.floor(first.z()) != Math.floor(block.z())
                || !g.arena.breach(block)) return false;
        f.trigger(S02, g.now);
        f.l.smashUntil = g.now + 2;
        f.l.safe = 0;
        return true;
    }

    /** Block and entity interactions precede the arm animation, even if damage was denied. */
    public void swordContact(Fighter from) {
        from.l.contactTick = g.now;
    }

    /** Charge is the fraction of vanilla sword cooldown elapsed, sampled before the swing. */
    public boolean swing(Fighter from, Fighter to, double charge) {
        if (!from.alive() || from.sleeping(g.now)) return false;
        swordContact(from);
        if (from.ally(to)) return false;
        from.l.safe = 0;
        double distance = from.pos().distance(to.pos());
        if (distance > from.reach() + .95 || !acceptDirect(from, to, true)) return false;
        charge = Math.clamp(charge, 0, 1);
        double damage =
                from.sword()
                        * (from.has(P24)
                                ? t.pct(P24, "ratio") * (1 + from.haste() / 2)
                                : .2 + .8 * charge * charge);
        boolean full = charge >= .999;
        SwordStrike strike =
                charge <= .9
                        ? SwordStrike.WEAK
                        : from.sprinting ? SwordStrike.SPRINT : SwordStrike.STRONG;
        Path root = g.path();
        g.react(
                () ->
                        direct(
                                from,
                                to,
                                new Hit(Type.SWORD, null, root, from.pos(), strike),
                                damage,
                                null,
                                full));
        return true;
    }

    boolean arrow(
            Volley shot,
            Fighter to,
            double part,
            boolean returning,
            Vec impactFrom,
            Rocket rocket) {
        Fighter from = shot.owner;
        if (!valid(from, to)) return false;
        if (!shot.counted.contains(to.id()) && !acceptDirect(from, to, false)) return false;
        double weight = shot.allowance(to.id(), part, returning);
        if (weight <= 1e-8) return true;
        double damage = shot.base * weight;
        if (shot.rockets) damage *= t.pct(P32, "direct");
        if (from.has(S12) && shot.crouched && shot.origin.distance(to.eye()) >= t.v(S12, "range")) {
            damage *= 1 + t.pct(S12, "bonus");
            if (!shot.counted.contains(to.id())) g.arena.shotCue(from, PIERCE, to.pos().up(1));
        }
        double value = damage;
        Augment source =
                returning ? P11 : shot.rockets ? P32 : shot.path.contains(from, P31) ? P31 : null;
        g.react(
                () ->
                        direct(
                                from,
                                to,
                                new Hit(
                                        Type.ARROW,
                                        source,
                                        shot.path,
                                        impactFrom,
                                        null,
                                        rocket,
                                        returning ? null : shot.origin),
                                value,
                                shot,
                                false));
        return true;
    }

    private void direct(Fighter f, Fighter e, Hit h, double base, Volley shot, boolean full) {
        boolean sword = h.melee();
        boolean first = shot == null || shot.counted.add(e.id());
        var l = f.l;
        int now = g.now;
        double factor;
        if (first) {
            boolean rolled = g.random.nextDouble() < f.crit();
            boolean fourth = f.has(G23) && ++l.every4 % 4 == 0;
            factor =
                    rolled || fourth
                            ? f.critFactor() + (rolled && fourth ? t.v(G23, "critBonus") : 0)
                            : 1;
            if (shot != null) shot.crit.put(e.id(), factor);
        } else factor = shot.crit.getOrDefault(e.id(), 1.0);
        if (sword && f.has(P05) && f.pos().distance(e.pos()) > t.v(P05, "distance")) {
            base *= 1 + t.pct(P05, "bonus");
            g.arena.cue(COMBO, e.pos().up(1.1));
        }
        double amount = base * factor;
        if (first) {
            if (f.has(S17)
                    && l.comboType == (sword ? 2 : 1)
                    && now - l.lastSwap <= t.ticks(S17, "window")) {
                amount += t.v(S17, "damage");
                g.arena.cue(COMBO, e.pos().up(1));
            }
            l.comboType = sword ? 1 : 2;
            l.lastSwap = now;
            if (f.has(S20)) {
                Deque<Integer> hits = l.third.computeIfAbsent(e.id(), k -> new ArrayDeque<>());
                hits.addLast(now);
                while (!hits.isEmpty() && now - hits.getFirst() > t.ticks(S20, "window"))
                    hits.removeFirst();
                if (hits.size() >= t.count(S20, "hits")) {
                    amount += t.v(S20, "damage");
                    g.arena.cue(CHIME, e.pos().up(1));
                    hits.clear();
                }
            }
            if (f.has(S18) && l.firstSnow) {
                l.firstSnow = false;
                slow(f, e, S18);
            }
            if (f.has(P28) && l.echoExpire > now) {
                if (l.saved > 0) {
                    g.arena.link(P28, f.pos().up(1), e.pos().up(1));
                    g.arena.cue(RELEASE, e.pos().up(1));
                }
                amount += l.saved;
                l.saved = 0;
            }
            if (f.has(P21) && ++f.oreHits >= t.count(P21, "hits")) {
                f.oreHits = 0;
                f.ore++;
                g.arena.cue(ORE, f.pos().up(.55));
            }
            if (f.has(P23) && ++l.twilightHits % 3 == 0 && f.trigger(P23, now))
                g.fields.zone(f, P23, e.pos(), h.path.child(f, P23));
        }
        if (sword) {
            if (f.has(G11) && l.aimUntil > now && f.trigger(G11, now)) {
                amount += t.v(G11, "damage");
                l.aimUntil = 0;
                slow(f, e, G11);
            }
            if (f.has(G13)
                    && (f.has(P24) ? ++l.shieldHits >= t.count(G13, "hits") : full)
                    && f.trigger(G13, now)) {
                l.shieldHits = 0;
                g.arena.ring(G13, f.pos(), t.v(G13, "radius"));
                g.in(
                        f.pos(),
                        t.v(G13, "radius"),
                        other -> {
                            if (f.ally(other))
                                shield(f, other, G13, t.v(G13, "shield"), t.ticks(G13, "time"));
                        });
            }
        } else if (shot != null) {
            if (shot.airborne && !shot.raised && f.trigger(G12, now)) {
                shot.raised = true;
                g.arena.cue(JUMP, f.pos());
                amount += t.v(G12, "damage");
                g.arena.velocity(
                        f, new Vec(0, .42 * Math.sqrt(t.v(G12, "lift")), 0), Arena.Motion.VERTICAL);
            }
            if (f.has(G15) && consume(e.l.arrowMarks, f.id())) {
                amount += t.v(G15, "damage");
                g.arena.cue(ICY, e.pos().up(1));
                f.l.snow = Math.min(f.snowCap(), f.l.snow + t.count(G15, "refund"));
                if (f.l.snow >= f.snowCap()) f.l.snowAt = 0;
            }
            if (f.has(S27)) g.arena.mark(f, e, t.ticks(S27, "time"));
            if (!shot.ricochetChecked && f.has(G24)) {
                shot.ricochetChecked = true;
                if (++l.arrowHits % 2 == 0) {
                    Fighter other = g.nearestEnemy(f, e.pos(), t.v(G24, "radius"), Set.of(e.id()));
                    if (other == null) {
                        amount += t.v(G24, "damage");
                        g.arena.cue(COMBO, e.pos().up(1));
                    } else {
                        double bounce = amount * t.pct(G24, "ratio");
                        Vec start = e.pos();
                        g.react(
                                () ->
                                        impact(
                                                f,
                                                other,
                                                new Hit(
                                                        Type.PROJECTILE,
                                                        G24,
                                                        h.path.child(f, G24),
                                                        start),
                                                bounce,
                                                false));
                    }
                }
            }
        }
        if (sword) {
            g.skills.sword(f, e, h.path(), amount);
            if (full && f.has(S02)) g.arena.signal(f, S02, e.pos().up(e.bodyHeight() * .45));
        }
        if (shot != null && shot.sleep && !shot.slept && h.skill() != P11 && f.ready(G34, now))
            shot.slept = g.skills.drowsy(f, e);
        impact(f, e, h, amount, factor > 1);
    }

    private boolean consume(Map<UUID, Integer> marks, UUID id) {
        Integer until = marks.remove(id);
        return until != null && until >= g.now;
    }

    public void effect(
            Fighter source,
            Fighter target,
            Augment skill,
            double raw,
            Path path,
            boolean projectile,
            Vec origin) {
        if (raw <= 0 || !valid(source, target)) return;
        Hit h = new Hit(projectile ? Type.PROJECTILE : Type.EFFECT, skill, path, origin);
        g.react(() -> impact(source, target, h, raw, false));
    }

    void straight(Fighter f, Fighter e, Augment id, double amount, Path path, Vec at, Vec origin) {
        Hit h = new Hit(Type.PROJECTILE, id, path, at, null, null, origin);
        g.react(() -> impact(f, e, h, amount, false));
    }

    void echo(Fighter f, Fighter e, double amount, Path path, Vec at) {
        impact(f, e, new Hit(Type.ECHO, P09, path, at), amount, false);
    }

    void splash(Fighter f, Fighter e, double amount, Path path, Vec at, Rocket rocket) {
        if (amount <= 0 || !valid(f, e)) return;
        Hit h =
                new Hit(
                        Type.PROJECTILE,
                        P32,
                        path,
                        at,
                        null,
                        rocket != null && rocket.victim == e ? rocket : null,
                        null);
        g.react(() -> impact(f, e, h, amount, false));
    }

    void environment(Fighter target, double amount) {
        Hit h = new Hit(Type.BORDER, null, g.path(), target.pos());
        g.react(() -> impact(null, target, h, amount, false));
    }

    private void impact(Fighter f, Fighter e, Hit h, double amount, boolean crit) {
        int now = g.now;
        if (!e.alive() || e.protectedFromHits(now) || amount <= 0 || f != null && !valid(f, e))
            return;
        var l = e.l;
        double oldHp = l.hp;
        if (f != null) {
            enterFight(f);
            enterFight(e);
            amount *= 1 + f.add(P02, "bonus") / 100;
            amount *= 1 + e.add(P02, "taken") / 100;
        }
        boolean hadBarrier = !l.shields.isEmpty();
        double post = f == null ? amount : defense.reduce(f, e, h, amount);
        if (post <= 0) return;
        g.skills.wake(e);
        double absorbed = defense.absorb(e, h.path, post);
        double lost = Math.min(l.hp, Math.max(0, post - absorbed));
        l.hp = Math.max(0, l.hp - lost);
        if (lost > 0) {
            l.lastHealthLoss = now;
            l.haste.remove(G10);
        }
        e.received += lost;
        if (f != null) {
            f.dealt += lost;
            if (lost > 0) f.feedback().add(now, crit ? "치명타" : "피해", lost);
            if (h.skill != null) f.bySkill.merge(h.skill, lost, Double::sum);
            if (lost > 0) {
                Deque<Fighter.Sample> hits =
                        l.damage.computeIfAbsent(f.id(), k -> new ArrayDeque<>());
                hits.addLast(new Fighter.Sample(now, lost));
                trim(hits, 100);
            }
        }
        g.arena.hit(f, e, h, absorbed, lost, crit);
        var cue = crit ? CRITICAL : HIT;
        Vec contact = e.pos().up(1.15);
        if (h.projectile() && f != null && !h.path().contains(f, P16))
            g.arena.shotCue(f, cue, contact);
        else g.arena.cue(cue, contact);
        boolean fatal = l.hp <= 1e-7;
        if (fatal) {
            if (e.has(P14) && !e.phoenix) {
                e.phoenix = true;
                l.hp = Math.max(.01, e.maxHealth() * t.pct(P14, "hp"));
                l.phoenixSafe = now + t.ticks(P14, "time");
                g.arena.cue(PHOENIX, e.pos().up(.9));
                g.arena.message(e.name() + " · 불사조로 생존!");
            } else g.death(e, f);
        }
        if (f == null) return;
        if (f.alive()) {
            if (h.melee() && f.has(S13) && consume(l.swordMarks, f.id())) {
                g.arena.cue(ICY, e.pos().up(.8));
                healFrom(f, f, t.v(S13, "heal"), h.path.child(f, S13), S13, e.pos().up(.85));
            }
            if (h.melee() && f.has(P18))
                healFrom(f, f, t.v(P18, "heal"), h.path, P18, e.pos().up(.88));
            if (h.type == Type.SWORD && e.alive()) {
                Vec direction =
                        push(
                                f,
                                e,
                                f.pos(),
                                (f.sprinting ? 1.75 : 1.1) * (1 + f.add(G07, "bonus") / 100));
                g.skills.trackWall(f, e, direction, h.path());
                g.skills.struck(f, e, h.path());
            } else if (h.type == Type.ECHO && e.alive())
                push(f, e, h.origin(), 1.1 * (1 + f.add(G07, "bonus") / 100));
            if (h.type == Type.ARROW && e.alive()) push(f, e, h.origin, .72);
            if (lost > 0 && f.vamp() > 0) {
                double before = f.hp();
                healFrom(f, f, lost * f.vamp(), h.path, f.has(P06) ? P06 : S09, e.pos().up(1));
                f.feedback().add(now, "흡혈", f.hp() - before);
            }
            effects.attack(f, e, h, oldHp, lost);
        }
        if (e.alive()) {
            defense.after(e, absorbed + lost, hadBarrier, h.path);
            effects.defend(f, e, h, lost, oldHp);
        }
    }

    private void enterFight(Fighter p) {
        if (!p.alive()) return;
        var l = p.l;
        if (!l.engaged && p.has(P17) && p.shield() <= 0 && p.bellReady <= g.now) {
            p.bellReady = g.now + t.cd(P17);
            shield(p, p, P17, t.v(P17, "shield"), t.ticks(P17, "time"));
        }
        l.engaged = true;
        l.regenStarted = false;
        l.hibernateUsed = false;
        l.lastFight = g.now;
    }

    void trim(Deque<Fighter.Sample> hits, int ticks) {
        while (!hits.isEmpty() && g.now - hits.getFirst().tick() > ticks) hits.removeFirst();
    }

    void shield(Fighter source, Fighter target, Augment id, double amount, int duration) {
        defense.shield(source, target, id, amount, duration);
    }

    void heal(Fighter source, Fighter target, double amount, Path path, boolean natural) {
        effects.heal(source, target, amount, path, natural);
    }

    // Only draw a transfer if HP was restored. Keep the actual origin for remote wells and pets.
    void healFrom(
            Fighter source, Fighter target, double amount, Path path, Augment skill, Vec origin) {
        if (effects.heal(source, target, amount, path, false) > 0)
            g.arena.link(skill, origin, target.pos().up(.98));
    }

    void slow(Fighter source, Fighter victim, Augment id) {
        slow(source, victim, t.pct(id, "slow"), t.ticks(id, "time"));
    }

    void slow(Fighter source, Fighter victim, double reduction, int duration) {
        if (!valid(source, victim)) return;
        var l = victim.l;
        if (victim.has(P04)) {
            duration = Math.max(1, duration / 2);
            l.windBreak = true;
        }
        if (l.slowUntil <= g.now || reduction >= l.slow) {
            if (l.slowUntil <= g.now || reduction > l.slow) g.arena.cue(SLOW, victim.pos().up(.2));
            l.slow = reduction;
            l.slowUntil = g.now + duration;
        }
        cc(source, victim);
    }

    void cc(Fighter source, Fighter victim) {
        victim.l.control.put(source.id(), g.now);
    }

    Vec push(Fighter source, Fighter target, Vec away, double blocks) {
        if (!valid(source, target)) return Vec.ZERO;
        target.l.wall = null;
        Vec direction = target.pos().minus(away).horizontal().unit();
        if (direction.length() < .01) direction = source.aim().horizontal().unit();
        double multiplier = 1 - target.add(S06, "resist") / 100;
        if (target.grounded
                && target.l.planted >= t.ticks(S06, "charge")
                && target.trigger(S06, g.now)) {
            multiplier = 1 - t.pct(S06, "brace");
            target.l.planted = 0;
            g.arena.signal(target, S06, target.pos());
            target.feedback().notice(g.now, "발 디딤", 14);
        }
        g.arena.velocity(
                target,
                direction.times(Math.min(1.7, .30 * blocks)).up(.23).times(multiplier),
                Arena.Motion.ADD);
        return multiplier > 0 && blocks > 0 ? direction : Vec.ZERO;
    }

    void tick(Fighter f) {
        if (f.l.windBreak && f.l.slowUntil <= g.now) {
            f.l.windBreak = false;
            g.arena.signal(f, P04, f.pos());
            f.feedback().notice(g.now, "둔화 해제", 12);
        }
        defense.tick(f);
        effects.tick(f);
    }
}
