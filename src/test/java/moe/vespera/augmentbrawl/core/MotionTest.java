package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Motion.Result.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MotionTest extends Fixture {
    final Vec x = new Vec(1, 0, 0), z = new Vec(0, 0, 1);

    private int iceSections;

    @Override
    public Runnable coverGround(Fighter owner, Augment skill, Vec center, double radius) {
        if (skill != P13) return () -> {};
        iceSections++;
        return () -> iceSections--;
    }

    @Test
    void snowTrailEndsOnDeathAndCannotRetriggerDuringCooldown() {
        give(a, P13);
        pose(b, 0, 0, 1);
        assertTrue(g.flights.snow(a));
        advance(1);
        assertTrue(iceSections > 0);
        int sections = iceSections;
        assertTrue(g.flights.snow(a));
        advance(1);
        assertEquals(sections, iceSections);
        hit(b, a, 200);
        advance(1);
        assertEquals(0, iceSections);
        g.close();
        assertEquals(0, iceSections);
    }

    @Test
    void militiaPersistsThroughAttacksAndFullyShieldedHits() {
        give(a, G10);
        advance(55);
        assertTrue(swing(a, b));
        g.combat.shield(a, a, S21, 10, 200);
        hit(b, a, 4);
        advance(5);
        assertEquals(1.3, a.speed(g.now), 1e-8);
        assertTrue(swing(a, b));
        hit(b, a, 6);
        assertEquals(0, a.shield());
        assertEquals(100, a.hp());
        advance(100);
        assertEquals(1.3, a.speed(g.now), 1e-8);
        assertEquals(java.util.List.of(Cue.HASTE), sounds);
        g.combat.shield(a, a, S21, 3, 200);
        hit(b, a, 4);
        assertEquals(99, a.hp());
        assertEquals(1, a.speed(g.now), 1e-8);
        advance(59);
        assertEquals(1, a.speed(g.now), 1e-8);
        advance(1);
        assertEquals(1.3, a.speed(g.now), 1e-8);
        assertEquals(java.util.List.of(Cue.HASTE, Cue.HASTE), sounds);
    }

    @Test
    void borderDamageRestartsMilitiaWithoutRemovingOtherSpeedBuffs() {
        give(a, G10, S04, P04);
        advance(60);
        assertEquals(1.57, a.speed(g.now), 1e-8);
        g.combat.environment(a, 9);
        assertEquals(1.27, a.speed(g.now), 1e-8);
        advance(50);
        hit(b, a, 1);
        advance(59);
        assertEquals(1.27, a.speed(g.now), 1e-8);
        advance(1);
        assertEquals(1.57, a.speed(g.now), 1e-8);
    }

    @Test
    void militiaResetsOnEverySpawnAndUsesHostTuning() {
        t.set(G10, "wait", 1.5);
        t.set(G10, "speed", 20);
        give(a, G10);
        assertTrue(t.description(G10).contains("1.5초"));
        assertTrue(t.description(G10).contains("20%"));
        assertEquals(G10, Augment.find("민병대").orElseThrow());
        advance(30);
        for (boolean respawn : new boolean[] {true, false}) {
            assertEquals(1.2, a.speed(g.now), 1e-8);
            a.spawn(Vec.ZERO, g.now, respawn);
            advance(29);
            assertEquals(1, a.speed(g.now), 1e-8);
            advance(1);
        }
        assertEquals(1.2, a.speed(g.now), 1e-8);
    }

    @Test
    void solidWallStillChargesDash() {
        give(a, S30);
        wallX = .31;
        pose(a, Vec.ZERO, z, x, true, false, false);
        assertEquals(OK, g.motion.activate(a, 0));
        assertEquals(Vec.ZERO, a.pos());
        assertEquals(180, a.remaining(S30, g.now));
        assertEquals(COOLDOWN, g.motion.activate(a, 0));
        advance(180);
        wallX = 2.3;
        assertEquals(OK, g.motion.activate(a, 0));
        assertEquals(2, a.pos().x(), .01);
    }

    @Test
    void dashDefaultsToBackwardsAndRespectsOptionalCancellation() {
        give(a, S30);
        assertEquals(OK, g.motion.activate(a, 0));
        assertEquals(-3, a.pos().z());
        advance(180);
        rules.set(DASH, 2);
        wallX = 1.5;
        pose(a, Vec.ZERO, z, x, true, false, false);
        assertEquals(INVALID, g.motion.activate(a, 0));
        assertTrue(a.ready(S30, g.now));
    }

    @Test
    void lockHistoryWallAndHealing() {
        give(a, P29, S30);
        pose(a, 4, 3, 1);
        advance(1);
        assertEquals(COOLDOWN, g.motion.activate(a, 0));
        pose(a, 0, 0, 0);
        a.l.hp = 33;
        assertEquals(OK, g.motion.activate(a, 1));
        advance(58);
        assertEquals(COOLDOWN, g.motion.activate(a, 0));
        advance(2);
        wallX = 4;
        assertEquals(OK, g.motion.activate(a, 0));
        assertEquals(new Vec(3.5, 3, 1), a.pos());
        assertEquals(63, a.hp());
        assertEquals(120, a.remaining(S30, g.now));
        assertEquals(440, a.remaining(P29, g.now));
    }

    @Test
    void noHistoryFromPreviousLife() {
        give(b, P29);
        advance(90);
        hit(a, b, 110);
        advance(60);
        Vec spawn = b.pos();
        assertTrue(b.alive());
        pose(b, 0, 2, 1);
        advance(59);
        assertEquals(COOLDOWN, g.motion.activate(b, 0));
        advance(1);
        assertEquals(OK, g.motion.activate(b, 0));
        assertEquals(spawn, b.pos());
    }

    @Test
    void rewindIntoFireKeepsAirbornePosition() {
        g.close();
        rules.set(SHRINK, 5);
        g =
                new Battle(
                        rules,
                        t,
                        users,
                        java.util.Set.of(a.id(), b.id()),
                        this,
                        new java.util.Random(5),
                        true,
                        false,
                        0);
        give(a, P29);
        pose(a, 14, 4, 0);
        pose(b, 0, 0, 0);
        advance(1);
        pose(a, 0, 0, 0);
        advance(60);
        assertEquals(OK, g.motion.activate(a, 0));
        assertEquals(new Vec(14, 4, 0), a.pos());
        assertFalse(a.pos().inside(g.half()));
        advance(9);
        assertEquals(91, a.hp(), .01);
    }

    @Test
    void stackedJumpsResetOnlyOnLanding() {
        give(a, S10, G08, P07);
        assertEquals(6, a.jumps());
        pose(a, 0, 1, 0);
        advance(1);
        for (int i = 0; i < 7; i++) g.motion.jump(a, true);
        assertEquals(6, moves);
        assertEquals(0, a.jumps());
        pose(a, 0, 0, 0);
        advance(1);
        assertEquals(6, a.jumps());
    }

    @Test
    void pearlChoosesGroundAndChargesOnlyOnLanding() {
        give(a, G29);
        assertEquals(OK, g.motion.activate(a, 0));
        assertEquals(IN_FLIGHT, g.motion.activate(a, 0));
        assertTrue(a.ready(G29, g.now));
        advance(10);
        assertTrue(a.pos().z() > 9);
        assertEquals(0, a.pos().y());
        assertFalse(a.ready(G29, g.now));
        advance(280);
        pose(a, 0, 0, 9);
        assertEquals(OK, g.motion.activate(a, 0));
        advance(10);
        assertEquals(9, a.pos().z());
        assertTrue(a.ready(G29, g.now));
    }

    @Test
    void snowMarksAreIndependent() {
        give(a, S13, G15, P26, G25);
        a.l.hp = 70;
        assertTrue(g.flights.snow(a));
        advance(4);
        assertEquals(81, b.hp());
        assertTrue(swing(a, b));
        assertEquals(76, a.hp());
        advance(5);
        g.flights.bow(a, 1);
        advance(1);
        assertEquals(51, b.hp());
        assertEquals(2, a.snow());
        assertTrue(b.l.swordMarks.isEmpty() && b.l.arrowMarks.isEmpty());
    }

    @Test
    void volleyUsesSeparateReturnBudget() {
        give(a, P25, P11, P21, S27);
        g.flights.bow(a, 1);
        advance(8);
        assertEquals(100 - 12 * 1.25 * 1.55, b.hp(), .01);
        assertEquals(1, a.oreHits);
        assertEquals(0, g.flights.size());
    }

    @Test
    void arrowsCannotPassWall() {
        pose(a, Vec.ZERO, x, Vec.ZERO, true, false, false);
        pose(b, 2, 0, 0);
        give(a, P25, G27);
        wallX = 1;
        g.flights.bow(a, 1);
        advance(1);
        assertEquals(100, b.hp());
    }

    @Test
    void shrinkingWallBlocksExitAndAllowsReentryOnEitherAxis() {
        assertEquals(new Vec(4.699, 1, 2), Arena.constrain(new Vec(4, 0, 0), new Vec(6, 1, 2), 5));
        assertEquals(new Vec(-4.699, 0, 1), Arena.constrain(Vec.ZERO, new Vec(-8, 0, 1), 5));
        Vec outer = new Vec(7, 3, -8);
        assertEquals(new Vec(6, 2, -8), Arena.constrain(outer, new Vec(6, 2, -10), 5));
        assertEquals(new Vec(7, 5, -6), Arena.constrain(outer, new Vec(10, 5, -6), 5));
        assertEquals(Vec.ZERO, Arena.constrain(outer, Vec.ZERO, 5));
    }

    @Test
    void outsidePlayersCanDashBackButCannotDashFurtherOut() {
        give(a, S30);
        pose(a, new Vec(18, 0, 0), z, x, true, false, false);
        assertEquals(OK, g.motion.activate(a, 0));
        assertEquals(18, a.pos().x());
        a.ready.clear();
        pose(a, a.pos(), z, x.times(-1), true, false, false);
        assertEquals(OK, g.motion.activate(a, 0));
        assertEquals(15, a.pos().x());
    }

    @Test
    void outsideDamageStopsOnReentryAndFollowsHealthAndHostRate() {
        give(a, P01);
        pose(a, 17, 0, 0);
        advance(10);
        assertEquals(145 * .91, a.hp(), 1e-6);
        pose(a, 15, 0, 0);
        advance(20);
        assertEquals(145 * .91, a.hp(), 1e-6);
        rules.set(BORDER_DAMAGE, 5);
        pose(a, 15, 0, -17);
        advance(10);
        assertEquals(145 * .86, a.hp(), 1e-6);
        advance(10);
        assertEquals(145 * .81, a.hp(), 1e-6);
    }

    private final java.util.List<Cue> sounds = new java.util.ArrayList<>();
    private int outward, inward;
    private double outboundDistance;

    @Override
    public void cue(Cue cue, Vec at) {
        if (cue == Cue.ARROW_TURN || cue == Cue.ARROW_CAUGHT || cue == Cue.HASTE) sounds.add(cue);
    }

    @Override
    public void arrowTrail(Fighter shooter, Vec from, Vec to, boolean returning) {
        assertNotNull(shooter);
        if (returning) inward++;
        else {
            outward++;
            outboundDistance += from.distance(to);
        }
    }

    @Test
    void threeArrowsShareOneTurnAndOneCatchEvenAtPointBlank() {
        give(a, P11, P25);
        g.flights.bow(a, 1);
        advance(8);
        assertEquals(java.util.List.of(Cue.ARROW_TURN, Cue.ARROW_CAUGHT), sounds);
        assertEquals(3, outward);
        assertEquals(3, inward);
        assertTrue(actors.isEmpty());
    }

    @Test
    void onlyFullyDrawnRewindPlaysReturnAndNoCatchThroughWall() {
        give(a, P11);
        g.flights.bow(a, .7);
        advance(6);
        assertTrue(sounds.isEmpty());
        assertEquals(0, inward);
        pose(a, Vec.ZERO, x, Vec.ZERO, true, false, false);
        g.flights.bow(a, 1);
        advance(8);
        assertEquals(java.util.List.of(Cue.ARROW_TURN), sounds);
        assertEquals(20, outboundDistance, 1e-6);
        wallX = 6;
        advance(8);
        assertEquals(java.util.List.of(Cue.ARROW_TURN), sounds);
        assertEquals(0, g.flights.size());
        assertTrue(actors.isEmpty());
    }

    @Test
    void rewindHitsAtEighteenBlocksAndStillDealsFiftyFivePercentOnReturn() {
        give(a, P11);
        pose(a, 0, 0, -9);
        pose(b, 0, 0, 9);
        g.flights.bow(a, 1);
        advance(20);
        assertEquals(100 - 12 * 1.55, b.hp(), .001);
        assertEquals(java.util.List.of(Cue.ARROW_TURN, Cue.ARROW_CAUGHT), sounds);
        assertTrue(t.description(P11).contains("20블록"));
    }

    @Test
    void steppingOffTheTurnPointAvoidsTheReturnHit() {
        give(a, P11);
        pose(a, 0, 0, -9);
        pose(b, 0, 0, 9);
        g.flights.bow(a, 1);
        for (int i = 0; i < 12 && inward == 0 && sounds.isEmpty(); i++) advance(1);
        assertEquals(java.util.List.of(Cue.ARROW_TURN), sounds);
        assertEquals(88, b.hp(), .001);
        pose(b, 0, 0, 9.01);
        advance(20);
        assertEquals(88, b.hp(), .001);
        assertTrue(inward > 0);
    }

    @Test
    void piercingFanHasTwentyBlocksPerArrow() {
        give(a, P11, G27, P25);
        pose(a, 0, 0, -12);
        pose(b, 0, 0, 10);
        g.flights.bow(a, 1);
        advance(20);
        assertEquals(60, outboundDistance, 1e-6);
        assertEquals(100, b.hp());
        assertEquals(0, g.flights.size());
        assertEquals(java.util.List.of(Cue.ARROW_TURN, Cue.ARROW_CAUGHT), sounds);
    }

    @Test
    void configuredRangeStillOverridesTheNewDefault() {
        give(a, P11);
        t.set(P11, "range", 12);
        pose(a, 0, 0, -10);
        pose(b, 0, 0, 6);
        g.flights.bow(a, 1);
        advance(20);
        assertEquals(12, outboundDistance, 1e-6);
        assertEquals(100, b.hp());
        assertTrue(t.description(P11).contains("12블록"));
    }
}
