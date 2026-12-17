package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import java.util.*;

/** Shared accounting for one release, including its return path and fragments. */
final class Volley {
    final Path path;
    final Fighter owner;
    final Vec origin;
    final boolean crouched, airborne, rockets;
    final double base;
    final Map<UUID, Double> direct = new HashMap<>(), back = new HashMap<>();
    final Set<UUID> counted = new HashSet<>(), marked = new HashSet<>();
    final Map<UUID, Integer> fragments = new HashMap<>();
    final Map<UUID, Double> crit = new HashMap<>();
    final Map<UUID, Double> splash = new HashMap<>();
    boolean sleep, slept, breached;
    boolean raised, ricochetChecked, turnPlayed, catchPlayed, shower;

    Volley(Fighter owner, Path path, double base) {
        this.owner = owner;
        this.path = path;
        this.base = base;
        origin = owner.eye();
        crouched = owner.sneaking;
        airborne = !owner.grounded;
        rockets = owner.has(P32);
    }

    Fighter shooter() {
        return path.contains(owner, P16) ? null : owner;
    }

    double allowance(UUID victim, double part, boolean returning) {
        double amount = consume(returning ? back : direct, victim, part);
        return returning ? amount * owner.t.pct(P11, "ratio") : amount;
    }

    double splashAllowance(UUID victim, double part) {
        return consume(splash, victim, part);
    }

    private double consume(Map<UUID, Double> ledger, UUID victim, double part) {
        double limit = owner.has(P25) ? owner.t.pct(P25, "cap") : 1;
        double used = ledger.getOrDefault(victim, 0.0);
        double amount = Math.max(0, Math.min(part, limit - used));
        ledger.put(victim, used + amount);
        return amount;
    }
}
