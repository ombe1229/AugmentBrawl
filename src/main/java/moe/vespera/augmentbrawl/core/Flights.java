package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import java.util.*;

/** Simulates a swept segment on every tick. Client entities are visual only. */
public final class Flights {
    private enum Kind {
        ARROW,
        BALL,
        CHIP,
        PEARL,
        BLADE
    }

    private final Battle g;
    private final Tuning t;
    private final ArrowRain rain;
    private final List<Flight> live = new ArrayList<>(), next = new ArrayList<>();
    private boolean ticking;

    private record Breach(Volley volley, int life, Vec point) {}

    private final List<Breach> breaches = new ArrayList<>();

    private static final class Flight {
        final long id;
        final int life;
        final Kind kind;
        final Volley volley;
        final Path path;
        final Set<UUID> touched = new HashSet<>();
        Vec p, velocity, lastTrail;
        final double initialPart;
        double travelled, part;
        int age, pause;
        boolean reflected;
        boolean returning, longShot, ice, impacted, hitOnWayOut;

        Flight(long key, Kind kind, Volley v, Path path, Vec pos, Vec velocity, double part) {
            this.id = key;
            this.kind = kind;
            volley = v;
            this.path = path;
            life = v.owner.serial;
            this.p = pos;
            this.velocity = velocity;
            this.part = part;
            initialPart = part;
        }
    }

    Flights(Battle g) {
        this.g = g;
        t = g.t;
        rain = new ArrowRain(g);
    }

    private void add(Flight f) {
        (ticking ? next : live).add(f);
    }

    public int size() {
        return live.size();
    }

    public boolean bow(Fighter f, double force) {
        // A P31 shot is emitted by the draw tick only. Releasing must never add a full-power arrow.
        if (!f.alive() || f.sleeping(g.now) || force <= 0 || f.has(P31)) return false;
        double power = Math.clamp(force, 0, 1);
        fire(f, g.path(), power, power, power >= .99);
        return true;
    }

    public boolean holdBow(Fighter f, int drawnTicks) {
        if (!f.alive()
                || f.sleeping(g.now)
                || !f.has(P31)
                || drawnTicks < t.cd(P31)
                || !f.trigger(P31, g.now)) return false;
        fire(f, g.path().child(f, P31), t.pct(P31, "ratio"), 1, drawnTicks >= 20);
        g.arena.launch(f, P31, f.eye(), f.eye().add(f.aim().times(1.25)));
        return true;
    }

    public boolean armSwing(Fighter f) {
        if (!f.alive() || f.sleeping(g.now) || f.l.smashUntil > g.now) return false;
        return g.skills.swing(f) || blade(f);
    }

    public boolean blade(Fighter f) {
        if (!f.alive() || f.sleeping(g.now) || !f.trigger(G32, g.now)) return false;
        f.l.safe = 0;
        Volley v = new Volley(f, g.path().child(f, G32), f.sword() * t.pct(G32, "ratio"));
        Vec start = f.eye().up(-.25);
        add(new Flight(g.nextId(), Kind.BLADE, v, v.path, start, f.aim().times(1.5), 1));
        g.arena.launch(f, G32, start, start.add(f.aim()));
        return true;
    }

    private void fire(Fighter f, Path path, double ratio, double force, boolean charged) {
        f.l.safe = 0;
        Volley v = new Volley(f, path, f.arrow() * ratio);
        v.sleep = charged && f.ready(G34, g.now);
        if (f.has(P25)) g.arena.launch(f, P25, f.eye(), f.eye().add(f.aim().times(1.25)));
        double speed = force * 2.8 * (1 + f.add(G27, "speed") / 100);
        for (int side : new int[] {0, -1, 1}) {
            if (side != 0 && !f.has(P25)) continue;
            double part = f.has(P25) ? t.pct(P25, side == 0 ? "center" : "side") : 1;
            Vec direction = f.aim().rotate(side * .13);
            Flight shot =
                    new Flight(
                            g.nextId(),
                            Kind.ARROW,
                            v,
                            v.path,
                            f.eye(),
                            direction.times(speed),
                            part);
            shot.longShot = f.has(P11) && charged;
            add(shot);
        }
    }

    public boolean snow(Fighter f) {
        if (!f.alive() || f.sleeping(g.now) || f.l.snow <= 0) return false;
        f.l.safe = 0;
        f.l.snow--;
        if (f.l.snowAt == 0) f.l.snowAt = g.now + f.snowInterval();
        launchBall(f, f.eye(), f.aim().times(1.56), 0, g.path());
        return true;
    }

