package moe.vespera.augmentbrawl.core;

import java.util.*;

public final class Loadout {
    private final EnumSet<Augment> owned = EnumSet.noneOf(Augment.class);
    private final List<Augment> order = new ArrayList<>();
    private final List<Augment> active = new ArrayList<>(2);

    public boolean has(Augment a) {
        return owned.contains(a);
    }

    public boolean canAdd(Augment a) {
        return !has(a) && (!a.active() || active.size() < 2);
    }

    public int size() {
        return order.size();
    }

    public boolean add(Augment a) {
        if (!canAdd(a)) return false;
        owned.add(a);
        order.add(a);
        if (a.active()) active.add(a);
        return true;
    }

    public Augment slot(int slot) {
        return slot >= 0 && slot < active.size() ? active.get(slot) : null;
    }

    public List<Augment> list() {
        return List.copyOf(order);
    }
}
