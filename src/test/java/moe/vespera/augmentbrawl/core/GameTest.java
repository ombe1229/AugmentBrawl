package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Game.Phase.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.*;

class GameTest {
    final Rules rules =
            new Rules()
                    .set(Option.COUNTDOWN, 1)
                    .set(ROUNDS, 1)
                    .set(ROUND_SECONDS, 10)
                    .set(FIRST_PICKS, 1);
    final Tuning tuning = new Tuning();
    final Arena arena = new Arena() {};
    Game game;

    List<Game.Seat> seats(int n, int teams) {
        var seats = new ArrayList<Game.Seat>();
        for (int i = 0; i < n; i++)
            seats.add(new Game.Seat(new UUID(1, i), "P" + i, i % teams + 1));
        return seats;
    }

    void until(Game.Phase phase) {
        int end = game.now() + 30000;
        while (game.phase() != phase && game.now() < end) game.tick();
        assertEquals(phase, game.phase());
    }

    Fighter player(int i) {
        return game.player(new UUID(1, i));
    }

    void eliminate(Fighter a, Fighter b) {
        game.battle().combat.effect(a, b, P08, 999, game.battle().path(), false, a.pos());
    }

    @Test
    void sixteenPlayersCompleteSevenRoundsWithTimeoutAndReroll() {
        for (int teamCount : new int[] {2, 4, 16}) {
            game = new Game(new Rules(), tuning, seats(16, teamCount), arena, 53, false);
            for (int r = 1; r <= 7; r++) {
                for (int slot = 1; slot <= (r == 1 ? 2 : 1); slot++) {
                    until(PICK);
                    assertEquals(slot, game.slot());
                    assertEquals(r, game.round());
                    for (Fighter f : game.players()) {
                        var d = game.draft(f.id());
                        assertEquals(game.grade(), d.grade);
                        assertTrue(d.roll(1));
                        if (f != player(0)) assertTrue(d.pick(1));
                    }
                    int wait = game.remaining();
                    for (int i = 0; i < wait; i++) game.tick();
                }
                assertEquals(FIGHT, game.phase());
                assertEquals(1800, game.remaining());
                for (Fighter f : game.players()) {
                    assertEquals(r + 1, f.loadout.size());
                    assertTrue(f.alive());
                    assertTrue(f.loadout.list().stream().filter(Augment::active).count() <= 2);
                }
                until(ROUND_END);
            }
            until(OVERTIME);
            assertEquals(16, game.players().size());
            game.close();
            assertNull(game.battle());
        }
    }

    @Test
    void rankedTieAndSimultaneousDeaths() {
        for (Augment a : Augment.values()) tuning.enable(a, a == S01);
        rules.set(SILVER, 100).set(GOLD, 0).set(PRISM, 0);
        game = new Game(rules, tuning, seats(3, 3), arena, 352, false);
        until(FIGHT);
        var one = player(0);
        var two = player(1);
        var three = player(2);
        assertFalse(game.grant(one.id(), P04));
        eliminate(one, three);
        for (int i = 0; i < 120; i++) game.tick();
        eliminate(two, three);
        until(OVERTIME);
        assertEquals(3, one.score());
        assertEquals(3, two.score());
        assertFalse(three.playing());
        assertTrue(one.alive());
        assertTrue(two.alive());
        var before = game.battle();
        eliminate(two, one);
        eliminate(one, two);
        game.tick();
        assertNotSame(before, game.battle());
        assertTrue(one.alive() && two.alive());
        assertEquals(0, one.deaths());
        eliminate(two, one);
        game.tick();
        assertEquals(RESULT, game.phase());
        assertEquals(Set.of(2), game.winners());
        until(CLOSED);
    }

    @Test
    void phoenixFreshOnceIntoOvertimeAndNotOncePerRematch() {
        for (Augment a : Augment.values()) tuning.enable(a, a == P14);
        rules.set(SILVER, 0).set(GOLD, 0).set(PRISM, 100);
        game = new Game(rules, tuning, seats(2, 2), arena, 14, false);
        until(FIGHT);
        var one = player(0);
        var two = player(1);
        eliminate(one, two);
        assertTrue(two.phoenix);
        until(OVERTIME);
        assertFalse(two.phoenix);
        eliminate(one, two);
        eliminate(two, one);
        assertTrue(one.phoenix && two.phoenix);
        for (int i = 0; i < 20; i++) game.tick();
        eliminate(one, two);
        eliminate(two, one);
        game.tick();
        assertTrue(one.phoenix && two.phoenix);
        assertTrue(one.alive() && two.alive());
        eliminate(one, two);
        game.tick();
        assertEquals(Set.of(1), game.winners());
    }

    @Test
    void snapshotProtectsMatchAndQuitClearsPendingDraft() {
        game = new Game(rules, tuning, seats(2, 2), arena, 0, true);
        rules.set(HEALTH, 222);
        tuning.enable(P21, false);
        assertEquals(100, player(0).maxHealth());
        assertTrue(game.tuning().enabled(P21));
        assertTrue(game.grant(player(0).id(), S30));
        until(PICK);
        assertFalse(game.grant(player(0).id(), P29));
        game.leave(player(1).id());
        game.tick();
        assertEquals(RESULT, game.phase());
        assertEquals(Set.of(1), game.winners());
    }

    @Test
    void closingDropsOutstandingEffects() {
        game = new Game(rules, tuning, seats(2, 2), arena, 55, true);
        until(FIGHT);
        var b = game.battle();
        var f = player(0);
        b.flights.bow(f, 1);
        b.after(1, () -> fail("orphan task"));
        game.close();
        b.tick();
        assertEquals(0, b.flights.size());
    }
}