    void golem(Fighter f, Vec pos, Fighter target, Path origin) {
        g.arena.cue(Arena.Cue.GOLEM_SHOT, pos);
        Vec delta = target.pos().up(1).minus(pos);
        Vec aim = delta.unit().times(1.3).up(.012 * delta.length());
        launchBall(f, pos, aim, t.v(P16, "damage"), origin);
    }

    private void launchBall(Fighter owner, Vec start, Vec velocity, double damage, Path path) {
        Volley v = new Volley(owner, path, damage);
        Flight shot = new Flight(g.nextId(), Kind.BALL, v, path, start, velocity, 1);
        shot.ice = !path.contains(owner, P13) && owner.trigger(P13, g.now);
        add(shot);
    }

    boolean pearl(Fighter owner) {
        if (owner.l.throwing) return false;
        owner.l.throwing = true;
        g.arena.shotCue(owner, Arena.Cue.PEARL_THROW, owner.eye());
        Volley v = new Volley(owner, g.path().child(owner, G29), 0);
        add(new Flight(g.nextId(), Kind.PEARL, v, v.path, owner.eye(), owner.aim().times(1.35), 1));
        return true;
    }

    void tick() {
        ticking = true;
        try {
            rain.tick();
            for (var it = live.iterator(); it.hasNext(); ) {
                Flight flight = it.next();
                if (!g.live(flight.volley.owner, flight.life) || !advance(flight)) {
                    g.arena.hide(flight.id);
                    it.remove();
                    if (flight.kind == Kind.PEARL && flight.volley.owner.serial == flight.life)
                        flight.volley.owner.l.throwing = false;
                }
            }
            // All simultaneous impacts see the same walls, including the side arrows of a fan.
            for (var pending : breaches) {
                Volley release = pending.volley;
                Fighter owner = release.owner;
                if (!release.breached
                        && owner.l.breachNext <= g.now
                        && g.live(owner, pending.life)
                        && g.arena.breach(pending.point)) {
                    release.breached = true;
                    owner.l.breachNext = g.now + t.ticks(P32, "interval");
                }
            }
        } finally {
            breaches.clear();
            ticking = false;
            live.addAll(next);
            next.clear();
        }
    }

    void clear() {
        rain.clear();
        for (Flight f : live) g.arena.hide(f.id);
        live.clear();
        next.clear();
    }

