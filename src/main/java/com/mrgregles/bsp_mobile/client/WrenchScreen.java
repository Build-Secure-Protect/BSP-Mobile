package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.Wrench;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import com.mrgregles.bsp_mobile.network.WrenchActionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * The Engineer's Wrench pop-up (MB-19a, C8; Look C of tools/preview/wrench_binding_concepts.html, DS52; D111): a small
 * panel beside the crosshair with a leader line to it, the world still drawn and the camera held while it is open. The
 * part's name; the sixteen dye chips (click one to put the part on it, the ringed one again to give it back to the
 * helm); the channel's name, or PASSIVE: NO CHANNEL; STEER and REV, teal while on (MB-20g, D143); the LOOK
 * line (click for the next look where the family has more than one); and for an engine a FACE and TURN row (DR20, drawn
 * plainly until the design draws it; from T2). Esc, a click outside it, or sneak and right-click close it. What it shows
 * is read from the world each frame; what it does goes to the server, which checks it ({@link Wrench#apply}).
 */
public class WrenchScreen extends Screen {
    private static final int W = 184, H = 74, ROW = 14;
    private static final int[] TIER = {0xFFE0A040, 0xFFE0A040, 0xFFB7C27A, 0xFFFFD23A, 0xFF19D3B0, 0xFFFF8A3D};
    private static final float S = 0.75f;
    private final BlockPos pos;
    private final int tier;
    private int qx, qy, h;

    private WrenchScreen(BlockPos pos, int tier) {
        super(Component.literal(Tr.t("wrench.title")));
        this.pos = pos.immutable();
        this.tier = tier;
    }

    public static void open(BlockPos pos, int tier) {
        Minecraft.getInstance().setScreen(new WrenchScreen(pos, tier));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private Wrench.View view() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : Wrench.view(mc.level, pos);
    }

    private void layout(Wrench.View v) {
        h = H + (v.facing() != null ? ROW : 0);
        int[] at = PopupPlace.place(width, height, W, h); // beside the crosshair, never over it (MB-22f)
        qx = at[0];
        qy = at[1];
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Wrench.View v = view();
        if (v == null) {
            onClose(); // the part is gone
            return;
        }
        layout(v);
        int cx = width / 2, cy = height / 2;
        line(g, cx + 4, cy - 2, qx, qy + h - 6, Ui.TEAL);
        g.fill(qx, qy, qx + W, qy + h, 0xEB10151C);
        Ui.frame(g, qx, qy, W, h, Ui.DIM);
        g.fill(qx, qy, qx + 2, qy + h, TIER[Math.max(1, Math.min(5, tier))]);
        Ui.text(g, font, Ui.fit(font, Component.translatable(v.name()).getString(), W - 14, S), qx + 7, qy + 5, Ui.TEXT, S);
        boolean off = v.passive();
        for (int i = 0; i < 16; i++) {
            int x = qx + 7 + i * 11, y = qy + 16;
            int c = Channels.colour(i) & 0xFFFFFF;
            g.fill(x, y, x + 10, y + 10, (off ? 0x40000000 : 0xFF000000) | c);
            if (!off && v.channel() == i) {
                Ui.frame(g, x - 1, y - 1, 12, 12, Ui.TEXT);
            }
        }
        String channel = off ? Tr.t("wrench.passive") : Channels.name(v.channel()).getString().toUpperCase(java.util.Locale.ROOT);
        Ui.text(g, font, Ui.fit(font, channel, W - 14, S), qx + 7, qy + 30, off ? Ui.MUTED : Ui.TEXT, S);
        // STEER and REV (MB-20g, D143): teal while on, plain while off, dim on a part without them
        switchKey(g, Tr.t("wrench.steer"), qx + 7, v.thrusts(), v.steer());
        switchKey(g, Tr.t("wrench.rev"), qx + 79, v.thrusts(), v.rev());
        boolean looks = v.look() != null;
        String look = Tr.t("wrench.look", looks ? Component.translatable(v.look()).getString().toUpperCase(java.util.Locale.ROOT) : Tr.t("wrench.one_look"));
        Ui.text(g, font, Ui.fit(font, look, W - 50, S), qx + 7, qy + 60, looks ? Ui.TEXT : Ui.MUTED, S);
        if (looks) {
            String hint = Tr.t("wrench.click");
            Ui.textRight(g, font, hint, qx + W - 6, qy + 60, 0xFF5F6878, S, 40);
        }
        if (v.facing() != null) {
            boolean can = tier >= Wrench.TURN_TIER;
            int bg = can ? Ui.DIM : 0xFF1A1F27, fg = can ? Ui.TEXT : 0xFF4A5160;
            Ui.key(g, font, Tr.t("wrench.face", Component.translatable("direction.bsp_mobile." + v.facing().getSerializedName()).getString()), qx + 7, qy + 72, 66, 12, bg, fg, S);
            Ui.key(g, font, Tr.t("wrench.turn", v.turn()), qx + 79, qy + 72, 66, 12, bg, fg, S);
            if (!can) {
                Ui.textTo(g, font, Tr.t("wrench.from_tier", Wrench.TURN_TIER), qx + 151, qy + 74, Ui.MUTED, S, W - 151 - 4);
            }
        }
        String close = Tr.t("wrench.close");
        close = Ui.fit(font, close, width - 8, S);
        Ui.text(g, font, close, (width - Ui.width(font, close, S)) / 2, height - 22, 0xB3FFFFFF, S);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void switchKey(GuiGraphics g, String label, int x, boolean can, boolean on) {
        int bg = !can ? 0xFF1A1F27 : on ? Ui.TEAL : Ui.DIM, fg = !can ? 0xFF4A5160 : on ? Ui.INK : Ui.TEXT;
        Ui.key(g, font, label, x, qy + 42, 66, 12, bg, fg, S);
    }

    /** A thin line drawn a pixel at a time. */
    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int colour) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= n; i++) {
            int x = x0 + (x1 - x0) * i / Math.max(1, n), y = y0 + (y1 - y0) * i / Math.max(1, n);
            g.fill(x, y, x + 1, y + 1, colour);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        Wrench.View v = view();
        if (v == null) {
            onClose();
            return true;
        }
        layout(v);
        if (button == 1 && hasShiftDown()) {
            onClose(); // sneak and right-click
            return true;
        }
        if (mx < qx || mx >= qx + W || my < qy || my >= qy + h) {
            onClose(); // a click outside the panel
            return true;
        }
        int x = (int) mx - qx, y = (int) my - qy;
        if (!v.passive() && y >= 16 && y < 26 && x >= 7 && x < 7 + 16 * 11 && (x - 7) % 11 < 10) {
            int chip = (x - 7) / 11;
            send(Wrench.Action.CHANNEL, v.channel() == chip ? Channels.HELM : chip);
            return true;
        }
        if (v.thrusts() && y >= 42 && y < 54) {
            if (x >= 7 && x < 73) {
                send(Wrench.Action.STEER, 0);
                return true;
            }
            if (x >= 79 && x < 145) {
                send(Wrench.Action.REV, 0);
                return true;
            }
        }
        if (v.look() != null && y >= 57 && y < 68) {
            send(Wrench.Action.LOOK, 0);
            return true;
        }
        if (v.facing() != null && y >= 72 && y < 84) {
            if (x >= 7 && x < 73) {
                send(Wrench.Action.FACE, v.facing().get3DDataValue() + 1);
                return true;
            }
            if (x >= 79 && x < 145) {
                send(Wrench.Action.TURN, 0);
                return true;
            }
        }
        return true;
    }

    private void send(Wrench.Action action, int value) {
        MobileNetwork.CHANNEL.sendToServer(new WrenchActionPacket(pos, action, value));
    }
}
