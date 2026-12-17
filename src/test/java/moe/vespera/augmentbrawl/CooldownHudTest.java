package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.CooldownFont.*;
import static moe.vespera.augmentbrawl.core.Augment.*;
import static moe.vespera.augmentbrawl.core.Cooldown.Part.*;
import static moe.vespera.augmentbrawl.core.Cooldown.State.*;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;

import moe.vespera.augmentbrawl.core.Augment;
import moe.vespera.augmentbrawl.core.Cooldown;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import org.junit.jupiter.api.Test;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipInputStream;

import javax.imageio.ImageIO;

class CooldownHudTest {
    static Cooldown timed(Augment a, int ticks, int total) {
        return new Cooldown(a, MAIN, ticks > 0 ? WAITING : READY, ticks, total, List.of(), false);
    }

    static String icon(Cooldown timer) {
        StringBuilder text = new StringBuilder();
        CooldownHud.icon(text, timer);
        return text.toString();
    }

    static int width(String text) {
        int result = 0;
        for (int i = 0; i < text.length(); i++) {
            int c = text.charAt(i);
            if (c >= SPACE - SPACE_RANGE && c <= SPACE + SPACE_RANGE) result += c - SPACE;
            else if (c >= SYMBOL + SMALL && c <= SYMBOL + SMALL + POINT) result += 6;
            else if (c >= SYMBOL && c <= SYMBOL + PAUSE) result += 9;
            else if (c >= ICON && c <= ICON + BELL_BURST || c >= MASK && c < MASK + 4 * FRAMES)
                result += ADVANCE;
            else fail("Unknown code point " + c);
        }
        return result;
    }

    @Test
    void countdownUsesGameTicksAndNeverShowsZeroOrChangesSlots() {
        assertEquals("0.3", CooldownHud.seconds(P24, 5));
        assertEquals("1.5", CooldownHud.seconds(G32, 30));
        assertEquals("1.1", CooldownHud.seconds(G32, 21));
        assertEquals("1", CooldownHud.seconds(G32, 20));
        assertEquals("0.4", CooldownHud.seconds(P31, 7));
        assertEquals("0.1", CooldownHud.seconds(P31, 1));
        assertEquals("1", CooldownHud.seconds(P08, 1));
        assertEquals("1", CooldownHud.seconds(P08, 20));
        assertEquals("2", CooldownHud.seconds(P08, 21));
        for (int i = 12000; i >= 0; i--) {
            String glyphs = icon(timed(P08, i, 12000));
            assertEquals(ICON + P08.ordinal(), glyphs.charAt(0));
            assertEquals(ADVANCE, width(glyphs));
            if (i == 0) assertEquals(1, glyphs.length());
            else assertEquals(MASK + (12000 - i) * FRAMES / 12000, glyphs.charAt(2));
        }
        for (var skill : List.of(P24, P31, G32))
            for (int i = 1; i <= 40; i++) assertEquals(ADVANCE, width(icon(timed(skill, i, 40))));
    }

    @Test
    void specialStatesHaveMarkersInsteadOfFakeTimesAndBellHasTwoDistinctIcons() {
        for (var state : List.of(IN_FLIGHT, NEXT_FIGHT, NEXT_ROUND)) {
            var text = icon(new Cooldown(P14, MAIN, state, 0, 0, List.of(), false));
            assertEquals(ADVANCE, width(text));
            assertTrue(text.charAt(4) >= SYMBOL + FLIGHT && text.charAt(4) <= SYMBOL + PAUSE);
        }
        String shield = icon(new Cooldown(P17, SHIELD, WAITING, 51, 200, List.of(), false));
        String burst = icon(new Cooldown(P17, BURST, WAITING, 51, 200, List.of(), false));
        assertEquals(ICON + P17.ordinal(), shield.charAt(0));
        assertEquals(ICON + BELL_BURST, burst.charAt(0));
        assertEquals(FRAMES, burst.charAt(2) - shield.charAt(2));
    }

