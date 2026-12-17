package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class FeedbackTest extends Fixture {
    private final Vec z = new Vec(0, 0, 1);

    @Test
    void aMissedParryShowsOnlyItsShortRetryWhileTheAutomaticGuardRemainsAvailable() {
        give(a, G26);
        g.flights.armSwing(a);
        assertTrue(a.feedback().ready(a, g).contains("반사 0.3초"));
        advance(6);
        assertEquals("반사 재시도 0.7초", a.feedback().ready(a, g));
        assertTrue(a.ready(G26, g.now));
        a.holdingSword(false);
        assertEquals("", a.feedback().ready(a, g));
        a.holdingSword(true);
        advance(14);
        assertEquals("", a.feedback().ready(a, g));
        g.flights.armSwing(a);
        assertTrue(a.trigger(G26, g.now));
        assertEquals("", a.feedback().ready(a, g));
        assertEquals(120, Cooldown.read(a, users, g.now).getFirst().ticks());
    }

    @Test
    void draftPreviewsCompareATemporaryLoadoutAndRespectTheCritCap() {
        give(a, S05, G03);
        var picks = a.loadout.list();
        double max = a.maxHealth();
        assertEquals(List.of("최대 체력 100 → 114"), Readout.preview(a, S01));
        assertTrue(Readout.preview(a, P03).stream().anyMatch(line -> line.contains("→ 100%")));
        assertTrue(Readout.preview(a, P34).contains("몸집 100% → 75%"));
        assertEquals(picks, a.loadout.list());
        assertEquals(max, a.maxHealth());
        assertFalse(a.has(P03));
        assertTrue(Readout.preview(a, S05).isEmpty());
        give(a, P03);
        assertEquals(1, a.crit());
        assertTrue(a.critWithout(P03) < 1);
    }

    @Test
    void attackHasteChangesDamageWithAnUnwoundSwordAndChargeNotificationsAreEdges() {
        assertTrue(Readout.preview(a, S03).getFirst().startsWith("검 완충"));
        assertFalse(a.chargeCompleted(1));
        assertFalse(a.chargeCompleted(.1f));
        assertTrue(a.chargeCompleted(1));
        assertFalse(a.chargeCompleted(1));
        give(a, P24);
        assertTrue(Readout.preview(a, S03).getFirst().startsWith("검 한 타"));
        assertFalse(Readout.preview(a, S03).stream().anyMatch(l -> l.contains("완충")));
        assertFalse(a.chargeCompleted(.1f));
        assertFalse(a.chargeCompleted(1));
    }

    @Test
    void vampAndPassiveRegenReportOnlyRealHealingSeparatelyFromOverheal() {
        give(a, S09, P06);
        hit(a, b, 10);
        assertFalse(a.feedback().recent(g.now).contains("흡혈"));
        a.l.hp = 99.4;
        hit(a, b, 20);
        assertTrue(a.feedback().recent(g.now).contains("흡혈 0.6"));
        a.l.hp = 98;
        advance(20);
        assertEquals("재생 1", a.feedback().recent(g.now));
        advance(18);
        assertEquals("", a.feedback().recent(g.now));
    }

    @Test
    void earlyRegenShowsTwoBlinksAndOnlyTheActualGain() {
        give(a, S08);
        hit(b, a, 2);
        advance(60);
        assertTrue(a.feedback().recent(g.now).contains("숨고르기 2"));
        for (int i : new int[] {0, 2, 7, 9})
            assertEquals(1, a.feedback().highlighted(g.now + i, 100, 10));
        for (int i : new int[] {4, 5, 10, 20})
            assertEquals(0, a.feedback().highlighted(g.now + i, 100, 10));
    }

    @Test
    void targetHintsDoNotRevealAHiddenOrUnrelatedOpponent() {
        give(a, S20, G33);
        pose(b, 2, 0, 0);
        pose(a, Vec.ZERO, new Vec(1, 0, 0), Vec.ZERO, true, false, false);
        swing(a, b);
        assertTrue(a.feedback().ready(a, g).contains("Bravo"));
        wallX = 1;
        assertFalse(a.feedback().ready(a, g).contains("Bravo"));
        wallX = 10;
        pose(a, 0, 0, 0);
        assertFalse(a.feedback().ready(a, g).contains("Bravo"));
    }

    @Test
    void damageReductionAndShieldConversionAreNeverEstimatedFromBaseDamage() {
        give(a, S07, S21);
        g.flights.bow(b, 1);
        advance(2);
        assertTrue(a.feedback().recent(g.now).contains("깃털 방어 2.4"));
        a.l.hp = 99;
        g.combat.heal(a, a, 5, g.path(), false);
        assertTrue(a.feedback().recent(g.now).contains("저금통 2"));
        assertEquals(2, a.shield());
        advance(18);
        assertEquals("", a.feedback().recent(g.now));
    }

    @Test
    void steppingAndRunningGrantOnlyTheLargerSingleJump() {
        give(a, S11, S14);
        a.l.prev = Vec.ZERO;
        a.l.sprintRun = 10;
        pose(a, Vec.ZERO.up(1), z, z, true, false, true);
        advance(1);
        g.motion.jump(a, false);
        assertEquals(Math.max(t.v(S11, "boost"), t.v(S14, "boost")) * .115, velocity.z(), 1e-7);
        int count = moves;
        g.motion.jump(a, false);
        assertEquals(count, moves);
        assertEquals(0, a.l.stepUntil);
    }

    @Test
    void aCancelledWellDoesNotSpendCooldownOrInstallWhenWalkingBack() {
        give(a, P12);
        a.l.prev = a.pos();
        pose(a, Vec.ZERO, z, Vec.ZERO, true, true, false);
        advance(21);
        assertNotNull(a.l.wellAnchor);
        assertTrue(a.feedback().ready(a, g).contains("샘"));
        pose(a, z.times(.12), z, z, true, true, false);
        advance(1);
        assertNull(a.l.wellAnchor);
        pose(a, 0, 0, 0);
        advance(1);
        assertEquals(0, bursts);
        assertTrue(a.ready(P12, g.now));
        pose(a, Vec.ZERO, z, Vec.ZERO, true, true, false);
        advance(21);
        pose(a, 0, 0, 0);
        advance(1);
        assertEquals(1, bursts);
        assertEquals(t.cd(P12), a.remaining(P12, g.now));
    }

    @Test
    void theSwordThatFinishesChargingAFloodDoesNotReleaseIt() {
        give(a, P18);
        a.l.hp = 60;
        g.combat.heal(a, a, 18, g.path(), false);
        swing(a, b);
        assertEquals(20, a.l.healing);
        assertEquals(88, b.hp());
        assertTrue(a.feedback().ready(a, g).contains("파동"));
        g.flights.armSwing(a);
        assertTrue(a.ready(P18, g.now));
        advance(8);
        swing(a, b);
        assertEquals(66, b.hp());
        assertEquals(2, a.l.healing);
        assertEquals(1, events.stream().filter(e -> e.skill() == P18).count());
    }

    @Test
    void lanternWaitsForRealHealingAndUnusedLightDoesNotSpendTheTimer() {
        give(a, S25);
        hit(a, b, 4);
        advance(3);
        assertTrue(actors.containsValue(Arena.Model.FAIRY));
        advance(77);
        assertFalse(actors.containsValue(Arena.Model.FAIRY));
        assertTrue(a.ready(S25, g.now));
        hit(a, b, 5);
        pose(c, 1, 0, 1);
        pose(d, -1, 0, 1);
        c.l.hp = 86;
        d.l.hp = 51;
        advance(2);
        assertEquals(55, d.hp());
        assertEquals(86, c.hp());
        assertFalse(a.ready(S25, g.now));
        assertFalse(actors.containsValue(Arena.Model.FAIRY));
    }

    @Test
    void lanternOverhealCanConvertToAShieldButCannotSpendOnAFullBank() {
        give(a, S25, S21);
        g.combat.shield(a, a, S21, 10, 300);
        hit(a, b, 5);
        advance(2);
        assertTrue(a.ready(S25, g.now));
        assertTrue(actors.containsValue(Arena.Model.FAIRY));
        hit(b, a, 4);
        advance(1);
        assertEquals(8, a.shield());
        assertFalse(a.ready(S25, g.now));
        assertFalse(actors.containsValue(Arena.Model.FAIRY));
    }

    @Test
    void theFirstRegularContributionPaysAgainNextRoundAndNeverInOvertime() {
        give(a, G16);
        hit(a, b, 20);
        hit(c, b, 110);
        assertEquals(103, a.maxHealth());
        b.spawn(b.pos(), g.now, false);
        hit(a, b, 110);
        assertEquals(104, a.maxHealth());
        g.close();
        g =
                new Battle(
                        rules,
                        t,
                        users,
                        Set.of(a.id(), b.id()),
                        this,
                        new Random(4),
                        false,
                        false,
                        5);
        hit(a, b, 110);
        assertEquals(107, a.maxHealth());
        g.close();
        g =
                new Battle(
                        rules,
                        t,
                        users,
                        Set.of(a.id(), b.id()),
                        this,
                        new Random(5),
                        true,
                        false,
                        8);
        hit(a, b, 110);
        assertEquals(107, a.maxHealth());
    }
}