    private boolean advance(Flight q) {
        if (++q.age > 120 || q.p.y() < -10 || !q.p.inside(60)) return false;
        Fighter f = q.volley.owner;
        if (q.pause > 0) {
            q.pause--;
            g.arena.model(q.id, model(q), q.p, q.velocity.unit().rotate((g.now % 8) * .8));
            return true;
        }
        if (q.returning) {
            Vec back = f.eye().minus(q.p);
            if (back.length() < .1) return caught(q);
            q.velocity = back.unit().times(Math.min(2.4, back.length()));
        }
        double maxRange =
                switch (q.kind) {
                    case PEARL -> t.v(G29, "range");
                    case BLADE -> t.v(G32, "range");
                    default -> q.longShot && !q.returning ? t.v(P11, "range") : 128;
                };
        double dist = Math.min(q.velocity.length(), Math.max(0, maxRange - q.travelled));
        Vec start = q.p, end = q.p.add(q.velocity.unit().times(dist));
        Optional<Vec> block = g.arena.obstruction(start, end);
        if (block.isPresent()) end = block.get();
        if (q.kind != Kind.PEARL) {
            // A returning or piercing projectile may pass through more than one box on one tick.
            List<Impact> collisions = collisions(q, start, end);
            for (Impact impact : collisions) {
                Fighter enemy = impact.fighter;
                Vec at = impact.pos;
                if (q.kind == Kind.ARROW) {
                    if (q.reflected) {
                        trace(q, start, at);
                        g.combat.straight(
                                f, enemy, G26, q.volley.base, q.path, start, q.volley.origin);
                        return false;
                    }
                    if (reflect(q, enemy, at)) return false;
                    Combat.Rocket pair =
                            q.volley.rockets && !q.impacted ? new Combat.Rocket(enemy) : null;
                    boolean accepted =
                            g.combat.arrow(q.volley, enemy, q.part, q.returning, start, pair);
                    if (accepted) {
                        if (!q.returning) q.hitOnWayOut = true;
                        impact(q, at, pair);
                    } else if (q.volley.rockets && !q.impacted) {
                        // A blocked hit still ends the visible rocket. It must not bypass
                        // direct-hit immunity via splash or detonate again on its way back.
                        q.impacted = true;
                        g.arena.firework(f, at, false);
                    }
                    q.touched.add(enemy.id());
                    if (q.touched.size() == 1 && f.has(G27) && !q.returning) {
                        g.arena.shotCue(f, Arena.Cue.PIERCE, at);
                        q.part *= t.pct(G27, "ratio");
                        continue;
                    }
                    if (!q.returning) {
                        trace(q, start, at);
                        return turn(q, at);
                    }
                } else {
                    trace(q, start, at);
                    if (q.ice) trail(q, start, at);
                    if (q.kind == Kind.BALL) divide(q, at, enemy);
                    else if (q.kind == Kind.BLADE)
                        g.combat.straight(
                                f, enemy, G32, q.volley.base, q.path, start, q.volley.origin);
                    else snowHit(q, enemy, true, at);
                    return false;
                }
            }
        }
        trace(q, start, end);
        q.travelled += start.distance(end);
        // The obstruction sample may already be inside a wall.
        if (q.ice) {
            Vec lastFree =
                    block.isEmpty()
                            ? end
                            : end.minus(
                                    q.velocity.unit().times(Math.min(.15, start.distance(end))));
            trail(q, start, lastFree);
        }
        if (block.isPresent() || q.travelled >= maxRange - 1e-6) {
            Vec at = end.minus(q.velocity.unit().times(.05));
            switch (q.kind) {
                case ARROW -> {
                    if (block.isPresent() && !q.reflected) {
                        boolean canBreak =
                                q.volley.rockets
                                        && !q.impacted
                                        && !q.returning
                                        && !q.volley.breached
                                        && f.l.breachNext <= g.now
                                        && end.inside(g.half());
                        impact(
                                q,
                                end.minus(
                                        q.velocity
                                                .unit()
                                                .times(Math.min(.16, start.distance(end)))),
                                null);
                        if (canBreak) breaches.add(new Breach(q.volley, q.life, end));
                    }
                    return turn(q, at);
                }
                case BALL -> divide(q, at, null);
                case PEARL -> landPearl(f, at);
                default -> {}
            }
            return false;
        }
        q.p = end;
        if (q.returning && f.eye().distance(q.p) < .2) return caught(q);
        if (!q.returning && q.kind != Kind.BLADE)
            q.velocity = q.velocity.times(.99).up(q.kind == Kind.ARROW ? -.05 : -.03);
        if (q.kind != Kind.BLADE) g.arena.model(q.id, model(q), q.p, q.velocity.unit());
        return true;
    }

    /** One physical rocket fires once even if it pierces a target or returns through it. */
    private void impact(Flight shot, Vec point, Combat.Rocket pair) {
        if (shot.impacted) return;
        shot.impacted = true;
        Volley volley = shot.volley;
        Fighter f = volley.owner;
        if (!g.live(f, shot.life)) return;
        if (!volley.shower && f.trigger(G31, g.now)) {
            volley.shower = true;
            rain.start(volley, point);
        }
        if (!volley.rockets) return;
        g.arena.firework(f, point, false);
        double radius = t.v(P32, "radius");
        double part = shot.part * (shot.returning ? t.pct(P11, "ratio") : 1);
        Path explosion = shot.path.child(f, P32);
        for (Fighter target : g.players) {
            if (!g.combat.valid(f, target)) continue;
            Vec body = target.pos().up(Math.clamp(point.y() - target.pos().y(), .1, target.eye));
            if (body.distanceSq(point) > radius * radius
                    || g.arena.obstruction(point, body).isPresent()) continue;
            double weight = volley.splashAllowance(target.id(), part);
            g.combat.splash(
                    f, target, volley.base * weight * t.pct(P32, "splash"), explosion, point, pair);
        }
    }

    private Arena.Model model(Flight q) {
        return switch (q.kind) {
            case ARROW -> !q.reflected && q.volley.rockets ? Arena.Model.ROCKET : Arena.Model.ARROW;
            case BLADE -> Arena.Model.BLADE;
            case BALL -> Arena.Model.SNOW;
            case CHIP -> Arena.Model.SHARD;
            case PEARL -> Arena.Model.PEARL;
        };
    }

