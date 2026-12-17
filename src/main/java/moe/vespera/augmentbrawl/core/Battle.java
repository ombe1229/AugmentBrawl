package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import java.util.*;
import java.util.function.Consumer;

/** Exactly one round. Dropping a Battle invalidates all its queued effects. */
public final class Battle {
    final Rules rules;
    final Tuning t;
    final Random random;
    final Arena arena;
    final List<Fighter> players;
    final Map<UUID, Fighter> byId = new LinkedHashMap<>();
    final boolean overtime;
    final Techniques skills;
    final Combat combat;
    final Motion motion;
    final Flights flights;
    final Fields fields;
    final int diameter;
    final int started;
    int now;
    private double half;
    private long sequence;
    private boolean closed;
    private final ArrayDeque<Runnable> reactions = new ArrayDeque<>();
    private final PriorityQueue<Task> later =
            new PriorityQueue<>(Comparator.comparingInt(Task::due).thenComparingLong(Task::serial));
    private boolean resolving;

    private record Task(int due, long serial, Runnable action) {}

    public Battle(
            Rules rules,
            Tuning t,
            List<Fighter> players,
            Set<UUID> participants,
            Arena arena,
            Random random,
            boolean overtime,
            boolean rematch,
            int start) {
        this.rules = rules;
        this.t = t;
        this.arena = arena;
        this.players = List.copyOf(players);
        this.random = random;
        this.overtime = overtime;
        this.started = start;
        this.now = start;
        this.diameter = rules.diameter(players.size());
        this.half = diameter * .5;
        skills = new Techniques(this);
        combat = new Combat(this);
        motion = new Motion(this);
        flights = new Flights(this);
        fields = new Fields(this);
        for (Fighter f : players) {
            byId.put(f.id(), f);
            f.newRound(f.present() && participants.contains(f.id()), !rematch);
        }
        arena.startBorder(diameter, overtime ? rules.seconds(SHRINK) : 0);
        for (Fighter f : players) if (f.playing()) spawn(f, false);
    }

    public int now() {
        return now;
    }

    public boolean overtime() {
        return overtime;
    }

    public double half() {
        return half;
    }

    public Combat combat() {
        return combat;
    }

    public Flights flights() {
        return flights;
    }

    public Motion movement() {
        return motion;
    }

    public Fighter player(UUID id) {
        return byId.get(id);
    }

    public List<Fighter> players() {
        return players;
    }

    long nextId() {
        return ++sequence;
    }

    Path path() {
        return Path.root(nextId());
    }

    boolean live(Fighter f, int serial) {
        return !closed && f.alive() && f.serial == serial;
    }

    void after(int ticks, Runnable action) {
        later.add(new Task(now + Math.max(1, ticks), nextId(), action));
    }

    void laterLife(Fighter f, int ticks, Runnable action) {
        int life = f.serial;
        after(
                ticks,
                () -> {
                    if (live(f, life)) action.run();
                });
    }

    /** Breadth-first effects prevent deep recursion and make deaths idempotent. */
    void react(Runnable action) {
        if (closed) return;
        reactions.add(action);
        if (resolving) return;
        resolving = true;
        try {
            while (!reactions.isEmpty()) reactions.removeFirst().run();
        } finally {
            resolving = false;
            reactions.clear();
        }
    }

    void in(Vec center, double radius, Consumer<Fighter> action) {
        for (Fighter f : players)
            if (f.alive() && center.distanceSq(f.pos()) <= radius * radius) action.accept(f);
    }

    Fighter nearestEnemy(Fighter owner, Vec pos, double range, Set<UUID> exclude) {
        double sq = range * range;
        Fighter found = null;
        for (Fighter f : players)
            if (f.alive() && !owner.ally(f) && !exclude.contains(f.id())) {
                double d = f.pos().distanceSq(pos);
                if (d <= sq) {
                    sq = d;
                    found = f;
                }
            }
        return found;
    }

    private void spawn(Fighter f, boolean respawn) {
        Vec previous = f.pos();
        List<Vec> valid =
                arena.spawnPoints(half).stream()
                        .filter(p -> p.inside(half - .4) && arena.standable(p))
                        .toList();
        if (valid.isEmpty()) throw new IllegalStateException("경계 안에 유효한 부활 지점이 없습니다.");
        record Candidate(Vec pos, double priority) {}
        var ranked = new ArrayList<Candidate>();
        for (Vec p : valid) {
            double rank = random.nextDouble() * 1.4;
            if (respawn) rank += Math.min(12, p.distance(previous)) * .15;
            for (Fighter other : players)
                if (other.alive() && other != f) {
                    double d = p.distance(other.pos());
                    if (d < 1.25) rank -= 500;
                    if (f.ally(other)) {
                        if (d > 1.6 && d < 8) rank += 5;
                        else rank -= Math.min(40, d) * .03;
                    } else {
                        rank -= Math.max(0, 15 - d) * 2;
                        if (d < 20 && arena.obstruction(other.eye(), p.up(1.4)).isEmpty())
                            rank -= 5;
                    }
                }
            ranked.add(new Candidate(p, rank));
        }
        ranked.sort(Comparator.comparingDouble(Candidate::priority).reversed());
        int count = 1;
        while (count < Math.min(3, ranked.size())
                && ranked.get(count).priority() > ranked.getFirst().priority() - 2) count++;
        Vec spawn = ranked.get(random.nextInt(count)).pos();
        f.spawn(spawn, now, respawn);
        arena.enter(f, spawn, respawn);
    }

