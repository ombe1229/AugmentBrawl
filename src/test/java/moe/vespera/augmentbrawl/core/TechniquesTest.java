package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class TechniquesTest extends Fixture {
    private static final Vec X = new Vec(1, 0, 0), Z = new Vec(0, 0, 1);
    private final List<Augment> signals = new ArrayList<>();

    @Override
    public void signal(Fighter f, Augment a, Vec p) {
        signals.add(a);
    }

    private final List<Integer> cuts = new ArrayList<>();

    @Override
    public void slashes(Vec at, int marks) {
        cuts.add(marks);
    }

    @Test
    void onlyFullSwingsThrowStoneChipsAndTheBleedHasOneStrokePerRealMark() {
        give(a, G33, S02);
        for (double charge : new double[] {.96, .1, 1}) {
            advance(12);
            assertTrue(g.combat.swing(a, b, charge));
        }
        assertEquals(List.of(1, 2, 3), cuts);
        assertEquals(1, Collections.frequency(signals, S02));
        advance(60);
        assertEquals(3, Collections.frequency(signals, G33));
        assertEquals(List.of(1, 2, 3), cuts);
    }

    @Test
    void tinyHitsAndOldCutsDoNotBuildFreshBleedsAndDeathCancelsDelayedDamage() {
        give(a, G33, P24);
        swing(a, b);
        advance(5);
        assertTrue(swing(a, b));
        assertEquals(1, b.l.cuts.get(a.id()).stacks(g.now));
        advance(45);
        swing(a, b);
        advance(40);
        swing(a, b);
        assertEquals(2, b.l.cuts.get(a.id()).stacks(g.now));
        advance(8);
        swing(a, b);
        assertEquals(g.now + 60, b.l.cuts.get(a.id()).bleedUntil());
        double hp = b.hp();
        advance(20);
        assertEquals(hp - 2, b.hp(), 1e-6);
        assertEquals(0, b.l.cuts.get(a.id()).stacks(g.now));
        a.spawn(a.pos(), g.now, false);
        advance(40);
        assertEquals(hp - 2, b.hp(), 1e-6);
    }

    @Test
    void bleedRewardsOnlyThePlayerMovingTowardsTheMarkedEnemy() {
        give(a, G33);
        for (int i = 0; i < 3; i++) {
            if (i > 0) advance(9);
            swing(a, b);
        }
        pose(a, new Vec(0, 0, .2), Z, Z, true, false, true);
        advance(1);
        assertEquals(1.2, a.speed(g.now), 1e-6);
        pose(a, Vec.ZERO, Z.times(-1), Z.times(-1), true, false, true);
        advance(2);
        assertEquals(1, a.speed(g.now), 1e-6);
        b.spawn(b.pos(), g.now, false);
        advance(20);
        assertEquals(100, b.hp());
    }

    @Test
    void onlyOneFullArrowSleepsAndAnyFirstHitWakesWithSharedImmunity() {
        give(a, G34, P25);
        give(c, G34);
        give(b, P31, S30);
        assertTrue(g.flights.bow(a, .8));
        advance(7);
        assertEquals(0, b.l.drowsyUntil);
        assertTrue(g.flights.bow(a, 1));
        advance(2);
        assertTrue(b.l.drowsyUntil > g.now);
        assertFalse(g.skills.drowsy(c, b));
        assertTrue(c.ready(G34, g.now));
        assertFalse(b.sleeping(g.now));
        advance(b.l.drowsyUntil - g.now);
        assertTrue(b.sleeping(g.now));
        assertTrue(b.rooted(g.now));
        assertFalse(g.flights.holdBow(b, 25));
        assertFalse(g.flights.snow(b));
        assertFalse(g.flights.armSwing(b));
        assertFalse(swing(b, a));
        assertEquals(moe.vespera.augmentbrawl.core.Motion.Result.INVALID, g.motion.activate(b, 0));
        hit(c, b, 1);
        assertFalse(b.sleeping(g.now));
        assertFalse(b.rooted(g.now));
        assertFalse(g.skills.drowsy(c, b));
        advance(99);
        assertFalse(g.skills.drowsy(c, b));
        advance(1);
        assertTrue(g.skills.drowsy(c, b));
    }

    @Test
    void holdingSneakThroughSleepRequiresAFreshChargeAfterWaking() {
        give(a, G34);
        give(b, G11, P12);
        assertTrue(g.skills.drowsy(a, b));
        advance(t.ticks(G34, "delay"));
        assertTrue(b.sleeping(g.now));
        pose(b, b.pos(), Z, Vec.ZERO, true, true, false);
        advance(t.ticks(G34, "time"));
        assertFalse(b.sleeping(g.now));
        assertFalse(b.l.aimUntil > g.now);
        assertNull(b.l.wellAnchor);
        advance(19);
        assertFalse(b.l.aimUntil > g.now);
        assertNull(b.l.wellAnchor);
        advance(1);
        assertTrue(b.l.aimUntil > g.now);
        assertNotNull(b.l.wellAnchor);
    }

    @Test
    void pendingSleepCannotCarryThroughEitherRespawn() {
        give(a, G34);
        assertTrue(g.skills.drowsy(a, b));
        a.spawn(Vec.ZERO, g.now, false);
        advance(16);
        assertFalse(b.sleeping(g.now));
        give(c, G34);
        assertTrue(g.skills.drowsy(c, b));
        b.spawn(b.pos(), g.now, false);
        advance(16);
        assertFalse(b.sleeping(g.now));
    }

    @Test
    void noSleepDuplicationEvenIfTheHostRemovesCooldown() {
        freeForAll();
        give(a, G34, G27);
        t.set(G34, "cd", 0);
        g.flights.bow(a, 1);
        advance(18);
        assertTrue(b.sleeping(g.now));
        assertFalse(c.sleeping(g.now));
    }

    @Test
    void aShortMachineGunDrawNeverArmsSleepButAFullyDrawnShotDoes() {
        give(a, G34, P31);
        assertTrue(g.flights.holdBow(a, 19));
        advance(7);
        assertTrue(a.ready(G34, g.now));
        assertTrue(g.flights.holdBow(a, 26));
        advance(2);
        assertTrue(a.remaining(G34, g.now) > 0);
        assertTrue(b.l.drowsyUntil > g.now);
    }

    @Test
    void theMovingRingIgnoresNearbyShotsMeleeAndAreaDamage() {
        pose(b, 0, 0, 10);
        give(a, P33);
        a.holdingSword(false);
        a.l.prev = a.pos();
        for (int i = 1; i <= 3; i++) {
            pose(a, Z.times(i), Z, Z, true, false, true);
            advance(1);
        }
        assertEquals(0, a.l.approach);
        a.holdingSword(true);
        for (int i = 2; i >= 0; i--) {
            pose(a, Z.times(i), Z.times(-1), Z.times(-1), true, false, true);
            advance(1);
        }
        assertEquals(0, a.l.approach);
        for (int i = 1; i <= 3; i++) {
            pose(a, Z.times(i), Z, Z, true, false, true);
            advance(1);
        }
        assertEquals(g.now + 40, a.l.rushUntil);
        assertEquals(3.5, g.flights.screen(a, b.eye(), 10), 1e-6);
        assertEquals(10, g.flights.screen(a, Z.times(7), 10), 1e-6);
        hit(b, a, 5);
        pose(b, 0, 0, 5);
        swing(b, a);
        assertEquals(83, a.hp(), 1e-6);
        advance(40);
        assertEquals(10, g.flights.screen(a, Z.times(12), 10));
    }

    @Test
    void smallerModelHasASmallerArrowHullAndNoFreeSpeed() {
        Vec high = new Vec(0, 1.55, 0), side = new Vec(.36, 1, 0);
        assertSame(b, g.flights.line(a, high, high.add(Z.times(4)), 0).target());
        assertSame(b, g.flights.line(a, side, side.add(Z.times(4)), 0).target());
        give(b, P34);
        assertNull(g.flights.line(a, high, high.add(Z.times(4)), 0).target());
        assertNull(g.flights.line(a, side, side.add(Z.times(4)), 0).target());
        assertSame(b, g.flights.line(a, Vec.ZERO.up(1), Z.times(4).up(1), 0).target());
        assertEquals(1, b.speed(g.now));
        assertThrows(IllegalArgumentException.class, () -> t.set(P34, "scale", 40));
        assertThrows(IllegalArgumentException.class, () -> t.set(P34, "scale", 120));
    }

    @Test
    void aFollowupDashNeedsNewForwardInputAndStopsAtAWall() {
        give(a, P35, G32);
        pose(a, Vec.ZERO, Z, Z, true, false, true);
        swing(a, b);
        assertTrue(g.flights.armSwing(a), "first swing may still cast the sword wave");
        assertEquals(Vec.ZERO, a.pos());
        advance(5);
        pose(a, Vec.ZERO, X, Vec.ZERO, true, false, false);
        g.flights.armSwing(a);
        assertEquals(Vec.ZERO, a.pos());
        wallX = 2;
        pose(a, Vec.ZERO, X, X, true, false, false);
        assertTrue(g.flights.armSwing(a));
        assertTrue(a.pos().x() > 1.5 && a.pos().x() < 1.71);
        assertEquals(0, a.pos().z());
        assertTrue(a.remaining(P35, g.now) > 0);
        assertFalse(g.flights.armSwing(a));
        assertEquals(0, events.stream().filter(h -> h.skill() == P35).count());
    }

    @Test
    void movingOutOfTheDelayedSlashCanLetAThirdPlayerTakeIt() {
        freeForAll();
        give(a, P09);
        a.l.echoUntil = 30;
        swing(a, b);
        pose(b, 1.1, 0, 2);
        advance(8);
        assertEquals(88, b.hp());
        assertEquals(92.2, c.hp(), 1e-6);
        assertEquals(1, events.stream().filter(h -> h.type() == Combat.Type.ECHO).count());
    }

    @Test
    void aWallCanBlockTheSlashEvenAfterTheOriginalHit() {
        freeForAll();
        give(a, P09);
        pose(b, 2, 0, 0);
        pose(c, 5, 0, 0);
        a.l.echoUntil = 30;
        swing(a, b);
        pose(b, 2, 0, 2);
        wallX = 3;
        advance(8);
        assertEquals(88, b.hp());
        assertEquals(100, c.hp());
    }

    @Test
    void theBeeCanBeSwattedOnlyByItsTargetWhenAimedAtIt() {
        give(a, G19);
        hit(b, a, 2);
        advance(2);
        assertTrue(actors.containsValue(Arena.Model.BEE));
        assertFalse(g.fields.swat(c));
        pose(b, b.pos(), Z, Vec.ZERO, true, false, false);
        assertFalse(g.fields.swat(b));
        pose(b, 0, 0, 2);
        assertTrue(g.flights.armSwing(b));
        assertFalse(actors.containsValue(Arena.Model.BEE));
        advance(40);
        assertEquals(100, b.hp());
    }
}
