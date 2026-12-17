import moe.vespera.augmentbrawl.core.Augment;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import javax.imageio.ImageIO;

/** Original 32px card sprites. Coordinates in the 21px inner field are shared by all glyphs. */
public final class PackArt {
    static final int WHITE = 0xfff9db,
            DARK = 0x142137,
            INK = 0x0a1020,
            RED = 0xff5b6e,
            FIRE = 0xff913d,
            SUN = 0xffd456,
            AQUA = 0x57ebef,
            ICE = 0xa7f6ff,
            BLUE = 0x4688fc,
            LEAF = 0x5bdd92,
            GREEN = 0x19ae84,
            LILAC = 0xda9cff,
            PURPLE = 0x9b67ff,
            PINK = 0xff72c2,
            METAL = 0xb6c5df,
            WOOD = 0xb76340;
    static final int[][] GRADES = {
        {0xf4fcff, 0x99c3e5, 0x416c99, 0x203c5c, 0x15263a},
        {0xfffcd5, 0xffc456, 0xce6828, 0x604026, 0x392233},
        {0xffedff, 0xe4a2ff, 0x8c5eeb, 0x4c3180, 0x261d49}
    };
    final BufferedImage sprite = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
    final Graphics2D g = sprite.createGraphics();
    final int tier, n;

    PackArt(Augment card) {
        this.tier = card.grade.ordinal();
        this.n = Integer.parseInt(card.name().substring(1));
        int[] c = GRADES[tier];
        box(INK, 5, 0, 22, 31);
        box(INK, 2, 3, 28, 25);
        box(INK, 3, 2, 26, 27);
        box(c[2], 5, 1, 22, 28);
        box(c[2], 3, 3, 26, 24);
        box(c[1], 4, 3, 24, 23);
        box(c[1], 5, 2, 22, 24);
        box(c[0], 6, 2, 15, 1);
        box(c[0], 4, 4, 1, 9);
        box(c[4], 5, 4, 22, 22);
        box(c[4], 6, 3, 20, 24);
        for (int y = 0; y < 20; y++) {
            int width = 10 - Math.abs(y - 10) / 3;
            int left = 16 - width;
            box(c[3], left, y + 5, width * 2, 1);
        }
        line(c[2], 1, 6, 20, 6, 23, 9, 26);
        line(c[2], 1, 25, 8, 25, 6, 22, 4);
        for (int i = 0; i <= tier; i++) {
            int x = 15 - tier * 4 + i * 8;
            diamond(INK, x, 28, 3);
            diamond(c[1], x, 28, 2);
            box(c[0], x - 1, 27, 2, 1);
        }
        g.translate(5, 4);
        switch (tier) {
            case 0 -> silver();
            case 1 -> gold();
            case 2 -> prism();
            default -> throw new IllegalArgumentException();
        }
        g.dispose();
    }

    void color(int c) {
        g.setColor(new Color(c));
    }

    void box(int c, int x, int y, int w, int h) {
        color(c);
        g.fillRect(x, y, w, h);
    }

    void disc(int c, int x, int y, int r) {
        color(c);
        g.fillOval(x - r, y - r, 2 * r + 1, 2 * r + 1);
    }

    void diamond(int c, int x, int y, int r) {
        poly(c, x, y - r, x + r + 1, y, x, y + r + 1, x - r, y);
    }

    void poly(int c, int... coords) {
        Polygon p = new Polygon();
        for (int i = 0; i < coords.length; i += 2) p.addPoint(coords[i], coords[i + 1]);
        color(c);
        g.fillPolygon(p);
    }

