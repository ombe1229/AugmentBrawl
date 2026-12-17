package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Arena.Cue.*;
import static moe.vespera.augmentbrawl.core.Arena.Motion.*;
import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import java.util.*;

/** Edge-triggered jump, landing, stance and active skills. */
public final class Motion {
    private final Battle g;
    private final Tuning t;

    Motion(Battle g) {
        this.g = g;
        t = g.t;
    }

    private Vec forward(Fighter f) {
        Vec v = f.move.horizontal().unit();
        if (v.length() == 0) v = f.aim().horizontal().unit();
        return v;
    }

    public void jump(Fighter f, boolean air) {
        if (!f.alive() || f.rooted(g.now)) return;
        var l = f.l;
        if (air) {
            if (f.grounded || l.jumps <= 0) return;
            l.jumps--;
            Vec v = forward(f).times(.26).up(.47);
            g.arena.velocity(f, v, REPLACE);
            g.arena.cue(JUMP, f.pos());
        } else {
            l.jumpFrom = g.now;
            l.lifted = false;
            double boost = f.has(S11) && l.sprintRun >= t.v(S11, "sprint") ? t.v(S11, "boost") : 0;
            if (l.stepUntil > g.now) {
                boost = Math.max(boost, t.v(S14, "boost"));
                l.stepUntil = 0;
            }
            if (boost > 0) {
                g.arena.velocity(f, forward(f).times(.115 * boost), ADD);
                g.arena.cue(BOOST, f.pos());
                l.sprintRun = 0;
            }
        }
    }

    void tick(Fighter f) {
        int now = g.now;
        var l = f.l;
        double moved = f.pos().horizontal().distance(l.prev.horizontal());
        l.rising = !f.grounded && f.pos().y() > l.prev.y() + .005 && now - l.jumpFrom <= 8;
        if (f.has(S06)) {
            l.planted = f.grounded && moved < .015 && f.move.length() < .05 ? l.planted + 1 : 0;
            if (l.planted == t.ticks(S06, "charge") && f.ready(S06, now))
                g.arena.signal(f, S06, f.pos());
        }
        if (moved > 2) moved = 0;
        if (f.grounded) {
            l.jumps = f.maxJumps();
            if (!l.wasGround) landed(f, l.high - f.pos().y());
            if (f.has(S14)
                    && l.wasGround
                    && f.pos().y() - l.prev.y() > .55
                    && f.trigger(S14, now)) {
                l.stepUntil = now + t.ticks(S14, "time");
                g.arena.cue(BOOST, f.pos());
            }
            l.high = f.pos().y();
        } else {
            l.high = Math.max(l.high, f.pos().y());
            if (f.has(G06) && f.move.length() > .1 && !f.rooted(now)) {
                Vec momentum = f.pos().minus(l.prev).horizontal();
                if (momentum.length() > .015 && momentum.unit().dot(forward(f)) < .95)
                    g.arena.velocity(f, forward(f).times(.025 * t.pct(G06, "control")), ADD);
            }
        }
        if (f.grounded && f.sprinting) {
            if (f.has(S04) && !l.sprintNotified && moved > .01) {
                g.arena.signal(f, S04, f.pos());
                l.sprintNotified = true;
            }
            l.sprintRun += moved;
            if (f.has(P09) && l.sprintRun >= t.v(P09, "sprint") && f.ready(P09, now)) {
                l.echoUntil = now + t.ticks(P09, "window");
                l.sprintRun = 0;
            }
            if (f.has(G28) && moved > .04 && now - l.lastHoney >= 4) {
                l.lastHoney = now;
                g.fields.zone(f, G28, l.prev, g.path().child(f, G28));
            }
        } else {
            l.sprintRun = 0;
            if (l.wasSprint) l.sprintEnd = now;
        }
        if (f.sneaking && !f.sleeping(now)) {
            if (!l.wasCrouch) l.crouchStart = now;
            if (f.grounded && !l.wasCrouch && now - l.sprintEnd <= 5 && f.trigger(G14, now)) {
                l.narrowUntil = now + t.ticks(G14, "time");
                g.arena.cue(GUARD, f.pos().up(.65));
            }
            if (f.has(G11) && now - l.crouchStart >= t.ticks(G11, "charge"))
                l.aimUntil = now + t.ticks(G11, "window");
            if (f.has(P12) && f.ready(P12, now)) {
                if (!f.grounded || moved > .015) {
                    l.holdStill = -1;
                    l.wellAnchor = null;
                } else {
                    if (l.holdStill < 0) l.holdStill = now;
                    if (l.wellAnchor == null && now - l.holdStill >= t.ticks(P12, "charge")) {
                        l.wellAnchor = f.pos();
                        g.arena.signal(f, P12, f.pos());
                    }
                    if (l.wellAnchor != null
                            && (now - l.holdStill - t.ticks(P12, "charge")) % 8 == 0
                            && now - l.holdStill > t.ticks(P12, "charge"))
                        g.arena.signal(f, P12, l.wellAnchor);
                }
            }
        } else {
            if (l.wellAnchor != null
                    && f.grounded
                    && !f.sleeping(now)
                    && f.pos().distance(l.wellAnchor) < .08
                    && f.trigger(P12, now))
                g.fields.zone(f, P12, l.wellAnchor, g.path().child(f, P12));
            l.wellAnchor = null;
            l.crouchStart = -1;
            l.holdStill = -1;
        }
        l.wasGround = f.grounded;
        l.wasSprint = f.sprinting;
        l.wasCrouch = f.sneaking && !f.sleeping(now);
        l.prev = f.pos();
    }

