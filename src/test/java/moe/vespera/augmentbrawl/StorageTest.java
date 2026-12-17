package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.core.Option.*;

import static org.junit.jupiter.api.Assertions.*;

import moe.vespera.augmentbrawl.core.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

class StorageTest {
    @TempDir Path temp;

    @Test
    void configValidationAndPresetRoundTrip() throws Exception {
        Settings s = new Settings(temp);
        s.reload();
        s.reload();
        assertEquals(35, s.rules().get(SILVER));
        assertEquals(99, Augment.values().length);
        s.odds(0, 0, 100);
        s.save("custom-1");
        s.load("fast");
        assertEquals(3, s.rules().get(ROUNDS));
        assertTrue(s.presets().contains("custom-1"));
        s.load("custom-1");
        assertEquals(100, s.rules().get(PRISM));
        assertThrows(IllegalArgumentException.class, () -> s.save("../x"));
        assertThrows(IllegalArgumentException.class, () -> s.odds(20, 10, 60));
        assertEquals(100, s.rules().get(PRISM));
        Files.writeString(temp.resolve("augments.yml"), "G19:\n  time: -1\n");
        assertThrows(IllegalArgumentException.class, s::reload);
        assertEquals(100, s.rules().get(PRISM));
        Files.writeString(temp.resolve("augments.yml"), "G19:\n  enabled: false\n");
        s.reload();
        assertFalse(s.tuning().enabled(Augment.G19));
    }

    @Test
    void newCardsAreAddedOnceWithoutChangingOverridesAndInvalidInputIsNeverWritten()
            throws Exception {
        var s = new Settings(temp);
        var cards = temp.resolve("augments.yml");
        String old = "# 증강 난투전 · 90종 수치\n\nG17:\n  enabled: false\n  damage: 31\nP31:\n  cd: 0.5\n";
        String invalid = old + "G31:\n  arrows: 2.5\n";
        Files.writeString(cards, invalid);
        assertThrows(IllegalArgumentException.class, s::reload);
        assertEquals(invalid, Files.readString(cards));
        Files.writeString(cards, old);
        s.reload();
        String updated = Files.readString(cards);
        assertTrue(updated.contains("99종 수치"));
        for (var key :
                java.util.List.of(
                        "G31:", "G32:", "P31:", "P32:", "G33:", "G34:", "P33:", "P34:", "P35:"))
            assertTrue(updated.contains(key));
        assertFalse(s.tuning().enabled(Augment.G17));
        assertEquals(31, s.tuning().v(Augment.G17, "damage"));
        assertEquals(10, s.tuning().cd(Augment.P31));
        assertEquals(45, s.tuning().v(Augment.P31, "ratio"));
        s.reload();
        assertEquals(updated, Files.readString(cards));
    }

    @Test
    void reachSpeedUpgradePreservesCustomValuesAndOnlySavesValidatedSettings() throws Exception {
        var settings = new Settings(temp);
        var file = temp.resolve("augments.yml");
        String old =
                """
                # custom range
                G05:
                  enabled: false
                  reach: 0.7
                P05:
                  reach: 1.25
                  bonus: 16
                  distance: 3.25
                  attackPenalty: 12.5
                """;
        String invalid = old.replace("attackPenalty: 12.5", "attackPenalty: 100");
        Files.writeString(file, invalid);
        assertThrows(IllegalArgumentException.class, settings::reload);
        assertEquals(invalid, Files.readString(file));
        Files.writeString(file, old);
        settings.reload();
        var tuning = settings.tuning();
        assertFalse(tuning.enabled(Augment.G05));
        assertEquals(.7, tuning.v(Augment.G05, "reach"));
        assertEquals(10, tuning.v(Augment.G05, "attackPenalty"));
        assertEquals(1.25, tuning.v(Augment.P05, "reach"));
        assertEquals(3.25, tuning.v(Augment.P05, "distance"));
        assertEquals(16, tuning.v(Augment.P05, "bonus"));
        assertEquals(12.5, tuning.v(Augment.P05, "attackPenalty"));
        String updated = Files.readString(file);
        assertTrue(updated.contains("attackPenalty: 10.0"));
        assertTrue(updated.contains("# custom range"));
        settings.reload();
        assertEquals(updated, Files.readString(file));
    }

