package moe.vespera.augmentbrawl.core;

import java.util.*;

class Fixture implements Arena {
    Rules rules = new Rules();
    Tuning t = new Tuning();
    List<Fighter> users = new ArrayList<>();
    Fighter a, b, c, d;
    Battle g;
    double wallX = 100;
    int moves, enters, marks, bursts, ice;
    Vec velocity = Vec.ZERO;

    @Override
    public boolean iceWall(Vec p, Vec dir, int ticks, double radius) {
        ice = ticks;
        return true;
    }

    Map<Long, Model> actors = new HashMap<>();
    List<Combat.Hit> events = new ArrayList<>();
    List<Fighter> helpers = List.of();

    Fixture() {
        a = add("Alpha", 1);
        b = add("Bravo", 2);
        c = add("Charlie", 1);
        d = add("Delta", 1);
        g =
                new Battle(
                        rules,
                        t,
                        users,
                        Set.of(a.id(), b.id(), c.id(), d.id()),
                        this,
                        new Random(0),
                        false,
                        false,
                        0);
        pose(a, 0, 0, 0);
        pose(b, 0, 0, 2);
        pose(c, 7, 0, 7);
        pose(d, -7, 0, -7);
    }

    /** Rebuild the immutable participant list for three-way collision tests. */
    void freeForAll() {
        g.close();
        users.clear();
        a = add("Alpha", 1);
        b = add("Bravo", 2);
        c = add("Charlie", 3);
        g =
                new Battle(
                        rules,
                        t,
                        users,
                        Set.of(a.id(), b.id(), c.id()),
                        this,
                        new Random(0),
                        false,
                        false,
                        0);
        pose(a, 0, 0, 0);
        pose(b, 0, 0, 2);
        pose(c, 0, 0, 5);
    }

    Fighter add(String name, int team) {
        var f = new Fighter(UUID.nameUUIDFromBytes(name.getBytes()), name, team, rules, t);
        users.add(f);
        return f;
    }

    @Override
    public boolean solid(Vec p) {
        return p.y() < 0 || p.x() >= wallX;
    }

    @Override
    public void enter(Fighter f, Vec p, boolean respawn) {
        enters++;
    }

    @Override
    public void mark(Fighter f, Fighter e, int ticks) {
        marks++;
    }

    @Override
    public void model(long k, Model m, Vec p, Vec dir) {
        actors.put(k, m);
    }

    @Override
    public void hide(long k) {
        actors.remove(k);
    }

    @Override
    public void hit(
            Fighter f, Fighter e, Combat.Hit hit, double absorbed, double lost, boolean crit) {
        events.add(hit);
    }

    @Override
    public void down(Fighter f, Fighter k, List<Fighter> assist, boolean ot) {
        helpers = assist;
    }

    @Override
    public void velocity(Fighter f, Vec v, Motion m) {
        moves++;
        velocity = v;
    }

    @Override
    public void ring(Augment id, Vec at, double r) {
        bursts++;
    }

    void pose(Fighter f, double x, double y, double z) {
        pose(f, new Vec(x, y, z), new Vec(0, 0, f == b ? -1 : 1), Vec.ZERO, y == 0, false, false);
    }

    void pose(
            Fighter f,
            Vec p,
            Vec aim,
            Vec direction,
            boolean ground,
            boolean sneak,
            boolean sprint) {
        f.pose(p, aim, direction, ground, sneak, sprint, sprint ? 1.3 : 1.62);
    }

    void give(Fighter f, Augment... ids) {
        for (var id : ids) if (!f.loadout.add(id)) throw new IllegalArgumentException(id.name());
        f.l.hp = f.maxHealth();
        f.l.jumps = f.maxJumps();
        f.l.snow = f.snowCap();
    }

    void advance(int ticks) {
        for (int i = 0; i < ticks; i++) g.tick();
    }

    void hit(Fighter f, Fighter e, double damage) {
        g.combat.effect(f, e, Augment.P08, damage, g.path(), false, f.pos());
    }

    boolean swing(Fighter f, Fighter e) {
        return g.combat.swing(f, e, 1);
    }
}
