package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.DriveCouplingMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * The Drive Coupling's screen (MB-60f, DS50 Flow, D349 Look A of tools/preview/drive_coupling_screen_concepts.html): the
 * Tank's 256 x 168 panel, DRIVE COUPLING (or GEARBOX COUPLING) with its mode on the right; one flow line that runs the
 * mode's way, SHAFT → COUPLING → BUS while IN and BUS → COUPLING → SHAFT while OUT, a claw coupling turning at the
 * shaft's speed in the coupling's box with three lamps (green turning, red slow or still); the speed over the first arrow
 * and the FE under the second; the rows MODE, SPEED, STRESS, FE, BUS; the status beside DONE. The mode is set with the
 * Engineer's Wrench (D352).
 */
public class DriveCouplingScreen extends AbstractContainerScreen<DriveCouplingMenu> {
    private static final int W = 256, H = 168, ANDESITE = 0xFFA6A38F, BRASS = 0xFFC9A145, CLAW = 0xFF8A8478, GREEN = 0xFF7DFFB0, RED = 0xFFE5484D;
    private static final float S = 0.75f;

    public DriveCouplingScreen(DriveCouplingMenu menu, Inventory inv, Component title) {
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
        boolean out = menu.get(DriveCouplingMenu.D_MODE) == 1;
        int rpm = menu.get(DriveCouplingMenu.D_RPM), su = menu.get(DriveCouplingMenu.D_SU), fe = menu.get(DriveCouplingMenu.D_FE);
        int bus = menu.get(DriveCouplingMenu.D_BUS), state = menu.get(DriveCouplingMenu.D_STATE), ports = Math.max(1, menu.get(DriveCouplingMenu.D_PORTS));
        boolean turning = state == 1, slow = state == 2;
        long now = System.currentTimeMillis();
        g.fill(px, py, px + W, py + H, Ui.PANEL);
        Ui.frame(g, px, py, W, H, Ui.DIM);
        Ui.textTo(g, font, ports > 1 ? Tr.t("drive.title_gearbox") : Tr.t("drive.title"), px + 8, py + 8, ANDESITE, 1f, 160);
        Ui.textRight(g, font, out ? Tr.t("drive.mode_out_short") : Tr.t("drive.mode_in_short"), px + 248, py + 9, Ui.MUTED, S, 70);
        // the flow line, the mode's way
        String shaft = ports > 1 ? Tr.t("drive.shaft_ports", ports) : Tr.t("drive.shaft");
        String left = out ? Tr.t("drive.bus") : shaft, right = out ? shaft : Tr.t("drive.bus");
        g.fill(px + 12, py + 50, px + 68, py + 80, Ui.DIM);
        centred(g, left, px + 40, py + (out ? 56 : 61), bus < 0 && out ? Ui.GOLD : Ui.TEXT, 52);
        if (out && bus >= 0) {
            bar(g, px + 18, py + 68, 44, 4, bus / 1000.0, Ui.TEAL);
        }
        g.fill(px + 100, py + 50, px + 156, py + 80, ANDESITE);
        centred(g, Tr.t("drive.machine"), px + 128, py + 52, Ui.INK, 52);
        // the claw coupling turning at the shaft's speed
        double a = rpm <= 0 ? 0 : (now / 1000.0) * rpm / 60.0 * 2 * Math.PI * 0.25;
        for (int i = 0; i < 4; i++) {
            double b = a + i * Math.PI / 2;
            int x = px + 128 + (int) Math.round(Math.cos(b) * 6), y = py + 69 + (int) Math.round(Math.sin(b) * 6);
            g.fill(x - 2, y - 2, x + 2, y + 2, CLAW);
        }
        g.fill(px + 125, py + 66, px + 131, py + 72, BRASS);
        for (int i = 0; i < 3; i++) {
            g.fill(px + 139 + i * 6, py + 75, px + 143 + i * 6, py + 78, turning ? GREEN : slow || i == 0 ? RED : Ui.DIM);
        }
        g.fill(px + 188, py + 50, px + 244, py + 80, Ui.DIM);
        centred(g, right, px + 216, py + (out ? 61 : 56), bus < 0 && !out ? Ui.GOLD : Ui.TEXT, 52);
        if (!out && bus >= 0) {
            bar(g, px + 194, py + 68, 44, 4, bus / 1000.0, Ui.TEAL);
        }
        arrow(g, px + 68, px + 100, py + 64, rpm > 0, now);
        arrow(g, px + 156, px + 188, py + 64, fe != 0, now);
        centred(g, Tr.t("drive.rpm", rpm), px + 84, py + 38, slow ? RED : Ui.MUTED, 64);
        String feText = fe < 0 ? Tr.t("drive.fe_out", -fe) : Tr.t("drive.fe_in", fe);
        centred(g, feText, px + 172, py + 86, fe != 0 ? Ui.TEAL : Ui.MUTED, 64);
        // the rows
        String[][] rows = {
                {Tr.t("drive.mode"), out ? Tr.t("drive.mode_out") : Tr.t("drive.mode_in")},
                {Tr.t("drive.speed"), Tr.t("drive.rpm", rpm) + (slow ? " " + Tr.t("drive.slow") : "")},
                {Tr.t("drive.stress"), out ? Tr.t("drive.gives_su", su) : Tr.t("drive.uses_su", su)},
                {out ? Tr.t("drive.fe_drawn") : Tr.t("drive.fe_in_row"), feText},
                {Tr.t("drive.bus"), bus < 0 ? Tr.t("drive.none") : Math.round(bus / 10.0) + " %"}};
        for (int i = 0; i < rows.length; i++) {
            int y = py + 104 + i * 9;
            Ui.textTo(g, font, rows[i][0], px + 12, y, Ui.MUTED, S, 60);
            String v = Ui.fit(font, rows[i][1], 150, S);
            Ui.text(g, font, v, px + 244 - Ui.width(font, v, S), y, i == 1 && slow ? RED : Ui.TEXT, S);
        }
        String says = bus < 0 ? "no_bus" : slow ? "slow" : !turning ? (out ? "still_out" : "still_in") : out ? "turning_out" : "turning_in";
        Ui.textTo(g, font, Tr.t("drive.status." + says), px + 76, py + 154, turning ? Ui.TEAL : Ui.GOLD, S, W - 88);
        Ui.key(g, font, Tr.t("drive.done"), px + 12, py + 152, 56, 12, Ui.DIM, Ui.TEXT, S);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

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