    private boolean reflect(Flight q, Fighter e, Vec contact) {
        if (q.returning
                || q.volley.rockets
                || e.sleeping(g.now)
                || !e.swordInHand
                || e.l.parryUntil < g.now
                || e.aim().dot(q.velocity.unit()) > -.1
                || !e.trigger(G26, g.now)) return false;
        e.l.parryUntil = 0;
        e.l.safe = 0;
        e.l.shellUntil = g.now + t.ticks(G26, "time");
        Volley bounce = new Volley(e, g.path().child(e, G26), q.volley.base * q.part);
        Flight reflected =
                new Flight(
                        g.nextId(),
                        Kind.ARROW,
                        bounce,
                        bounce.path,
                        contact,
                        e.aim().times(Math.max(1, q.velocity.length())),
                        1);
        reflected.reflected = true;
        add(reflected);
        e.feedback().notice(g.now, "화살 반사", 18);
        g.arena.shotCue(e, Arena.Cue.GUARD, contact);
        return true;
    }

    double screen(Fighter defender, Vec origin, double damage) {
        if (defender.l.rushUntil <= g.now
                || origin.horizontal().distance(defender.pos().horizontal()) <= t.v(P33, "radius"))
            return damage;
        double stopped = damage * t.pct(P33, "reduction");
        defender.feedback().add(g.now, "전선 방어", stopped);
        return damage - stopped;
    }

    private void trace(Flight q, Vec start, Vec end) {
        if (q.volley.sleep && !q.volley.slept && !q.reflected && !q.returning && g.now % 2 == 0)
            g.arena.signal(q.volley.owner, G34, end);
        if (q.longShot && (!q.volley.rockets || q.returning))
            g.arena.arrowTrail(q.volley.owner, start, end, q.returning);
        else g.arena.trail(q.volley.shooter(), model(q), start, end);
    }

    private boolean turn(Flight q, Vec at) {
        if (!q.longShot || q.returning) return false;
        q.returning = true;
        q.part = q.initialPart;
        q.p = at;
        q.travelled = 0;
        if (q.hitOnWayOut) q.pause = t.ticks(P11, "delay");
        q.touched.clear();
        if (!q.volley.turnPlayed) {
            q.volley.turnPlayed = true;
            g.arena.shotCue(q.volley.owner, Arena.Cue.ARROW_TURN, at);
        }
        return true;
    }

    private boolean caught(Flight q) {
        if (!q.volley.catchPlayed) {
            q.volley.catchPlayed = true;
            g.arena.shotCue(q.volley.owner, Arena.Cue.ARROW_CAUGHT, q.volley.owner.pos().up(.95));
        }
        return false;
    }

    private void landPearl(Fighter f, Vec at) {
        if (!at.inside(g.half() - .31)) {
            g.arena.cue(Arena.Cue.PEARL_MISS, at);
            return;
        }
        for (int i = 0; i <= 5; i++) {
            Vec p = new Vec(at.x(), Math.floor(at.y() + .25) - i, at.z());
            if (g.arena.standable(p, f.scale()) && f.pos().distance(p) <= t.v(G29, "range") + .05) {
                g.warp(f, p);
                f.trigger(G29, g.now);
                g.arena.cue(Arena.Cue.TELEPORT, p);
                return;
            }
        }
        g.arena.cue(Arena.Cue.PEARL_MISS, at);
    }

    private void trail(Flight q, Vec from, Vec to) {
        int n = Math.max(1, (int) Math.ceil(from.distance(to)));
        for (int i = 1; i <= n; i++) {
            Vec p = from.add(to.minus(from).times((double) i / n));
            for (int j = 0; j <= 16; j++) {
                Vec floor = p.up(-j);
                if (g.arena.solid(floor)) {
                    Vec top = new Vec(p.x(), Math.floor(floor.y()) + 1.02, p.z());
                    if (q.lastTrail == null || q.lastTrail.distance(top) > .65) {
                        g.fields.zone(q.volley.owner, P13, top, q.path.child(q.volley.owner, P13));
                        q.lastTrail = top;
                    }
                    break;
                }
            }
        }
    }

