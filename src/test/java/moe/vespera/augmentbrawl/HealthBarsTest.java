package moe.vespera.augmentbrawl;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HealthBarsTest {
    @Test
    void damageTrailExpiresInTenTicks() {
        var trail = new HealthBars.Trail();
        trail.hit(70, 30, 20);
        assertEquals(100, trail.edge(70, 20));
        assertEquals(100, trail.edge(70, 22));
        assertEquals(85, trail.edge(70, 26));
        assertEquals(70, trail.edge(70, 30));
        assertEquals(70, trail.edge(70, 31));
    }

    @Test
    void rapidHitsReuseTheCurrentEdgeAndRecoveryDoesNotCreateDamage() {
        var trail = new HealthBars.Trail();
        trail.hit(90, 10, 1);
        trail.hit(70, 20, 1);
        assertEquals(100, trail.edge(70, 1));
        trail.hit(65, 5, 7);
        assertEquals(85, trail.edge(65, 7));
        assertEquals(80, trail.edge(80, 12));
        assertEquals(110, trail.edge(110, 14));
        trail.hit(110, 0, 15);
        assertEquals(110, trail.edge(110, 16));
        trail.hit(0, 110, 16);
        assertEquals(44, trail.edge(44, 17));
    }

    @Test
    void smallAndLargePoolsStayInBounds() {
        for (int count : new int[] {10, 24}) {
            var m = HealthBars.Meter.of(.1, 500, 26.1, 500, count);
            assertEquals(1, m.filled());
            assertEquals(count - 1, m.trailing());
            assertEquals(27, m.shield());
            assertEquals(Ui.RED, m.tint());
            assertEquals(0, HealthBars.Meter.of(130, 150, 0, 130, count).trailing());
            assertEquals(count, HealthBars.Meter.of(10, 10, 0, 10, count).filled());
        }
    }
}
