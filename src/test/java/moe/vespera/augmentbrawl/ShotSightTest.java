package moe.vespera.augmentbrawl;

import static org.junit.jupiter.api.Assertions.*;

import moe.vespera.augmentbrawl.core.Vec;

import org.junit.jupiter.api.Test;

import java.util.List;

class ShotSightTest {
    @Test
    void clearTheImmediateMuzzleAndOnlyANarrowDistantCone() {
        var sight = new ShotSight(Vec.ZERO, new Vec(0, 0, 1));
        assertTrue(sight.covers(new Vec(1, 0, 1.3), 0));
        assertTrue(sight.covers(new Vec(0, 0, 24), 0));
        assertTrue(sight.covers(new Vec(.5, 0, 8), 0));
        assertFalse(sight.covers(new Vec(1, 0, 8), 0));
        assertTrue(sight.covers(new Vec(1, 0, 8), .5));
        assertFalse(sight.covers(new Vec(0, 0, -8), 0));
        assertFalse(sight.covers(new Vec(3, 0, 0), 0));
    }

    @Test
    void trailsCanCrossTheCenterBetweenVisibleEndpointsInAnyDirection() {
        var eye = new Vec(5, 1.3, -7);
        for (Vec aim :
                List.of(
                        new Vec(0, 0, 1),
                        new Vec(0, 1, 0),
                        new Vec(0, -1, 0),
                        new Vec(-1, 2, 3).unit())) {
            var sight = new ShotSight(eye, aim);
            var plane = EffectShapes.Plane.facing(aim);
            Vec center = eye.add(aim.times(10));
            Vec a = center.add(plane.offset(-1, 0)), b = center.add(plane.offset(2, 0));
            assertFalse(sight.covers(a, 0));
            assertFalse(sight.covers(b, 0));
            assertTrue(sight.crosses(a, b));
            assertTrue(sight.crosses(b, a));
            assertFalse(sight.crosses(a, a));
            assertTrue(sight.crosses(center, center));
            assertFalse(sight.crosses(a.add(plane.offset(0, 2)), b.add(plane.offset(0, 2))));
            assertTrue(sight.crosses(eye.add(plane.offset(3, 0)), eye.add(plane.offset(-3, 0))));
            assertFalse(sight.crosses(eye.minus(aim.times(4)), eye.minus(aim.times(9))));
        }
    }
}
