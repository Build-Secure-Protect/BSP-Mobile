package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import com.mrgregles.bsp_mobile.network.TankRequestPacket;
import com.mrgregles.bsp_mobile.network.TankViewPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Locale;

/**
 * The Fuel Tank's screen (MB-19g, C5, DS50 Look C Flow; D139, D140): a 256 x 168 panel, FUEL TANK in the tier's colour;
 * a flow line PIPES, TANK (in the tier's colour), ENGINES (BUS once the energy bus exists) joined by arrows whose
 * dashes move while fuel flows, the fill rate over the first arrow and the drain under the second; the rows FUEL,
 * RATING, LEVEL, FILL, DRAIN; DONE. For the whole box of tiles. Asks the server twice a second; the rates are worked
 * out from the counts over the last two seconds. Closes when the tank is gone or out of reach.
 */
public class TankScreen extends Screen {
    private static final int W = 256, H = 168, TIER_1 = 0xFFC9A145, EVERY = 10, GIVE_UP = 100;
    /** The tiers' colours (DS38: T1 copper, T2 olive, T3 yellow, T4 white; MB-60g). */
    private static final int[] TIERS = {TIER_1, 0xFF9AA55A, 0xFFE5C33A, 0xFFE8E6DC};
    private final BlockPos pos;
    @Nullable
    private TankViewPacket view;
    private final ArrayDeque<TankViewPacket> history = new ArrayDeque<>();
    private int ticks, quiet;

