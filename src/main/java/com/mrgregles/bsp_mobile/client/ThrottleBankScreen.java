package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.DualThrottleBlock;
import com.mrgregles.bsp_mobile.construct.DualThrottleBlockEntity;
import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import com.mrgregles.bsp_mobile.construct.ThrottleBlockEntity;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import com.mrgregles.bsp_mobile.network.ThrottleActionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * The fader screen (MB-50b, D287 C Faders; tools/preview/throttle_bank_screen_concepts.html), for a Throttle Bank
 * (opened from a side of a lever in a bank, that lever chosen, D288) and for the Dual Throttle (MB-50d, D294 A Two
 * Faders; tools/preview/dual_throttle_screen_concepts.html). A mixing desk: a fader per lever, left to right as they
 * stand, each with its label (1 to 9 on a bank, L and R on a Dual Throttle), a track to drag (the knob gold on HOLD, teal
 * on the chosen lever), its value 0 to 10, its channel chip (click for the next colour, right-click for the one before)
 * and a HOLD lamp to click. The bottom line names the chosen lever's channel and its target height with - and + (one
 * block, ten with Shift; dim while it is not on HOLD), and DONE. Every lever is still its own throttle (D281, D296): each
 * change goes to that lever through {@link ThrottleActionPacket}. Read from the blocks each frame; the layout is
 * {@link FaderLayout}.
 */
public class ThrottleBankScreen extends Screen {
    /** The room for the target's text left of its keys; the channel's name has the rest of the line. */
    private static final int TARGET_W = 38;
    private static final int KNOB = 0xFF8F96A0, TICK = 0xFF3A404C, OFF = 0xFF1A1F27, OFF_TEXT = 0xFF4A5160;

    /** The levers the screen shows, read afresh each frame. */
    private interface Source {
        /** Reads the levers now; false when none is left. */
        boolean scan(ClientLevel level);

        int count();

        /** Lever {@code i}'s level, HOLD, channel and hold height; null when it is gone. */
        Lever lever(ClientLevel level, int i);

        String label(int i);

        String title();

        void send(int i, ThrottleBlock.Action action, int value);

        /** Lever {@code i} is now the chosen one. */
        default void choose(int i) {}

        /** Where the chosen lever stands now (after a scan), given where it stood. */
        default int follow(int chosen) {
            return chosen;
        }
    }

    private record Lever(int level, boolean hold, int channel, double holdY) {}

    /** A Throttle Bank: its levers by position, the chosen one followed as the bank changes. */
    private static final class Bank implements Source {
        /** The chosen lever, which the bank is found from. */
        private BlockPos anchor;
        private List<BlockPos> levers = List.of();

        Bank(BlockPos pos) {
            anchor = pos.immutable();
        }

        @Override
        public boolean scan(ClientLevel level) {
            List<BlockPos> now = ThrottleBlock.bank(level, anchor);
            if (now.isEmpty()) {
                for (BlockPos p : levers) {
                    now = ThrottleBlock.bank(level, p);
                    if (!now.isEmpty()) {
                        break; // the chosen lever went: the rest of the bank stays on screen
                    }
                }
            }
            levers = now;
            return !now.isEmpty();
        }

        @Override
        public void choose(int i) {
            anchor = levers.get(i);
        }

        /** The chosen lever's place in the bank now; where it was (within the bank) when it went. */
        @Override
        public int follow(int chosen) {
            int i = levers.indexOf(anchor);
            return i >= 0 ? i : Math.max(0, Math.min(levers.size() - 1, chosen));
        }

        @Override
        public int count() {
            return levers.size();
        }

        int indexOf(BlockPos p) {
            return levers.indexOf(p);
        }