    private void landed(Fighter f, double fall) {
        Path root = g.path();
        if (fall >= t.v(S16, "fall") && f.trigger(S16, g.now)) {
            Vec at = f.pos();
            g.arena.ring(S16, at, t.v(S16, "radius"));
            g.in(
                    at,
                    t.v(S16, "radius"),
                    e -> {
                        if (g.combat.valid(f, e)) {
                            g.combat.push(f, e, at, t.v(S16, "push"));
                            g.combat.cc(f, e);
                        }
                    });
        }
        if (fall >= t.v(G09, "fall") && f.trigger(G09, g.now))
            g.fields.summon(f, G09, null, root.child(f, G09));
        if (fall >= t.v(P08, "fall") && f.trigger(P08, g.now)) {
            Vec at = f.pos();
            g.arena.ring(P08, at, t.v(P08, "radius"));
            double raw = Math.min(t.v(P08, "cap"), fall * t.v(P08, "damage"));
            g.in(
                    at,
                    t.v(P08, "radius"),
                    e -> g.combat.effect(f, e, P08, raw, root.child(f, P08), false, at));
        }
    }

    public enum Result {
        OK,
        NOT_EQUIPPED,
        COOLDOWN,
        INVALID,
        IN_FLIGHT
    }

    public Result activate(Fighter f, int slot) {
        Augment id = f.loadout.slot(slot);
        if (id == null || !f.alive()) return Result.NOT_EQUIPPED;
        if (f.sleeping(g.now)) return Result.INVALID;
        if (!f.ready(id, g.now)) return Result.COOLDOWN;
        switch (id) {
            case S30 -> {
                if (f.rooted(g.now) || !dash(f)) return Result.INVALID;
            }
            case G29 -> {
                return g.flights.pearl(f) ? Result.OK : Result.IN_FLIGHT;
            }
            case G30 -> {
                Vec target = ground(f, t.v(G30, "range"));
                if (target == null
                        || !g.arena.iceWall(target, f.aim(), t.ticks(G30, "time"), g.half()))
                    return Result.INVALID;
            }
            case P29 -> {
                if (!rewind(f)) return Result.INVALID;
            }
            case P30 -> {
                Vec target = ground(f, t.v(P30, "range"));
                if (target == null) return Result.INVALID;
                f.l.safe = 0;
                g.fields.zone(f, P30, target, g.path().child(f, P30));
            }
            default -> {
                return Result.INVALID;
            }
        }
        f.trigger(id, g.now);
        return Result.OK;
    }

    private boolean dash(Fighter f) {
        Vec direction = f.move.horizontal().unit();
        if (direction.length() < .1) direction = f.aim().horizontal().unit().times(-1);
        Vec at = f.pos();
        double range = t.v(S30, "distance");
        int steps = (int) Math.ceil(range * 16);
        int i = 1;
        for (; i <= steps; i++) {
            Vec p = f.pos().add(direction.times(Math.min(range, i / 16.0)));
            if (!Arena.constrain(at, p, g.half()).equals(p) || !g.arena.clear(p, f.scale())) break;
            at = p;
        }
        int mode = g.rules.get(DASH);
        if (i <= steps && mode >= 2) return mode == 3;
        if (at.distance(f.pos()) < .001 && mode == 1) return false;
        g.arena.link(S30, f.pos(), at);
        if (at.distance(f.pos()) > .001) g.warp(f, at);
        return true;
    }

    private Vec ground(Fighter f, double range) {
        Vec end = f.eye().add(f.aim().times(range));
        Vec at =
                g.arena.obstruction(f.eye(), end).map(p -> p.minus(f.aim().times(.08))).orElse(end);
        if (!at.inside(g.half() - .25)) return null;
        for (int i = 0; i < 32; i++) {
            Vec point = at.up(-i * .25);
            if (g.arena.solid(point)) {
                Vec ground = new Vec(point.x(), Math.floor(point.y()) + 1, point.z());
                if (f.pos().horizontal().distance(ground.horizontal()) <= range + .01)
                    return ground;
                return null;
            }
        }
        return null;
    }

    private boolean rewind(Fighter f) {
        Fighter.Frame frame = f.l.past(g.now);
        if (frame == null) return false;
        Vec at = frame.pos();
        int mode = g.rules.get(REWIND);
        if (mode == 0 && !g.arena.clear(at, f.scale())) at = closest(at, false, f.scale());
        else if (mode != 0 && (!at.inside(g.half() - .3) || !g.arena.standable(at, f.scale()))) {
            if (mode == 2) return false;
            at = mode == 3 ? f.pos() : closest(at.clamp(g.half() - .4), true, f.scale());
        }
        if (at == null) return false;
        g.arena.link(P29, f.pos(), at);
        g.warp(f, at);
        double restore = Math.max(0, Math.min(t.v(P29, "heal"), frame.hp() - f.hp()));
        f.l.hp = Math.min(f.maxHealth(), f.hp() + restore);
        if (restore > 0) g.arena.cue(HEAL, at.up(1));
        return true;
    }

    private Vec closest(Vec root, boolean safe, double scale) {
        Vec nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (int r = 1; r <= 16 && r * r * .25 < best; r++) {
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++)
                    for (int y = -r; y <= r; y++) {
                        if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) != r)
                            continue;
                        double sq = (x * x + y * y + z * z) * .25;
                        if (sq >= best) continue;
                        Vec p = root.add(x * .5, y * .5, z * .5);
                        if (safe
                                ? (p.inside(g.half() - .3) && g.arena.standable(p, scale))
                                : g.arena.clear(p, scale)) {
                            nearest = p;
                            best = sq;
                        }
                    }
        }
        return nearest;
    }
}