    private TankScreen(BlockPos pos) {
        super(Component.literal(Tr.t("tank.title")));
        this.pos = pos.immutable();
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new TankScreen(pos));
        MobileNetwork.CHANNEL.sendToServer(new TankRequestPacket(pos));
    }

    public static void receive(TankViewPacket p) {
        if (Minecraft.getInstance().screen instanceof TankScreen s && s.pos.equals(p.pos())) {
            if (!p.present()) {
                s.onClose();
                return;
            }
            s.view = p;
            s.quiet = 0;
            s.history.addLast(p);
            while (s.history.size() > 5) {
                s.history.removeFirst();
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (++ticks % EVERY == 0) {
            MobileNetwork.CHANNEL.sendToServer(new TankRequestPacket(pos));
        }
        if (++quiet > GIVE_UP) {
            onClose(); // no word from the server
        }
    }

    /** Millibuckets a second in (true) or out over the readings kept. */
    private double rate(boolean in) {
        if (history.size() < 2) {
            return 0;
        }
        TankViewPacket a = history.peekFirst(), b = history.peekLast();
        long dt = b.time() - a.time();
        if (dt <= 0) {
            return 0;
        }
        long d = in ? b.summary().filled() - a.summary().filled() : b.summary().drained() - a.summary().drained();
        return Math.max(0, d) * 20.0 / dt;
    }

    private static String fluidName(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Fluid f = rl == null ? null : ForgeRegistries.FLUIDS.getValue(rl);
        return f == null ? id : f.getFluidType().getDescription().getString();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int px = (width - W) / 2, py = (height - H) / 2;
        g.fill(px, py, px + W, py + H, Ui.PANEL);
        Ui.frame(g, px, py, W, H, Ui.DIM);
        // the tier from the block the client sees (MB-60g): T1 keeps its title, T2 to T4 name theirs; the Pressure Sphere
        // (MB-60i, D358) is PRESSURE SPHERE in T4's colour
        var seen = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getBlockState(pos).getBlock();
        boolean sphere = seen instanceof com.mrgregles.bsp_mobile.construct.PressureSphereBlock;
        int tier = sphere ? 4 : seen instanceof com.mrgregles.bsp_mobile.construct.FuelTankBlock t ? t.tier() : 1, colour = TIERS[tier - 1];
        Ui.textTo(g, font, sphere ? Tr.t("tank.title_sphere") : tier > 1 ? Tr.t("tank.title_tier", tier) : Tr.t("tank.title"), px + 8, py + 8, colour, 1f, 150);
        FuelTankBlockEntity.Summary s = view == null ? null : view.summary();
        double in = rate(true), out = rate(false);
        // the flow line
        String[] boxes = {Tr.t("tank.pipes"), Tr.t("tank.tank"), Tr.t("tank.engines")};
        int[] bx = {px + 12, px + 100, px + 188};
        for (int i = 0; i < 3; i++) {
            g.fill(bx[i], py + 50, bx[i] + 56, py + 80, i == 1 ? colour : Ui.DIM);
            String label = Ui.fit(font, boxes[i], 52, 0.75f);
            Ui.text(g, font, label, bx[i] + 28 - Ui.width(font, label, 0.75f) / 2, py + 62, i == 1 ? Ui.INK : Ui.TEXT, 0.75f);
        }
        if (s != null && s.capacity() > 0) {
            // the tank's box shows its level as a darker band from the bottom
            int h = (int) Math.round(30.0 * s.amount() / s.capacity());
            g.fill(bx[1], py + 80 - h, bx[1] + 56, py + 80, 0x40000000);
        }
        long now = System.currentTimeMillis();
        arrow(g, px + 68, px + 100, py + 64, in > 0, now);
        arrow(g, px + 156, px + 188, py + 64, out > 0, now);
        centred(g, String.format(Locale.ROOT, "+%.0f mB/s", in), px + 84, py + 38, Ui.MUTED);
        centred(g, String.format(Locale.ROOT, "-%.0f mB/s", out), px + 172, py + 86, Ui.TEAL);
        // the rows
        String[][] rows = {
                {Tr.t("tank.fuel"), s == null ? "-" : s.fluid().isEmpty() ? Tr.t("tank.empty") : fluidName(s.fluid())},
                {Tr.t("tank.rating"), s == null || s.fluid().isEmpty() ? "-" : Tr.t("tank.per_mb", String.format(Locale.ROOT, "%.1f", s.worth()))},
                {Tr.t("tank.level"), s == null ? "-" : String.format(Locale.ROOT, "%,d / %,d mB", s.amount(), s.capacity())},
                {Tr.t("tank.fill"), String.format(Locale.ROOT, "+%.0f mB/s", in)},
                {Tr.t("tank.drain"), String.format(Locale.ROOT, "-%.0f mB/s", out)}};
        for (int i = 0; i < rows.length; i++) {
            int y = py + 104 + i * 10;
            Ui.textTo(g, font, rows[i][0], px + 12, y, Ui.MUTED, 0.75f, 76);
            String v = Ui.fit(font, rows[i][1], 150, 0.75f);
            Ui.text(g, font, v, px + 244 - Ui.width(font, v, 0.75f), y, Ui.TEXT, 0.75f);
        }
        if (s != null && s.tiles() > 1) {
            String t = Tr.t("tank.tiles", s.tiles());
            Ui.textRight(g, font, t, px + 248, py + 9, Ui.MUTED, 0.75f, 80); // clear of the title (150 wide)
        }
        Ui.key(g, font, Tr.t("tank.done"), px + 12, py + 154 - 2, 56, 12, Ui.DIM, Ui.TEXT, 0.75f);
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** An arrow between two boxes: four teal dashes moving along while fuel flows, still and dim when not. */
    private static void arrow(GuiGraphics g, int x0, int x1, int y, boolean flowing, long now) {
        int span = x1 - x0;
        for (int i = 0; i < 4; i++) {
            int d = flowing ? (int) ((now / 50 + i * 8) % 32) : i * 8;
            int x = x0 + d * span / 32;
            g.fill(x, y, x + 3, y + 2, flowing ? Ui.TEAL : Ui.DIM);
        }
        g.fill(x1 - 3, y - 2, x1, y + 4, flowing ? Ui.TEAL : Ui.DIM);
    }

    private void centred(GuiGraphics g, String s, int cx, int y, int colour) {
        s = Ui.fit(font, s, 80, 0.75f);
        Ui.text(g, font, s, cx - Ui.width(font, s, 0.75f) / 2, y, colour, 0.75f);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int px = (width - W) / 2, py = (height - H) / 2;
        if (mx >= px + 12 && mx < px + 68 && my >= py + 152 && my < py + 164) {
            onClose();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
