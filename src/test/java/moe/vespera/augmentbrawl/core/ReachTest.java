package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.List;

class ReachTest extends Fixture {
    private Cooldown timer(Fighter owner) {
        return Cooldown.read(owner, users, g.now()).stream()
                .filter(timer -> timer.augment() == P24)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void chargeSpeedIsScaledAfterPositiveBonusesWithNoDamageOrRangeLoss() {
        assertEquals(1.6, a.swordSpeed(), 1e-9);
        give(a, G05);
        assertEquals(3.5, a.reach());
        assertEquals(1.44, a.swordSpeed(), 1e-9);
        give(c, P05);
        assertEquals(4, c.reach());
        assertEquals(1.28, c.swordSpeed(), 1e-9);
        give(a, P05);
        give(c, G05);
        assertEquals(4.5, a.reach());
        assertEquals(.72, a.reachSpeedFactor(), 1e-9);
        assertEquals(1.152, a.swordSpeed(), 1e-9);
        assertEquals(a.swordSpeed(), c.swordSpeed());
        give(a, S03, G02);
        assertEquals(1.6 * 1.45 * .72, a.swordSpeed(), 1e-9);
        pose(b, 0, 0, 4.5);
        assertTrue(swing(a, b));
        assertEquals(100 - 12 * 1.15, b.hp(), 1e-9);
        assertEquals(12, a.arrow());
        assertEquals(1, a.speed(0));
    }

    @Test
    void sustainedFastSwordUsesTheRequestedRateAndShowsTheRealGateEveryTick() {
        // A fixed six-tick gate for both cards would erase the difference between 10% and 20%.
        checkCadence(100);
        checkCadence(90, G05);
        checkCadence(80, P05);
        checkCadence(72, P05, G05);
    }

    private static void checkCadence(int expected, Augment... cards) {
        var m = new ReachTest();
        m.give(m.a, cards);
        m.give(m.a, P24);
        int hits = 0, previous = 0;
        for (int tick = 0; tick < 500; tick++) {
            var hud = m.timer(m.a);
            boolean accepted = m.swing(m.a, m.b);
            assertEquals(hud.state() == Cooldown.State.READY, accepted);
            if (accepted) {
                hits++;
                previous = tick;
                var lock = m.timer(m.a);
                assertEquals(lock.ticks(), lock.duration());
                assertEquals(
                        List.of(new Cooldown.Target(m.b.name(), lock.ticks())), lock.targets());
            } else {
                assertEquals(previous + hud.duration() - tick, hud.ticks());
            }
            m.b.l.hp = 100;
            m.advance(1);
        }
        assertEquals(expected, hits);
        assertEquals(Cooldown.State.READY, m.timer(m.a).state());
    }

    @Test
    void hasteStillIncreasesFastSwordDamageAndIdleTimeCannotBankExtraAttacks() {
        give(a, G05, P05, S03, G02, P24);
        assertEquals(2.88, a.swordSpeed(), 1e-9);
        assertTrue(g.combat.swing(a, b, 0));
        assertEquals(12 * .45 * 1.225, a.dealt(), 1e-9);
        assertEquals(7, timer(a).ticks());
        advance(6);
        assertFalse(swing(a, b));
        assertEquals(1, timer(a).ticks());
        advance(40);
        assertTrue(swing(a, b));
        assertEquals(7, timer(a).ticks());
        assertFalse(swing(a, b));
        advance(7);
        assertTrue(swing(a, b));
    }

    @Test
    void perOpponentDelaysAreIndependentEvenWithImmunityDisabledAndResetOnRespawn() {
        rules.set(Option.IMMUNITY, 2).set(Option.PROTECTION, 0);
        give(b, G05, P05, P24);
        pose(c, 1, 0, 1);
        assertTrue(swing(b, a));
        assertTrue(timer(b).otherReady());
        advance(2);
        assertTrue(swing(b, c));
        assertFalse(swing(b, a));
        assertEquals(
                List.of(new Cooldown.Target(a.name(), 5), new Cooldown.Target(c.name(), 7)),
                timer(b).targets());
        advance(5);
        assertTrue(swing(b, a));
        assertFalse(swing(b, c));
        assertEquals(2, timer(b).ticks());
        c.spawn(c.pos(), g.now(), true);
        assertTrue(swing(b, c));
    }

    @Test
    void customPenaltiesAndIntervalUseTheSameClock() {
        t.set(G05, "attackPenalty", 0);
        t.set(P05, "attackPenalty", 25);
        t.set(P24, "interval", .45);
        give(a, G05, P05, P24);
        assertEquals(.75, a.reachSpeedFactor());
        assertEquals(20.0 / 12, a.swordSpeed(), 1e-9);
        assertTrue(swing(a, b));
        assertEquals(12, timer(a).ticks());
        advance(11);
        assertFalse(swing(a, b));
        advance(1);
        assertTrue(swing(a, b));
        assertTrue(t.description(P05).contains("25%"));
        assertThrows(IllegalArgumentException.class, () -> t.set(G05, "attackPenalty", 100));
        assertThrows(IllegalArgumentException.class, () -> t.set(P05, "attackPenalty", -1));
    }

    @Test
    void reachDoesNotChangeMachineGunIntervalOrBladeCooldown() {
        give(a, G05, P05, G32, P31);
        assertTrue(g.flights.blade(a));
        assertEquals(30, a.remaining(G32, g.now()));
        assertTrue(g.flights.holdBow(a, 7));
        advance(6);
        assertFalse(g.flights.holdBow(a, 13));
        advance(1);
        assertTrue(g.flights.holdBow(a, 14));
        assertEquals(7, a.remaining(P31, g.now()));
        assertEquals(23, a.remaining(G32, g.now()));
    }
}
