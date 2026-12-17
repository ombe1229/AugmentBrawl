package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import java.util.*;

/** A read-only view of the very same deadlines used by combat. No display-side timers. */
public record Cooldown(
        Augment augment,
        Part part,
        State state,
        int ticks,
        int duration,
        List<Target> targets,
        boolean otherReady) {
    public enum Part {
        MAIN,
        SHIELD,
        BURST,
        TARGET,
        QUIET,
        REFILL
    }

    public enum State {
        READY,
        WAITING,
        IN_FLIGHT,
        NEXT_FIGHT,
        NEXT_ROUND
    }

    public record Target(String name, int ticks) {}

    public static List<Cooldown> read(Fighter f, Collection<Fighter> players, int now) {
        List<Cooldown> result = new ArrayList<>();
        for (Augment a : f.loadout.list()) {
            if (a == P17) {
                result.add(timer(a, Part.SHIELD, f.bellReady - now, f.t.cd(a)));
                result.add(timer(a, Part.BURST, f.remaining(a, now), f.t.cd(a)));
            } else if (a == P10 || a == G28 || a == P24 || a == S15) {
                result.add(targets(f, a, players, now));
            } else {
                Cooldown timer = single(f, a, now);
                if (timer != null) result.add(timer);
            }
        }
        return List.copyOf(result);
    }

    private static Cooldown single(Fighter f, Augment a, int now) {
        var life = f.l;
        var tuning = f.t;
        int quiet = now - life.lastFight;
        if (a == S08 || a == S21) {
            int delay = f.regenerationDelay();
            return timer(a, Part.QUIET, life.regenStarted ? 0 : delay - quiet, delay);
        }
        if (a == S18 || a == G10) {
            int wait = tuning.ticks(a, "wait");
            int remaining =
                    a == G10 ? life.lastHealthLoss + wait - now : life.firstSnow ? 0 : wait - quiet;
            return timer(a, Part.QUIET, remaining, wait);
        }
        if (a == S26) return timer(a, Part.REFILL, f.snowIn(now), f.snowInterval());
        if (a == P14) return condition(a, f.phoenix ? State.NEXT_ROUND : State.READY);
        if (a == G29 && f.pearlInFlight()) return condition(a, State.IN_FLIGHT);
        if (a == P32)
            return timer(a, Part.MAIN, life.breachNext - now, tuning.ticks(a, "interval"));
        if (!a.defaults.containsKey("cd")) return null;

        int remaining = f.remaining(a, now);
        int duration = tuning.cd(a);
        if (a == P29
                && life.born + f.rules.seconds(Option.REWIND_LOCK) > f.ready.getOrDefault(a, 0))
            duration = f.rules.seconds(Option.REWIND_LOCK);
        if (a == P27 && life.helmetUntil - now > remaining)
            return timer(a, Part.MAIN, life.helmetUntil - now, tuning.ticks(a, "time"));
        if (a == P20) {
            if (life.hibernateUsed && remaining == 0) return condition(a, State.NEXT_FIGHT);
            int wait = tuning.ticks(a, "wait");
            if (!life.hibernateUsed && wait - quiet > remaining)
                return timer(a, Part.QUIET, wait - quiet, wait);
        }
        return timer(a, Part.MAIN, remaining, duration);
    }

    private static Cooldown targets(
            Fighter owner, Augment a, Collection<Fighter> players, int now) {
        int duration =
                a == P24 ? Fighter.SwordLock.ceilTick(owner.fastIntervalTicks()) : owner.t.cd(a);
        int firstExpiry = Integer.MAX_VALUE;
        List<Target> locked = new ArrayList<>();
        boolean available = false;
        for (Fighter target : players) {
            if (!target.playing() || a != G28 && owner.ally(target)) continue;
            var lock = a == P24 ? target.l.fast.get(owner.id()) : null;
            int expires =
                    switch (a) {
                        case S15 -> target.l.upperImmune;
                        case P10 -> owner.rootReady.getOrDefault(target.id(), 0);
                        case G28 -> owner.honeyReady.getOrDefault(target.id(), 0);
                        case P24 -> lock == null ? 0 : lock.readyAt();
                        default -> throw new AssertionError(a);
                    };
            if (expires > now) {
                locked.add(new Target(target.name(), expires - now));
                if (lock != null && expires < firstExpiry) {
                    duration = expires - lock.hitAt();
                    firstExpiry = expires;
                }
            } else if (target.alive()) available = true;
        }
        if (locked.isEmpty()) return timer(a, Part.TARGET, 0, duration);
        locked.sort(Comparator.comparingInt(Target::ticks));
        return new Cooldown(
                a,
                Part.TARGET,
                State.WAITING,
                locked.getFirst().ticks(),
                duration,
                List.copyOf(locked),
                available);
    }

    private static Cooldown condition(Augment a, State state) {
        return new Cooldown(a, Part.MAIN, state, 0, 0, List.of(), false);
    }

    private static Cooldown timer(Augment a, Part part, int ticks, int duration) {
        return new Cooldown(
                a,
                part,
                ticks > 0 ? State.WAITING : State.READY,
                Math.max(0, ticks),
                duration,
                List.of(),
                false);
    }
}
