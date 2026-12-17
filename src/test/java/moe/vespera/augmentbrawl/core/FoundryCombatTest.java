package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class FoundryCombatTest extends Fixture {
    private static final Vec Z = new Vec(0, 0, 1);
    private double height = 5;
    private final Set<Integer> broken = new LinkedHashSet<>();
    private boolean panel;
    private int blasts;
    private int strikes;

    @Override
    public boolean solid(Vec p) {
        return p.y() < 0
                || p.x() >= wallX && p.y() < height
                || panel
                        && p.z() >= 2
                        && p.z() < 3
                        && p.y() < 2
                        && !broken.contains((int) Math.floor(p.x()));
    }

    @Override
    public boolean breach(Vec p) {
        return panel
                && p.z() >= 2
                && p.z() < 3
                && p.y() >= 1
                && p.y() < 2
                && broken.add((int) Math.floor(p.x()));
    }

    @Override
    public void firework(Fighter f, Vec at, boolean rain) {
        if (!rain) blasts++;
    }

    @Override
    public void cue(Cue cue, Vec p) {
        if (cue == Cue.STRIKE) strikes++;
    }

    @Test
    void onlyContactInTheDirectionOfTheSwordImpulseCanPin() {
        give(a, P10);
        pose(b, 2, 0, 0);
        wallX = 3;
        advance(1);
        assertTrue(swing(a, b));
        assertFalse(b.rooted(g.now));
        pose(b, 2.39, .23, 0);
        advance(1);
        assertFalse(b.rooted(g.now));
        pose(b, 2.7, .32, 0);
        advance(1);
        assertTrue(b.rooted(g.now));
        assertEquals(80, b.hp(), .001);
        assertEquals(120, a.rootReady.get(b.id()) - g.now);
        advance(10);
        assertFalse(b.rooted(g.now));
        assertTrue(swing(a, b));
        assertEquals(68, b.hp(), .001);
    }

    @Test
    void grazingTheWallAndClimbingAStepCannotPin() {
        give(a, P10);
        wallX = .3;
        swing(a, b);
        advance(10);
        assertFalse(b.rooted(g.now));
        assertEquals(88, b.hp());
        pose(b, 2, 0, 0);
        wallX = 2.3;
        height = 1;
        swing(a, b);
        assertFalse(b.rooted(g.now));
        assertEquals(76, b.hp());
    }

    @Test
    void anotherKnockbackAWarpAndAnExpiredWindowAllCancelAnOldWallCheck() {
        give(a, P10);
        pose(b, 2, 0, 0);
        wallX = 3;
        swing(a, b);
        g.combat.push(c, b, c.pos(), 1);
        assertNull(b.l.wall);
        pose(b, 2.7, 0, 0);
        advance(10);
        assertFalse(b.rooted(g.now));
        pose(b, 2, 0, 0);
        swing(a, b);
        g.warp(b, new Vec(2.7, 0, 0));
        advance(10);
        assertFalse(b.rooted(g.now));
        pose(b, 2, 0, 0);
        swing(a, b);
        advance(10);
        pose(b, 2.7, 0, 0);
        advance(1);
        assertEquals(64, b.hp(), .001);
    }

    @Test
    void bracingConsumesOnePushAndRequiresBeingStationary() {
        give(a, S06);
        a.l.prev = a.pos();
        advance(5);
        assertTrue(a.feedback().ready(a, g).contains("버티기"));
        g.combat.push(b, a, b.pos(), 1);
        assertEquals(-.09, velocity.z(), 1e-6);
        advance(10);
        g.combat.push(b, a, b.pos(), 1);
        assertEquals(-.24, velocity.z(), 1e-6);
        pose(a, Vec.ZERO, Z, Z, true, false, false);
        advance(100);
        assertEquals(0, a.l.planted);
    }

    @Test
    void uppercutIsLimitedPerJumpAndVictimAndRequiresActualAscent() {
        give(a, S15);
        give(c, S15);
        pose(c, .4, 0, 0);
        advance(1);
        pose(a, 0, .4, 0);
        advance(1);
        swing(a, b);
        assertEquals(0, b.l.upperImmune, "other knockback did not start a jump");
        advance(6);
        pose(a, 0, 0, 0);
        advance(1);
        g.motion.jump(a, false);
        pose(a, 0, .42, 0);
        advance(1);
        swing(a, b);
        int until = b.l.upperImmune;
        assertEquals(100, until - g.now);
        g.motion.jump(c, false);
        pose(c, .4, .35, 0);
        advance(1);
        swing(c, b);
        assertEquals(until, b.l.upperImmune);
        assertFalse(c.l.lifted);
        assertTrue(a.l.lifted);
        assertEquals(99, Cooldown.read(c, users, g.now).getFirst().ticks());
    }

    @Test
    void aFullSwordSpendsOneChargeAndTheSameArmPacketCannotLaunchABlade() {
        panel = true;
        give(a, S02, G32, P24);
        Vec block = new Vec(.5, 1.5, 2.5);
        assertFalse(g.combat.breakCover(a, block, .98));
        assertFalse(g.combat.breakCover(a, block.up(-1), 1));
        assertTrue(g.combat.breakCover(a, block, 1));
        assertFalse(g.flights.armSwing(a));
        assertFalse(g.combat.breakCover(a, block.add(-1, 0, 0), 1));
        assertEquals(1, broken.size());
        advance(20);
        assertTrue(g.combat.breakCover(a, block.add(-1, 0, 0), 1));
    }

    @Test
    void oneRocketOpensOnePanelOnlyAfterResolvingSplashAgainstTheWall() {
        give(a, P32, P25);
        panel = true;
        pose(b, 0, 0, 3.6);
        g.flights.bow(a, 1);
        advance(1);
        assertEquals(100, b.hp(), 1e-6);
        assertEquals(1, broken.size());
        assertEquals(3, blasts, "side arrows see the same intact cover");
        assertEquals(20, Cooldown.read(a, users, g.now).getFirst().ticks());
        advance(2);
        assertEquals(100, b.hp(), 1e-6);
        g.flights.bow(a, 1);
        advance(3);
        assertTrue(b.hp() < 100, "next shot uses the new sight line");
        assertEquals(1, broken.size());
        advance(20);
        pose(a, -2, 0, 0);
        g.flights.bow(a, 1);
        advance(2);
        assertEquals(2, broken.size());
    }

    @Test
    void parryRedirectsOnePlainArrowAndDoesNotCopyPayloadsOrBuildAReflectionLoop() {
        give(a, G34, G31, P11, G26);
        give(b, G26, G31, P32, G34, P11, P21);
        g.flights.armSwing(a);
        g.flights.armSwing(b);
        assertTrue(g.flights.bow(a, 1));
        advance(6);
        assertEquals(100, b.hp());
        assertTrue(a.hp() < 100);
        assertEquals(1, events.size());
        assertEquals(G26, events.getFirst().skill());
        assertEquals(0, blasts);
        assertEquals(0, b.oreHits);
        assertTrue(b.remaining(G26, g.now) > 0);
        assertEquals(0, a.remaining(G34, g.now));
        assertEquals(0, b.remaining(G34, g.now));
        assertEquals(0, b.remaining(G31, g.now));
        assertEquals(0, g.flights.size());
        advance(40);
        assertEquals(1, events.size());
    }

    @Test
    void theSixthSimulationTickStillReflectsButTheSeventhOnlyGuards() {
        for (int arrival : List.of(6, 7)) {
            var duel = new Fixture();
            duel.give(duel.b, G26);
            duel.g.flights.armSwing(duel.b);
            duel.advance(arrival - 1);
            duel.g.flights.bow(duel.a, 1);
            duel.advance(3);
            assertEquals(arrival == 6 ? 88 : 100, duel.a.hp(), 1e-6);
            assertEquals(arrival == 6 ? 100 : 95.2, duel.b.hp(), 1e-6);
        }
    }

    @Test
    void earlySwingCannotBeKeptActiveBySpammingAndLeavesAutomaticGuardIntact() {
        give(b, G26);
        for (int i = 0; i < 9; i++) {
            g.flights.armSwing(b);
            advance(1);
        }
        assertTrue(g.flights.bow(a, 1));
        advance(2);
        assertEquals(100, a.hp());
        assertEquals(95.2, b.hp(), 1e-6);
        assertTrue(b.remaining(G26, g.now) > 0);
    }

    @Test
    void aRearArrowAndAFrontRocketCannotBeReflected() {
        give(b, G26);
        pose(b, b.pos(), Z, Vec.ZERO, true, false, false);
        g.flights.armSwing(b);
        g.flights.bow(a, 1);
        advance(6);
        assertEquals(88, b.hp(), 1e-6);
        assertTrue(b.ready(G26, g.now));
        advance(15);
        pose(b, 0, 0, 2);
        give(a, P32);
        g.flights.armSwing(b);
        g.flights.bow(a, 1);
        advance(4);
        assertEquals(1, blasts);
        assertTrue(b.hp() < 88);
        assertTrue(events.stream().noneMatch(h -> h.skill() == G26));
    }

    @Test
    void aRocketIsOneLightningStackAndItsRawDamageIsCombinedForTheBell() {
        give(a, P32, P15);
        give(b, G22, S07);
        g.flights.bow(a, 1);
        advance(2);
        assertEquals(100 - 13.8 * .8, b.hp(), 1e-6);
        assertEquals(94, a.hp(), 1e-6);
        assertEquals(0, strikes);
        assertEquals(1, events.stream().filter(h -> h.skill() == G22).count());
        advance(7);
        g.flights.bow(a, 1);
        advance(2);
        assertEquals(1, strikes);
        assertEquals(1, events.stream().filter(h -> h.skill() == P15).count());
    }

    @Test
    void aBellOnlyRingsOnceEvenIfTheHostDisablesCooldown() {
        give(a, P32);
        give(b, G22);
        t.set(G22, "cd", 0);
        t.set(G22, "threshold", 8);
        g.flights.bow(a, 1);
        advance(3);
        assertEquals(1, events.stream().filter(h -> h.skill() == G22).count());
    }

    @Test
    void screenReducesDirectDamageOnlyAndPreservesBellRawDamage() {
        pose(b, 0, 0, 6);
        give(a, P32);
        give(b, G22, P33);
        b.l.rushUntil = 40;
        g.flights.bow(a, 1);
        advance(4);
        assertEquals(100 - 12 * .8 * .35 - 12 * .35, b.hp(), 1e-6);
        assertFalse(b.ready(G22, g.now));
    }

    @Test
    void directAndSplashDoNotShareABellWithOtherPlayersOrOtherRockets() {
        give(a, P32);
        give(c, P32);
        give(b, G22);
        pose(c, .3, 0, 0);
        g.flights.bow(a, .5);
        g.flights.bow(c, .5);
        advance(5);
        assertEquals(86.2, b.hp(), 1e-6);
        assertTrue(b.ready(G22, g.now));
        assertEquals(0, events.stream().filter(h -> h.skill() == G22).count());
    }

    @Test
    void aPiercingReturnCountsAgainAndDoesNotPauseUntilLeavingTheLastEnemy() {
        freeForAll();
        give(a, P11, G27, P15);
        g.flights.bow(a, 1);
        advance(2);
        assertTrue(b.hp() < 100);
        assertTrue(c.hp() < 100);
        assertEquals(0, strikes);
        advance(3);
        assertEquals(0, strikes);
        advance(5);
        assertTrue(strikes > 0);
    }
}
