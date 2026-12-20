package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.FireboxBlockEntity;
import com.mrgregles.bsp_mobile.construct.FireboxMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * The Firebox's screen (MB-60c, DS50 Flow, D329 Look B of tools/preview/firebox_screen_concepts.html): a 256 x 132
 * panel, FIREBOX (or BOILER FIREBOX with its size) in the tier's colour; the flow line FUEL (the slot inside it, the
 * piece's burn as a gold bar under it), FIREBOX (the coal bed by the heat), BUS (its fill, or NO BUS) joined by arrows
 * whose dashes move while it feeds the bus, the output under the second; the rows FUEL and BURN, OUTPUT and HEAT in two
 * columns; the status line; DONE. The player's inventory under the panel: 222 tall in all, so no scaling in a
 * 320 x 240 window.
 */
public class FireboxScreen extends AbstractContainerScreen<FireboxMenu> {
    private static final int W = 256, PANEL_H = 132, TIER_1 = 0xFFC9A145;
    private static final float S = 0.75f;
    private static final int[][] BED = {{0xFF2B2B2B, 0xFF1F1F1F}, {0xFF6B2A10, 0xFF3A1A0C}, {0xFFFF7A1A, 0xFFB8400F}, {0xFFFFE0A0, 0xFFFF8A2A}};

    public FireboxScreen(FireboxMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = FireboxMenu.INV_Y + 3 * 18 + 4 + 18;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int px = leftPos, py = topPos;
        int tiles = Math.max(1, menu.get(FireboxBlockEntity.D_TILES)), heat = Math.max(0, Math.min(3, menu.get(FireboxBlockEntity.D_HEAT)));
        int status = menu.get(FireboxBlockEntity.D_STATUS), bus = menu.get(FireboxBlockEntity.D_BUS), out = menu.get(FireboxBlockEntity.D_OUTPUT);
        boolean burning = status == FireboxBlockEntity.Status.BURNING.ordinal();
        g.fill(px, py, px + W, py + PANEL_H, Ui.PANEL);
        Ui.frame(g, px, py, W, PANEL_H, Ui.DIM);
        Ui.textTo(g, font, tiles > 1 ? Tr.t("firebox.title_boiler") : Tr.t("firebox.title"), px + 8, py + 8, TIER_1, 1f, 140);
        Ui.textRight(g, font, tiles > 1 ? Tr.t("firebox.size", tiles / 4, tiles) : Tr.t("firebox.tier"), px + 248, py + 9, Ui.MUTED, S, 96);
        // the flow line: FUEL with the slot, FIREBOX with its bed, BUS
        g.fill(px + 12, py + 30, px + 68, py + 60, Ui.DIM);
        centred(g, Tr.t("firebox.fuel_box"), px + 40, py + 32, Ui.TEXT, 52);
        g.fill(px + FireboxMenu.SLOT_X - 1, py + FireboxMenu.SLOT_Y - 1, px + FireboxMenu.SLOT_X + 17, py + FireboxMenu.SLOT_Y + 17, Ui.SLOT);
        g.fill(px + 100, py + 30, px + 156, py + 60, TIER_1);
        centred(g, Tr.t("firebox.machine"), px + 128, py + 34, Ui.INK, 52);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 6; i++) {
            int x = px + 110 + (i % 3) * 12, y = py + 46 + (i / 3) * 5;
            g.fill(x, y, x + 11, y + 4, BED[heat][(i + (heat > 0 ? (int) (now / 400) : 0)) % 2]); // the bed flickers while lit
        }
        g.fill(px + 188, py + 30, px + 244, py + 60, Ui.DIM);
        centred(g, bus < 0 ? Tr.t("firebox.no_bus") : Tr.t("firebox.bus"), px + 216, py + 36, bus < 0 ? Ui.GOLD : Ui.TEXT, 52);
        if (bus >= 0) {
            bar(g, px + 194, py + 48, 44, 4, bus / 1000.0, bus >= 1000 ? Ui.GOLD : Ui.TEAL);
        }
        arrow(g, px + 68, px + 100, py + 44, burning, now);
        arrow(g, px + 156, px + 188, py + 44, burning, now);
        bar(g, px + 12, py + 64, 56, 3, menu.get(FireboxBlockEntity.D_SHARE) / 1000.0, Ui.GOLD);
        centred(g, Tr.t("firebox.fe", out), px + 172, py + 64, burning ? Ui.TEAL : Ui.MUTED, 64);
        // the rows, in two columns
        ItemStack fuel = menu.getSlot(0).getItem();
        int seconds = menu.get(FireboxBlockEntity.D_SECONDS), share = menu.get(FireboxBlockEntity.D_SHARE);
        row(g, Tr.t("firebox.fuel"), fuel.isEmpty() ? Tr.t("firebox.none") : fuel.getHoverName().getString() + " x " + fuel.getCount(), px + 12, px + 122, py + 78, Ui.TEXT);
        row(g, Tr.t("firebox.burn"), share > 0 ? Tr.t("firebox.seconds", seconds) : "-", px + 12, px + 122, py + 88, Ui.TEXT);
        row(g, Tr.t("firebox.output"), Tr.t("firebox.fe", out), px + 134, px + 244, py + 78, Ui.TEXT);
        row(g, Tr.t("firebox.heat"), Tr.t("firebox.heat." + heat), px + 134, px + 244, py + 88, heat == 3 ? Ui.GOLD : Ui.TEXT);
        String[] says = {"cold", "burning", "holding", "no_bus"};
        String line = Tr.t("firebox.status." + says[Math.max(0, Math.min(3, status))]);
        Ui.textTo(g, font, line, px + 12, py + 100, burning ? Ui.TEAL : Ui.GOLD, S, W - 24);
        Ui.key(g, font, Tr.t("firebox.done"), px + 12, py + 116, 56, 12, Ui.DIM, Ui.TEXT, S);
        // the inventory, under the panel
        Ui.textTo(g, font, Tr.t("firebox.inventory"), px + FireboxMenu.INV_X, py + PANEL_H + 4, Ui.MUTED, S, 160);
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 9; c++) {
                int x = px + FireboxMenu.INV_X - 1 + c * 18, y = py + FireboxMenu.INV_Y - 1 + r * 18 + (r == 3 ? 4 : 0);
                g.fill(x, y, x + 18, y + 18, Ui.SLOT);
            }
        }
    }

    /** The screen draws its own words; the game's title and inventory labels are left out. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    private void row(GuiGraphics g, String label, String value, int x, int right, int y, int colour) {
        Ui.textTo(g, font, label, x, y, Ui.MUTED, S, 40);
        String v = Ui.fit(font, value, right - x - 42, S);
        Ui.text(g, font, v, right - Ui.width(font, v, S), y, colour, S);
    }

    private void centred(GuiGraphics g, String s, int cx, int y, int colour, int maxW) {
        s = Ui.fit(font, s, maxW, S);
        Ui.text(g, font, s, cx - Ui.width(font, s, S) / 2, y, colour, S);
    }

    private static void bar(GuiGraphics g, int x, int y, int w, int h, double f, int colour) {
        g.fill(x, y, x + w, y + h, Ui.DIM);
        g.fill(x, y, x + (int) Math.round(w * Math.max(0, Math.min(1, f))), y + h, colour);
    }

    /** An arrow between two boxes: four teal dashes moving along while it feeds the bus, still and dim when not. */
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
        if (mx >= leftPos + 12 && mx < leftPos + 68 && my >= topPos + 116 && my < topPos + 128) {
            onClose();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