        @Override
        public Lever lever(ClientLevel level, int i) {
            BlockPos p = levers.get(i);
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof ThrottleBlock)) {
                return null;
            }
            double y = level.getBlockEntity(p) instanceof ThrottleBlockEntity be ? be.holdY() : p.getY();
            return new Lever(s.getValue(ThrottleBlock.LEVEL), s.getValue(ThrottleBlock.HOLD), s.getValue(Channels.CONTROL_CHANNEL), y);
        }

        @Override
        public String label(int i) {
            return String.valueOf(i + 1);
        }

        @Override
        public String title() {
            return Tr.t("throttle.bank.title");
        }

        @Override
        public void send(int i, ThrottleBlock.Action action, int value) {
            MobileNetwork.CHANNEL.sendToServer(new ThrottleActionPacket(levers.get(i), action, value));
        }
    }

    /** A Dual Throttle: its two levers, left and right. */
    private record Dual(BlockPos pos) implements Source {
        @Override
        public boolean scan(ClientLevel level) {
            return level.getBlockState(pos).getBlock() instanceof DualThrottleBlock && level.getBlockEntity(pos) instanceof DualThrottleBlockEntity;
        }

        @Override
        public int count() {
            return 2;
        }

        @Override
        public Lever lever(ClientLevel level, int i) {
            return level.getBlockEntity(pos) instanceof DualThrottleBlockEntity be ? new Lever(be.level(i), be.hold(i), be.channel(i), be.holdY(i)) : null;
        }

        @Override
        public String label(int i) {
            return Tr.t(i == DualThrottleBlock.LEFT ? "throttle.dual.left" : "throttle.dual.right");
        }

        @Override
        public String title() {
            return Tr.t("throttle.dual.title");
        }

        @Override
        public void send(int i, ThrottleBlock.Action action, int value) {
            MobileNetwork.CHANNEL.sendToServer(new ThrottleActionPacket(pos, i, action, value));
        }
    }

    private final Source source;
    private int chosen;
    private int px, py, w, shown = -1, dragging = -1, lastSent = -1;

    private ThrottleBankScreen(Source source, int chosen) {
        super(Component.literal(source.title()));
        this.source = source;
        this.chosen = chosen;
    }

    /** The bank {@code pos} stands in, that lever chosen. */
    public static void open(BlockPos pos) {
        Bank bank = new Bank(pos);
        ClientLevel level = Minecraft.getInstance().level;
        int at = level != null && bank.scan(level) ? Math.max(0, bank.indexOf(pos.immutable())) : 0;
        Minecraft.getInstance().setScreen(new ThrottleBankScreen(bank, at));
    }

    /** The Dual Throttle at {@code pos}, its left lever chosen. */
    public static void openDual(BlockPos pos) {
        Minecraft.getInstance().setScreen(new ThrottleBankScreen(new Dual(pos.immutable()), DualThrottleBlock.LEFT));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** The levers as they stand now; the layout again when their number changed. False when none is left. */
    private boolean scan() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !source.scan(level)) {
            return false;
        }
        int n = source.count();
        chosen = Math.max(0, Math.min(n - 1, source.follow(chosen)));
        source.choose(chosen);
        if (n != shown) {
            shown = n;
            w = FaderLayout.width(n);
            px = (width - w) / 2;
            py = (height - FaderLayout.H) / 2;
        }
        return true;
    }

    @Override
    protected void init() {
        shown = -1;
        if (!scan()) {
            onClose();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!scan()) {
            onClose(); // the levers are gone
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        renderBackground(g);
        int n = source.count();
        g.fill(px, py, px + w, py + FaderLayout.H, Ui.PANEL);
        Ui.frame(g, px, py, w, FaderLayout.H, Ui.DIM);
        Ui.textTo(g, font, source.title(), px + 8, py + 6, Ui.TEAL, 0.75f, w - 16);
        for (int i = 0; i < n; i++) {
            Lever l = source.lever(level, i);
            if (l == null) {
                continue;
            }
            boolean me = i == chosen;
            int mid = px + FaderLayout.middle(n, i);
            centred(g, source.label(i), mid, py + FaderLayout.NUMBER_Y, me ? Ui.TEAL : Ui.MUTED);
            int top = py + FaderLayout.TRACK_TOP;
            g.fill(mid - 2, top, mid + 2, top + FaderLayout.TRACK_H, Ui.SLOT);
            for (int k = 0; k <= 10; k++) {
                int ty = top + FaderLayout.TRACK_H * (10 - k) / 10;
                g.fill(mid - 6, ty, mid - 4, ty + 1, k % 5 == 0 ? Ui.MUTED : TICK);
            }
            int ky = py + FaderLayout.knobY(l.level());
            g.fill(mid - 6, ky, mid + 6, ky + 6, l.hold() ? Ui.GOLD : me ? Ui.TEAL : KNOB);
            g.fill(mid - 5, ky + 2, mid + 5, ky + 3, Ui.INK);
            centred(g, String.valueOf(l.level()), mid, py + FaderLayout.VALUE_Y, Ui.TEXT);
            int cx = mid - FaderLayout.CHIP / 2, cy = py + FaderLayout.CHIP_Y;
            g.fill(cx, cy, cx + FaderLayout.CHIP, cy + FaderLayout.CHIP, 0xFF000000 | (Channels.colour(l.channel()) & 0xFFFFFF));
            if (me) {
                Ui.frame(g, cx - 1, cy - 1, FaderLayout.CHIP + 2, FaderLayout.CHIP + 2, Ui.TEXT);
            }
            g.fill(cx, py + FaderLayout.LAMP_Y, cx + FaderLayout.CHIP, py + FaderLayout.LAMP_Y + FaderLayout.LAMP_H, l.hold() ? Ui.GOLD : Ui.DIM);
        }
        g.fill(px + 4, py + FaderLayout.LINE_Y, px + w - 4, py + FaderLayout.LINE_Y + 1, Ui.DIM);
        Lever c = source.lever(level, chosen);
        boolean hold = c != null && c.hold();
        int keysY = py + FaderLayout.KEYS_Y;
        if (c != null) {
            String name = source.label(chosen) + " " + Channels.name(c.channel()).getString().toUpperCase(java.util.Locale.ROOT);
            Ui.textTo(g, font, name, px + 8, keysY + 2, Ui.TEXT, 0.75f, w - 74 - TARGET_W - 4);
        }
        Ui.textRight(g, font, Tr.t("throttle.bank.target", hold ? String.valueOf((int) Math.floor(c.holdY())) : "-"), px + w - 64, keysY + 2,
                hold ? Ui.TEXT : Ui.MUTED, 0.75f, TARGET_W);
        int[] down = FaderLayout.targetDown(n), up = FaderLayout.targetUp(n), done = FaderLayout.done(n);
        Ui.key(g, font, "-", px + down[0], keysY, down[1], FaderLayout.KEY_H, hold ? Ui.DIM : OFF, hold ? Ui.TEXT : OFF_TEXT, 0.75f);
        Ui.key(g, font, "+", px + up[0], keysY, up[1], FaderLayout.KEY_H, hold ? Ui.DIM : OFF, hold ? Ui.TEXT : OFF_TEXT, 0.75f);
        Ui.key(g, font, Tr.t("throttle.done"), px + done[0], keysY, done[1], FaderLayout.KEY_H, Ui.DIM, Ui.TEXT, 0.75f);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void centred(GuiGraphics g, String s, int cx, int y, int colour) {
        s = Ui.fit(font, s, FaderLayout.COL, 0.75f);
        Ui.text(g, font, s, cx - Ui.width(font, s, 0.75f) / 2, y, colour, 0.75f);
    }

    private static boolean in(double x, double y, int[] key, int keysY) {
        return x >= key[0] && x < key[0] + key[1] && y >= keysY && y < keysY + FaderLayout.KEY_H;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!scan()) {
            onClose();
            return true;
        }
        ClientLevel level = Minecraft.getInstance().level;
        int n = source.count();
        double x = mx - px, y = my - py;
        if (in(x, y, FaderLayout.done(n), FaderLayout.KEYS_Y)) {
            onClose();
            return true;
        }
        if (in(x, y, FaderLayout.targetDown(n), FaderLayout.KEYS_Y)) {
            source.send(chosen, ThrottleBlock.Action.TARGET, hasShiftDown() ? -10 : -1);
            return true;
        }
        if (in(x, y, FaderLayout.targetUp(n), FaderLayout.KEYS_Y)) {
            source.send(chosen, ThrottleBlock.Action.TARGET, hasShiftDown() ? 10 : 1);
            return true;
        }
        int i = FaderLayout.columnAt(n, x, y);
        if (i < 0) {
            return super.mouseClicked(mx, my, button);
        }
        Lever l = source.lever(level, i);
        if (l == null) {
            return true;
        }
        chosen = i;
        source.choose(i);
        switch (FaderLayout.partAt(y)) {
            case FADER -> {
                if (button == 0) {
                    dragging = i;
                    lastSent = -1;
                    setFromTrack(i, y, l.level());
                }
            }
            case CHIP -> source.send(i, ThrottleBlock.Action.CHANNEL, (l.channel() + (button == 1 ? 15 : 1)) % 16);
            case HOLD -> source.send(i, ThrottleBlock.Action.HOLD, l.hold() ? 0 : 1);
            case COLUMN -> {}
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging >= 0 && dragging < source.count()) {
            Lever l = source.lever(Minecraft.getInstance().level, dragging);
            if (l != null) {
                setFromTrack(dragging, my - py, l.level());
            }
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging >= 0 && dragging < source.count()) {
            Lever l = source.lever(Minecraft.getInstance().level, dragging);
            int level = FaderLayout.levelAt(my - py); // where the fader was let go, even if a step on the way was dropped
            if (l != null && level != l.level()) {
                source.send(dragging, ThrottleBlock.Action.LEVEL, level);
            }
        }
        dragging = -1;
        return super.mouseReleased(mx, my, button);
    }

    private void setFromTrack(int i, double y, int now) {
        int level = FaderLayout.levelAt(y);
        if (level != now && level != lastSent) { // one ask a step, not one a frame while the server catches up
            lastSent = level;
            source.send(i, ThrottleBlock.Action.LEVEL, level);
        }
    }
}
