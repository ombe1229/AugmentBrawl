package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Cooldown.State.*;
import static moe.vespera.augmentbrawl.core.Motion.Result.OK;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.List;

class CooldownTest extends Fixture {
    private List<Cooldown> read() {
        return Cooldown.read(a, users, g.now);
    }

    private Cooldown timer(Augment id) {
        return read().stream().filter(v -> v.augment() == id).findFirst().orElseThrow();
    }

    @Test
    void everyConfiguredAbilityUsesItsActualTunedDeadlineAndDoesNotMutateCombat() {
        int count = 0;
        for (Augment id : Augment.values()) {
            if (!id.defaults.containsKey("cd")) continue;
            count++;
            var match = new Fixture();
            match.give(match.a, id);
            match.t.set(id, "cd", 42.35);
            int now = 100;
            if (id == G28) match.a.honeyReady.put(match.b.id(), now + match.t.cd(id));
            else if (id == S15) match.b.l.upperImmune = now + match.t.cd(id);
            else if (id == P10) match.a.rootReady.put(match.b.id(), now + match.t.cd(id));
            else assertTrue(match.a.trigger(id, now), id.name());
            var first = Cooldown.read(match.a, match.users, now + 1);
            var active = first.getLast();
            assertEquals(id, active.augment());
            assertEquals(847, active.duration(), id.name());
            assertEquals(846, active.ticks(), id.name());
            assertEquals(WAITING, active.state());
            assertEquals(1, Cooldown.read(match.a, match.users, now + 846).getLast().ticks());
            assertEquals(READY, Cooldown.read(match.a, match.users, now + 847).getLast().state());
            assertEquals(first, Cooldown.read(match.a, match.users, now + 1));
        }
        assertEquals(48, count);
    }

    @Test
    void bellShowsShieldAndExplosionInAcquisitionOrderUntilTheirIndividualEndTicks() {
        give(a, S01, G10, P17, S30, S06);
        hit(b, a, 2);
        assertEquals(
                List.of(G10, P17, P17, S30, S06), read().stream().map(Cooldown::augment).toList());
        assertEquals(Cooldown.Part.SHIELD, read().get(1).part());
        assertEquals(Cooldown.Part.BURST, read().get(2).part());
        assertEquals(200, read().get(1).ticks());
        assertEquals(READY, read().get(2).state());
        advance(12);
        hit(b, a, 20);
        assertEquals(188, read().get(1).ticks());
        assertEquals(200, read().get(2).ticks());
        advance(188);
        assertEquals(READY, read().get(1).state());
        assertEquals(12, read().get(2).ticks());
    }

    @Test
    void militiaResetsOnlyOnActualHealthLossAndFirstSnowStaysArmedAfterTakingDamage() {
        give(a, G10, S08, S18, S21);
        advance(59);
        assertEquals(1, timer(G10).ticks());
        advance(41);
        assertEquals(READY, timer(S18).state());
        g.combat.shield(a, a, G13, 10, 100);
        hit(b, a, 1);
        assertEquals(READY, timer(G10).state());
        assertEquals(60, timer(S08).ticks());
        assertEquals(60, timer(S21).ticks());
        hit(b, a, 20);
        assertEquals(60, timer(G10).ticks());
        assertEquals(READY, timer(S18).state());
        assertTrue(swing(a, b));
        assertEquals(100, timer(S18).ticks());
    }

    @Test
    void teleportLockAndRemainingCooldownTakeTheSameMaximumAsActivation() {
        give(a, P29);
        assertEquals(60, timer(P29).duration());
        assertEquals(60, timer(P29).ticks());
        advance(60);
        assertEquals(READY, timer(P29).state());
        assertEquals(OK, g.motion.activate(a, 0));
        assertEquals(440, timer(P29).duration());
        advance(50);
        a.spawn(Vec.ZERO, g.now, true);
        assertEquals(390, timer(P29).ticks());
        assertEquals(440, timer(P29).duration());
        a.newRound(true, true);
        a.spawn(Vec.ZERO, g.now, false);
        assertEquals(60, timer(P29).ticks());
    }

    @Test
    void pearlHasNoCountdownUntilAValidLandingAndSnowUsesNextRefill() {
        give(a, G29, S26);
        assertTrue(g.flights.snow(a));
        assertEquals(80, timer(S26).ticks());
        assertEquals(OK, g.motion.activate(a, 0));
        assertEquals(IN_FLIGHT, timer(G29).state());
        assertEquals(0, timer(G29).ticks());
        advance(10);
        assertEquals(WAITING, timer(G29).state());
        assertEquals(a.remaining(G29, g.now), timer(G29).ticks());
        assertEquals(70, timer(S26).ticks());
        advance(70);
        assertEquals(READY, timer(S26).state());
    }

    @Test
    void perTargetTimersUseTheFirstExpiryAndDoNotDisableOtherPeople() {
        give(a, G28, P10, P24);
        wallX = 2.3;
        pose(b, 2, 0, 0);
        assertTrue(swing(a, b));
        assertEquals(120, timer(P10).ticks());
        assertFalse(timer(P10).otherReady());
        assertEquals(5, timer(P24).ticks());
        a.honeyReady.put(b.id(), 65);
        a.honeyReady.put(c.id(), 24);
        assertEquals(24, timer(G28).ticks());
        assertEquals(
                List.of(new Cooldown.Target("Charlie", 24), new Cooldown.Target("Bravo", 65)),
                timer(G28).targets());
        assertTrue(timer(G28).otherReady());
        advance(24);
        assertEquals(41, timer(G28).ticks());
        assertEquals(READY, timer(P24).state());
        a.spawn(Vec.ZERO, g.now, true);
        assertEquals(41, timer(G28).ticks());
        assertEquals(96, timer(P10).ticks());
        a.newRound(true, true);
        a.spawn(Vec.ZERO, g.now, false);
        assertTrue(read().stream().allMatch(timer -> timer.state() == READY));
    }

    @Test
    void combatAndRoundGatesNeverDisplayInventedSeconds() {
        give(a, P14, P20);
        assertEquals(60, timer(P20).ticks());
        advance(60);
        assertEquals(240, timer(P20).ticks());
        advance(240);
        assertEquals(NEXT_FIGHT, timer(P20).state());
        hit(b, a, 400);
        assertEquals(NEXT_ROUND, timer(P14).state());
        assertEquals(0, timer(P14).ticks());
        a.newRound(true, true);
        a.spawn(Vec.ZERO, g.now, false);
        assertEquals(READY, timer(P14).state());
    }

    @Test
    void zeroCooldownAndLongerHelmetProtectionFollowTheirGameplayGates() {
        give(a, S22, P27);
        t.set(S22, "cd", 0);
        t.set(P27, "cd", 1);
        t.set(P27, "time", 3);
        hit(b, a, 1);
        assertEquals(READY, timer(S22).state());
        assertEquals(60, timer(P27).ticks());
        advance(59);
        assertEquals(1, timer(P27).ticks());
        advance(1);
        assertEquals(READY, timer(P27).state());
    }
}
