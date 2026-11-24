package com.mrgregles.bsp_mobile.client;

/**
 * Where a pop-up beside the crosshair goes (MB-22f, audit F2): never over the middle of the screen, where the part being
 * worked on is. To the right of the crosshair when it fits, else to the left, else below it (or above), centred across.
 * Plain arithmetic with no game classes, so the GameTests can check it at every window size.
 */
public final class PopupPlace {
    /** The square around the crosshair kept clear, half its side. */
    public static final int CLEAR = 20;
    private static final int MARGIN = 4;

    private PopupPlace() {}

    /** The pop-up's top-left corner, {@code {x, y}}, for a {@code w} × {@code h} pop-up on a {@code screenW} × {@code screenH} screen. */
    public static int[] place(int screenW, int screenH, int w, int h) {
        int cx = screenW / 2, cy = screenH / 2;
        int y = clamp(cy - 64, MARGIN, screenH - h - MARGIN);
        if (cx + CLEAR + w <= screenW - MARGIN) {
            return new int[]{cx + CLEAR, y};
        }
        if (cx - CLEAR - w >= MARGIN) {
            return new int[]{cx - CLEAR - w, y};
        }
        int x = clamp(cx - w / 2, MARGIN, screenW - w - MARGIN);
        if (cy + CLEAR + h <= screenH - MARGIN) {
            return new int[]{x, cy + CLEAR};
        }
        return new int[]{x, clamp(cy - CLEAR - h, MARGIN, screenH - h - MARGIN)};
    }

    /** True when the pop-up at {@code x, y} keeps the square round the crosshair clear. */
    public static boolean clearOfCentre(int screenW, int screenH, int x, int y, int w, int h) {
        int cx = screenW / 2, cy = screenH / 2;
        return x >= cx + CLEAR || x + w <= cx - CLEAR || y >= cy + CLEAR || y + h <= cy - CLEAR;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
