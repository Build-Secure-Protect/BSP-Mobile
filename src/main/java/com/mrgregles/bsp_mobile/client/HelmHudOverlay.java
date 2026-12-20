package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.HelmHud;
import com.mrgregles.bsp_mobile.network.HudPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Helm HUD (MB-19e, C1, DS46 Look A Corner Stack): a 118 x 66 panel in the bottom-left corner above the chat
 * line while the player sits at a helm. FUEL (the tanks, D135) with its bar, % and minutes left and BURN a second; or,
 * with a bus machine aboard or charge in the bus (MB-60b, D327), BUS with its bar, % and minutes and FE a tick in and out; LIFT against the weight as two thin bars and a % (gold under 100); speed and climb; the height above
 * the ground; a STRESS bar (teal, gold past 45 %, red past 60 %). The warnings stack above it, one line each, gold or
 * red. Shown for a second after the last word from the server (it sends four times a second while the player sits).
 */
public final class HelmHudOverlay {
    private static final int W = 118, H = 66;
    private static final float S = 0.75f;
    private static final long SHOWN_MS = 1000;
    @Nullable
    private static HudPacket last;
    private static long at;

    private HelmHudOverlay() {}

    public static void accept(HudPacket p) {
        last = p;
        at = System.currentTimeMillis();
    }

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        HudPacket p = last;
        Minecraft mc = Minecraft.getInstance();
        if (p == null || mc.player == null || System.currentTimeMillis() - at > SHOWN_MS || mc.options.hideGui) {
            return;
        }
        Font font = mc.font;
        int px = 4, py = height - 94;
        panel(g, px, py, W, H);
        boolean fuelWarn = (p.warnings() & (HelmHud.LOW_FUEL | HelmHud.OUT_OF_FUEL)) != 0;
        if (p.busFill() >= 0) {
            // BUS: bar, % and minutes at this draw; FE: in and out a tick (MB-60b)
            Ui.textTo(g, font, Tr.t("hud.bus"), px + 4, py + 4, Ui.MUTED, S, 21);
            bar(g, px + 26, py + 5, 54, 5, p.busFill(), fuelWarn ? Ui.GOLD : Ui.TEAL);
            String m = Math.round(p.busFill() * 100) + "%" + (p.busMinutes() >= 0 ? " " + Math.round(p.busMinutes()) + "m" : "");
            Ui.textTo(g, font, m, px + 84, py + 4, Ui.TEXT, S, W - 86);
            Ui.textTo(g, font, Tr.t("hud.fe"), px + 4, py + 14, Ui.MUTED, S, 21);
            Ui.textTo(g, font, Tr.t("hud.fe_flow", Math.round(p.feIn()), Math.round(p.feOut())), px + 26, py + 14, p.starved() > 0 ? Ui.GOLD : Ui.TEAL, S, W - 30);
        } else {
            // FUEL: bar, % and minutes; BURN: what the tanks give a second
            Ui.textTo(g, font, Tr.t("hud.fuel"), px + 4, py + 4, Ui.MUTED, S, 21);
            if (p.fill() < 0) {
                Ui.textTo(g, font, Tr.t("hud.none"), px + 26, py + 4, Ui.MUTED, S, W - 30);
            } else {
                bar(g, px + 26, py + 5, 54, 5, p.fill(), fuelWarn ? Ui.GOLD : Ui.TEAL);
                String m = p.minutes() >= 0 ? Math.round(p.fill() * 100) + "% " + Math.round(p.minutes()) + "m" : Math.round(p.fill() * 100) + "%";
                Ui.textTo(g, font, m, px + 84, py + 4, Ui.TEXT, S, W - 86);
            }
            Ui.textTo(g, font, Tr.t("hud.burn"), px + 4, py + 14, Ui.MUTED, S, 21);
            if (p.fill() >= 0) {
                Ui.text(g, font, String.format(Locale.ROOT, "-%.1f/s", p.burn()), px + 26, py + 14, p.starved() > 0 ? Ui.GOLD : Ui.TEAL, S);
            }
        }
        // LIFT against the weight
        Ui.textTo(g, font, Tr.t("hud.lift"), px + 4, py + 24, Ui.MUTED, S, 21);
        if (p.lift() < 0) {
            Ui.textTo(g, font, Tr.t("hud.none"), px + 26, py + 24, Ui.MUTED, S, W - 30);
        } else {
            boolean short_ = p.lift() < 1;
            bar(g, px + 26, py + 25, 54, 2, Math.min(1, p.lift()), Ui.TEAL);
            bar(g, px + 26, py + 28, 54, 2, p.lift() > 1 ? 1 / p.lift() : 1, Ui.MUTED);
            Ui.text(g, font, Math.round(Math.min(999, p.lift() * 100)) + "%", px + 84, py + 24, short_ ? Ui.GOLD : Ui.TEAL, S);
        }
        // speed and climb, the ground
        String climb = (p.climb() >= 0 ? "+" : "") + String.format(Locale.ROOT, "%.1f", p.climb());
        Ui.textTo(g, font, Tr.t("hud.speed", String.format(Locale.ROOT, "%.1f", p.speed()), climb), px + 4, py + 35, Ui.TEXT, S, W - 8);
        Ui.textTo(g, font, Tr.t("hud.ground", p.ground() < 0 ? "-" : Integer.toString(Math.round(p.ground()))), px + 4, py + 45, Ui.MUTED, S, W - 8);
        // STRESS
        Ui.textTo(g, font, Tr.t("hud.stress"), px + 4, py + 55, Ui.MUTED, S, 35);
        double s = HelmHud.stressBar(p.strain());
        bar(g, px + 40, py + 56, 72, 4, s, s > 0.6 ? Ui.BAD : s > 0.45 ? Ui.GOLD : Ui.TEAL);
        // the warnings, stacked upward
        List<String> lines = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        int w = p.warnings();
        if ((w & HelmHud.OUT_OF_FUEL) != 0) {
            add(lines, colours, p.starved() > 0 ? Tr.t("hud.warn.out_of_fuel_parts", p.starved()) : Tr.t("hud.warn.out_of_fuel"), Ui.BAD);
        }
        if ((w & HelmHud.LOW_FUEL) != 0) {
            double left = p.busFill() >= 0 ? p.busMinutes() : p.minutes();
            add(lines, colours, left >= 0 ? Tr.t("hud.warn.low_fuel_minutes", Math.round(left)) : Tr.t("hud.warn.low_fuel"), Ui.GOLD);
        }
        if ((w & HelmHud.TOO_HEAVY) != 0) {
            add(lines, colours, Tr.t("hud.warn.too_heavy"), Ui.BAD);
        }
        if ((w & HelmHud.UNBALANCED_LEFT) != 0) {
            add(lines, colours, Tr.t("hud.warn.rolls_left"), Ui.GOLD);
        }
        if ((w & HelmHud.UNBALANCED_RIGHT) != 0) {
            add(lines, colours, Tr.t("hud.warn.rolls_right"), Ui.GOLD);
        }
        if ((w & HelmHud.OVERSTRESS) != 0) {
            add(lines, colours, Tr.t("hud.warn.overstress"), Ui.BAD);
        }
        if ((w & HelmHud.ROUGH_AIR) != 0) {
            add(lines, colours, Tr.t("hud.warn.rough_air"), Ui.GOLD);
        }
        for (int i = 0; i < lines.size(); i++) {
            int wy = py - 12 - i * 12;
            panel(g, px, wy, W, 11);
            Ui.text(g, font, Ui.fit(font, lines.get(i), W - 8, S), px + 4, wy + 2, colours.get(i), S);
        }
    }

    private static void add(List<String> lines, List<Integer> colours, String s, int colour) {
        lines.add(s);
        colours.add(colour);
    }

    private static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xD110151C);
        Ui.frame(g, x, y, w, h, Ui.DIM);
    }

    private static void bar(GuiGraphics g, int x, int y, int w, int h, double f, int colour) {
        g.fill(x, y, x + w, y + h, Ui.DIM);
        g.fill(x, y, x + (int) Math.round(w * Math.max(0, Math.min(1, f))), y + h, colour);
    }
}
