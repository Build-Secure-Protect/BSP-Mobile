package com.mrgregles.bsp_mobile.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Drawing helpers for this mod's screens, in the BSP panel palette (as in the other BSP mods): scaled text, text fitted
 * to a width with an ellipsis, text wrapped to a width, frames, inset boxes, keys, and clipping that survives the
 * screen's own scale. Every string on a screen goes through {@link #fit} or {@link #wrap}.
 */
final class Ui {
    static final int PANEL = 0xF010151C, SLOT = 0xFF0C0E12, DIM = 0xFF2A2F3A, MUTED = 0xFF9AA3B5, TEXT = 0xFFE6EAF2,
            TEAL = 0xFF19D3B0, VIOLET = 0xFFB58CFF, GOLD = 0xFFFFD23A, BAD = 0xFFFF6B5C, OK = 0xFF8FE04A, ROW_LINE = 0xFF1C222C, INK = 0xFF10151C,
            SURE_BG = 0xFF3A2A2A, SURE_FG = 0xFFFF8F86, SURE_LINE = 0xFFD63B2F;

    private Ui() {}

    static void text(GuiGraphics g, Font font, String s, int x, int y, int colour, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, s, 0, 0, colour, false);
        g.pose().popPose();
    }

    static int width(Font font, String s, float scale) {
        return (int) Math.ceil(font.width(s) * scale);
    }

    /**
     * Strings already fitted or wrapped, by text, width and scale (MB-22e, audit F1): each is worked out once and drawn
     * from here every frame after. Cleared when the resources (and so the font) reload.
     */
    private static final int MEMO_SIZE = 2048;
    private static final java.util.Map<String, Object> MEMO = new java.util.LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(java.util.Map.Entry<String, Object> eldest) {
            return size() > MEMO_SIZE;
        }
    };

    /** Forgets every fitted and wrapped string (the font may have changed). */
    static void forget() {
        MEMO.clear();
    }

    private static String memoKey(char kind, String s, int maxW, float scale) {
        return kind + "" + maxW + "|" + Float.floatToIntBits(scale) + "|" + s;
    }

    /** The text cut to fit {@code maxW} (in drawn units at {@code scale}), with an ellipsis when cut; worked out once. */
    static String fit(Font font, String s, int maxW, float scale) {
        String key = memoKey('f', s, maxW, scale);
        Object known = MEMO.get(key);
        if (known instanceof String str) {
            return str;
        }
        int room = (int) (Math.max(0, maxW) / scale);
        String out;
        if (font.width(s) <= room) {
            out = s;
        } else {
            String dots = "…";
            out = font.plainSubstrByWidth(s, Math.max(0, room - font.width(dots))) + dots;
        }
        MEMO.put(key, out);
        return out;
    }

    /** The text broken into lines no wider than {@code maxW} at {@code scale}; line breaks in the text are kept; worked out once. */
    @SuppressWarnings("unchecked")
    static List<String> wrap(Font font, String s, int maxW, float scale) {
        if (s.isEmpty()) {
            return List.of();
        }
        String key = memoKey('w', s, maxW, scale);
        Object known = MEMO.get(key);
        if (known instanceof List<?> list) {
            return (List<String>) list;
        }
        List<String> out = new ArrayList<>();
        for (FormattedText line : font.getSplitter().splitLines(s, (int) (maxW / scale), Style.EMPTY)) {
            out.add(line.getString());
        }
        out = List.copyOf(out);
        MEMO.put(key, out);
        return out;
    }

    /** Draws the text from {@code x}, cut to {@code maxW}. */
    static void textTo(GuiGraphics g, Font font, String s, int x, int y, int colour, float scale, int maxW) {
        text(g, font, fit(font, s, maxW, scale), x, y, colour, scale);
    }

    /** Draws the text ending at {@code right}, cut to {@code maxW}. */
    static void textRight(GuiGraphics g, Font font, String s, int right, int y, int colour, float scale, int maxW) {
        String f = fit(font, s, maxW, scale);
        text(g, font, f, right - width(font, f, scale), y, colour, scale);
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h, int colour) {
        g.fill(x, y, x + w, y + 1, colour);
        g.fill(x, y + h - 1, x + w, y + h, colour);
        g.fill(x, y, x + 1, y + h, colour);
        g.fill(x + w - 1, y, x + w, y + h, colour);
    }

    static void inset(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, SLOT);
        frame(g, x, y, w, h, DIM);
    }

    /** A key drawn by hand: a filled box with centred upper-case text. */
    static void key(GuiGraphics g, Font font, String label, int x, int y, int w, int h, int bg, int fg, float scale) {
        g.fill(x, y, x + w, y + h, bg);
        String s = fit(font, label.toUpperCase(java.util.Locale.ROOT), w - 6, scale);
        int tw = width(font, s, scale);
        text(g, font, s, x + (w - tw) / 2, y + (h - (int) (9 * scale)) / 2 + 1, fg, scale);
    }

    /** A key with only a border. */
    static void ghostKey(GuiGraphics g, Font font, String label, int x, int y, int w, int h, int colour, float scale) {
        frame(g, x, y, w, h, colour);
        String s = fit(font, label.toUpperCase(java.util.Locale.ROOT), w - 6, scale);
        int tw = width(font, s, scale);
        text(g, font, s, x + (w - tw) / 2, y + (h - (int) (9 * scale)) / 2 + 1, colour, scale);
    }

    /**
     * Clips drawing to a box given in the current drawing units. Minecraft's scissor ignores the drawing scale, so the
     * corners are carried through it here.
     */
    static void scissor(GuiGraphics g, int x1, int y1, int x2, int y2) {
        var m = g.pose().last().pose();
        Vector4f a = m.transform(new Vector4f(x1, y1, 0, 1)), b = m.transform(new Vector4f(x2, y2, 0, 1));
        g.enableScissor((int) Math.floor(a.x()), (int) Math.floor(a.y()), (int) Math.ceil(b.x()), (int) Math.ceil(b.y()));
    }

    /** A clickable box collected while drawing. */
    record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }
}
