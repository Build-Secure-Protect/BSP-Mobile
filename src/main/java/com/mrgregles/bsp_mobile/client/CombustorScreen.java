package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.CombustorBlockEntity;
import com.mrgregles.bsp_mobile.construct.CombustorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;

import java.util.Locale;

/**
 * The Combustor's screen (MB-60d, DS50 Flow, D334 Look A of tools/preview/combustor_screen_concepts.html): the Fuel
 * Tank's 256 x 168 panel, COMBUSTOR (or COMBUSTION BANK) in the tier's colour with the tier and cells on the right; the
 * flow line TANKS, COMBUSTOR (a blue flame by the burn), BUS (its fill, or NO BUS), the worth burnt a second over the
 * first arrow and the FE a tick under the second, the dashes moving while it burns; the rows FUEL, RATING, BURN (with a
 * bar against its most), OUTPUT, BUS; DONE. No inventory.
 */
public class CombustorScreen extends AbstractContainerScreen<CombustorMenu> {
    private static final int W = 256, H = 168, T2 = 0xFF78834B, T3 = 0xFFE8BB22, FLAME = 0xFF6FB0FF, FLAME_CORE = 0xFFDFF0FF;
    private static final float S = 0.75f;

    public CombustorScreen(CombustorMenu menu, Inventory inv, Component title) {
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
        int tier = menu.get(CombustorBlockEntity.D_TIER), cells = Math.max(1, menu.get(CombustorBlockEntity.D_CELLS));
        int burn = Math.max(0, Math.min(3, menu.get(CombustorBlockEntity.D_BURN))), bus = menu.get(CombustorBlockEntity.D_BUS);
        int out = menu.get(CombustorBlockEntity.D_OUTPUT), status = menu.get(CombustorBlockEntity.D_STATUS);
        double burnt = menu.get(CombustorBlockEntity.D_BURNT) / 10.0, most = menu.get(CombustorBlockEntity.D_MOST) / 10.0, worth = menu.get(CombustorBlockEntity.D_WORTH) / 10.0;
        int colour = tier >= 3 ? T3 : T2;
        boolean on = burnt > 0;
        g.fill(px, py, px + W, py + H, Ui.PANEL);
        Ui.frame(g, px, py, W, H, Ui.DIM);
        Ui.textTo(g, font, cells > 1 ? Tr.t("combustor.title_bank") : Tr.t("combustor.title"), px + 8, py + 8, colour, 1f, 150);
        Ui.textRight(g, font, cells > 1 ? Tr.t("combustor.tier_cells", tier, cells) : Tr.t("combustor.tier", tier), px + 248, py + 9, Ui.MUTED, S, 80);
        // the flow line
        g.fill(px + 12, py + 50, px + 68, py + 80, Ui.DIM);
        centred(g, Tr.t("combustor.tanks"), px + 40, py + 62, Ui.TEXT, 52);
        g.fill(px + 100, py + 50, px + 156, py + 80, colour);
        centred(g, Tr.t("combustor.machine"), px + 128, py + 53, Ui.INK, 52);
        g.fill(px + 118, py + 62, px + 138, py + 78, 0xFF1A1D22);
        long now = System.currentTimeMillis();
        int fh = new int[]{0, 4, 9, 14}[burn];
        if (fh > 0) {
            int flicker = (int) ((now / 90) % 2);
            g.fill(px + 125, py + 77 - fh - flicker, px + 131, py + 77, FLAME);
            g.fill(px + 127, py + 77 - Math.max(2, fh / 2), px + 129, py + 77, FLAME_CORE);
        }
        g.fill(px + 188, py + 50, px + 244, py + 80, Ui.DIM);
        centred(g, bus < 0 ? Tr.t("combustor.no_bus") : Tr.t("combustor.bus"), px + 216, py + 56, bus < 0 ? Ui.GOLD : Ui.TEXT, 52);
        if (bus >= 0) {
            bar(g, px + 194, py + 68, 44, 4, bus / 1000.0, bus >= 1000 ? Ui.GOLD : Ui.TEAL);
        }
        arrow(g, px + 68, px + 100, py + 64, on, now);
        arrow(g, px + 156, px + 188, py + 64, on, now);
        centred(g, Tr.t("combustor.worth_s", fmt(burnt)), px + 84, py + 38, Ui.MUTED, 64);
        centred(g, Tr.t("combustor.fe", out), px + 172, py + 86, on ? Ui.TEAL : Ui.MUTED, 64);
        // the rows
        int fluidId = menu.get(CombustorBlockEntity.D_FLUID);
        Fluid fluid = fluidId < 0 ? null : BuiltInRegistries.FLUID.byId(fluidId);
        String fuel = fluid == null ? Tr.t("combustor.none") : fluid.getFluidType().getDescription().getString();
        String rating = fluid == null || worth <= 0 ? "-" : Tr.t("combustor.rating_value", fmt(worth), menu.get(CombustorBlockEntity.D_FE_MB));
        String[][] rows = {
                {Tr.t("combustor.fuel"), fuel},
                {Tr.t("combustor.rating"), rating},
                {Tr.t("combustor.burn"), Tr.t("combustor.burn_value", fmt(burnt), fmt(most))},
                {Tr.t("combustor.output"), Tr.t("combustor.fe", out)},
                {Tr.t("combustor.bus_row"), bus < 0 ? Tr.t("combustor.none") : Math.round(bus / 10.0) + " %"}};
        for (int i = 0; i < rows.length; i++) {
            int y = py + 104 + i * 10;
            Ui.textTo(g, font, rows[i][0], px + 12, y, Ui.MUTED, S, 60);
            String v = Ui.fit(font, rows[i][1], 150, S);
            Ui.text(g, font, v, px + 244 - Ui.width(font, v, S), y, Ui.TEXT, S);
        }
        bar(g, px + 60, py + 133, 100, 2, most <= 0 ? 0 : burnt / most, Ui.TEAL);
        String[] says = {"dry", "no_bus", "pilot", "burning", "full"};
        String line = Tr.t("combustor.status." + says[Math.max(0, Math.min(4, status))]);
        boolean good = status == CombustorBlockEntity.Status.BURNING.ordinal() || status == CombustorBlockEntity.Status.FULL.ordinal();
        Ui.textTo(g, font, line, px + 76, py + 154, good ? Ui.TEAL : Ui.GOLD, S, W - 88);
        Ui.key(g, font, Tr.t("combustor.done"), px + 12, py + 152, 56, 12, Ui.DIM, Ui.TEXT, S);
    }

    /** The screen draws its own words. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    private static String fmt(double v) {
        return v == Math.rint(v) ? Long.toString(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
    }

    private void centred(GuiGraphics g, String s, int cx, int y, int colour, int maxW) {
        s = Ui.fit(font, s, maxW, S);
        Ui.text(g, font, s, cx - Ui.width(font, s, S) / 2, y, colour, S);
    }

    private static void bar(GuiGraphics g, int x, int y, int w, int h, double f, int colour) {
        g.fill(x, y, x + w, y + h, Ui.DIM);
        g.fill(x, y, x + (int) Math.round(w * Math.max(0, Math.min(1, f))), y + h, colour);
    }

    /** An arrow between two boxes: four teal dashes moving along while it burns, still and dim when not. */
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
