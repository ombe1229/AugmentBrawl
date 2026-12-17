package moe.vespera.augmentbrawl.core;

import java.util.*;

/** Bridge to the world. All coordinates are local to the arena's center at floor level. */
public interface Arena {
    enum Model {
        ARROW,
        SNOW,
        SHARD,
        SLIME,
        BEE,
        GOLEM,
        WOLF,
        PEARL,
        ROCKET,
        RAIN_ARROW,
        RAIN_ROCKET,
        FAIRY,
        BLADE
    }

    enum Cue {
        HIT,
        CRITICAL,
        SHIELD,
        BREAK,
        HEAL,
        BOOST,
        BURN,
        PHOENIX,
        JUMP,
        TELEPORT,
        WARN,
        STRIKE,
        SLOW,
        MARK,
        ARROW_TURN,
        ARROW_CAUGHT,
        SNOW_HIT,
        SHATTER,
        ROOT,
        GUARD,
        COMBO,
        CHIME,
        GROW,
        ORE,
        GOLEM_SHOT,
        CHARGE,
        HASTE,
        ICY,
        PIERCE,
        RELEASE,
        RESPAWN,
        DOWN,
        ICE_WALL,
        PEARL_THROW,
        PEARL_MISS,
        PULL
    }

    enum Motion {
        REPLACE,
        ADD,
        HORIZONTAL,
        VERTICAL
    }

    default boolean solid(Vec pos) {
        return pos.y() < 0;
    }

    default boolean clear(Vec feet) {
        return clear(feet, 1);
    }

    default boolean clear(Vec feet, double scale) {
        double side = .3 * scale - .01;
        for (double x : new double[] {-side, side})
            for (double z : new double[] {-side, side})
                for (double h : new double[] {.01, .9 * scale, 1.8 * scale - .01})
                    if (solid(feet.add(x, h, z))) return false;
        return true;
    }

    default boolean standable(Vec pos) {
        return standable(pos, 1);
    }

    default boolean standable(Vec pos, double scale) {
        return clear(pos, scale) && solid(pos.up(-.08));
    }

    default boolean wall(Vec feet, double distance) {
        for (int i = 0; i < 8; i++) {
            Vec p =
                    feet.add(
                            distance * Math.cos(i * Math.PI / 4),
                            .6,
                            distance * Math.sin(i * Math.PI / 4));
            if (solid(p) || solid(p.up(.8))) return true;
        }
        return false;
    }

    default Optional<Vec> obstruction(Vec start, Vec end) {
        Vec delta = end.minus(start);
        int steps = Math.max(1, (int) Math.ceil(delta.length() / .15));
        for (int i = 1; i <= steps; i++) {
            Vec p = start.add(delta.times((double) i / steps));
            if (solid(p)) return Optional.of(p);
        }
        return Optional.empty();
    }

    default List<Vec> spawnPoints(double half) {
        List<Vec> spots = new ArrayList<>();
        for (double r : new double[] {half * .74, half * .50})
            for (int i = 0; i < 16; i++) spots.add(new Vec(r, 0, 0).rotate(i * Math.PI / 8));
        return spots;
    }

    default boolean selectsCards(Fighter player) {
        return true;
    }

    default void automaticPick(Fighter f, Augment chosen) {}

    default void enter(Fighter player, Vec pos, boolean respawn) {}

    default void warp(Fighter player, Vec pos) {}

    default void velocity(Fighter player, Vec vec, Motion motion) {}

    default void down(Fighter player, Fighter killer, List<Fighter> helpers, boolean overtime) {}

    default void hit(
            Fighter player,
            Fighter victim,
            Combat.Hit hit,
            double absorbed,
            double lost,
            boolean crit) {}

    default void model(long key, Model type, Vec pos, Vec direction) {}

    // Carry the actual shooter through rendering. A summon has an owner but no player aiming it.
    default void arrowTrail(Fighter shooter, Vec from, Vec to, boolean returning) {}

    default void trail(Fighter shooter, Model model, Vec from, Vec to) {}

    /** Play a cosmetic explosion. Damage always goes through Combat. */
    default void firework(Fighter shooter, Vec at, boolean rain) {}

    default void launch(Fighter shooter, Augment skill, Vec from, Vec to) {
        link(skill, from, to);
    }

    default void shotCue(Fighter shooter, Cue type, Vec pos) {
        cue(type, pos);
    }

    default void link(Augment skill, Vec from, Vec to) {}

    default void hide(long key) {}

    default void cue(Cue type, Vec pos) {}

    default void ring(Augment effect, Vec pos, double radius) {}

    /** Refresh an existing zone without replaying its creation sound. */
    default void pulse(Augment effect, Vec pos, double radius) {
        ring(effect, pos, radius);
    }

    default void mark(Fighter viewer, Fighter target, int ticks) {}

    /** Release this section when its zone expires, including early removal on death. */
    default Runnable coverGround(Fighter owner, Augment skill, Vec center, double radius) {
        return () -> {};
    }

    default boolean iceWall(Vec pos, Vec facing, int duration, double half) {
        return false;
    }

    /** Called only for direct contact with a designated breakable cell. */
    default boolean breach(Vec at) {
        return false;
    }

    /** A compact cue for an individual mechanic, separate from combat damage. */
    default void signal(Fighter owner, Augment skill, Vec at) {}

    /** One visible stroke per active sword mark, before the bleed consumes them. */
    default void slashes(Vec at, int marks) {}

    default void clearRound() {}

    double FINAL_WIDTH = 6;

    /**
     * Keep a full player hitbox inside. A border can overtake a player on either axis. Preserve
     * inward, lateral and vertical movement even at an outside corner.
     */
    static Vec constrain(Vec from, Vec to, double half) {
        double edge = Math.max(0, half - .301);
        double x = Math.clamp(to.x(), Math.min(-edge, from.x()), Math.max(edge, from.x()));
        double z = Math.clamp(to.z(), Math.min(-edge, from.z()), Math.max(edge, from.z()));
        return new Vec(x, to.y(), z);
    }

    /** A zero duration holds the regular arena at its full size. */
    default void startBorder(double width, int shrinkTicks) {}

    /** The simulator follows its own clock. Paper returns the live world boundary. */
    default double borderWidth(double simulatedWidth) {
        return simulatedWidth;
    }

    default void message(String text) {}
}