    private void divide(Flight q, Vec at, Fighter original) {
        Fighter f = q.volley.owner;
        boolean shards = f.has(P26) && !q.path.contains(f, P26);
        g.arena.shotCue(q.volley.shooter(), shards ? Arena.Cue.SHATTER : Arena.Cue.SNOW_HIT, at);
        if (original != null) snowHit(q, original, false, at);
        else if (f.has(S29) && g.arena.solid(at.up(-.2)))
            g.fields.zone(f, S29, at, q.path.child(f, S29));
        if (!shards) return;
        Path branch = q.path.child(f, P26);
        Vec dir = q.velocity.horizontal().unit();
        if (dir.length() == 0) dir = f.aim().horizontal().unit();
        for (int i = -1; i <= 1; i++) {
            Vec velocity = dir.rotate(i * .7).times(.78).up(.16);
            add(new Flight(g.nextId(), Kind.CHIP, q.volley, branch, at.up(.06), velocity, 1));
        }
    }

    private void snowHit(Flight q, Fighter e, boolean fragment, Vec at) {
        Volley v = q.volley;
        Fighter f = v.owner;
        if (!g.combat.valid(f, e)) return;
        if (fragment && v.fragments.merge(e.id(), 1, Integer::sum) > 2) return;
        boolean first = v.marked.add(e.id());
        if (first) {
            if (f.has(S13) || f.has(G15)) g.arena.cue(Arena.Cue.MARK, e.pos().up(2));
            if (f.has(S13)) e.l.swordMarks.put(f.id(), g.now + t.ticks(S13, "window"));
            if (f.has(G15)) e.l.arrowMarks.put(f.id(), g.now + t.ticks(G15, "window"));
        }
        if (fragment) g.combat.slow(f, e, P26);
        if (first && f.has(G25)) g.fields.zone(f, G25, at, q.path.child(f, G25));
        double amount =
                (fragment ? t.v(P26, "damage") : v.base) + (first ? f.add(G25, "damage") : 0);
        Augment source = fragment ? P26 : v.base > 0 ? P16 : G25;
        g.combat.effect(f, e, source, amount, q.path, true, q.p);
    }

    private record Impact(Fighter fighter, Vec pos, double distance) {}

    record Line(Fighter target, Vec stop) {}

    Line line(Fighter owner, Vec start, Vec end, double extra) {
        Vec stop = g.arena.obstruction(start, end).orElse(end);
        var targets = collisions(null, owner, start, stop, extra);
        if (targets.isEmpty()) return new Line(null, stop);
        Impact hit = targets.getFirst();
        return new Line(hit.fighter(), hit.pos());
    }

    private List<Impact> collisions(Flight q, Vec a, Vec b) {
        return collisions(q, q.volley.owner, a, b, 0);
    }

    private List<Impact> collisions(Flight q, Fighter owner, Vec a, Vec b, double extra) {
        List<Impact> hits = new ArrayList<>();
        Vec delta = b.minus(a);
        for (Fighter e : g.players) {
            if (!g.combat.valid(owner, e) || q != null && q.touched.contains(e.id())) continue;
            if (q != null && q.kind == Kind.CHIP && q.volley.fragments.getOrDefault(e.id(), 0) >= 2)
                continue;
            Vec p = e.pos();
            // Inflate the player hull by projectile radius. Intersect a line segment with three
            // slabs.
            double t0 = 0, t1 = 1;
            double[] d = {delta.x(), delta.y(), delta.z()};
            double[] p0 = {a.x() - p.x(), a.y() - p.y(), a.z() - p.z()};
            double width = e.bodyRadius() + .1 + extra;
            double height = e.bodyHeight() + .1;
            double[] min = {-width, -.1, -width}, max = {width, height, width};
            for (int i = 0; i < 3; i++) {
                // A turn on a hitbox face can round just outside it when converted back to local
                // coordinates.
                if (q != null && q.returning) {
                    if (Math.abs(p0[i] - min[i]) < 1e-9) p0[i] = min[i];
                    else if (Math.abs(p0[i] - max[i]) < 1e-9) p0[i] = max[i];
                }
                if (Math.abs(d[i]) < 1e-8) {
                    if (p0[i] < min[i] || p0[i] > max[i]) {
                        t1 = -1;
                        break;
                    }
                    continue;
                }
                double lo = (min[i] - p0[i]) / d[i], hi = (max[i] - p0[i]) / d[i];
                t0 = Math.max(t0, Math.min(lo, hi));
                t1 = Math.min(t1, Math.max(lo, hi));
            }
            if (t0 <= t1) hits.add(new Impact(e, a.add(delta.times(t0)), t0));
        }
        hits.sort(Comparator.comparingDouble(Impact::distance));
        return hits;
    }
}
