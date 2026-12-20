package com.mrgregles.bsp_mobile.client;

/**
 * Where everything sits on the Throttle Bank screen (MB-50b, D287 C Faders; tools/preview/throttle_bank_screen_concepts.html),
 * in GUI pixels from the panel's top-left corner: a fader per lever side by side (its number, the track with a tick a
 * tenth, the knob, its value, the channel chip, the HOLD lamp), and one line at the bottom (the chosen lever's channel,
 * its target with - and +, DONE). Plain arithmetic with no game classes, so the GameTests can check it.
 */
public final class FaderLayout {
    /** A fader's column width, the narrowest panel, and the panel's height. */
    public static final int COL = 22, MIN_W = 160, H = 146;
    /** The track's top and height; 0 at its foot, 10 at its head. */
    public static final int TRACK_TOP = 30, TRACK_H = 62;
    /** The rows of a column: its number, its value, the chip (10 square), the lamp (10 x 5). */
    public static final int NUMBER_Y = 18, VALUE_Y = 96, CHIP_Y = 106, CHIP = 10, LAMP_Y = 119, LAMP_H = 5;
    /** The bottom line's divider, its row of keys, and the keys' height. */
    public static final int LINE_Y = H - 16, KEYS_Y = H - 12, KEY_H = 9;

    /** What a click in a column touches. */
    public enum Part { FADER, CHIP, HOLD, COLUMN }

    private FaderLayout() {}

    /** The panel's width for a bank of {@code n} levers. */
    public static int width(int n) {
        return Math.max(MIN_W, 16 + n * COL);
    }

    /** The left edge of lever {@code i}'s column. */
    public static int columnX(int n, int i) {
        return (width(n) - n * COL) / 2 + i * COL;
    }

    /** The middle of lever {@code i}'s column, where its track runs. */
    public static int middle(int n, int i) {
        return columnX(n, i) + COL / 2;
    }

    /** The column under a point, or -1 (outside the columns' band, from the number row to the lamp). */
    public static int columnAt(int n, double x, double y) {
        if (y < NUMBER_Y - 2 || y >= LAMP_Y + LAMP_H + 2) {
            return -1;
        }
        double from = columnX(n, 0);
        if (x < from || x >= from + n * COL) {
            return -1;
        }
        return Math.min(n - 1, (int) ((x - from) / COL));
    }

    /** What a point inside a column touches: the chip, the lamp, the fader (the track and the knob's reach), or just the column. */
    public static Part partAt(double y) {
        if (y >= CHIP_Y - 1 && y < CHIP_Y + CHIP + 1) {
            return Part.CHIP;
        }
        if (y >= LAMP_Y - 1 && y < LAMP_Y + LAMP_H + 2) {
            return Part.HOLD;
        }
        if (y >= TRACK_TOP - 4 && y < TRACK_TOP + TRACK_H + 4) {
            return Part.FADER;
        }
        return Part.COLUMN;
    }

    /** The level (0 to 10) a fader held at {@code y} sets: the head of the track is 10. */
    public static int levelAt(double y) {
        double f = (TRACK_TOP + TRACK_H - y) / TRACK_H;
        return (int) Math.round(Math.max(0, Math.min(1, f)) * 10);
    }

    /** The top of the knob for a level, six pixels tall and centred on the level's tick. */
    public static int knobY(int level) {
        return TRACK_TOP + TRACK_H * (10 - level) / 10 - 3;
    }

    /** The bottom line's keys: target -, target + and DONE, each {@code {x, w}}. */
    public static int[] targetDown(int n) {
        return new int[]{width(n) - 60, 10};
    }

    public static int[] targetUp(int n) {
        return new int[]{width(n) - 48, 10};
    }

    public static int[] done(int n) {
        return new int[]{width(n) - 34, 28};
    }
}
