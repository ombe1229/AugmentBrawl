package moe.vespera.augmentbrawl.core;

import java.util.UUID;

/** Immutable ancestry of one causal branch, shared by projectiles, summons and delayed work. */
public record Path(long root, Path parent, UUID player, Augment effect) {
    public static Path root(long id) {
        return new Path(id, null, null, null);
    }

    public boolean contains(Fighter f, Augment a) {
        for (Path p = this; p != null; p = p.parent)
            if (p.effect == a && f.id().equals(p.player)) return true;
        return false;
    }

    public Path child(Fighter f, Augment a) {
        if (contains(f, a)) throw new IllegalStateException("Repeated effect on one branch: " + a);
        return new Path(root, this, f.id(), a);
    }
}
