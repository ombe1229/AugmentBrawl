package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.*;

/** Deliberately packs 128 effects into a few blocks. No rendering or network is simulated. */
class CrowdTest {
    static final class Counter implements Arena {
        int hits, rings, finalBlows, companions;
        Set<Long> active = new HashSet<>();

        public void hit(
                Fighter from,
                Fighter to,
                Combat.Hit h,
                double absorbed,
                double lost,
                boolean crit) {
            assertFalse(from.ally(to));
            assertTrue(lost >= 0 && absorbed >= 0 && Double.isFinite(lost));
            hits++;
        }

        public void ring(Augment id, Vec p, double radius) {
            rings++;
        }

        public void down(Fighter f, Fighter owner, List<Fighter> helpers, boolean ot) {
            finalBlows++;
        }

        public void model(long id, Model type, Vec v, Vec d) {
            if (active.add(id)) companions++;
        }

        public void hide(long key) {
            active.remove(key);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 16})
    void simultaneousRocketFansAndRainStayBoundedAndCleanUp(int teams) {
        Counter counter = new Counter();
        Tuning t = new Tuning();
        Rules r = new Rules().set(Option.HEALTH, 500);
        var players = new ArrayList<Fighter>();
        var seats = new LinkedHashSet<UUID>();
        for (int i = 0; i < 16; i++) {
            var id = new UUID(17, i);
            seats.add(id);
            var f = new Fighter(id, "F" + i, i % teams + 1, r, t);
            players.add(f);
            for (var card : List.of(G31, G32, P31, P32, P11, P25, G27, P21))
                assertTrue(f.loadout.add(card));
        }
        Battle battle =
                new Battle(r, t, players, seats, counter, new Random(teams), false, false, 0);
        int peak = 0;
        for (int tick = 1; tick <= 600; tick++) {
            for (int i = 0; i < players.size(); i++) {
                Fighter f = players.get(i);
                if (!f.alive()) continue;
                double angle = i * Math.PI / 8;
                Vec aim = new Vec(-Math.cos(angle), 0, -Math.sin(angle));
                f.pose(aim.times(-3), aim, Vec.ZERO, true, false, false, 1.62);
                if (tick % 80 >= 65) battle.flights.blade(f);
                else battle.flights.holdBow(f, tick % 80);
            }
            battle.tick();
            peak = Math.max(peak, counter.active.size());
            // All three arrows could be in the air or on the return leg. A shower belongs
            // to its original shot and each fighter can have only one at default cadence.
            assertTrue(counter.active.size() <= 16 * (15 + 3 * 5));
            for (Fighter f : players) assertTrue(f.hp() >= 0 && f.hp() <= f.maxHealth() + 1e-6);
        }
        assertTrue(counter.hits > 1000);
        assertTrue(counter.rings > 30);
        assertTrue(peak >= 80);
        battle.close();
        assertTrue(counter.active.isEmpty());
        assertEquals(0, battle.flights.size());
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 4, 16})
    void sustainedCombat(int teams) {
        Counter counter = new Counter();
        Tuning t = new Tuning();
        Rules r = new Rules();
        var players = new ArrayList<Fighter>();
        var seats = new LinkedHashSet<UUID>();
        Augment[][] choices = {
            {P16, P26, P13, G25, G15, S27, P25, P11},
            {P06, G19, P19, G22, P17, G18, G21, S21},
            {P08, G09, G17, P15, P23, P21, G16, P24},
            {P20, G28, P12, S25, G04, P18, P22, P14},
            {S26, S13, G24, G27, P25, P26, P24, G13},
            {P27, P28, G26, G20, S28, P10, G19, S24},
            {S05, G03, P03, G23, G14, G29, G30, S18},
            {S10, G08, P07, P08, P09, P30, P29, P11}
        };
        for (int i = 0; i < 16; i++) {
            UUID id = new UUID(8, i);
            seats.add(id);
            Fighter f = new Fighter(id, "P" + i, i % teams + 1, r, t);
            players.add(f);
            for (Augment a : choices[i % 8]) assertTrue(f.loadout.add(a));
        }
        Battle b = new Battle(r, t, players, seats, counter, new Random(teams), false, false, 0);
        for (int tick = 0; tick < 1800; tick++) {
            for (int i = 0; i < 16; i++) {
                Fighter f = players.get(i);
                if (!f.alive()) continue;
                double rotation = i * Math.PI / 8 + tick * .09;
                Vec aim = new Vec(-Math.cos(rotation), 0, -Math.sin(rotation));
                double h = tick % 60 < 8 && i % 2 == 0 ? 3.3 : 0;
                f.pose(
                        aim.times(-2).up(h),
                        aim,
                        aim,
                        h == 0,
                        tick % 65 < 23,
                        tick % 65 >= 23,
                        1.62);
            }
            for (int i = 0; i < 16; i++) {
                Fighter f = players.get(i);
                if (!f.alive()) continue;
                Fighter nearest = b.nearestEnemy(f, f.pos(), 7, Set.of());
                if (nearest != null && (tick + i) % 6 == 0) b.combat.swing(f, nearest, 1);
                if ((tick + i) % 17 == 0) b.flights.bow(f, 1);
                if ((tick + i) % 21 == 0) b.flights.snow(f);
                if ((tick + i) % 33 == 0) b.motion.activate(f, i % 2);
            }
            b.tick();
            for (Fighter f : players) {
                assertTrue(f.hp() >= 0 && f.hp() <= f.maxHealth() + 1e-6);
                assertTrue(f.snow() >= 0 && f.snow() <= f.snowCap());
            }
        }
        b.close();
        assertEquals(players.stream().mapToInt(Fighter::kills).sum(), counter.finalBlows);
        assertTrue(counter.finalBlows > 50);
        assertTrue(counter.hits > 1000);
        assertTrue(counter.rings > 200);
        assertTrue(counter.companions > 300);
        assertEquals(0, counter.active.size());
        System.out.printf(
                "teams=%d, players=16, ticks=1800, hits=%d, rings=%d, visuals=%d, deaths=%d%n",
                teams, counter.hits, counter.rings, counter.companions, counter.finalBlows);
    }
}
