package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Motion.Result.OK;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** One observable gameplay contract for each card in isolation. */
class CatalogTest extends Fixture {
    final Vec z = new Vec(0, 0, 1);

    void eq(double wanted, double actual) {
        assertEquals(wanted, actual, .00001);
    }

    void run(int length) {
        a.l.prev = Vec.ZERO;
        for (int i = 1; i <= length; i++) {
            pose(a, new Vec(0, 0, i), z, z, true, false, true);
            advance(1);
        }
    }

    void land() {
        pose(a, 0, 4, 0);
        advance(1);
        pose(a, 0, 0, 0);
        advance(1);
    }

    void crouch() {
        pose(a, Vec.ZERO, z, Vec.ZERO, true, true, false);
        advance(21);
    }

    void arrow() {
        g.flights.bow(a, 1);
        advance(2);
    }

    void activate() {
        assertEquals(OK, g.motion.activate(a, 0));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Augment.class)
    void play(Augment id) {
        give(a, id);
        a.l.prev = Vec.ZERO;
        switch (id) {
            case S01 -> eq(114, a.hp());
            case S02 -> {
                swing(a, b);
                eq(86, b.hp());
            }
            case S03 -> eq(.15, a.haste());
            case S04 -> {
                eq(1.09, a.speed(0));
                pose(a, 0, 1, 0);
                eq(1, a.speed(0));
            }
            case S05 -> eq(.2, a.crit());
            case S06 -> {
                swing(b, a);
                eq(-.264, velocity.z());
            }
            case S07 -> {
                g.flights.bow(b, 1);
                advance(1);
                eq(90.4, a.hp());
            }
            case S08 -> {
                hit(b, a, 20);
                advance(59);
                eq(80, a.hp());
                advance(1);
                eq(85, a.hp());
            }
            case S09 -> {
                a.l.hp = 60;
                swing(a, b);
                eq(60.72, a.hp());
            }
            case S10 -> eq(1, a.jumps());
            case S11 -> {
                run(5);
                g.motion.jump(a, false);
                eq(.23, velocity.z());
            }
            case S12 -> {
                crouch();
                pose(b, 0, 0, 9);
                arrow();
                advance(3);
                eq(85.6, b.hp());
            }
            case S13 -> {
                a.l.hp = 60;
                g.flights.snow(a);
                advance(2);
                swing(a, b);
                eq(66, a.hp());
            }
            case S14 -> {
                pose(a, Vec.ZERO.up(1), z, z, true, false, false);
                advance(1);
                eq(1, a.speed(g.now));
                g.motion.jump(a, false);
                eq(.345, velocity.z());
            }
            case S15 -> {
                g.motion.jump(a, false);
                pose(a, 0, .42, 0);
                advance(1);
                swing(a, b);
                eq(88, b.hp());
                eq(.42 * Math.sqrt(1.6), velocity.y());
            }
            case S16 -> {
                land();
                eq(.45, velocity.z());
            }
            case S17 -> {
                swing(a, b);
                advance(5);
                arrow();
                eq(73, b.hp());
            }
            case S18 -> {
                advance(100);
                swing(a, b);
                eq(.8, b.speed(g.now));
            }
            case S19 -> {
                hit(b, a, 66);
                advance(60);
                eq(46, a.hp());
            }
            case S20 -> {
                for (int i = 0; i < 3; i++) {
                    swing(a, b);
                    advance(5);
                }
                eq(57, b.hp());
            }
            case S21 -> {
                advance(100);
                eq(4, a.shield());
                g.combat.heal(a, a, 15, g.path(), false);
                eq(10, a.shield());
            }
            case S22 -> {
                hit(b, a, 3);
                eq(1.18, a.speed(0));
            }
            case S23 -> {
                a.l.hp = 50;
                hit(a, b, 100);
                eq(59, a.hp());
            }
            case S24 -> {
                hit(b, a, 10);
                eq(9, a.shield());
            }
            case S25 -> {
                a.l.hp = 80;
                c.l.hp = 40;
                pose(c, 0, 0, 1);
                hit(a, b, 1);
                eq(84, a.hp());
                eq(44, c.hp());
            }
            case S26 -> {
                eq(3, a.snow());
                g.flights.snow(a);
                advance(79);
                eq(2, a.snow());
                advance(1);
                eq(3, a.snow());
            }
            case S27 -> {
                arrow();
                eq(1, marks);
            }
            case S28 -> {
                hit(b, a, 10);
                hit(b, a, 10);
                eq(81.2, a.hp());
            }
            case S29 -> {
                pose(a, Vec.ZERO, new Vec(0, -1, 1), Vec.ZERO, true, false, false);
                pose(b, 1, 0, 2);
                g.flights.snow(a);
                advance(5);
                eq(.8, b.speed(g.now));
            }
            case S30 -> {
                activate();
                eq(-3, a.pos().z());
            }
            case G01 -> {
                eq(126, a.hp());
                eq(.96, a.speed(0));
            }
            case G02 -> eq(.3, a.haste());
            case G03 -> {
                eq(.3, a.crit());
                eq(1.85, a.critFactor());
            }
            case G04 -> {
                a.l.hp = 70;
                g.combat.heal(a, a, 8, g.path(), false);
                eq(80, a.hp());
            }
            case G05 -> eq(3.5, a.reach());
            case G06 -> {
                pose(a, 0, 1, 0);
                hit(b, a, 10);
                eq(91.8, a.hp());
            }
            case G07 -> {
                swing(a, b);
                eq(.495, velocity.z());
            }
            case G08 -> eq(2, a.jumps());
            case G09 -> {
                land();
                advance(10);
                eq(91, b.hp());
            }
            case G10 -> {
                advance(59);
                eq(1, a.speed(g.now));
                advance(1);
                eq(1.3, a.speed(g.now));
            }
            case G11 -> {
                crouch();
                swing(a, b);
                eq(81, b.hp());
                eq(.7, b.speed(g.now));
            }
            case G12 -> {
                pose(a, 0, .1, 0);
                arrow();
                eq(83, b.hp());
                eq(2, moves);
            }
            case G13 -> {
                pose(c, 1, 0, 0);
                swing(a, b);
                eq(6, a.shield());
                eq(6, c.shield());
            }
            case G14 -> {
                run(1);
                crouchImmediately();
                hit(b, a, 10);
                eq(94, a.hp());
            }
            case G15 -> {
                g.flights.snow(a);
                advance(2);
                arrow();
                eq(82, b.hp());
                eq(2, a.snow());
            }
            case G16 -> {
                hit(a, b, 100);
                eq(103, a.maxHealth());
            }
            case G17 -> {
                hit(a, b, 30);
                advance(14);
                eq(60, b.hp());
            }
            case G18 -> {
                hit(b, a, 60);
                eq(16, a.shield());
            }
            case G19 -> {
                hit(b, a, 2);
                advance(t.ticks(G19, "delay") - 1);
                eq(100, b.hp());
                advance(8);
                eq(94, b.hp());
            }
            case G20 -> {
                hit(a, b, 51);
                eq(1.25, a.speed(0));
            }
            case G21 -> {
                a.l.hp = 60;
                hit(a, b, 40);
                advance(60);
                eq(72, a.hp());
            }
            case G22 -> {
                hit(b, a, 12);
                eq(94, b.hp());
                eq(.75, b.speed(0));
            }
            case G23 -> {
                for (int i = 0; i < 4; i++) {
                    swing(a, b);
                    advance(5);
                }
                eq(46, b.hp());
            }
            case G24 -> {
                arrow();
                advance(5);
                arrow();
                eq(70, b.hp());
            }
            case G25 -> {
                g.flights.snow(a);
                advance(3);
                eq(95, b.hp());
                eq(.7, b.speed(g.now));
            }
            case G26 -> {
                hit(b, a, 10);
                eq(96, a.hp());
            }
            case G27 -> {
                arrow();
                eq(1, g.flights.size());
                eq(88, b.hp());
            }
            case G28 -> {
                a.l.hp = 60;
                run(1);
                pose(b, 0, 0, 0);
                advance(2);
                eq(.75, b.speed(g.now));
            }
            case G29 -> {
                activate();
                advance(10);
                assertTrue(a.pos().z() > 9);
            }
            case G30 -> {
                activate();
                eq(60, ice);
            }
            case P01 -> {
                eq(145, a.hp());
                eq(14, a.sword());
                eq(.92, a.speed(0));
            }
            case P02 -> {
                hit(a, b, 10);
                hit(b, a, 10);
                eq(86.8, b.hp());
                eq(88.5, a.hp());
            }
            case P03 -> {
                eq(.5, a.crit());
                eq(1.75, a.critFactor());
            }
            case P04 -> {
                eq(1.18, a.speed(0));
                g.combat.slow(b, a, .3, 20);
                eq(10, a.l.slowUntil);
            }
            case P05 -> {
                pose(b, 0, 0, 3.5);
                swing(a, b);
                eq(86.2, b.hp());
                eq(4, a.reach());
            }
            case P06 -> {
                a.l.hp = 60;
                hit(a, b, 10);
                advance(20);
                eq(62, a.hp());
            }
            case P07 -> eq(3, a.jumps());
            case P08 -> {
                land();
                eq(88, b.hp());
            }
            case P09 -> {
                run(8);
                pose(b, 0, 0, 9);
                swing(a, b);
                advance(8);
                eq(80.2, b.hp());
            }
            case P10 -> {
                wallX = 2.3;
                pose(b, 2, 0, 0);
                swing(a, b);
                assertTrue(b.rooted(g.now));
                eq(80, b.hp());
            }
            case P11 -> {
                arrow();
                eq(88, b.hp());
                advance(2 + t.ticks(P11, "delay"));
                eq(81.4, b.hp());
            }
            case P12 -> {
                a.l.hp = 60;
                crouch();
                assertNotNull(a.l.wellAnchor);
                pose(a, 0, 0, 0);
                advance(21);
                eq(66, a.hp());
            }
            case P13 -> {
                g.flights.snow(a);
                advance(2);
                eq(1.35, a.speed(g.now));
            }
            case P14 -> {
                hit(b, a, 150);
                eq(40, a.hp());
                assertTrue(a.alive());
            }
            case P15 -> {
                hit(a, b, 1);
                hit(a, b, 1);
                eq(90, b.hp());
            }
            case P16 -> {
                hit(a, b, 35);
                advance(25);
                eq(61, b.hp());
            }
            case P17 -> {
                hit(b, a, 10);
                eq(100, a.hp());
                eq(88, b.hp());
            }
            case P18 -> {
                a.l.hp = 50;
                g.combat.heal(a, a, 20, g.path(), false);
                eq(100, b.hp());
                assertTrue(swing(a, b));
                eq(78, b.hp());
            }
            case P19 -> {
                hit(b, a, 25);
                advance(60);
                eq(85, b.hp());
            }
            case P20 -> {
                hit(b, a, 30);
                advance(60);
                eq(82, a.hp());
                eq(12, a.shield());
            }
            case P21 -> {
                for (int i = 0; i < 10; i++) {
                    b.l.hp = 100;
                    swing(a, b);
                    advance(5);
                }
                eq(102, a.maxHealth());
                eq(12.5, a.arrow());
            }
            case P22 -> {
                hit(b, a, 61);
                hit(b, a, 10);
                advance(20);
                eq(36, a.hp());
            }
            case P23 -> {
                for (int i = 0; i < 3; i++) {
                    swing(a, b);
                    advance(5);
                }
                hit(b, a, 10);
                eq(92.5, a.hp());
            }
            case P24 -> {
                g.combat.swing(a, b, 0);
                eq(94.6, b.hp());
            }
            case P25 -> {
                arrow();
                eq(85, b.hp());
            }
            case P26 -> {
                g.flights.snow(a);
                advance(4);
                eq(86, b.hp());
            }
            case P27 -> {
                hit(b, a, 20);
                eq(87, a.hp());
                advance(80);
                eq(3.5, a.shield());
            }
            case P28 -> {
                hit(b, a, 10);
                swing(a, b);
                eq(86.2, b.hp());
            }
            case P29 -> {
                advance(1);
                pose(a, 4, 0, 0);
                a.l.hp = 60;
                advance(60);
                activate();
                eq(90, a.hp());
                eq(0, a.pos().x());
            }
            case P30 -> {
                pose(b, 0, 0, 7);
                activate();
                advance(60);
                eq(85, b.hp());
                eq(3, moves);
            }
            case G31 -> {
                arrow();
                eq(88, b.hp());
                advance(17);
                eq(76, b.hp());
            }
            case G32 -> {
                pose(b, 0, 0, 10);
                assertTrue(g.flights.blade(a));
                advance(8);
                eq(92.8, b.hp());
            }
            case P31 -> {
                assertFalse(g.flights.holdBow(a, 6));
                assertTrue(g.flights.holdBow(a, 7));
                assertFalse(g.flights.bow(a, 1));
                advance(2);
                eq(94.6, b.hp());
            }
            case G33 -> {
                for (int i = 0; i < 3; i++) {
                    if (i > 0) advance(8);
                    assertTrue(swing(a, b));
                }
                eq(64, b.hp());
                advance(60);
                eq(58, b.hp());
            }
            case G34 -> {
                arrow();
                assertFalse(b.sleeping(g.now));
                advance(t.ticks(G34, "delay"));
                assertTrue(b.sleeping(g.now));
            }
            case P33 -> {
                pose(b, 0, 0, 11);
                run(3);
                assertTrue(a.l.rushUntil > g.now);
                g.flights.bow(b, 1);
                advance(6);
                eq(95.8, a.hp());
            }
            case P34 -> eq(.75, a.scale());
            case P35 -> {
                pose(a, Vec.ZERO, z, z, true, false, true);
                assertTrue(swing(a, b));
                advance(4);
                assertTrue(g.flights.armSwing(a));
                eq(3, a.pos().z());
                eq(80.2, b.hp());
            }
            case P32 -> {
                arrow();
                eq(86.2, b.hp());
            }
        }
    }

    void crouchImmediately() {
        pose(a, a.pos(), z, Vec.ZERO, true, true, false);
        advance(1);
    }
}