    public void tick() {
        if (closed) return;
        now++;
        if (overtime) {
            double pct = Math.min(1, (now - started) / (double) rules.seconds(SHRINK));
            double expected = diameter + (Arena.FINAL_WIDTH - diameter) * pct;
            half = arena.borderWidth(expected) * .5;
        } else half = arena.borderWidth(diameter) * .5;
        for (Fighter f : players) {
            if (!f.playing()) continue;
            if (!f.alive()) {
                if (!overtime && f.respawnAt > 0 && f.respawnAt <= now) spawn(f, true);
                continue;
            }
            f.l.shields.removeIf(s -> s.expires <= now);
            f.l.record(now, f.pos(), f.hp());
            if (f.pos().y() < -12) {
                combat.environment(f, f.maxHealth() * 2 + f.shield());
                if (f.alive()) warp(f, arena.spawnPoints(half).getFirst());
                continue;
            }
            if (!f.pos().inside(half) && (now - started) % 10 == 0) {
                arena.cue(Arena.Cue.BURN, f.pos().up(.6));
                double severity =
                        overtime
                                ? 1 + Math.max(0, now - started - rules.seconds(SHRINK)) / 200.0
                                : 1;
                combat.environment(f, f.maxHealth() * rules.get(BORDER_DAMAGE) / 100.0 * severity);
            }
            if (!f.alive()) continue;
            skills.tick(f);
            if (!f.alive()) continue;
            motion.tick(f);
            if (f.alive()) combat.tick(f);
        }
        while (!later.isEmpty() && later.peek().due() <= now) react(later.remove().action());
        fields.tick();
        flights.tick();
    }

    void warp(Fighter f, Vec p) {
        f.l.wall = null;
        f.l.jumpFrom = -100;
        f.l.rising = false;
        f.l.planted = 0;
        f.l.approach = 0;
        f.l.wellAnchor = null;
        f.l.holdStill = -1;
        f.l.stepUntil = 0;
        f.position(p);
        f.l.prev = p;
        f.l.high = p.y();
        arena.warp(f, p);
    }

    void death(Fighter victim, Fighter attacker) {
        var l = victim.l;
        if (l.fairy != null) arena.hide(l.fairyKey);
        l.hp = 0;
        victim.respawnAt = overtime ? 0 : now + rules.seconds(RESPAWN);
        var helpers = new ArrayList<Fighter>();
        if (!overtime) {
            victim.deaths++;
            Set<Fighter> direct = new LinkedHashSet<>();
            if (attacker != null && !attacker.ally(victim) && attacker.present())
                direct.add(attacker);
            for (Fighter f : players) {
                if (!f.present() || f.ally(victim)) continue;
                double damage = 0;
                var history = l.damage.get(f.id());
                if (history != null)
                    for (var sample : history)
                        if (now - sample.tick() <= 100) damage += sample.amount();
                if (damage >= victim.maxHealth() * .1
                        || l.control.getOrDefault(f.id(), -1000) >= now - 100) direct.add(f);
            }
            Set<Fighter> contributors = new LinkedHashSet<>(direct);
            for (Fighter helper : players) {
                if (!helper.present() || helper.ally(victim)) continue;
                for (Fighter participant : direct)
                    if (helper != participant
                            && helper.ally(participant)
                            && participant.l.aid.getOrDefault(helper.id(), -1000) >= now - 100) {
                        contributors.add(helper);
                        break;
                    }
            }
            for (Fighter f : contributors) {
                if (f == attacker) f.kills++;
                else {
                    f.assists++;
                    helpers.add(f);
                }
                if (f.has(G16)) {
                    f.trees++;
                    if (!f.contributedThisRound) {
                        f.firstRings++;
                        f.contributedThisRound = true;
                    }
                    if (f.alive()) arena.cue(Arena.Cue.GROW, f.pos().up(.55));
                }
                if (f.alive() && f.trigger(S23, now))
                    combat.heal(f, f, t.v(S23, "heal"), path().child(f, S23), false);
            }
        }
        l.shields.clear();
        arena.down(victim, attacker, List.copyOf(helpers), overtime);
    }

    public void close() {
        if (closed) return;
        closed = true;
        later.clear();
        reactions.clear();
        flights.clear();
        fields.clear();
        arena.clearRound();
    }
}