    @Test
    void alternatePagesKeepTheirOwnPositionsAndHealthStyle() {
        var health = Ui.txt("♥".repeat(10) + " 100/100  ❄2", Ui.MINT);
        var timers = new ArrayList<Cooldown>();
        assertSame(health, CooldownHud.overlay(health, timers, 0));
        for (var id : Augment.values()) {
            timers.add(timed(id, 199, 300));
            for (int i = 0; i < timers.size(); i += 10) {
                var line = CooldownHud.overlay(health, timers, 60 * (i / 10));
                var layer = (TextComponent) line.children().getFirst();
                assertEquals(KEY, layer.font().asString());
                assertEquals(ShadowColor.none(), layer.shadowColor());
                assertEquals(0, width(layer.content()));
                var codes =
                        layer.content()
                                .chars()
                                .filter(c -> c >= ICON && c <= ICON + BELL_BURST)
                                .toArray();
                assertEquals(Math.min(10, timers.size() - i), codes.length);
                for (int j = 0; j < codes.length; j++) assertEquals(ICON + i + j, codes[j]);
                Component hp = line.children().getLast();
                assertNull(hp.font());
                var plain = PlainTextComponentSerializer.plainText();
                assertTrue(plain.serialize(hp).startsWith(plain.serialize(health)));
            }
        }
    }

    @Test
    void targetDetailsPreserveIndividualSecondsAndReadiness() {
        var timer =
                new Cooldown(
                        G28,
                        TARGET,
                        WAITING,
                        19,
                        100,
                        List.of(new Cooldown.Target("One", 19), new Cooldown.Target("Two", 41)),
                        true);
        var t = PlainTextComponentSerializer.plainText();
        var lines = CooldownHud.details(G28, List.of(timer)).stream().map(t::serialize).toList();
        assertEquals(4, lines.size());
        assertTrue(lines.getFirst().contains("1초 남음"));
        assertTrue(lines.get(1).contains("다른 대상"));
        assertTrue(lines.get(2).contains("One  1초"));
        assertTrue(lines.get(3).contains("Two  3초"));
        assertTrue(CooldownHud.details(P10, List.of(timer)).isEmpty());
        assertTrue(icon(timer).charAt(2) >= MASK + FRAMES);
    }

    @Test
    void packagedBitmapMetricsAndUnicodeRangesMatchTheSender() throws Exception {
        var files = new HashMap<String, byte[]>();
        try (var zip =
                new ZipInputStream(
                        Objects.requireNonNull(
                                getClass().getResourceAsStream("/brawl-icons.zip")))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                String path = entry.getName();
                assertFalse(path.startsWith("assets/minecraft/"));
                files.put(path, zip.readAllBytes());
            }
        }
        String prefix = "assets/augmentbrawl/";
        var font =
                JsonParser.parseString(
                                new String(
                                        files.get(prefix + "font/cooldowns.json"),
                                        StandardCharsets.UTF_8))
                        .getAsJsonObject();
        Set<Character> seen = new HashSet<>();
        for (var item : font.getAsJsonArray("providers")) {
            var p = item.getAsJsonObject();
            if ("space".equals(p.get("type").getAsString())) {
                for (var entry : p.getAsJsonObject("advances").entrySet()) {
                    assertTrue(seen.add(entry.getKey().charAt(0)));
                    assertEquals(width(entry.getKey()), entry.getValue().getAsInt());
                }
                continue;
            }
            int height = p.get("height").getAsInt();
            assertEquals(HEIGHT, height);
            assertEquals(HEIGHT, p.get("ascent").getAsInt());
            var data = files.get(prefix + "textures/" + p.get("file").getAsString().split(":")[1]);
            var image = ImageIO.read(new ByteArrayInputStream(data));
            var rows = p.getAsJsonArray("chars");
            int h = image.getHeight() / rows.size();
            int w = image.getWidth() / rows.get(0).getAsString().length();
            for (int y = 0; y < rows.size(); y++) {
                var row = rows.get(y).getAsString();
                for (int x = 0; x < row.length(); x++) {
                    char c = row.charAt(x);
                    assertTrue(seen.add(c));
                    int right = 0;
                    for (int i = 0; i < w; i++)
                        for (int j = 0; j < h; j++) {
                            if ((image.getRGB(x * w + i, y * h + j) >>> 24) == 0) continue;
                            right = Math.max(right, i + 1);
                            assertTrue(j < 2 * SIZE, "Overlaps the health line");
                        }
                    assertEquals(
                            width(String.valueOf(c)), 1 + Math.round(right * (float) height / h));
                }
            }
        }
        assertEquals(100 + FRAMES * 4 + 13 + 11 + 2 * SPACE_RANGE + 1, seen.size());
        assertEquals(99, BELL_BURST);
        for (Augment a : Augment.values()) {
            String id = a.name().toLowerCase(Locale.ROOT);
            assertTrue(files.containsKey(prefix + "items/" + id + ".json"));
            assertTrue(files.containsKey(prefix + "textures/item/" + id + ".png"));
            assertTrue(seen.contains((char) (ICON + a.ordinal())));
        }
    }
}
