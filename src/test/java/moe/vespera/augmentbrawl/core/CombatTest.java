package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CombatTest extends Fixture {
    @Test
    void forecastStaysOnWarnedGroundEvenAfterTheEnemyMoves() {
        var signals = new java.util.ArrayList<Vec>();
        var match =
                new Fixture() {
                    @Override
                    public void ring(Augment id, Vec at, double radius) {
                        if (id == G17) signals.add(at);
                    }

                    @Override
                    public void pulse(Augment id, Vec at, double radius) {
                        if (id == G17) signals.add(at);
                    }

                    @Override
                    public void cue(Cue cue, Vec p) {
                        if (cue == Cue.STRIKE) signals.add(p);
                    }
                };
        match.give(match.a, G17);
        Vec warned = match.b.pos();
        match.hit(match.a, match.b, 30);
        match.pose(match.b, 6, 0, 2);
        assertEquals(java.util.List.of(warned), signals);
        match.advance(13);
        assertEquals(java.util.List.of(warned, warned), signals);
        match.advance(1);
        assertEquals(java.util.List.of(warned, warned, warned), signals);
        assertEquals(70, match.b.hp());
    }

    @Test
    void firstLightningTargetGetsOneStrikeThenTwoLinks() {
        var strikes = new java.util.ArrayList<Vec>();
        var links = new java.util.ArrayList<Vec>();
        var match =
                new Fixture() {
                    @Override
                    public void cue(Cue cue, Vec p) {
                        if (cue == Cue.STRIKE) strikes.add(p);
                    }

                    @Override
                    public void link(Augment id, Vec from, Vec to) {
                        if (id == P15) {
                            links.add(from);
                            links.add(to);
                        }
                    }
                };
        match.give(match.b, P15);
        match.pose(match.c, 3, 0, 0);
        match.pose(match.d, 6, 0, 0);
        match.hit(match.b, match.a, 1);
        assertTrue(strikes.isEmpty());
        match.hit(match.b, match.a, 1);
        assertEquals(java.util.List.of(match.a.pos()), strikes);
        assertEquals(
                java.util.List.of(
                        match.a.pos().up(1),
                        match.c.pos().up(1),
                        match.c.pos().up(1),
                        match.d.pos().up(1)),
                links);
        assertEquals(90, match.a.hp());
        assertEquals(92, match.c.hp());
        assertEquals(92, match.d.hp());
        match.hit(match.b, match.a, 1);
        match.hit(match.b, match.a, 1);
        assertEquals(1, strikes.size());
    }

    @Test
    void nineHitsAndRespawn() {
        for (int i = 0; i < 8; i++) {
            assertTrue(swing(a, b));
            advance(14);
        }
        assertEquals(4, b.hp(), 1e-8);
        swing(a, b);
        assertEquals(3, a.score());
        assertFalse(b.alive());
        advance(59);
        assertFalse(b.alive());
        advance(1);
        assertTrue(b.alive());
        assertTrue(b.protectedFromHits(g.now));
        advance(60);
        assertFalse(b.protectedFromHits(g.now));
    }

    @Test
    void victimImmunityIsPerPair() {
        pose(c, 1, 0, 1);
        assertTrue(swing(a, b));
        advance(2);
        assertTrue(swing(c, b));
        assertFalse(swing(a, b));
        advance(2);
        assertFalse(swing(a, b));
        advance(1);
        assertTrue(swing(a, b));
        assertFalse(swing(c, b));
        advance(2);
        assertTrue(swing(c, b));
    }

    @Test
    void sharedImmunityCanBeSelected() {
        rules.set(IMMUNITY, 1);
        pose(c, 1, 0, 1);
        assertTrue(swing(a, b));
        assertFalse(swing(c, b));
        advance(5);
        assertTrue(swing(c, b));
    }

    @Test
    void fastSwordAndGrowth() {
        give(a, P24, P21, S03, G02);
        rules.set(HEALTH, 500);
        b.l.hp = 500;
        assertTrue(swing(a, b));
        assertEquals(12 * .45 * 1.225, a.dealt(), 1e-6);
        for (int i = 1; i < 100; i++) {
            b.l.hp = 500;
            advance(4);
            assertFalse(swing(a, b));
            advance(1);
            assertTrue(swing(a, b));
        }
        assertEquals(10, a.growth());
        assertEquals(17, a.arrow(), 1e-8);
        assertEquals(520, a.maxHealth(), 1e-8);
    }

    @Test
    void criticalStackAndFourthBonus() {
        give(a, S05, G03, P03, G23);
        assertEquals(1, a.crit());
        assertEquals(2.1, a.critFactor(), 1e-8);
        b.l.hp = 200;
        for (int i = 0; i < 4; i++) {
            swing(a, b);
            advance(5);
        }
        assertEquals(105.6, a.dealt(), 1e-7);
    }

    @Test
    void phoenixPaysOnlyOnActualDeath() {
        give(b, P14);
        give(a, S23, G16);
        give(c, G16);
        a.l.hp = 50;
        hit(c, b, 15);
        hit(a, b, 100);
        assertEquals(40, b.hp());
        assertEquals(0, b.deaths());
        assertEquals(0, a.score() + c.score());
        assertEquals(0, a.trees());
        assertEquals(50, a.hp());
        hit(a, b, 100);
        assertEquals(40, b.hp());
        advance(20);
        hit(a, b, 100);
        assertEquals(1, b.deaths());
        assertEquals(3, a.score());
        assertEquals(1, c.score());
        assertEquals(1, a.trees());
        assertEquals(1, c.trees());
        assertEquals(59, a.hp());
    }

    @Test
    void supportsStopAtOneLevel() {
        a.l.hp = 70;
        c.l.hp = 80;
        g.combat.heal(c, a, 4, g.path(), false);
        g.combat.heal(d, c, 4, g.path(), false);
        hit(a, b, 110);
        assertEquals(1, c.score());
        assertEquals(0, d.score());
    }

    @Test
    void zeroHealAndUnspentShieldAreNotSupport() {
        g.combat.heal(c, a, 4, g.path(), false);
        g.combat.shield(d, a, G13, 10, 60);
        hit(a, b, 110);
        assertEquals(0, c.score() + d.score());
    }

    @Test
    void absorbedShieldAndCrowdControlCreditOnlyOnce() {
        g.combat.shield(c, a, G13, 10, 60);
        hit(b, a, 2);
        g.combat.cc(d, b);
        hit(d, b, 11);
        hit(a, b, 110);
        assertEquals(1, c.assists());
        assertEquals(1, d.assists());
    }

    @Test
    void overkillCannotInflateLifesteal() {
        give(a, S09, P06, G04);
        a.l.hp = 50;
        b.l.hp = 5;
        hit(a, b, 20);
        assertEquals(51, a.hp(), 1e-7);
    }

    @Test
    void orderOfWeakeningAndHelmet() {
        give(a, P23);
        give(b, P27, P28);
        g.fields.zone(a, P23, a.pos(), g.path().child(a, P23));
        // Source is an ally of the field. Change to enemy-owned field.
        g.fields.zone(b, P23, a.pos(), g.path().child(b, P23));
        hit(a, b, 40);
        assertEquals(80.5, b.hp(), 1e-7);
        assertEquals(3.51, b.l.saved, 1e-7);
        advance(80);
        assertEquals(5.25, b.shield(), 1e-7);
    }

    @Test
    void frontShellAndHelmet() {
        give(b, P27, G26, P28);
        hit(a, b, 20);
        assertEquals(94.8, b.hp(), 1e-8);
        assertEquals(.936, b.l.saved, 1e-8);
        advance(80);
        assertEquals(3.5, b.shield(), 1e-8);
    }

    @Test
    void echoIncludesAbsorbedDamageOnce() {
        give(b, P28);
        g.combat.shield(b, b, S24, 10, 80);
        hit(a, b, 20);
        assertEquals(90, b.hp());
        assertEquals(3.6, b.l.saved, 1e-6);
        assertTrue(swing(b, a));
        assertEquals(84.4, a.hp(), 1e-6);
        assertEquals(0, b.l.saved);
    }

    @Test
    void bellsDoNotLoop() {
        give(a, G22);
        give(b, G22);
        t.set(G22, "threshold", 1);
        t.set(G22, "cd", 0);
        hit(a, b, 15);
        assertEquals(3, events.size());
        assertEquals(94, a.hp());
        assertEquals(79, b.hp());
    }

    @Test
    void beeFlightRetainsBranchAfterCooldown() {
        give(a, G19);
        give(b, G19);
        pose(a, 0, 0, -10);
        pose(b, 0, 0, 9.9);
        hit(a, b, 1);
        advance(230);
        assertEquals(3, events.size());
        assertTrue(actors.isEmpty());
        hit(a, b, 1);
        advance(120);
        assertEquals(6, events.size());
    }

    @Test
    void bellExpiresWithoutShatter() {
        give(b, P17);
        hit(a, b, 2);
        advance(100);
        assertEquals(0, b.shield());
        assertEquals(100, a.hp());
        hit(a, b, 14);
        assertEquals(100, a.hp());
        g.combat.shield(b, b, G13, 8, 60);
        hit(a, b, 14);
        assertEquals(88, a.hp());
    }

    @Test
    void branchDiffersByOwnerAndSibling() {
        Path root = g.path();
        Path p = root.child(a, G19).child(b, G19);
        assertTrue(p.contains(a, G19));
        assertFalse(root.contains(a, G19));
        assertThrows(IllegalStateException.class, () -> p.child(a, G19));
        assertDoesNotThrow(() -> root.child(b, G19));
    }
}
