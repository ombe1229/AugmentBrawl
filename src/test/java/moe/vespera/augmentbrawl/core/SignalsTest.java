package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class SignalsTest extends Fixture {
    record Transfer(Augment skill, Vec from, Vec to) {}

    final List<Transfer> transfers = new ArrayList<>();
    final List<Cue> cues = new ArrayList<>();

    @Override
    public void link(Augment skill, Vec from, Vec to) {
        transfers.add(new Transfer(skill, from, to));
    }

    @Override
    public void cue(Cue type, Vec pos) {
        cues.add(type);
    }

    @Test
    void noFalseTransferWhenAlreadyFullOrOnlyShieldIsGained() {
        give(a, S09);
        hit(a, b, 10);
        assertTrue(transfers.isEmpty());
        give(a, S21);
        hit(a, b, 10);
        assertTrue(a.shield() > 0);
        assertTrue(transfers.isEmpty());
        hit(b, a, 20);
        double before = a.hp();
        hit(a, b, 10);
        assertEquals(before + .6, a.hp(), .00001);
        assertEquals(List.of(new Transfer(S09, b.pos().up(1), a.pos().up(.98))), transfers);
    }

    @Test
    void supportConnectsToTheOnlyInjuredAllyAndNeverTargetsAnEnemy() {
        give(a, S25, G13, G20);
        pose(c, 3, 0, 0);
        hit(b, c, 15);
        assertTrue(swing(a, b));
        assertEquals(89, c.hp(), .00001);
        assertEquals(6, c.shield(), .00001);
        assertEquals(
                List.of(
                        new Transfer(G13, a.pos().up(1), c.pos().up(1)),
                        new Transfer(S25, a.pos().up(1.18), c.pos().up(.98))),
                transfers);
        hit(a, b, 45);
        assertTrue(c.hasted(g.now));
        assertEquals(new Transfer(G20, a.pos().up(.52), c.pos().up(.36)), transfers.getLast());
        advance(t.ticks(G20, "time"));
        assertFalse(c.hasted(g.now));
    }

    @Test
    void remoteWellShowsItsOwnLocationAfterOwnerMoves() {
        Vec at = new Vec(1, 0, 1);
        pose(c, 1, 0, 1);
        hit(b, c, 15);
        g.fields.zone(a, P12, at, g.path().child(a, P12));
        pose(a, -9, 0, -8);
        advance(20);
        assertEquals(List.of(new Transfer(P12, at.up(.28), c.pos().up(.98))), transfers);
        assertEquals(85 + t.v(P12, "heal"), c.hp(), .00001);
    }

    @Test
    void chargeFlashesOnceUntilTheEchoIsConsumed() {
        give(a, P28);
        hit(b, a, 12);
        hit(b, a, 8);
        assertEquals(1, Collections.frequency(cues, Cue.CHARGE));
        assertTrue(swing(a, b));
        assertTrue(cues.contains(Cue.RELEASE));
        assertEquals(List.of(new Transfer(P28, a.pos().up(1), b.pos().up(1))), transfers);
        hit(b, a, 12);
        assertEquals(2, Collections.frequency(cues, Cue.CHARGE));
    }

    @Test
    void fanAndGolemOnlyCueOncePerVolley() {
        give(a, P25);
        g.flights.bow(a, 1);
        assertEquals(3, g.flights.size());
        assertEquals(1, transfers.size());
        assertEquals(P25, transfers.getFirst().skill());
        g.flights.golem(a, a.pos().up(1.55), b, g.path().child(a, P16));
        assertEquals(4, g.flights.size());
        assertEquals(1, Collections.frequency(cues, Cue.GOLEM_SHOT));
    }
}
