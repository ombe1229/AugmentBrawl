package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import java.util.*;

public final class Fighter {
    private final UUID id;
    private final String name;
    private final int team;
    final Tuning t;
    final Rules rules;
    public final Loadout loadout = new Loadout();
    final EnumMap<Augment, Integer> ready = new EnumMap<>(Augment.class);
    int bellReady;
    final Map<UUID, Integer> honeyReady = new HashMap<>();
    final Map<UUID, Integer> rootReady = new HashMap<>();
    final Map<Augment, Double> bySkill = new EnumMap<>(Augment.class);
    int kills, assists, deaths, oreHits, ore, trees, firstRings;
    boolean contributedThisRound;
    double dealt, received, restored;
    boolean present = true, playing, phoenix;
    int serial, respawnAt;
    Life l = new Life();
    private Vec pos = Vec.ZERO;
    private Vec direction = new Vec(0, 0, 1);
    Vec move = Vec.ZERO;
    boolean grounded = true, sneaking, sprinting, swordInHand = true;
    double eye = 1.62;

    public Fighter(UUID id, String name, int team, Rules rules, Tuning t) {
        this.id = id;
        this.name = name;
        this.team = team;
        this.rules = rules;
        this.t = t;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public int team() {
        return team;
    }

    public boolean has(Augment a) {
        return loadout.has(a);
    }

    public boolean ally(Fighter other) {
        return other != null && other.team == team;
    }

    public boolean present() {
        return present;
    }

    public boolean playing() {
        return playing && present;
    }

    public boolean alive() {
        return playing() && l.hp > 0;
    }

    public boolean protectedFromHits(int now) {
        return now < l.safe || now < l.phoenixSafe;
    }

    public boolean rooted(int now) {
        return l.root > now || sleeping(now);
    }

    public boolean sleeping(int now) {
        return l.asleepUntil > now;
    }

    public double bodyRadius() {
        return .3 * scale();
    }

    public double bodyHeight() {
        return (sneaking ? 1.5 : 1.8) * scale();
    }

    public double scale() {
        return has(P34) ? t.pct(P34, "scale") : 1;
    }

    public void holdingSword(boolean value) {
        swordInHand = value;
    }

    /** True once when the equipped sword has actually finished a charge. */
    public boolean chargeCompleted(float fraction) {
        boolean ready = swordInHand && !has(P24) && fraction >= .999;
        boolean completed = ready && l.charging;
        l.charging = swordInHand && !has(P24) && !ready;
        l.fullSword = ready;
        return completed;
    }

    public Readout feedback() {
        return l.feedback;
    }

    public boolean hasted(int now) {
        for (int until : l.haste.values()) if (until > now) return true;
        return false;
    }

    public boolean sneaking() {
        return sneaking;
    }

    public int kills() {
        return kills;
    }

    public int assists() {
        return assists;
    }

    public int deaths() {
        return deaths;
    }

    public int score() {
        return kills * rules.get(KILL) + assists * rules.get(ASSIST);
    }

    public double dealt() {
        return dealt;
    }

    public double received() {
        return received;
    }

    public double healed() {
        return restored;
    }

    public int growth() {
        return ore;
    }

    public int trees() {
        return trees;
    }

    public Map<Augment, Double> skillDamage() {
        return Map.copyOf(bySkill);
    }

    public double hp() {
        return l.hp;
    }

    public Vec pos() {
        return pos;
    }

    public Vec aim() {
        return direction;
    }

    public Vec eye() {
        return pos.up(eye);
    }

    public int snow() {
        return l.snow;
    }

    public int jumps() {
        return l.jumps;
    }

    public int respawnIn(int now) {
        return Math.max(0, respawnAt - now);
    }

    public int snowIn(int now) {
        return l.snowAt == 0 ? 0 : Math.max(0, l.snowAt - now);
    }

    public int snowCap() {
        return has(S26) ? t.count(S26, "capacity") : 2;
    }

    public int snowInterval() {
        return has(S26) ? t.ticks(S26, "interval") : 100;
    }

    public int maxJumps() {
        return (int) (add(S10, "jumps") + add(G08, "jumps") + add(P07, "jumps"));
    }

    public double shield() {
        double total = 0;
        for (var s : l.shields) total += s.amount;
        return total;
    }

    public double maxHealth() {
        return rules.get(HEALTH)
                + add(S01, "hp")
                + add(G01, "hp")
                + add(P01, "hp")
                + ore * t.v(P21, "hp")
                + (trees - firstRings) * t.v(G16, "hp")
                + firstRings * t.v(G16, "first");
    }

    public double sword() {
        return rules.get(SWORD)
                + add(S02, "attack")
                + add(P01, "attack")
                + ore * t.v(P21, "attack");
    }

    public double arrow() {
        return rules.get(ARROW) + ore * t.v(P21, "attack");
    }

    public double haste() {
        return (add(S03, "haste") + add(G02, "haste")) / 100.0;
    }

    public double reach() {
        return 3 + add(G05, "reach") + add(P05, "reach");
    }

    public double reachSpeedFactor() {
        return (1 - add(G05, "attackPenalty") / 100) * (1 - add(P05, "attackPenalty") / 100);
    }

    /** Full charges per second, or P24 hits per second against one opponent. */
    public double swordSpeed() {
        // P24 already converts positive haste to damage in Combat.swing.
        return has(P24) ? 20.0 / fastIntervalTicks() : 1.6 * (1 + haste()) * reachSpeedFactor();
    }

    double fastIntervalTicks() {
        return t.ticks(P24, "interval") / reachSpeedFactor();
    }

    public double crit() {
        return critWithout(null);
    }

    public double critWithout(Augment card) {
        double chance =
                (card == S05 ? 0 : add(S05, "crit"))
                        + (card == G03 ? 0 : add(G03, "crit"))
                        + (card == P03 ? 0 : add(P03, "crit"));
        return Math.min(1, chance / 100);
    }

    public double critFactor() {
        return 1.5 + add(G03, "critBonus") + add(P03, "critBonus");
    }

    public double vamp() {
        return (add(S09, "steal") + add(P06, "steal")) / 100.0;
    }

    public double speed(int now) {
        if (rooted(now)) return 0;
        double factor =
                1
                        + (add(P04, "speed")
                                        - add(P01, "penalty")
                                        - add(G01, "penalty")
                                        + (grounded ? add(S04, "speed") : 0))
                                / 100.0;
        for (var entry : l.haste.entrySet())
            if (entry.getValue() > now) factor += t.pct(entry.getKey(), "speed");
        return Math.clamp(factor * (l.slowUntil > now ? 1 - l.slow : 1), .05, 4);
    }

    double add(Augment a, String key) {
        return has(a) ? t.v(a, key) : 0;
    }

    public int remaining(Augment a, int now) {
        int until = ready.getOrDefault(a, 0);
        if (a == P29) until = Math.max(until, l.born + rules.seconds(REWIND_LOCK));
        return Math.max(0, until - now);
    }

    public boolean pearlInFlight() {
        return l.throwing;
    }

    int regenerationDelay() {
        return has(S08) ? t.ticks(S08, "wait") : 100;
    }

    boolean ready(Augment a, int now) {
        return has(a) && remaining(a, now) == 0;
    }

    boolean trigger(Augment a, int now) {
        if (!ready(a, now)) return false;
        ready.put(a, now + t.cd(a));
        return true;
    }

    void haste(Augment a, int until) {
        l.haste.put(a, until);
    }

    public void pose(
            Vec pos,
            Vec direction,
            Vec move,
            boolean ground,
            boolean sneaking,
            boolean sprinting,
            double eye) {
        this.pos = pos;
        this.direction = direction.unit();
        this.move = move;
        this.grounded = ground;
        this.sneaking = sneaking;
        this.sprinting = sprinting;
        this.eye = eye;
    }

    void position(Vec p) {
        pos = p;
    }

    void newRound(boolean participant, boolean resetPhoenix) {
        contributedThisRound = false;
        ready.clear();
        rootReady.clear();
        bellReady = 0;
        honeyReady.clear();
        if (resetPhoenix) phoenix = false;
        playing = participant;
        respawnAt = 0;
        l = new Life();
    }

    void spawn(Vec start, int now, boolean respawn) {
        l = new Life();
        serial++;
        respawnAt = 0;
        pose(start, Vec.ZERO.minus(start).horizontal().unit(), Vec.ZERO, true, false, false, 1.62);
        l.hp = maxHealth();
        if (has(S01) && !respawn) feedback().highlight(now, t.v(S01, "hp"));
        l.snow = snowCap();
        l.jumps = maxJumps();
        l.born = now;
        l.lastFight = now;
        l.lastHealthLoss = now;
        l.safe = respawn ? now + rules.seconds(PROTECTION) : 0;
        l.prev = start;
        l.high = start.y();
        l.record(now, pos, l.hp);
    }

    /** Keep fractional ticks for consecutive P24 hits so 10% and 20% remain distinct at 20 TPS. */
    record SwordLock(int hitAt, double deadline) {
        static int ceilTick(double tick) {
            // Floating point noise near exact tick boundaries must not add an extra tick.
            return (int) Math.ceil(tick - 1e-8);
        }

        int readyAt() {
            return ceilTick(deadline);
        }
    }

    /** Replaced atomically on every spawn. No cross-life marks, contributors or rewind frames. */
    static final class Life {
        double hp,
                high,
                sprintRun,
                slow,
                saved,
                helmet,
                damageStorm,
                damageWell,
                damageGolem,
                healing;
        int born,
                safe,
                phoenixSafe,
                root,
                slowUntil,
                snow,
                snowAt,
                jumps,
                lastFight,
                lastHealthLoss;
        int crouchStart = -1,
                sprintEnd = -200,
                aimUntil,
                chargeUntil,
                lastHoney = -200,
                meleeAt = -200;
        int lastSwap = -200,
                every4,
                shieldHits,
                arrowHits,
                twilightHits,
                returnUntil,
                shellUntil,
                narrowUntil,
                echoUntil,
                echoExpire,
                helmetUntil,
                wolfUntil,
                comboType,
                holdStill = -1;
        boolean wasGround = true,
                wasSprint,
                wasCrouch,
                regenStarted,
                engaged,
                hibernateUsed,
                firstSnow,
                landed,
                allowBoost,
                throwing;
        // Short-lived combat state belongs to this life only.
        int planted,
                stepUntil,
                jumpFrom = -100,
                upperImmune,
                parryUntil,
                parryNext,
                smashUntil,
                contactTick = -200,
                drawFrom,
                drawUntil,
                rushUntil,
                asleepUntil,
                awakeUntil,
                drowsyUntil,
                fairyUntil,
                breachNext;
        double approach;
        boolean rising, lifted, windBreak, charging, fullSword, sprintNotified;
        Vec wellAnchor;
        Path fairy;
        long fairyKey;
        Techniques.WallCheck wall;
        final Map<UUID, Techniques.Cuts> cuts = new HashMap<>();
        final Readout feedback = new Readout();
        Vec prev;
        final Map<UUID, SwordLock> fast = new HashMap<>();
        final Map<UUID, Integer> immune = new HashMap<>(),
                repeat = new HashMap<>(),
                swordMarks = new HashMap<>(),
                arrowMarks = new HashMap<>(),
                control = new HashMap<>(),
                aid = new HashMap<>(),
                lightning = new HashMap<>();
        final Map<UUID, Deque<Sample>> damage = new HashMap<>(), storm = new HashMap<>();
        final Map<UUID, Deque<Integer>> third = new HashMap<>();
        final List<Shield> shields = new ArrayList<>();
        final EnumMap<Augment, Integer> haste = new EnumMap<>(Augment.class);
        final Frame[] history = new Frame[61];

        void record(int now, Vec p, double hp) {
            history[now % history.length] = new Frame(p, hp, now);
        }

        Frame past(int now) {
            int target = Math.max(born, now - 60);
            Frame frame = history[target % history.length];
            return frame != null && frame.tick() == target ? frame : null;
        }
    }

    record Sample(int tick, double amount) {}

    record Frame(Vec pos, double hp, int tick) {}

    static final class Shield {
        final Fighter owner;
        final Augment skill;
        double amount;
        int expires;

        Shield(Fighter owner, Augment skill, double amount, int expires) {
            this.owner = owner;
            this.skill = skill;
            this.amount = amount;
            this.expires = expires;
        }
    }
}
