package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import com.mrgregles.bsp_mobile.construct.ThrottleBlockEntity;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import com.mrgregles.bsp_mobile.network.ThrottleActionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Throttle screen (MB-19b, C7; Look A Column of tools/preview/throttle_screen_concepts.html, DS51), opened from a
 * side of the throttle (D129). A 240 x 150 panel titled THROTTLE: the sixteen dye chips in a 4 x 4 grid (the chosen one
 * ringed, its name and CHANNEL under it); a tall value bar (teal, gold while HOLD steers it) with its percentage and -
 * and + under it, clicked or dragged to set the handle; HOLD ON/OFF; TARGET with the height and its own - and + (one
 * block, ten with Shift; dim while HOLD is off); DONE. Read from the throttle each frame; every change goes to the server.
 */
public class ThrottleScreen extends Screen {
    private static final int W = 240, H = 150, CHIP = 12, BAR_X = 100, BAR_Y = 22, BAR_W = 14, BAR_H = 90;
    private final BlockPos pos;
    private int px, py;
    private boolean dragging;

    private ThrottleScreen(BlockPos pos) {
        super(Component.literal(Tr.t("throttle.title")));
        this.pos = pos.immutable();
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new ThrottleScreen(pos));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private BlockState state() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : mc.level.getBlockState(pos);
    }

    @Override
    protected void init() {
        px = (width - W) / 2;
        py = (height - H) / 2;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        BlockState s = state();
        if (s == null || !(s.getBlock() instanceof ThrottleBlock)) {
            onClose(); // the throttle is gone
            return;
        }
        renderBackground(g);
        int ch = s.getValue(Channels.CONTROL_CHANNEL), level = s.getValue(ThrottleBlock.LEVEL);
        boolean hold = s.getValue(ThrottleBlock.HOLD);
        g.fill(px, py, px + W, py + H, Ui.PANEL);
        Ui.frame(g, px, py, W, H, Ui.DIM);
        Ui.textTo(g, font, Tr.t("throttle.title"), px + 10, py + 7, Ui.TEXT, 1f, W - 20);
        for (int i = 0; i < 16; i++) {
            int x = px + 10 + (i % 4) * 14, y = py + 22 + (i / 4) * 14;
            g.fill(x, y, x + CHIP, y + CHIP, 0xFF000000 | (Channels.colour(i) & 0xFFFFFF));
            if (i == ch) {
                Ui.frame(g, x - 1, y - 1, CHIP + 2, CHIP + 2, Ui.TEXT);
            }
        }
        centred(g, Ui.fit(font, Channels.name(ch).getString().toUpperCase(java.util.Locale.ROOT), 70, 0.75f), px + 36, py + 82, Ui.TEXT);
        centred(g, Tr.t("throttle.channel"), px + 36, py + 92, Ui.MUTED);
        g.fill(px + BAR_X, py + BAR_Y, px + BAR_X + BAR_W, py + BAR_Y + BAR_H, Ui.DIM);
        int filled = BAR_H * level / 10;
        g.fill(px + BAR_X, py + BAR_Y + BAR_H - filled, px + BAR_X + BAR_W, py + BAR_Y + BAR_H, hold ? Ui.GOLD : Ui.TEAL);
        centred(g, (level * 10) + "%", px + 107, py + 116, Ui.TEXT);
        Ui.key(g, font, "-", px + 86, py + 128, 18, 12, Ui.DIM, Ui.TEXT, 0.75f);
        Ui.key(g, font, "+", px + 110, py + 128, 18, 12, Ui.DIM, Ui.TEXT, 0.75f);
        Ui.textTo(g, font, Tr.t("throttle.hold"), px + 160, py + 22, Ui.MUTED, 0.75f, W - 164);
        Ui.key(g, font, Tr.t(hold ? "throttle.on" : "throttle.off"), px + 160, py + 32, 60, 12, hold ? Ui.TEAL : Ui.DIM, hold ? Ui.INK : Ui.TEXT, 0.75f);
        Ui.textTo(g, font, Tr.t("throttle.target"), px + 160, py + 54, Ui.MUTED, 0.75f, W - 164);
        double y = Minecraft.getInstance().level.getBlockEntity(pos) instanceof ThrottleBlockEntity be ? be.holdY() : pos.getY();
        centred(g, hold ? Tr.t("throttle.metres", (int) Math.floor(y)) : "-", px + 190, py + 66, hold ? Ui.TEXT : Ui.MUTED);
        int dim = hold ? Ui.DIM : 0xFF1A1F27, dimText = hold ? Ui.TEXT : 0xFF4A5160;
        Ui.key(g, font, "-", px + 160, py + 78, 26, 12, dim, dimText, 0.75f);
        Ui.key(g, font, "+", px + 194, py + 78, 26, 12, dim, dimText, 0.75f);
        Ui.key(g, font, Tr.t("throttle.done"), px + 160, py + 128, 60, 12, Ui.DIM, Ui.TEXT, 0.75f);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void centred(GuiGraphics g, String s, int cx, int y, int colour) {
        s = Ui.fit(font, s, 70, 0.75f);
        Ui.text(g, font, s, cx - Ui.width(font, s, 0.75f) / 2, y, colour, 0.75f);
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        BlockState s = state();
        if (s == null || !(s.getBlock() instanceof ThrottleBlock)) {
            onClose();
            return true;
        }
        int level = s.getValue(ThrottleBlock.LEVEL);
        for (int i = 0; i < 16; i++) {
            if (in(mx, my, px + 10 + (i % 4) * 14, py + 22 + (i / 4) * 14, CHIP, CHIP)) {
                send(ThrottleBlock.Action.CHANNEL, i);
                return true;
            }
        }
        if (in(mx, my, px + BAR_X, py + BAR_Y, BAR_W, BAR_H)) {
            dragging = true;
            setFromBar(my, level);
            return true;
        }
        if (in(mx, my, px + 86, py + 128, 18, 12)) {
            send(ThrottleBlock.Action.LEVEL, level - 1);
        } else if (in(mx, my, px + 110, py + 128, 18, 12)) {
            send(ThrottleBlock.Action.LEVEL, level + 1);
        } else if (in(mx, my, px + 160, py + 32, 60, 12)) {
            send(ThrottleBlock.Action.HOLD, s.getValue(ThrottleBlock.HOLD) ? 0 : 1);
        } else if (in(mx, my, px + 160, py + 78, 26, 12)) {
            send(ThrottleBlock.Action.TARGET, hasShiftDown() ? -10 : -1);
        } else if (in(mx, my, px + 194, py + 78, 26, 12)) {
            send(ThrottleBlock.Action.TARGET, hasShiftDown() ? 10 : 1);
        } else if (in(mx, my, px + 160, py + 128, 60, 12)) {
            onClose();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        BlockState s = state();
        if (dragging && s != null && s.getBlock() instanceof ThrottleBlock) {
            setFromBar(my, s.getValue(ThrottleBlock.LEVEL));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    /** The handle from where the bar is held: the top is full. */
    private void setFromBar(double my, int now) {
        int level = (int) Math.round(Math.max(0, Math.min(1, (py + BAR_Y + BAR_H - my) / BAR_H)) * 10);
        if (level != now) {
            send(ThrottleBlock.Action.LEVEL, level);
        }
    }

    private void send(ThrottleBlock.Action action, int value) {
        MobileNetwork.CHANNEL.sendToServer(new ThrottleActionPacket(pos, action, value));
    }
}