    void line(int c, int width, int... coords) {
        color(c);
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_BEVEL));
        for (int i = 2; i < coords.length; i += 2)
            g.drawLine(coords[i - 2], coords[i - 1], coords[i], coords[i + 1]);
    }

    void ring(int c, int x, int y, int r) {
        disc(c, x, y, r);
        disc(DARK, x, y, r - 2);
    }

    void shine(int x, int y) {
        box(WHITE, x - 2, y, 5, 1);
        box(WHITE, x, y - 2, 1, 5);
    }

    void plus(int x, int y, int c) {
        box(c, x - 4, y - 1, 9, 3);
        box(c, x - 1, y - 4, 3, 9);
    }

    void heart(int c) {
        poly(INK, 1, 6, 5, 2, 10, 5, 14, 2, 20, 6, 20, 11, 10, 21, 1, 11);
        poly(c, 2, 6, 5, 3, 10, 6, 14, 3, 19, 6, 19, 10, 10, 19, 2, 10);
        poly(WHITE, 3, 7, 5, 5, 8, 6, 5, 7, 4, 10);
        line(WHITE, 1, 13, 14, 16, 11);
    }

    void shield(int c) {
        poly(INK, 1, 4, 10, 0, 20, 4, 19, 14, 10, 21, 2, 14);
        poly(c, 2, 5, 10, 1, 19, 5, 18, 13, 10, 20, 3, 13);
        poly(DARK, 5, 6, 10, 4, 16, 6, 15, 12, 10, 16, 6, 12);
        line(WHITE, 1, 3, 5, 9, 2);
    }

    void sword(int c) {
        line(WOOD, 3, 3, 18, 8, 13);
        line(SUN, 3, 3, 10, 10, 17);
        poly(c, 6, 12, 15, 2, 20, 1, 19, 7, 9, 15);
        line(WHITE, 2, 8, 11, 16, 3, 18, 3);
        box(SUN, 1, 17, 3, 3);
    }

    void bolt(int c) {
        poly(c, 12, 1, 19, 1, 12, 8, 19, 8, 5, 21, 8, 12, 2, 12);
        line(WHITE, 1, 12, 2, 5, 10, 10, 10);
    }

    void boot(int c) {
        poly(INK, 4, 1, 12, 1, 13, 10, 19, 13, 20, 19, 3, 19);
        poly(c, 5, 2, 11, 2, 12, 11, 18, 14, 18, 17, 4, 17);
        box(WHITE, 4, 2, 9, 3);
        box(WHITE, 4, 16, 15, 2);
        box(DARK, 8, 8, 5, 2);
    }

    void feather(int c) {
        poly(c, 4, 15, 5, 8, 12, 2, 20, 1, 18, 9, 14, 10, 16, 11, 11, 15);
        line(WHITE, 2, 2, 19, 16, 5);
        line(DARK, 1, 6, 10, 9, 10);
    }

    void snow(int c) {
        for (int i = 0; i < 3; i++) {
            double theta = i * Math.PI / 3;
            int x = (int) Math.round(8 * Math.cos(theta)),
                    y = (int) Math.round(8 * Math.sin(theta));
            line(c, 2, 10 - x, 10 - y, 10 + x, 10 + y);
            diamond(c, 10 + x, 10 + y, 2);
            diamond(c, 10 - x, 10 - y, 2);
        }
        diamond(WHITE, 10, 10, 3);
    }

    void star(int c) {
        poly(c, 10, 0, 14, 6, 21, 8, 15, 13, 17, 20, 10, 16, 3, 20, 5, 13, 0, 8, 7, 7);
        diamond(WHITE, 10, 10, 3);
    }

    void arrow(int c) {
        line(WHITE, 2, 3, 18, 16, 5);
        line(c, 3, 3, 14, 3, 18, 7, 18);
        poly(c, 10, 3, 20, 1, 18, 11, 15, 6);
    }

    void target(int c) {
        ring(c, 10, 10, 8);
        ring(WHITE, 10, 10, 5);
        disc(c, 10, 10, 2);
    }

    void bell(int c) {
        box(WHITE, 9, 1, 3, 3);
        disc(FIRE, 10, 16, 3);
        disc(c, 10, 9, 6);
        box(c, 4, 9, 13, 5);
        box(c, 2, 13, 17, 3);
        box(WHITE, 6, 7, 2, 5);
        box(WHITE, 3, 13, 15, 1);
        box(WOOD, 3, 16, 15, 1);
    }

    void drop(int c) {
        poly(c, 10, 0, 18, 12, 17, 17, 13, 20, 6, 20, 2, 15, 3, 11);
        line(WHITE, 2, 6, 11, 5, 14, 7, 16);
    }

    void steps(int c, int count) {
        for (int i = 0; i < count; i++) {
            int y = 18 - i * 6;
            box(c, 2 + i * 2, y - 2, 9, 3);
            box(WHITE, 2 + i * 2, y - 2, 9, 1);
        }
        line(LEAF, 2, 15, 14, 18, 9, 18, 3);
        poly(LEAF, 14, 6, 18, 0, 21, 6);
    }

    void gust(int c) {
        line(c, 3, 1, 7, 14, 7, 17, 4, 15, 2, 13, 2);
        line(WHITE, 2, 4, 11, 19, 11);
        line(c, 2, 2, 15, 12, 15, 14, 17, 12, 19);
    }

    void bow(int c) {
        line(c, 3, 1, 7, 7, 3, 13, 3, 18, 8, 18, 14, 14, 19);
        line(METAL, 1, 1, 7, 14, 19);
        arrow(WHITE);
    }

    void silver() {
        switch (n) {
            case 1 -> {
                shield(METAL);
                plus(10, 9, LEAF);
            }
            case 2 -> {
                poly(METAL, 1, 6, 12, 2, 19, 5, 20, 13, 12, 19, 5, 17);
                line(WHITE, 2, 3, 7, 11, 4, 17, 6);
                line(DARK, 1, 13, 4, 12, 11, 17, 15);
                box(INK, 4, 12, 6, 2);
            }
            case 3 -> {
                sword(SUN);
                line(AQUA, 2, 2, 6, 7, 6);
                line(AQUA, 2, 5, 2, 10, 2);
            }
            case 4 -> {
                boot(ICE);
                line(AQUA, 1, 0, 9, 5, 9);
                shine(16, 5);
            }
            case 5 -> {
                diamond(AQUA, 10, 10, 9);
                diamond(BLUE, 10, 10, 5);
                shine(10, 10);
                shine(18, 3);
            }
            case 6 -> {
                boot(WOOD);
                box(METAL, 2, 15, 18, 4);
                box(WHITE, 3, 16, 12, 1);
            }
            case 7 -> {
                shield(ICE);
                feather(METAL);
            }
            case 8 -> {
                gust(AQUA);
                plus(6, 6, LEAF);
            }
            case 9 -> {
                poly(WHITE, 2, 3, 17, 3, 16, 8, 10, 10, 6, 18, 3, 12);
                disc(RED, 13, 16, 3);
            }
            case 10 -> steps(WHITE, 1);
            case 11 -> {
                boot(LEAF);
                line(SUN, 2, 1, 14, 5, 14);
                line(SUN, 2, 0, 10, 7, 10);
                line(SUN, 1, 1, 7, 3, 7);
            }
            case 12 -> {
                target(AQUA);
                line(WHITE, 1, 10, 0, 10, 5);
                line(WHITE, 1, 15, 10, 20, 10);
            }
            case 13 -> {
                drop(BLUE);
                plus(12, 13, AQUA);
            }
            case 14 -> {
                box(METAL, 1, 15, 8, 5);
                box(ICE, 9, 10, 11, 10);
                line(SUN, 2, 3, 11, 5, 6, 11, 3);
                poly(SUN, 8, 0, 16, 2, 11, 8);
            }
            case 15 -> {
                sword(ICE);
                line(RED, 3, 2, 8, 2, 3, 7, 3);
            }
            case 16 -> {
                boot(METAL);
                line(FIRE, 2, 0, 15, 2, 12);
                line(FIRE, 2, 15, 19, 19, 18);
                line(SUN, 2, 4, 19, 11, 19);
            }
            case 17 -> {
                line(FIRE, 5, 3, 9, 9, 3);
                line(AQUA, 5, 11, 17, 17, 11);
                line(WHITE, 2, 3, 11, 9, 5);
                line(WHITE, 2, 11, 15, 16, 10);
            }
            case 18 -> snow(AQUA);
            case 19 -> {
                disc(FIRE, 10, 11, 8);
                line(SUN, 3, 5, 9, 7, 11);
                line(SUN, 3, 9, 6, 12, 9);
                plus(14, 14, WHITE);
            }
            case 20 -> {
                bell(SUN);
                box(AQUA, 8, 5, 6, 2);
                box(AQUA, 11, 6, 3, 7);
                box(AQUA, 8, 8, 5, 1);
                box(AQUA, 8, 11, 5, 2);
            }
            case 21 -> {
                disc(PINK, 10, 12, 7);
                box(PINK, 1, 9, 18, 6);
                box(DARK, 4, 10, 2, 2);
                box(DARK, 9, 6, 6, 2);
                disc(SUN, 12, 3, 3);
                shine(13, 2);
            }
            case 22 -> {
                line(WHITE, 4, 5, 11, 2, 3);
                line(WHITE, 4, 12, 10, 16, 2);
                disc(WHITE, 9, 13, 6);
                box(DARK, 6, 12, 2, 2);
                box(DARK, 12, 12, 2, 2);
                box(PINK, 9, 15, 2, 2);
            }
            case 23 -> {
                disc(WHITE, 10, 11, 7);
                poly(WOOD, 1, 10, 20, 10, 16, 18, 5, 18);
                line(SUN, 2, 2, 11, 18, 11);
                line(METAL, 2, 15, 8, 19, 3);
            }
            case 24 -> {
                disc(WOOD, 10, 10, 9);
                line(FIRE, 3, 5, 13, 5, 7, 9, 4, 10, 15, 14, 17, 16, 10);
                shine(5, 5);
            }
            case 25 -> {
                ring(SUN, 10, 5, 4);
                box(FIRE, 5, 6, 11, 12);
                box(SUN, 3, 5, 15, 3);
                box(SUN, 3, 17, 15, 2);
                box(WHITE, 7, 9, 7, 6);
                shine(17, 3);
            }
            case 26 -> {
                poly(BLUE, 1, 9, 18, 9, 20, 16, 15, 20, 5, 20, 1, 16);
                disc(ICE, 5, 7, 4);
                disc(WHITE, 12, 5, 4);
                disc(ICE, 16, 9, 3);
                box(METAL, 1, 10, 18, 2);
            }
            case 27 -> {
                line(BLUE, 4, 2, 17, 14, 5);
                line(AQUA, 2, 9, 18, 17, 10);
                diamond(SUN, 14, 6, 6);
                shine(14, 6);
            }
            case 28 -> {
                disc(METAL, 6, 10, 6);
                disc(WHITE, 10, 7, 6);
                disc(ICE, 14, 12, 6);
                disc(WHITE, 6, 14, 5);
                diamond(DARK, 10, 13, 3);
            }
            case 29 -> {
                disc(ICE, 10, 10, 8);
                disc(WHITE, 8, 8, 5);
                box(BLUE, 4, 18, 12, 2);
                box(AQUA, 2, 16, 4, 2);
                box(AQUA, 16, 16, 4, 2);
            }
            case 30 -> {
                line(ICE, 4, 2, 16, 8, 10, 2, 4);
                line(AQUA, 4, 11, 16, 17, 10, 11, 4);
            }
            default -> throw new AssertionError(n);
        }
    }

    void gold() {
        switch (n) {
            case 1 -> {
                heart(LEAF);
                line(WOOD, 3, 10, 17, 10, 8);
                line(WHITE, 1, 6, 10, 10, 13, 14, 9);
            }
            case 2 -> {
                sword(FIRE);
                line(SUN, 2, 2, 6, 6, 2);
                line(SUN, 2, 15, 18, 18, 15);
                shine(6, 7);
            }
            case 3 -> {
                target(RED);
                arrow(SUN);
            }
            case 4 -> {
                poly(FIRE, 2, 10, 5, 8, 9, 12, 15, 7, 19, 9, 13, 18, 7, 19);
                line(SUN, 2, 2, 10, 8, 14, 13, 13);
                plus(9, 5, LEAF);
            }
            case 5 -> {
                line(WHITE, 3, 2, 4, 2, 16);
                line(SUN, 2, 3, 10, 17, 10);
                poly(SUN, 13, 4, 20, 10, 13, 16);
                box(WHITE, 5, 12, 3, 3);
            }
            case 6 -> {
                feather(WHITE);
                line(AQUA, 2, 1, 6, 4, 3);
                line(AQUA, 2, 14, 18, 18, 14);
            }
            case 7 -> {
                line(WOOD, 4, 3, 17, 13, 7);
                poly(METAL, 5, 5, 10, 1, 20, 11, 15, 16);
                line(WHITE, 2, 7, 5, 10, 2, 18, 10);
                line(FIRE, 2, 3, 5, 1, 3);
            }
            case 8 -> steps(ICE, 2);
            case 9 -> {
                box(GREEN, 2, 4, 17, 15);
                box(LEAF, 2, 4, 17, 11);
                box(WHITE, 3, 5, 11, 2);
                box(DARK, 5, 9, 3, 4);
                box(DARK, 13, 9, 3, 4);
                box(DARK, 9, 13, 3, 3);
            }
            case 10 -> {
                boot(SUN);
                poly(AQUA, 0, 5, 10, 8, 7, 14, 2, 12, 5, 11, 1, 9, 4, 9);
                line(WHITE, 1, 0, 5, 9, 8);
                box(WHITE, 13, 2, 7, 2);
                box(AQUA, 14, 6, 4, 2);
            }
            case 11 -> {
                disc(WHITE, 10, 4, 3);
                line(FIRE, 4, 9, 9, 14, 13, 9, 18);
                line(SUN, 2, 4, 13, 9, 9, 15, 10);
                line(WHITE, 2, 3, 18, 9, 18);
            }
            case 12 -> {
                arrow(AQUA);
                line(WHITE, 2, 10, 19, 17, 19);
                line(ICE, 2, 14, 16, 20, 16);
                line(ICE, 1, 0, 7, 6, 7);
            }
            case 13 -> {
                bell(FIRE);
                sword(WHITE);
            }
            case 14 -> {
                line(METAL, 4, 3, 2, 3, 18);
                line(METAL, 4, 17, 2, 17, 18);
                line(SUN, 2, 10, 18, 10, 4);
                poly(SUN, 6, 8, 10, 0, 14, 8);
            }
            case 15 -> {
                ring(AQUA, 10, 11, 7);
                disc(WHITE, 10, 11, 3);
                poly(SUN, 1, 5, 10, 1, 9, 9);
            }
            case 16 -> {
                disc(FIRE, 10, 10, 9);
                ring(WOOD, 10, 10, 8);
                ring(SUN, 10, 10, 5);
                disc(FIRE, 10, 10, 2);
                line(WHITE, 1, 11, 9, 18, 5);
            }
            case 17 -> {
                bolt(SUN);
                disc(METAL, 5, 5, 4);
                disc(ICE, 10, 3, 3);
                disc(WHITE, 14, 5, 3);
            }
            case 18 -> {
                disc(FIRE, 10, 10, 9);
                disc(SUN, 10, 10, 7);
                for (int x : new int[] {6, 12})
                    for (int y : new int[] {6, 12}) box(WOOD, x, y, 3, 3);
                shine(16, 4);
            }
            case 19 -> {
                disc(ICE, 7, 5, 4);
                disc(WHITE, 13, 5, 4);
                disc(SUN, 10, 12, 7);
                box(DARK, 6, 7, 3, 11);
                box(DARK, 12, 7, 3, 11);
                box(FIRE, 1, 11, 4, 3);
                box(WHITE, 15, 10, 3, 2);
            }
            case 20 -> {
                box(WOOD, 3, 7, 15, 12);
                box(FIRE, 2, 6, 17, 4);
                box(SUN, 2, 17, 17, 2);
                line(WHITE, 2, 1, 1, 7, 7);
                line(WHITE, 2, 19, 1, 13, 7);
                line(SUN, 1, 4, 16, 7, 11, 10, 16, 13, 11, 16, 16);
            }
            case 21 -> {
                disc(ICE, 10, 10, 9);
                disc(DARK, 14, 7, 7);
                shine(13, 6);
                box(AQUA, 4, 16, 14, 2);
                box(BLUE, 8, 19, 7, 1);
            }
            case 22 -> {
                bell(AQUA);
                line(WHITE, 1, 10, 5, 12, 8, 10, 10, 14, 16);
                shine(16, 5);
            }
            case 23 -> {
                disc(FIRE, 8, 12, 7);
                disc(SUN, 8, 11, 6);
                diamond(WHITE, 8, 11, 3);
                plus(15, 5, LEAF);
            }
            case 24 -> {
                line(AQUA, 2, 1, 18, 19, 18);
                line(WHITE, 1, 2, 5, 8, 14, 14, 6, 18, 11);
                disc(METAL, 9, 13, 3);
                shine(15, 5);
            }
            case 25 -> {
                disc(WHITE, 9, 8, 6);
                disc(ICE, 9, 16, 5);
                box(DARK, 6, 6, 2, 2);
                box(DARK, 11, 6, 2, 2);
                box(FIRE, 9, 9, 6, 2);
                line(WOOD, 2, 14, 14, 19, 8);
            }
            case 26 -> {
                poly(ICE, 0, 7, 4, 2, 15, 2, 21, 7, 14, 19, 7, 19);
                line(BLUE, 2, 3, 7, 10, 17, 17, 7);
                line(BLUE, 1, 10, 3, 10, 17);
                disc(WHITE, 10, 14, 4);
            }
            case 27 -> {
                arrow(LEAF);
                line(AQUA, 2, 2, 11, 9, 4);
                line(WHITE, 1, 10, 16, 15, 11);
            }
            case 28 -> {
                boot(SUN);
                box(FIRE, 12, 13, 3, 6);
                box(FIRE, 4, 7, 2, 6);
                box(WHITE, 5, 4, 5, 2);
            }
            case 29 -> {
                ring(AQUA, 10, 10, 9);
                disc(GREEN, 10, 10, 6);
                disc(DARK, 10, 10, 4);
                diamond(ICE, 9, 7, 3);
                shine(17, 15);
            }
            case 30 -> {
                box(BLUE, 1, 4, 19, 14);
                box(ICE, 1, 4, 19, 3);
                line(AQUA, 2, 1, 11, 19, 11);
                line(AQUA, 2, 11, 6, 11, 10);
                line(AQUA, 2, 6, 12, 6, 17);
                shine(16, 5);
            }
            case 31 -> {
                for (int i = 0; i < 3; i++) {
                    int x = 4 + i * 6, y = i == 1 ? 5 : i == 0 ? 1 : 0;
                    int c = i == 1 ? WHITE : SUN;
                    box(c, x - 1, y + 1, 2, 11);
                    poly(c, x - 4, y + 9, x + 4, y + 9, x, y + 15);
                    line(FIRE, 2, x - 2, y, x, y + 3, x + 2, y);
                }
                box(FIRE, 0, 18, 6, 2);
                box(FIRE, 15, 18, 6, 2);
            }
            case 32 -> {
                poly(BLUE, 0, 13, 2, 6, 7, 1, 15, 0, 8, 5, 5, 12, 7, 17, 3, 15);
                line(ICE, 2, 1, 11, 3, 6, 8, 2, 14, 1);
                line(AQUA, 3, 9, 13, 18, 4);
                line(WHITE, 1, 9, 13, 18, 4);
                line(SUN, 3, 6, 10, 13, 17);
                line(FIRE, 2, 9, 14, 4, 19);
                shine(17, 14);
            }
            case 33 -> {
                for (int i = 0; i < 3; i++) {
                    int x = 1 + i * 5;
                    poly(RED, x, 15, x + 3, 7, x + 8, 2, x + 4, 11, x, 19);
                    line(PINK, 1, x + 1, 14, x + 4, 7, x + 7, 3);
                }
                diamond(RED, 16, 15, 4);
                diamond(WHITE, 15, 14, 1);
            }
            case 34 -> {
                poly(LILAC, 11, 0, 6, 6, 7, 11, 12, 14, 18, 13, 14, 18, 7, 17, 2, 13, 1, 6, 5, 2);
                line(WHITE, 1, 10, 1, 5, 6, 6, 12, 12, 15, 17, 14);
                line(AQUA, 2, 13, 3, 19, 3, 13, 9, 19, 9);
                shine(3, 17);
            }
            default -> throw new AssertionError(n);
        }
    }

    void prism() {
        switch (n) {
            case 1 -> {
                heart(RED);
                plus(10, 10, WHITE);
                shine(18, 3);
            }
            case 2 -> {
                poly(SUN, 1, 3, 6, 9, 10, 1, 15, 9, 20, 3, 17, 17, 4, 17);
                box(WHITE, 4, 15, 14, 2);
                diamond(PINK, 10, 11, 3);
            }
            case 3 -> {
                poly(RED, 1, 5, 10, 0, 20, 5, 20, 15, 10, 20, 1, 15);
                poly(PINK, 1, 5, 10, 0, 20, 5, 10, 10);
                line(DARK, 1, 1, 5, 10, 10, 19, 5);
                line(DARK, 1, 10, 10, 10, 19);
                disc(WHITE, 10, 5, 2);
                disc(WHITE, 6, 12, 1);
                disc(WHITE, 14, 12, 1);
            }
            case 4 -> {
                gust(WHITE);
                diamond(AQUA, 7, 7, 4);
                shine(15, 3);
            }
            case 5 -> {
                sword(LILAC);
                line(WHITE, 1, 1, 7, 6, 2);
                line(PINK, 2, 13, 20, 20, 13);
                shine(15, 8);
            }
            case 6 -> {
                heart(BLUE);
                line(ICE, 2, 1, 10, 7, 10, 9, 7, 11, 13, 14, 9, 19, 9);
            }
            case 7 -> steps(LILAC, 3);
            case 8 -> {
                poly(FIRE, 4, 8, 19, 1, 15, 15);
                disc(RED, 7, 13, 6);
                disc(SUN, 7, 13, 4);
                diamond(WHITE, 7, 13, 2);
                line(WHITE, 1, 2, 6, 6, 3);
            }
            case 9 -> {
                for (int x = 0; x < 3; x++)
                    line(
                            new int[] {PURPLE, LILAC, WHITE}[x],
                            3,
                            1 + x * 6,
                            16,
                            6 + x * 6,
                            10,
                            1 + x * 6,
                            4);
            }
            case 10 -> {
                box(METAL, 1, 4, 6, 16);
                box(METAL, 14, 4, 6, 16);
                box(WHITE, 1, 4, 6, 3);
                box(WHITE, 14, 4, 6, 3);
                ring(SUN, 10, 8, 5);
                box(SUN, 5, 9, 11, 8);
                box(DARK, 9, 11, 3, 4);
            }
            case 11 -> {
                bow(LILAC);
                poly(AQUA, 1, 12, 10, 11, 6, 19);
                line(AQUA, 2, 5, 14, 12, 18, 18, 17);
            }
            case 12 -> {
                drop(AQUA);
                plus(10, 12, WHITE);
                line(BLUE, 1, 1, 19, 19, 19);
            }
            case 13 -> {
                poly(AQUA, 0, 20, 6, 11, 4, 1, 14, 1, 19, 11, 11, 20);
                line(WHITE, 2, 5, 17, 13, 11, 9, 4);
                shine(17, 6);
            }
            case 14 -> {
                poly(
                        RED, 0, 1, 8, 8, 12, 8, 20, 1, 19, 9, 15, 13, 17, 19, 10, 16, 3, 19, 5, 13,
                        1, 9);
                poly(FIRE, 0, 5, 9, 12, 10, 4, 15, 5, 12, 8, 12, 12, 20, 5, 13, 15, 10, 20, 7, 15);
                diamond(WHITE, 10, 13, 3);
            }
            case 15 -> {
                ring(LILAC, 10, 10, 8);
                bolt(AQUA);
            }
            case 16 -> {
                disc(WHITE, 10, 7, 6);
                disc(ICE, 10, 16, 5);
                box(DARK, 7, 6, 2, 2);
                box(DARK, 12, 6, 2, 2);
                box(FIRE, 9, 9, 6, 2);
                box(PURPLE, 4, 0, 12, 3);
                box(LILAC, 2, 3, 16, 2);
                shine(17, 14);
            }
            case 17 -> {
                bell(LILAC);
                line(DARK, 2, 11, 4, 8, 9, 12, 11, 10, 17);
                line(WHITE, 1, 14, 9, 18, 6);
            }
            case 18 -> {
                poly(BLUE, 1, 8, 9, 1, 16, 3, 20, 9, 14, 7, 10, 10, 17, 16, 20, 19, 1, 19);
                line(ICE, 2, 1, 9, 8, 3, 15, 4, 18, 7);
                line(AQUA, 3, 1, 13, 7, 10, 13, 15, 19, 16);
            }
            case 19 -> {
                box(GREEN, 7, 4, 6, 16);
                box(LEAF, 7, 4, 2, 16);
                line(LEAF, 3, 2, 6, 2, 12, 9, 12);
                line(LEAF, 3, 12, 9, 18, 9, 18, 3);
                diamond(PINK, 10, 3, 4);
                shine(10, 3);
            }
            case 20 -> {
                disc(WHITE, 9, 12, 7);
                disc(DARK, 12, 9, 6);
                line(AQUA, 2, 10, 1, 17, 1, 11, 7, 18, 7);
                shine(5, 4);
            }
            case 21 -> {
                box(METAL, 2, 3, 17, 16);
                box(DARK, 4, 5, 13, 12);
                diamond(AQUA, 9, 11, 6);
                diamond(WHITE, 10, 10, 3);
                shine(16, 4);
            }
            case 22 -> {
                poly(METAL, 0, 1, 7, 6, 14, 6, 20, 1, 18, 13, 11, 20, 4, 14);
                box(WHITE, 6, 12, 9, 6);
                box(BLUE, 4, 9, 3, 2);
                box(BLUE, 14, 9, 3, 2);
                box(INK, 8, 12, 5, 3);
            }
            case 23 -> {
                disc(FIRE, 10, 10, 8);
                disc(SUN, 10, 10, 5);
                box(DARK, 1, 11, 19, 9);
                box(PINK, 1, 11, 19, 2);
                box(LILAC, 5, 15, 11, 2);
                box(PURPLE, 8, 19, 6, 1);
            }
            case 24 -> {
                ring(FIRE, 9, 9, 7);
                box(SUN, 7, 0, 4, 4);
                box(SUN, 0, 7, 4, 4);
                sword(AQUA);
            }
            case 25 -> {
                for (int x : new int[] {3, 10, 17}) {
                    line(WHITE, 2, 10, 19, x, 5);
                    poly(LILAC, x - 3, 6, x, 0, x + 3, 6);
                }
                box(SUN, 7, 17, 7, 3);
            }
            case 26 -> {
                snow(LILAC);
                shine(2, 3);
                shine(17, 18);
                diamond(AQUA, 10, 10, 4);
            }
            case 27 -> {
                disc(SUN, 10, 12, 8);
                box(DARK, 1, 14, 19, 7);
                box(FIRE, 0, 13, 21, 3);
                box(WHITE, 8, 1, 5, 11);
                disc(METAL, 10, 9, 4);
                disc(ICE, 10, 9, 3);
                shine(10, 9);
            }
            case 28 -> {
                shield(LILAC);
                line(AQUA, 2, 3, 9, 7, 9, 10, 6, 12, 12, 14, 9, 19, 9);
            }
            case 29 -> {
                ring(WHITE, 10, 10, 9);
                line(PINK, 2, 10, 4, 10, 10, 14, 13);
                poly(AQUA, 0, 3, 8, 7, 0, 10);
                box(AQUA, 1, 11, 7, 2);
                shine(17, 4);
            }
            case 30 -> {
                disc(FIRE, 10, 10, 9);
                disc(SUN, 10, 10, 8);
                disc(INK, 9, 9, 7);
                shine(15, 15);
                diamond(LILAC, 3, 3, 3);
            }
            case 31 -> {
                for (int i = 0; i < 3; i++) {
                    int x = 1 + 3 * i, y = 5 + 6 * i;
                    line(LILAC, 2, 0, y, x + 6, y);
                    box(WHITE, x + 4, y - 1, 7, 3);
                    poly(i == 1 ? SUN : AQUA, x + 9, y - 3, x + 14, y, x + 9, y + 3);
                }
                shine(17, 4);
            }
            case 32 -> {
                line(FIRE, 3, 7, 14, 2, 19);
                line(SUN, 2, 6, 15, 1, 18);
                poly(WHITE, 4, 11, 12, 3, 18, 9, 10, 17);
                line(RED, 3, 7, 9, 12, 14);
                poly(RED, 10, 4, 20, 0, 17, 11);
                line(PINK, 1, 12, 4, 18, 2);
                shine(4, 4);
                diamond(SUN, 17, 17, 3);
            }
            case 33 -> {
                poly(BLUE, 1, 4, 10, 0, 19, 4, 17, 14, 10, 20, 3, 14);
                line(ICE, 2, 2, 5, 10, 2, 18, 5, 16, 13, 10, 18, 4, 13, 2, 5);
                poly(AQUA, 10, 5, 16, 12, 11, 10, 10, 16, 9, 10, 4, 12);
                shine(17, 4);
            }
            case 34 -> {
                diamond(LILAC, 10, 10, 4);
                box(WHITE, 9, 8, 3, 3);
                for (int i : new int[] {0, 1})
                    for (int j : new int[] {0, 1}) {
                        int x = i * 20, y = j * 20, dx = 1 - 2 * i, dy = 1 - 2 * j;
                        line(AQUA, 2, x + dx, y + dy, x + dx * 5, y + dy * 5);
                        line(
                                ICE,
                                2,
                                x + dx * 2,
                                y + dy * 5,
                                x + dx * 5,
                                y + dy * 5,
                                x + dx * 5,
                                y + dy * 2);
                    }
            }
            case 35 -> {
                poly(PURPLE, 0, 15, 6, 5, 17, 0, 10, 6, 4, 16);
                poly(PINK, 5, 20, 12, 9, 20, 5, 14, 12, 10, 19);
                line(WHITE, 2, 4, 18, 11, 8, 19, 1);
                line(SUN, 2, 1, 12, 8, 19);
                shine(16, 15);
            }
            default -> throw new AssertionError(n);
        }
    }

    static void write(Path file, String s) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, s + "\n");
    }

    public static void main(String[] args) throws IOException {
        Path output = Path.of(args[0]),
                pack = output.resolve("pack"),
                root = pack.resolve("assets/augmentbrawl");
        Files.createDirectories(root.resolve("textures/item"));
        write(
                pack.resolve("pack.mcmeta"),
                """
{"pack":{"min_format":[75,0],"max_format":75,"description":"증강 난투전  ◆  전용 아이콘 %d종과 쿨타임 표시   |   /ab icons"}}
"""
                        .formatted(Augment.values().length));
        var preview = new BufferedImage(1320, 736, BufferedImage.TYPE_INT_RGB);
        var bg = preview.createGraphics();
        bg.setColor(new Color(0x0b1421));
        bg.fillRect(0, 0, preview.getWidth(), preview.getHeight());
        for (Augment card : Augment.values()) {
            String id = card.name().toLowerCase(Locale.ROOT);
            PackArt icon = new PackArt(card);
            int grade = icon.tier, idx = icon.n;
            var art = icon.sprite;
            var key = "augmentbrawl:item/" + id;
            write(
                    root.resolve("items/" + id + ".json"),
                    "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + key + "\"}}");
            write(
                    root.resolve("models/item/" + id + ".json"),
                    "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\""
                            + key
                            + "\"}}");
            ImageIO.write(art, "png", root.resolve("textures/item/" + id + ".png").toFile());
            if (id.equals("p14")) ImageIO.write(art, "png", pack.resolve("pack.png").toFile());
            int col = (idx - 1) % 18, row = grade * 2 + (idx - 1) / 18;
            bg.drawImage(art, 14 + col * 72, 16 + row * 114 + grade * 10, 64, 64, null);
            bg.setFont(new Font(Font.MONOSPACED, Font.BOLD, 15));
            bg.setColor(new Color(GRADES[grade][1]));
            bg.drawString(id.toUpperCase(Locale.ROOT), 33 + col * 72, 101 + row * 114 + grade * 10);
        }
        bg.dispose();
        CooldownArt.write(root);
        ImageIO.write(preview, "png", output.resolve("icons.png").toFile());
    }
}
