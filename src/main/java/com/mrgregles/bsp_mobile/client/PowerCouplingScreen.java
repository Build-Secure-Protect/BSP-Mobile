package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.PowerCouplingBlockEntity;
import com.mrgregles.bsp_mobile.construct.PowerCouplingMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * The Power Coupling's screen (MB-60e, DS50 Flow, D342 Look A of tools/preview/power_coupling_screen_concepts.html): a
 * 256 x 168 panel, POWER COUPLING (or HEAVY POWER COUPLING) with its rate; two flow lines, CABLES → COUPLING → BUS for
 * what comes in and BUS → COUPLING → FRONT for what goes out, each with DS42's lamp ring in the coupling's box (green
 * chasing while it flows, amber when the bus is full, red otherwise) and its figure; the rows IN, OUT, BUS, STATE; DONE.
 */
public class PowerCouplingScreen extends AbstractContainerScreen<PowerCouplingMenu> {
    private static final int W = 256, H = 168, GALV = 0xFF9AA6B2, GREEN = 0xFF7DFFB0, GREEN_DIM = 0xFF2A7A4A, AMBER = 0xFFFFB347, RED = 0xFFE5484D;
    private static final float S = 0.75f;

    public PowerCouplingScreen(PowerCouplingMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = H;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int px = leftPos, py = topPos;
        int in = menu.get(PowerCouplingBlockEntity.D_IN), out = menu.get(PowerCouplingBlockEntity.D_OUT), bus = menu.get(PowerCouplingBlockEntity.D_BUS);
        int state = menu.get(PowerCouplingBlockEntity.D_STATE), rate = menu.get(PowerCouplingBlockEntity.D_RATE);
        boolean heavy = menu.get(PowerCouplingBlockEntity.D_HEAVY) == 1, off = menu.get(PowerCouplingBlockEntity.D_OFF) == 1;
        long now = System.currentTimeMillis();
        g.fill(px, py, px + W, py + H, Ui.PANEL);
        Ui.frame(g, px, py, W, H, Ui.DIM);
        Ui.textTo(g, font, heavy ? Tr.t("coupling.title_heavy") : Tr.t("coupling.title"), px + 8, py + 8, GALV, 1f, 160);
        Ui.textRight(g, font, Tr.t("coupling.fe", rate), px + 248, py + 9, Ui.MUTED, S, 70);
        // in: cables to the bus
        box(g, px + 12, py + 30, Tr.t("coupling.cables"), Ui.DIM, Ui.TEXT);
        box(g, px + 100, py + 30, Tr.t("coupling.machine"), GALV, Ui.INK);
        lamps(g, px + 128, py + 49, state, now);
        box(g, px + 188, py + 30, Tr.t("coupling.bus"), Ui.DIM, bus < 0 ? Ui.GOLD : Ui.TEXT);
        if (bus >= 0) {
            bar(g, px + 194, py + 46, 44, 3, bus / 1000.0, bus >= 1000 ? Ui.GOLD : Ui.TEAL);
        }
        arrow(g, px + 68, px + 100, py + 42, in > 0, now);
        arrow(g, px + 156, px + 188, py + 42, in > 0, now);
        centred(g, Tr.t("coupling.in_figure", in), px + 128, py + 20, in > 0 ? Ui.TEAL : Ui.MUTED, 120);
        // out: the bus to the front
        box(g, px + 12, py + 70, Tr.t("coupling.bus"), Ui.DIM, Ui.TEXT);
        box(g, px + 100, py + 70, Tr.t("coupling.machine"), GALV, Ui.INK);
        lamps(g, px + 128, py + 89, state, now);
        box(g, px + 188, py + 70, Tr.t("coupling.front"), Ui.DIM, Ui.TEXT);
        arrow(g, px + 68, px + 100, py + 82, out > 0, now);
        arrow(g, px + 156, px + 188, py + 82, out > 0, now);
        centred(g, Tr.t("coupling.out_figure", out), px + 128, py + 99, out > 0 ? Ui.TEAL : Ui.MUTED, 120);
        // the rows
        String says = off ? "off" : switch (state) {
            case 1 -> in > 0 && out > 0 ? "both" : in > 0 ? "in" : "out";
            case 2 -> "full";
            default -> bus < 0 ? "no_bus" : "none";
        };
        String[][] rows = {
                {Tr.t("coupling.in_row"), Tr.t("coupling.fe", in)},
                {Tr.t("coupling.out_row"), Tr.t("coupling.fe", out)},
                {Tr.t("coupling.bus"), bus < 0 ? Tr.t("coupling.none") : Math.round(bus / 10.0) + " %"},
                {Tr.t("coupling.state"), Tr.t("coupling.status." + says)}};
        for (int i = 0; i < rows.length; i++) {
            int y = py + 112 + i * 9;
            Ui.textTo(g, font, rows[i][0], px + 12, y, Ui.MUTED, S, 70);
            String v = Ui.fit(font, rows[i][1], 150, S);
            Ui.text(g, font, v, px + 244 - Ui.width(font, v, S), y, i == 3 && (off || state != 1) ? Ui.GOLD : Ui.TEXT, S);
        }
        Ui.key(g, font, Tr.t("coupling.done"), px + 12, py + 152, 56, 12, Ui.DIM, Ui.TEXT, S);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    private void box(GuiGraphics g, int x, int y, String label, int fill, int colour) {
        g.fill(x, y, x + 56, y + 26, fill);
        centred(g, label, x + 28, y + 3, colour, 52);
    }

    /** DS42's ring of six lamps: green chasing while it flows, amber full, red otherwise. */
    private static void lamps(GuiGraphics g, int cx, int cy, int state, long now) {
        int lit = (int) ((now / 125) % 6);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 - Math.PI / 2;
            int x = cx + (int) Math.round(Math.cos(a) * 5), y = cy + (int) Math.round(Math.sin(a) * 5);
            int c = state == 1 ? (i == lit ? GREEN : GREEN_DIM) : state == 2 ? AMBER : RED;
            g.fill(x - 1, y - 1, x + 2, y + 2, c);
        }
    }

    private void centred(GuiGraphics g, String s, int cx, int y, int colour, int maxW) {
        s = Ui.fit(font, s, maxW, S);
        Ui.text(g, font, s, cx - Ui.width(font, s, S) / 2, y, colour, S);
    }

    private static void bar(GuiGraphics g, int x, int y, int w, int h, double f, int colour) {
        g.fill(x, y, x + w, y + h, Ui.DIM);
        g.fill(x, y, x + (int) Math.round(w * Math.max(0, Math.min(1, f))), y + h, colour);
    }

    private static void arrow(GuiGraphics g, int x0, int x1, int y, boolean flowing, long now) {
        int span = x1 - x0;
        for (int i = 0; i < 4; i++) {
            int d = flowing ? (int) ((now / 50 + i * 8) % 32) : i * 8;
            int x = x0 + d * span / 32;
            g.fill(x, y, x + 3, y + 2, flowing ? Ui.TEAL : Ui.DIM);
        }
        g.fill(x1 - 3, y - 2, x1, y + 4, flowing ? Ui.TEAL : Ui.DIM);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (mx >= leftPos + 12 && mx < leftPos + 68 && my >= topPos + 152 && my < topPos + 164) {
            onClose();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
