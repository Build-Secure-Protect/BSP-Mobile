package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.PartCards;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The part tooltip card (MB-19h, C9, DS53 Look B Card; D141): in place of the game's tooltip for a part, a BSP dark
 * panel 150 wide with a 2 px tier-coloured top edge; the name and a T badge in the tier's colour; the rule line in grey;
 * a row per figure (label left, value right) with a 3 px bar filled against the best of its kind across tiers. Shift
 * adds the size table (one tile to the tier's cap, with the main figure), then the item's own lines on how it is used,
 * and a "Live config values" foot; without Shift the foot reads "Shift: sizes and use". Figures from {@link PartCards}.
 */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, value = Dist.CLIENT)
public final class PartCardRenderer {
    private static final int W = 150, RULE = 0xFF7D8698, FOOT = 0xFF5F6878;
    /** The stack whose own lines were last worked out, and those lines. */
    private static ItemStack lastStack;
    private static List<String> lastUse;
    private static final int[] TIER = {0xFFE0A040, 0xFFE0A040, 0xFFB7C27A, 0xFFFFD23A, 0xFF19D3B0, 0xFFFF6A1A};
    private static final float S = 0.75f;

    private PartCardRenderer() {}

    static String number(double v) {
        return Math.abs(v) < 10 && v != Math.rint(v) ? String.format(Locale.ROOT, "%.1f", v) : String.format(Locale.ROOT, "%,.0f", v);
    }

    @SubscribeEvent
    public static void onTooltip(RenderTooltipEvent.Pre event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        PartCards.Card card = PartCards.of(stack.getItem());
        if (card == null) {
            return;
        }
        event.setCanceled(true);
        GuiGraphics g = event.getGraphics();
        Font font = event.getFont();
        boolean shift = Screen.hasShiftDown();
        int tier = TIER[Math.max(1, Math.min(5, card.tier()))];
        // the item's own lines on how it is used (the game's tooltip less its name), wrapped, for Shift
        List<String> use = new ArrayList<>();
        if (shift) {
            if (lastStack != stack || lastUse == null) {
                // the item's own lines, wrapped, worked out once while the same stack is shown (MB-22f, audit F1)
                List<String> built = new ArrayList<>();
                List<Component> lines = stack.getTooltipLines(Minecraft.getInstance().player, TooltipFlag.NORMAL);
                for (int i = 1; i < lines.size(); i++) {
                    built.addAll(Ui.wrap(font, lines.get(i).getString(), W - 12, S));
                }
                lastStack = stack;
                lastUse = List.copyOf(built);
            }
            use.addAll(lastUse);
        }
        int sizes = shift && !card.sizes().isEmpty() ? 14 + card.sizes().size() * 10 : 0;
        int h = 34 + card.stats().size() * 20 + 12 + sizes + (use.isEmpty() ? 0 : use.size() * 8 + 4);
        int x = event.getX() + 12, y = event.getY() - 12;
        if (x + W > event.getScreenWidth() - 4) {
            x = Math.max(4, event.getX() - 16 - W);
        }
        y = Math.max(4, Math.min(y, event.getScreenHeight() - h - 4));
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(x, y, x + W, y + h, 0xF510151C);
        Ui.frame(g, x, y, W, h, Ui.DIM);
        g.fill(x, y, x + W, y + 2, tier);
        Ui.text(g, font, Ui.fit(font, stack.getHoverName().getString(), W - 40, 0.85f), x + 6, y + 6, Ui.TEXT, 0.85f);
        g.fill(x + W - 26, y + 5, x + W - 6, y + 15, tier);
        String badge = "T" + card.tier();
        Ui.text(g, font, badge, x + W - 16 - Ui.width(font, badge, S) / 2, y + 7, Ui.INK, S);
        Ui.text(g, font, Ui.fit(font, Tr.t(card.rule()), W - 12, S), x + 6, y + 18, RULE, S);
        for (int i = 0; i < card.stats().size(); i++) {
            PartCards.Stat st = card.stats().get(i);
            int ry = y + 32 + i * 20;
            Ui.textTo(g, font, Tr.t(st.label()).toUpperCase(Locale.ROOT), x + 6, ry, Ui.MUTED, S, (W - 12) / 2);
            String v = Tr.t(st.unit(), number(st.value()));
            Ui.textRight(g, font, v, x + W - 6, ry, Ui.TEXT, S, (W - 12) / 2 - 4);
            g.fill(x + 6, ry + 11, x + W - 6, ry + 14, Ui.DIM);
            g.fill(x + 6, ry + 11, x + 6 + (int) Math.round((W - 12) * st.share()), ry + 14, tier);
        }
        int fy = y + 32 + card.stats().size() * 20;
        if (sizes > 0) {
            Ui.textTo(g, font, Tr.t("card.size"), x + 6, fy, Ui.TEAL, S, (W - 12) / 2);
            String main = Tr.t(card.stats().get(0).label()).toUpperCase(Locale.ROOT);
            Ui.textRight(g, font, main, x + W - 6, fy, Ui.TEAL, S, (W - 12) / 2 - 4);
            for (int i = 0; i < card.sizes().size(); i++) {
                PartCards.Size z = card.sizes().get(i);
                int ry = fy + 11 + i * 10;
                String label = z.name() != null ? Tr.t(z.name()) : Tr.t("card.dims", z.x(), z.y(), z.z(), z.tiles());
                Ui.textTo(g, font, label, x + 6, ry, Ui.TEXT, S, (W - 12) / 2);
                String v = Tr.t(card.sizeUnit(), number(z.value()));
                Ui.textRight(g, font, v, x + W - 6, ry, Ui.TEXT, S, (W - 12) / 2 - 4);
            }
            fy += sizes;
        }
        for (int i = 0; i < use.size(); i++) {
            Ui.text(g, font, use.get(i), x + 6, fy + i * 8, Ui.MUTED, S);
        }
        if (!use.isEmpty()) {
            fy += use.size() * 8 + 4;
        }
        Ui.textTo(g, font, Tr.t(shift ? "card.live" : "card.shift"), x + 6, fy, FOOT, S, W - 12);
        g.pose().popPose();
    }
}