    @Test
    void legacyValuesMigrateAfterValidationAndBackUpTheExactOriginalOnlyOnce() throws Exception {
        var settings = new Settings(temp);
        var file = temp.resolve("augments.yml");
        var backup = temp.resolve("augments-before-2.0.yml");
        String old =
                """
                # 증강 난투전 · 94종 수치

                S06:
                  resist: 30
                S14:
                  enabled: false
                  speed: 15
                  cd: 12
                S15:
                  height: 1
                  damage: 4
                P10:
                  range: 1
                  damage: 13
                P11:
                  range: 19
                """;
        String invalid = old + "P34:\n  scale: 0\n";
        Files.writeString(file, invalid);
        assertThrows(IllegalArgumentException.class, settings::reload);
        assertEquals(invalid, Files.readString(file));
        assertFalse(Files.exists(backup));
        Files.writeString(file, old);
        settings.reload();
        assertEquals(old, Files.readString(backup));
        String first = Files.readString(file);
        var t = settings.tuning();
        assertFalse(t.enabled(Augment.S14));
        assertEquals(20, t.v(Augment.S06, "resist"));
        assertEquals(70, t.v(Augment.S06, "brace"));
        assertEquals(12, t.v(Augment.S14, "cd"));
        assertEquals(3, t.v(Augment.S14, "boost"));
        assertEquals(13, t.v(Augment.P10, "damage"));
        assertEquals(19, t.v(Augment.P11, "range"));
        assertEquals(4, t.ticks(Augment.P11, "delay"));
        assertEquals(75, t.v(Augment.P34, "scale"));
        settings.reload();
        assertEquals(first, Files.readString(file));
        Files.writeString(file, old.replace("resist: 30", "resist: 41"));
        settings.reload();
        assertEquals(41, settings.tuning().v(Augment.S06, "resist"));
        assertEquals(old, Files.readString(backup));
    }

    @Test
    void wallSprintConfigMigratesOnceAndOnlyAfterValidation() throws Exception {
        var s = new Settings(temp);
        var cards = temp.resolve("augments.yml");
        String old =
                """
                # 골드  모퉁이 달리기 · 기본 행동
                G10:
                  enabled: false
                  sprint: 3
                  speed: 37
                  time: 2
                  cd: 5
                P11:
                  range: 20
                """;
        String invalid = old + "G19:\n  time: -1\n";
        Files.writeString(cards, invalid);
        assertThrows(IllegalArgumentException.class, s::reload);
        assertEquals(invalid, Files.readString(cards));
        Files.writeString(cards, old);
        s.reload();
        assertFalse(s.tuning().enabled(Augment.G10));
        assertEquals(37, s.tuning().v(Augment.G10, "speed"));
        assertEquals(3, s.tuning().v(Augment.G10, "wait"));
        assertEquals(20, s.tuning().v(Augment.P11, "range"));
        String updated = Files.readString(cards);
        assertTrue(updated.contains("민병대"));
        assertFalse(
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(cards.toFile())
                        .contains("G10.sprint"));
        assertTrue(updated.contains("wait:"));
        s.reload();
        assertEquals(updated, Files.readString(cards));
        Files.writeString(cards, "G10:\n  cd: 5\n  wait: 4\n");
        s.reload();
        assertEquals(4, s.tuning().v(Augment.G10, "wait"));
    }

    @Test
    void summariesRebuildWithoutCountingPractice() throws Exception {
        var one = new java.util.UUID(1, 1);
        var two = new java.util.UUID(1, 2);
        var seats = java.util.List.of(new Game.Seat(one, "A", 1), new Game.Seat(two, "B", 2));
        for (int i = 0; i < 3; i++) {
            var rules = new Rules().set(FIRST_PICKS, 1).set(SILVER, 0).set(GOLD, 0).set(PRISM, 100);
            var game = new Game(rules, new Tuning(), seats, new Arena() {}, 3, i == 2);
            while (!game.fighting()) game.tick();
            game.leave(two);
            game.tick();
            try (var reports = new Reports(temp, java.util.logging.Logger.getAnonymousLogger())) {
                reports.record(game, java.util.List.of(java.util.Map.of("tick", 100, "damage", 6)));
            }
        }
        var root =
                com.google.gson.JsonParser.parseString(
                                Files.readString(temp.resolve("summary.json")))
                        .getAsJsonObject();
        assertEquals(2, root.get("games").getAsInt());
        assertEquals(4, root.get("participants").getAsInt());
        assertEquals(99, root.getAsJsonObject("cards").size());
        try (var files = Files.list(temp.resolve("combat"))) {
            assertEquals(2, files.count());
        }
        try (var files = Files.list(temp.resolve("matches"))) {
            assertEquals(2, files.count());
        }
    }
}
