package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class RangedTest extends Fixture {
    private final Set<Long> drops = new HashSet<>();
    private final List<Vec> impacts = new ArrayList<>();
    private int showerExplosions, warnings, landings;
    private boolean roof;

    @Override
    public boolean solid(Vec p) {
        return super.solid(p) || (roof && p.y() >= 3 && p.y() <= 4);
    }

    @Override
    public void model(long key, Model model, Vec at, Vec heading) {
        super.model(key, model, at, heading);
        if (model == Model.RAIN_ROCKET || model == Model.RAIN_ARROW) {
            assertEquals(new Vec(0, -1, 0), heading);
            drops.add(key);
        }
    }

    @Override
    public void ring(Augment id, Vec at, double radius) {
        super.ring(id, at, radius);
        if (id == G31) {
            warnings++;
            assertEquals(t.v(G31, "radius"), radius);
        }
    }

    @Override
    public void pulse(Augment id, Vec at, double radius) {
        if (id == G31) landings++;
    }

    @Override
    public void firework(Fighter shooter, Vec p, boolean rain) {
        assertNotNull(shooter);
        if (rain) showerExplosions++;
        else impacts.add(p);
    }

    @Test
    void onlyPlayerFiredVolleysClearTheOwnersSight() {
        Path shot = g.path().child(a, P31);
        assertSame(a, new Volley(a, shot, 12).shooter());
        assertNull(new Volley(a, shot.child(a, P16), 12).shooter());
        assertSame(a, new Volley(a, shot.child(b, P16), 12).shooter());
    }

    @Test
    void machineGunFiresOnDrawTicksOnlyAndDoesNotDuplicateOnRelease() {
        assertFalse(g.flights.holdBow(a, 20));
        give(a, P31);
        for (int held = 1; held <= 35; held++) {
            assertEquals(held % 7 == 0, g.flights.holdBow(a, held));
            assertFalse(g.flights.holdBow(a, held));
            advance(1);
        }
        assertFalse(g.flights.bow(a, 1));
        advance(10);
        assertEquals(5, events.size());
        assertTrue(
                events.stream().allMatch(h -> h.skill() == P31 && h.type() == Combat.Type.ARROW));
        assertEquals(100 - 5 * 12 * .45, b.hp(), 1e-6);
        assertFalse(g.flights.holdBow(a, 1));
        assertFalse(g.flights.bow(a, .2));
        assertEquals(0, g.flights.size());
    }

    @Test
    void returnStartsWhenTheBowIsFullyDrawn() {
        give(a, P11, P31);
        assertTrue(g.flights.holdBow(a, 19));
        advance(7);
        assertEquals(1, events.size());
        assertTrue(g.flights.holdBow(a, 26));
        advance(t.ticks(P11, "delay"));
        assertEquals(List.of(P31, P31), events.stream().map(Combat.Hit::skill).toList());
        advance(3);
        assertEquals(List.of(P31, P31, P11), events.stream().map(Combat.Hit::skill).toList());
        assertEquals(100 - 12 * .45 * 2.55, b.hp(), 1e-6);
    }

    @Test
    void chargedFanOfRocketsHasSeparateDamageBudgetsAndOneShower() {
        give(a, P11, P25, P31, P32, G31, P21);
        pose(c, 0, 0, 1);
        assertTrue(g.flights.holdBow(a, 21));
        assertEquals(3, g.flights.size());
        advance(3);
        assertEquals(3, impacts.size());
        assertEquals(1, warnings);
        assertEquals(1, a.oreHits);
        assertEquals(100 - 12 * .45 * 1.25 * (.8 + .35), b.hp(), 1e-6);
        advance(t.ticks(P11, "delay"));
        double direct = 12 * .45 * 1.25 * (.8 + .35 + .55 * .8);
        assertEquals(100 - direct, b.hp(), 1e-6);
        advance(30);
        assertEquals(100 - direct - 4 * 3 * 1.15, b.hp(), 1e-6);
        assertEquals(1, a.oreHits);
        assertEquals(100, c.hp());
        assertEquals(100, a.hp());
        assertEquals(3, impacts.size());
        assertEquals(15, showerExplosions);
        assertEquals(3, landings);
        assertEquals(15, drops.size());
        assertTrue(actors.isEmpty());
        assertEquals(
                3,
                events.stream()
                        .filter(
                                h ->
                                        h.skill() == G31
                                                && h.path().contains(a, P31)
                                                && h.path().contains(a, P32))
                        .count());
    }

    @Test
    void rocketDirectSplashAndPierceApplyOnceEach() {
        give(b, P32, G27);
        pose(c, 0, 0, -3.5);
        pose(d, 1.7, 0, 0);
        g.flights.bow(b, 1);
        advance(5);
        assertEquals(1, impacts.size());
        assertEquals(100 - 12 * 1.15, a.hp(), 1e-6);
        assertEquals(100 - 12 * .8 * .6, c.hp(), 1e-6);
        assertEquals(100 - 12 * .35, d.hp(), 1e-6);
        assertEquals(100, b.hp());
        assertEquals(0, g.flights.size());
    }

    @Test
    void explosionOnWallHitsOnlyExposedEnemies() {
        give(b, P32);
        pose(b, Vec.ZERO, new Vec(1, 0, 0), Vec.ZERO, true, false, false);
        pose(a, .25, 0, 1);
        pose(c, 1.7, 0, 0);
        pose(d, 0, 0, 3.5);
        wallX = 1;
        g.flights.bow(b, 1);
        advance(2);
        assertEquals(1, impacts.size());
        assertTrue(impacts.getFirst().x() < 1);
        assertEquals(100 - 12 * .35, a.hp(), 1e-6);
        assertEquals(100, c.hp());
        assertEquals(100, d.hp());
    }

    @Test
    void immuneTargetStillSeesTheBlastWithoutTakingSplashOrTriggeringRain() {
        give(a, P11, P32, G31);
        assertTrue(swing(a, b));
        double afterSword = b.hp();
        g.flights.bow(a, 1);
        advance(20);
        assertEquals(1, impacts.size());
        assertEquals(0, warnings);
        assertEquals(0, showerExplosions);
        assertEquals(afterSword, b.hp(), 1e-6);
    }

    @Test
    void bladePassesAlliesStopsAtFirstEnemyAndDoesNotProcBasicAttack() {
        give(b, G32, P21, P24, P25, P32, G31);
        pose(c, 0, 0, -2);
        assertTrue(g.flights.blade(b));
        assertFalse(g.flights.blade(b));
        assertEquals(30, b.remaining(G32, g.now()));
        advance(5);
        assertEquals(100 - 12 * .6, a.hp(), 1e-6);
        assertEquals(100, c.hp());
        assertEquals(0, b.oreHits);
        assertEquals(0, warnings);
        assertTrue(impacts.isEmpty());
        assertEquals(1, events.size());
        assertEquals(G32, events.getFirst().skill());
        assertTrue(events.getFirst().projectile());
        advance(24);
        assertFalse(g.flights.blade(b));
        advance(1);
        assertTrue(g.flights.blade(b));
        // P24 still has an independent melee cooldown and damage calculation.
        assertTrue(swing(b, a));
        advance(2);
        assertEquals(1, b.oreHits);
        assertTrue(a.hp() < 100 - 2 * 12 * .6);
    }

    @Test
    void bladeTravelsStraightAndCannotCrossWallOrRange() {
        assertFalse(g.flights.blade(a));
        give(a, G32);
        pose(a, Vec.ZERO, new Vec(1, 0, 0), Vec.ZERO, true, false, false);
        pose(c, .5, 0, 0);
        wallX = 1;
        pose(b, 2, 0, 0);
        assertTrue(g.flights.blade(a));
        advance(1);
        assertEquals(0, g.flights.size());
        assertEquals(100, b.hp());
        advance(29);
        wallX = 100;
        pose(b, 12.5, 0, 0);
        assertTrue(g.flights.blade(a));
        advance(8);
        assertEquals(0, g.flights.size());
        assertEquals(100, b.hp());
        advance(22);
        pose(b, 12, 0, 0);
        assertTrue(g.flights.blade(a));
        advance(8);
        assertEquals(100 - 12 * .6, b.hp(), 1e-6);
    }

    @Test
    void rainCanBeDodgedOrBlockedBetweenWavesAndStopsAtThree() {
        give(a, G31);
        g.flights.bow(a, 1);
        advance(1);
        assertEquals(120, a.remaining(G31, g.now()));
        assertEquals(1, warnings);
        advance(8);
        assertEquals(88, b.hp());
        assertTrue(actors.containsValue(Model.RAIN_ARROW));
        advance(1);
        assertEquals(84, b.hp());
        pose(b, 4, 0, 2);
        advance(4);
        assertEquals(84, b.hp());
        pose(b, 0, 0, 2);
        roof = true;
        advance(4);
        assertEquals(84, b.hp());
        roof = false;
        assertEquals(15, drops.size());
        assertTrue(actors.isEmpty());
        g.flights.bow(a, 1);
        advance(20);
        assertEquals(72, b.hp());
        assertEquals(1, warnings);
        assertEquals(3, landings);
        assertEquals(0, showerExplosions);
    }

    @Test
    void missedArrowCanTriggerRainOnGroundWithoutRecursing() {
        give(a, G31);
        pose(a, Vec.ZERO, new Vec(0, -1, 0), Vec.ZERO, true, false, false);
        pose(c, 0, 0, 1);
        g.flights.bow(a, 1);
        advance(50);
        assertEquals(1, warnings);
        assertEquals(88, b.hp(), 1e-6);
        assertEquals(3, landings);
        assertEquals(3, events.size());
        assertEquals(100, a.hp());
        assertEquals(100, c.hp());
        assertTrue(actors.isEmpty());
    }

    @Test
    void casterDeathAndBattleCloseClearPendingWavesAndModels() {
        give(a, G31, P32);
        g.flights.bow(a, 1);
        advance(4);
        assertTrue(actors.containsValue(Model.RAIN_ROCKET));
        hit(b, a, 1000);
        assertFalse(a.alive());
        advance(20);
        assertTrue(actors.isEmpty());
        assertEquals(0, showerExplosions);
        assertEquals(100 - 12 * 1.15, b.hp(), 1e-6);
        give(b, G31);
        pose(c, 0, 0, 0);
        g.flights.bow(b, 1);
        advance(6);
        assertTrue(actors.containsValue(Model.RAIN_ARROW));
        g.close();
        assertTrue(actors.isEmpty());
    }

    @Test
    void configuredCountSpacingAndCadenceUseTheHostsValues() {
        assertThrows(IllegalArgumentException.class, () -> t.set(P31, "cd", 0));
        assertThrows(IllegalArgumentException.class, () -> t.set(G31, "arrows", 3.5));
        assertThrows(IllegalArgumentException.class, () -> t.set(G31, "arrows", 46));
        t.set(G31, "arrows", 10);
        t.set(G31, "delay", .2);
        t.set(G31, "interval", .3);
        t.set(G31, "damage", 2);
        t.set(P31, "cd", .5);
        t.set(P31, "ratio", 50);
        give(a, G31, P31);
        assertFalse(g.flights.holdBow(a, 9));
        assertTrue(g.flights.holdBow(a, 10));
        advance(4);
        assertEquals(94, b.hp());
        advance(1);
        assertEquals(92, b.hp());
        advance(6);
        assertEquals(90, b.hp());
        advance(6);
        assertEquals(88, b.hp());
        assertEquals(10, drops.size());
        assertTrue(actors.isEmpty());
    }
}
