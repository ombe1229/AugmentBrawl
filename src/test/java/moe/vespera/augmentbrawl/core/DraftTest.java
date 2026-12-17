package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class DraftTest {
    @Test
    void catalogIsComplete() {
        Tuning t = new Tuning();
        for (var tier : Grade.values())
            assertEquals(
                    tier == Grade.SILVER ? 30 : tier == Grade.GOLD ? 34 : 35,
                    Arrays.stream(Augment.values()).filter(a -> a.grade == tier).count());
        assertEquals(99, CAP.max);
        assertEquals(5, Arrays.stream(Augment.values()).filter(Augment::active).count());
        for (Augment a : Augment.values()) {
            assertFalse(t.description(a).contains("{"));
            for (var e : a.defaults.entrySet()) t.set(a, e.getKey(), e.getValue());
        }
        assertThrows(IllegalArgumentException.class, () -> t.set(S03, "haste", -1));
        assertThrows(IllegalArgumentException.class, () -> t.set(P16, "interval", 0));
        assertThrows(IllegalArgumentException.class, () -> t.set(G16, "hp", Double.NaN));
    }

    @Test
    void longDraftNeverLeaksCards() {
        var rng = new Random(2);
        var tuning = new Tuning();
        var r = new Rules();
        for (Grade g : Grade.values()) {
            Loadout f = new Loadout();
            f.add(S30);
            f.add(G29);
            for (int slot = 1; slot <= 25; slot++) {
                Draft draft = new Draft(g, f, tuning, r, rng);
                assertFalse(draft.done());
                var all = new HashSet<Augment>();
                for (int i = 0; i < 3; i++) assertTrue(all.add(draft.card(i)));
                for (int i = 0; i < 3; i++) {
                    boolean rerolled = draft.roll(i);
                    if (slot <= 23) assertTrue(rerolled);
                    if (rerolled) assertTrue(all.add(draft.card(i)));
                    assertFalse(draft.roll(i));
                }
                for (Augment a : all) {
                    assertFalse(f.has(a));
                    assertEquals(g, a.grade);
                    assertFalse(a.active());
                }
                assertTrue(draft.pick(0));
                assertFalse(draft.pick(1));
            }
        }
    }

    @Test
    void poolExhaustionAndCapSkipSafely() {
        var t = new Tuning();
        var r = new Rules();
        var rng = new Random(0);
        for (Augment a : Augment.values()) t.enable(a, a == P14);
        Loadout f = new Loadout();
        Draft d = new Draft(Grade.PRISM, f, t, r, rng);
        assertNotNull(d.card(0));
        assertNull(d.card(1));
        assertFalse(d.roll(0));
        assertFalse(d.pick(1));
        d.timeout(r, rng);
        assertTrue(f.has(P14));
        assertTrue(new Draft(Grade.PRISM, f, t, r, rng).skipped());
        assertTrue(new Draft(Grade.GOLD, f, new Tuning(), r.set(CAP, 1), rng).skipped());
        assertThrows(IllegalArgumentException.class, () -> r.check(t));
        assertDoesNotThrow(() -> r.set(SILVER, 0).set(GOLD, 0).set(PRISM, 100).check(t));
        for (int i = 0; i < 100; i++) assertEquals(Grade.PRISM, Draft.draw(r, rng));
    }

    @Test
    void teamChoiceAndBalanceAreIndependent() {
        var ids = new LinkedHashMap<UUID, Integer>();
        for (int i = 0; i < 4; i++) ids.put(new UUID(4, i), i == 0 ? 1 : 2);
        var r = new Rules().set(TEAMS, 2);
        var rng = new Random(7);
        assertThrows(IllegalArgumentException.class, () -> Teams.assign(r, ids, rng, false));
        assertEquals(2, Collections.frequency(Teams.assign(r, ids, rng, true).values(), 2));
        assertEquals(ids, Teams.assign(r.set(UNBALANCED, 1), ids, rng, false));
        assertThrows(
                IllegalArgumentException.class,
                () -> Teams.assign(r.set(TEAM_SIZE, 2), ids, rng, false));
        assertEquals(
                4, new HashSet<>(Teams.assign(r.set(TEAMS, 0), ids, rng, false).values()).size());
    }
}
