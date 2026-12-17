package moe.vespera.augmentbrawl;

import moe.vespera.augmentbrawl.core.Augment;

/** Shared by the resource pack compiler and the server. All measures are GUI pixels. */
public final class CooldownFont {
    private CooldownFont() {}

    public static final String KEY = "augmentbrawl:cooldowns";
    public static final int HEIGHT = 32, SIZE = 20, ADVANCE = SIZE + 1, STRIDE = 22;
    public static final int FRAMES = 16;
    public static final int ICON = 0xe000, MASK = 0xe100, SYMBOL = 0xe200, SPACE = 0xe500;
    public static final int BELL_BURST = Augment.values().length;
    public static final int FLIGHT = 10, SPENT = 11, PAUSE = 12;
    public static final int SMALL = 16, POINT = 10;
    public static final int SPACE_RANGE = 256;

    public static char space(int pixels) {
        if (Math.abs(pixels) > SPACE_RANGE)
            throw new IllegalArgumentException("HUD shift " + pixels);
        return (char) (SPACE + pixels);
    }

    /**
     * Draw a label over the previous icon. Every label leaves the cursor exactly where it began.
     */
    public static void label(StringBuilder out, String label) {
        boolean small = label.length() > 2;
        int step = small ? 6 : 9;
        int left = (SIZE - (label.length() * step - 1)) / 2;
        out.append(space(left - ADVANCE));
        for (int i = 0; i < label.length(); i++) {
            int index =
                    switch (label.charAt(i)) {
                        case '.' -> SMALL + POINT;
                        case '…' -> FLIGHT;
                        case '×' -> SPENT;
                        case '‖' -> PAUSE;
                        default -> (small ? SMALL : 0) + label.charAt(i) - '0';
                    };
            out.append((char) (SYMBOL + index));
        }
        out.append(space(ADVANCE - left - label.length() * step));
    }
}
