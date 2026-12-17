import static moe.vespera.augmentbrawl.CooldownFont.*;

import moe.vespera.augmentbrawl.core.Augment;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.StringJoiner;

import javax.imageio.ImageIO;

/** Half-size bitmap font above the action bar. Only this namespace uses negative space. */
final class CooldownArt {
    private static final int SIDE = SIZE * 2;
    private static final int BELL = Augment.P17.ordinal();
    private static final String[] DIGITS = {
        "111101101101111", "010110010010111", "111001111100111", "111001111001111",
        "101101111001001", "111100111001111", "111100111101111", "111001001001001",
        "111101111101111", "111101111001111", "000000000000101", "000101010101000",
        "101101101101101"
    };

    private CooldownArt() {}

    static void write(Path root) throws IOException {
        Files.createDirectories(root.resolve("textures/font"));
        StringJoiner providers = new StringJoiner(",", "{\"providers\":[", "]}");
        int cells = BELL_BURST + 1;
        int columns = 20;
        while (columns > 1 && cells % columns != 0) columns--;
        providers.add(
                sheet(root, "skills", ICON, columns, cells / columns, SIDE, CooldownArt::icon));
        providers.add(sheet(root, "dial", MASK, FRAMES, 4, SIDE, CooldownArt::mask));
        providers.add(sheet(root, "seconds", SYMBOL, 13, 1, 16, (g, i) -> digit(g, i, false)));
        providers.add(
                sheet(root, "compact", SYMBOL + SMALL, 11, 1, 10, (g, i) -> digit(g, i, true)));
        StringJoiner spaces = new StringJoiner(",", "{\"type\":\"space\",\"advances\":{", "}}");
        for (int i = -SPACE_RANGE; i <= SPACE_RANGE; i++) spaces.add("\"" + space(i) + "\":" + i);
        providers.add(spaces.toString());
        PackArt.write(root.resolve("font/cooldowns.json"), providers.toString());
    }

    private interface Painter {
        void paint(Graphics2D g, int index);
    }

    private static String sheet(
            Path root, String name, int start, int cols, int rows, int width, Painter painter)
            throws IOException {
        int height = HEIGHT * 2;
        var texture = new BufferedImage(width * cols, height * rows, BufferedImage.TYPE_INT_ARGB);
        StringJoiner chars = new StringJoiner(",", "[", "]");
        var base = texture.createGraphics();
        for (int y = 0; y < rows; y++) {
            StringBuilder row = new StringBuilder();
            for (int x = 0; x < cols; x++) {
                int index = y * cols + x;
                row.append((char) (start + index));
                var cell = (Graphics2D) base.create(x * width, y * height, width, height);
                painter.paint(cell, index);
                cell.dispose();
            }
            chars.add("\"" + row + "\"");
        }
        base.dispose();
        ImageIO.write(texture, "png", root.resolve("textures/font/" + name + ".png").toFile());
        return "{\"type\":\"bitmap\",\"file\":\"augmentbrawl:font/"
                + name
                + ".png\",\"height\":"
                + HEIGHT
                + ",\"ascent\":"
                + HEIGHT
                + ",\"chars\":"
                + chars
                + "}";
    }

    private static void icon(Graphics2D g, int id) {
        int card = id == BELL_BURST ? BELL : id;
        var augment = Augment.values()[card];
        int grade = augment.grade.ordinal();
        var colors = PackArt.GRADES[grade];
        g.setColor(new Color(0x08101e));
        g.fillRoundRect(0, 0, SIDE, SIDE, 8, 8);
        g.setColor(new Color(colors[1]));
        g.fillRoundRect(1, 1, 38, 38, 7, 7);
        g.setColor(new Color(colors[4]));
        g.fillRoundRect(3, 3, 34, 34, 4, 4);
        g.drawImage(new PackArt(augment).sprite, 4, 4, null);
        g.setColor(new Color(0x9dffe2));
        g.fillRect(13, 37, 14, 2);
        if (card == BELL) badge(g, id == BELL_BURST);
    }

    private static void badge(Graphics2D g, boolean burst) {
        g.setColor(new Color(0x07131e));
        g.fillRoundRect(0, 0, 12, 12, 4, 4);
        if (burst) {
            g.setColor(new Color(0xff9a36));
            g.fillPolygon(
                    new int[] {0, 4, 6, 8, 12, 9, 10, 6, 2, 3},
                    new int[] {4, 4, 0, 4, 4, 7, 10, 8, 10, 7},
                    10);
        } else {
            g.setColor(new Color(0x62eeff));
            g.fillPolygon(new int[] {1, 11, 11, 6, 1}, new int[] {1, 1, 6, 10, 6}, 5);
            g.setColor(new Color(0x178fc9));
            g.fillRect(6, 3, 3, 4);
        }
    }

    private static void mask(Graphics2D g, int index) {
        int frame = index % FRAMES;
        double sweep = frame * 2 * Math.PI / FRAMES;
        g.setComposite(AlphaComposite.Src);
        for (int y = 0; y < SIDE; y++) {
            for (int x = 0; x < SIDE; x++) {
                double dx = x + .5 - SIZE, dy = y + .5 - SIZE;
                if (Math.min(x, SIDE - 1 - x) + Math.min(y, SIDE - 1 - y) < 3) continue;
                double angle = Math.atan2(dx, -dy);
                if (angle < 0) angle += Math.PI * 2;
                int color = angle < sweep ? 0x42051320 : 0xb7040a1c;
                if (Math.abs(angle - sweep) < .063 && Math.hypot(dx, dy) > 11) color = 0xf490f9ff;
                g.setColor(new Color(color, true));
                g.fillRect(x, y, 1, 1);
            }
        }
        if (index >= FRAMES * 2) badge(g, index >= FRAMES * 3);
        else if (index >= FRAMES) {
            // A mint pip means that another target has no per-target cooldown.
            g.setColor(new Color(0x041c28));
            g.fillOval(29, 29, 11, 11);
            g.setColor(new Color(0x58ffbd));
            g.fillOval(31, 31, 7, 7);
        }
    }

    private static void digit(Graphics2D g, int id, boolean small) {
        int w = small ? 2 : 4, h = small ? 3 : 4;
        int top = 12;
        // All glyphs touch their last column. Minecraft derives advance from the rightmost pixel.
        for (int stroke : new int[] {2, 0}) {
            g.setColor(new Color(stroke > 0 ? 0x020817 : 0xfffff3));
            if (!small && id == FLIGHT) {
                for (int x : new int[] {2, 7, 11})
                    g.fillRect(x - stroke, 19 - stroke, 3 + stroke * 2, 4 + stroke * 2);
                continue;
            }
            for (int i = 0; i < 15; i++) {
                if (small && id == POINT ? i < 13 : DIGITS[id].charAt(i) != '1') continue;
                g.fillRect(
                        2 + i % 3 * w - stroke,
                        top + i / 3 * h - stroke,
                        w + 2 * stroke,
                        h + 2 * stroke);
            }
        }
    }
}
