package moe.vespera.augmentbrawl.core;

import moe.vespera.augmentbrawl.core.Augment.Grade;

import java.util.*;

/** A single simultaneous choice. All replacements come from the remainder of the same shuffle. */
public final class Draft {
    public static final int SLOTS = 3;
    private final Augment[] cards = new Augment[SLOTS];
    private final boolean[] rolled = new boolean[SLOTS];
    private final Deque<Augment> pool = new ArrayDeque<>();
    public final Grade grade;
    private final Loadout loadout;
    private Augment chosen;

    public static Grade draw(Rules rules, Random random) {
        int left = random.nextInt(100);
        for (Grade g : Grade.values()) if ((left -= rules.weight(g)) < 0) return g;
        throw new IllegalStateException("등급 확률 합계 오류");
    }

    public Draft(Grade grade, Loadout loadout, Tuning tuning, Rules rules, Random random) {
        this.grade = grade;
        this.loadout = loadout;
        if (rules.limited(loadout.size())) return;
        List<Augment> valid = new ArrayList<>();
        for (Augment a : Augment.values())
            if (a.grade == grade && loadout.canAdd(a) && tuning.enabled(a)) valid.add(a);
        Collections.shuffle(valid, random);
        pool.addAll(valid);
        for (int i = 0; i < SLOTS; i++) cards[i] = pool.poll();
    }

    public boolean skipped() {
        return cards[0] == null;
    }

    public boolean done() {
        return chosen != null || skipped();
    }

    public Augment chosen() {
        return chosen;
    }

    public Augment card(int slot) {
        return slot < 0 || slot >= SLOTS ? null : cards[slot];
    }

    public boolean canRoll(int slot) {
        return !done() && card(slot) != null && !rolled[slot] && !pool.isEmpty();
    }

    public boolean roll(int slot) {
        if (!canRoll(slot)) return false;
        rolled[slot] = true;
        cards[slot] = pool.removeFirst();
        return true;
    }

    public boolean pick(int slot) {
        if (done() || card(slot) == null || !loadout.add(card(slot))) return false;
        chosen = card(slot);
        return true;
    }

    public void timeout(Rules rules, Random random) {
        if (done()) return;
        int size = 0;
        while (size < SLOTS && cards[size] != null) size++;
        pick(rules.get(Option.INACTIVE) == 0 ? random.nextInt(size) : 0);
    }
}
