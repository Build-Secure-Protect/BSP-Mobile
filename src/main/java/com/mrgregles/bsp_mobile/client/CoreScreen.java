package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.ConstructState;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.MobileCoreItem;
import com.mrgregles.bsp_mobile.construct.Preflight;
import com.mrgregles.bsp_mobile.construct.Prices;
import com.mrgregles.bsp_mobile.network.CoreActionPacket;
import com.mrgregles.bsp_mobile.network.CoreViewPacket;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Mobile Core's screen (D16, R4): a teal panel of 320 x 200 with the tabs CORE, BLOCKS and UPGRADE (HELM and PLAN
 * closed until their tasks), drawn as the confirmed page {@code tools/preview/core_refined.html}. CORE: the name box,
 * the state, the allowance and tier, what was left out, the Aboard box, ASSEMBLE or RELEASE (release needs a second
 * click within three seconds) and SHOW OUTLINE. BLOCKS: the ledger of kinds with counts, refused kinds first in red.
 * UPGRADE: the tier ladder with each step's price, the coins the viewer carries, and BUY (a second click within three
 * seconds confirms; the server takes the coins with change). A lock (D32, Layout A): a LOCKED chip beside the state chip,
 * UNLOCK or STEAL at the right end of the key row, the actions greyed "locked" for those the lock does not admit, and a
 * thin red bar with the thief's name while a steal runs. The server decides; this screen only shows and asks.
 */
public class CoreScreen extends Screen {
    static final int W = 320, H = 200;
    private static final int PAD = 8, TAB_W = 40, TAB_H = 13, KEY_H = 14, ROW_H = 12;
    private static final float SMALL = 0.75f, TINY = 0.65f;
    private static final long SURE_MS = 3000;
    private static final int REFRESH_TICKS = 40, SAVE_DELAY_TICKS = 20;
    private static final int CORE = 0, BLOCKS = 1, UPGRADE = 2, HELM = 3, PLAN = 4;
    private static final int SURE_RELEASE = 1, SURE_LOCK = 2, SURE_BUY = 3;

    private CoreViewPacket view;
    private int tab = CORE;
    private long sureUntil;
    private int sureKey;
    private int refreshTicks = REFRESH_TICKS;
    private int listScroll;
    /** The HELM tab's info box shows the parts table (MB-19c, D130) or the notes. */
    private boolean helmTable = true;
    /** The pre-flight check is open over the HELM tab (MB-19d, DS48). */
    private boolean preflight;
    private final List<Ui.Hit> hits = new ArrayList<>();
    @Nullable
    private EditBox nameBox;
    @Nullable
    private EditBox cruiseBox;
    private String cruiseTyped = "";
    private String typed = "";
    private boolean dirty;
    private int dirtyTicks;
    /** A cruise height typed and not yet sent. */
    private boolean cruiseDirty;
    /** The Blocks tab's rows and the view they were built from. */
    private List<String[]> blockRows = List.of();
    private CoreViewPacket rowsFor;
    /** Ticks since the server last answered; the screen closes after {@link #QUIET_TICKS} (MB-22e, audit C12). */
    private int quietTicks;
    private static final int QUIET_TICKS = 100;
    private String note = "";
    private long noteUntil;

    public CoreScreen(CoreViewPacket view) {
        super(Component.literal(Tr.t("core.title")));
        this.view = view;
        this.typed = view.name();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    /** A fresh view from the server. */
    void accept(CoreViewPacket next) {
        view = next;
        if (!dirty && nameBox != null && !nameBox.isFocused() && !nameBox.getValue().equals(next.name())) {
            typed = next.name(); // first, so the box's responder sees nothing typed and sends no rename back (MB-22e, audit C9)
            nameBox.setValue(next.name());
        }
        if (nameBox != null) {
            nameBox.setEditable(next.admitted());
        }
        if (cruiseBox != null) {
            cruiseBox.setEditable(next.admitted());
            if (!cruiseBox.isFocused() && !Integer.toString(next.cruise()).equals(cruiseTyped)) {
                cruiseTyped = Integer.toString(next.cruise());
                cruiseBox.setValue(cruiseTyped);
            }
        }
        quietTicks = 0;
        if (!next.note().isEmpty()) {
            note = next.note();
            noteUntil = System.currentTimeMillis() + SURE_MS;
        }
    }

    @Override
    protected void init() {
        super.init();
        nameBox = new EditBox(font, left() + PAD + 32, top() + 22, 120, 12, Component.literal(Tr.t("name")));
        nameBox.setMaxLength(MobileCoreBlockEntity.NAME_MAX);
        nameBox.setBordered(false);
        nameBox.setTextColor(Ui.TEXT);
        nameBox.setValue(typed);
        nameBox.setEditable(view.admitted());
        nameBox.setResponder(s -> {
            if (!s.equals(typed)) {
                typed = s;
                dirty = true;
                dirtyTicks = SAVE_DELAY_TICKS;
            }
        });
        nameBox.visible = tab == CORE;
        addRenderableWidget(nameBox);
        cruiseBox = new EditBox(font, left() + W - PAD - 40, top() + 22, 36, 12, Component.literal(Tr.t("plan.cruise")));
        cruiseBox.setMaxLength(3);
        cruiseBox.setBordered(false);
        cruiseBox.setTextColor(Ui.TEXT);
        cruiseBox.setFilter(s -> s.matches("[0-9]{0,3}"));
        cruiseTyped = Integer.toString(view.cruise());
        cruiseBox.setValue(cruiseTyped);
        cruiseBox.setEditable(view.admitted());
        cruiseBox.setResponder(s -> {
            if (!s.equals(cruiseTyped) && !s.isEmpty()) {
                cruiseTyped = s;
                cruiseDirty = true; // sent on Enter or when the box loses focus, never a keystroke at a time (MB-22e, audit C10)
            }
        });
        cruiseBox.visible = tab == PLAN;
        addRenderableWidget(cruiseBox);
    }

    @Override
    public void tick() {
        super.tick();
        if (dirty && --dirtyTicks <= 0) {
            dirty = false;
            send(CoreActionPacket.Action.RENAME, typed);
        }
        if (cruiseDirty && cruiseBox != null && !cruiseBox.isFocused()) {
            sendCruise();
        }
        if (--refreshTicks <= 0) {
            refreshTicks = REFRESH_TICKS;
            send(CoreActionPacket.Action.REFRESH, "");
        }
        if (++quietTicks > QUIET_TICKS) {
            onClose(); // the core is gone or out of reach: no stale figures and dead keys
        }
    }

    private void sendCruise() {
        cruiseDirty = false;
        send(CoreActionPacket.Action.PLAN_CRUISE, cruiseTyped);
    }

    private void send(CoreActionPacket.Action action, String text) {
        MobileNetwork.CHANNEL.sendToServer(new CoreActionPacket(view.pos(), action, text));
    }

    @Override
    public void onClose() {
        if (dirty) {
            dirty = false;
            send(CoreActionPacket.Action.RENAME, typed);
        }
        if (cruiseDirty) {
            sendCruise();
        }
        if (!ClientCore.keep()) {
            ClientCore.clearOutline();
        }
        super.onClose();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        hits.clear();
        int x = left(), y = top();
        g.fill(x, y, x + W, y + H, Ui.PANEL);
        Ui.frame(g, x - 1, y - 1, W + 2, H + 2, Ui.TEAL);
        // the header: title and tabs
        Ui.textTo(g, font, Tr.t("core.title").toUpperCase(Locale.ROOT), x + PAD, y + 6, Ui.TEAL, 1f, W - 2 * PAD - 5 * (TAB_W + 3));
        String[] tabs = {Tr.t("tab.core"), Tr.t("tab.blocks"), Tr.t("tab.upgrade"), Tr.t("tab.helm"), Tr.t("tab.plan")};
        int tx = x + W - PAD - tabs.length * TAB_W - (tabs.length - 1) * 3;
        for (int i = 0; i < tabs.length; i++) {
            boolean closed = i > PLAN, on = i == tab;
            int bx = tx + i * (TAB_W + 3);
            g.fill(bx, y + 5, bx + TAB_W, y + 5 + TAB_H, on ? Ui.TEAL : Ui.DIM);
            String s = Ui.fit(font, tabs[i].toUpperCase(Locale.ROOT), TAB_W - 4, TINY);
            int tw = Ui.width(font, s, TINY);
            Ui.text(g, font, s, bx + (TAB_W - tw) / 2, y + 9, on ? Ui.INK : closed ? 0xFF5A6270 : Ui.MUTED, TINY);
            if (!closed) {
                int which = i;
                hits.add(new Ui.Hit(bx, y + 5, TAB_W, TAB_H, () -> openTab(which)));
            }
        }
        if (nameBox != null) {
            nameBox.visible = tab == CORE;
        }
        if (cruiseBox != null) {
            cruiseBox.visible = tab == PLAN;
        }
        switch (tab) {
            case CORE -> drawCore(g, x, y);
            case BLOCKS -> drawBlocks(g, x, y);
            case HELM -> {
                drawHelm(g, x, y);
                if (preflight) {
                    drawPreflight(g);
                }
            }
            case PLAN -> drawPlan(g, x, y);
            default -> drawUpgrade(g, x, y);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void openTab(int which) {
        tab = which;
        preflight = false;
        listScroll = 0;
        sureUntil = 0;
    }

    /** Arms a key's SURE? step for three seconds. */
    private void arm(int which) {
        sureKey = which;
        sureUntil = System.currentTimeMillis() + SURE_MS;
    }

    private boolean armed(int which) {
        return sureKey == which && System.currentTimeMillis() < sureUntil;
    }

    /** m:ss from ticks. */
    private static String clock(int ticks) {
        int s = Math.max(0, ticks) / 20;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    /** A greyed action key with the "locked" hint beside it (D30). */
    private void lockedKey(GuiGraphics g, String label, int kx, int ky) {
        Ui.key(g, font, label, kx, ky, 64, KEY_H, Ui.DIM, 0xFF5A6270, SMALL);
        Ui.textTo(g, font, Tr.t("locked_hint"), kx + 68, ky + 4, Ui.VIOLET, TINY, 46); // clear of the next key
    }

    /** The server's answer to the last action, for a few seconds above the keys. */
    private void drawNote(GuiGraphics g, int x, int ky) {
        if (System.currentTimeMillis() < noteUntil && Tr.has("note." + note)) {
            Ui.text(g, font, Ui.fit(font, Tr.t("note." + note), W - 2 * PAD, TINY), x + PAD, ky - 9, note.startsWith("fail") ? Ui.BAD : Ui.OK, TINY);
        }
    }

    private ConstructState state() {
        return ConstructState.values()[Mth.clamp(view.state(), 0, ConstructState.values().length - 1)];
    }

    private void drawCore(GuiGraphics g, int x, int y) {
        ConstructState state = state();
        // the name row and the state chip
        Ui.textTo(g, font, Tr.t("name").toUpperCase(Locale.ROOT), x + PAD, y + 24, Ui.MUTED, TINY, 28);
        Ui.inset(g, x + PAD + 30, y + 20, 124, 15);
        String chip = switch (state) {
            case NOT_ASSEMBLED -> Tr.t("state.not_assembled");
            case PARKED -> Tr.t("state.parked");
            case LIVE -> Tr.t("state.live");
            case MOVING -> view.locked() ? Tr.t("state.moving_short") : Tr.t("state.moving", String.format(Locale.ROOT, "%.1f", view.speed()));
        };
        int chipColour = switch (state) {
            case NOT_ASSEMBLED -> Ui.MUTED;
            case PARKED -> Ui.TEAL;
            case LIVE, MOVING -> Ui.GOLD;
        };
        int right = x + W - PAD;
        if (view.locked()) {
            // the LOCKED chip (D32): violet, red while a steal runs
            int lockColour = view.stealLeft() > 0 ? Ui.BAD : Ui.VIOLET;
            String lockText = Ui.fit(font, Tr.t("state.locked", view.ownerName().isEmpty() ? "?" : view.ownerName()), 84, SMALL);
            int lw = Ui.width(font, lockText, SMALL) + 8;
            Ui.frame(g, right - lw, y + 21, lw, 13, lockColour);
            Ui.text(g, font, lockText, right - lw + 4, y + 24, lockColour, SMALL);
            right -= lw + 4;
        }
        String chipText = Ui.fit(font, chip, 130, SMALL);
        int cw = Ui.width(font, chipText, SMALL) + 8;
        Ui.frame(g, right - cw, y + 21, cw, 13, chipColour);
        Ui.text(g, font, chipText, right - cw + 4, y + 24, chipColour, SMALL);
        // the allowance box
        int bx = x + PAD, by = y + 40, bw = 194, bh = 108;
        Ui.inset(g, bx, by, bw, bh);
        Ui.textTo(g, font, Tr.t("allowance", MobileCoreItem.roman(view.tier())).toUpperCase(Locale.ROOT), bx + 6, by + 6, Ui.MUTED, TINY, bw - 12);
        String big = Gather.Result.shownCount(view.count(), view.unloaded());
        Ui.text(g, font, big, bx + 6, by + 15, view.tooMany() || view.unloaded() ? Ui.BAD : Ui.TEXT, 1.6f);
        Ui.text(g, font, Ui.fit(font, Tr.t("of_blocks", view.allowance()), bw - 12 - Ui.width(font, big, 1.6f) - 4, SMALL),
                bx + 6 + Ui.width(font, big, 1.6f) + 4, by + 21, Ui.MUTED, SMALL);
        int barW = bw - 12;
        g.fill(bx + 6, by + 34, bx + 6 + barW, by + 39, Ui.DIM);
        float frac = view.allowance() == 0 ? 0 : Math.min(1f, view.count() / (float) view.allowance());
        g.fill(bx + 6, by + 34, bx + 6 + Math.round(barW * frac), by + 39, view.tooMany() || view.unloaded() ? Ui.BAD : Ui.TEAL);
        int ly = by + 45;
        if (view.tooMany()) {
            for (String line : Ui.wrap(font, Tr.t("too_many", view.allowance()), bw - 12, SMALL)) {
                Ui.text(g, font, line, bx + 6, ly, Ui.BAD, SMALL);
                ly += 8;
            }
        } else if (view.unloaded()) {
            for (String line : Ui.wrap(font, Tr.t("note.fail.not_loaded"), bw - 12, SMALL)) {
                Ui.text(g, font, line, bx + 6, ly, Ui.BAD, SMALL);
                ly += 8;
            }
        } else if (!view.refused().isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (CoreViewPacket.Refused r : view.refused()) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(blockName(r.block())).append(' ').append(r.count());
            }
            for (String line : Ui.wrap(font, Tr.t("left_out", sb), bw - 12, SMALL)) {
                Ui.text(g, font, line, bx + 6, ly, Ui.BAD, SMALL);
                ly += 8;
            }
        } else {
            Ui.textTo(g, font, Tr.t("left_out_none"), bx + 6, ly, Ui.MUTED, SMALL, bw - 12);
            ly += 8;
        }
        String noteKey = switch (state) {
            case NOT_ASSEMBLED -> "note.idle";
            case PARKED -> "note.parked";
            case LIVE -> "note.live";
            case MOVING -> "note.moving";
        };
        for (String line : Ui.wrap(font, Tr.t(noteKey), bw - 12, TINY)) {
            Ui.text(g, font, line, bx + 6, ly + 2, Ui.MUTED, TINY);
            ly += 7;
        }
        // the Aboard box
        int ax = bx + bw + 6, aw = W - PAD - (ax - x);
        Ui.inset(g, ax, by, aw, bh);
        Ui.textTo(g, font, Tr.t("aboard").toUpperCase(Locale.ROOT), ax + 6, by + 6, Ui.MUTED, TINY, aw - 12);
        int ay = by + 15;
        String[] aboardLines = {Tr.t("aboard.totems", view.totems()), Tr.t("aboard.chests", view.chests(), view.machines()),
                Tr.t("owner", view.ownerName().isEmpty() ? "?" : view.ownerName()), Tr.t(view.locked() ? "helm.open_locked" : "helm.open")};
        for (int i = 0; i < aboardLines.length; i++) {
            Ui.text(g, font, Ui.fit(font, aboardLines[i], aw - 12, SMALL), ax + 6, ay, i < 2 ? Ui.TEXT : Ui.MUTED, SMALL);
            ay += 9;
        }
        if (view.totems() > 0) {
            // D34: a totem aboard caps the construct (enforced by the driving task)
            for (String line : Ui.wrap(font, Tr.t("aboard.totem_capped"), aw - 12, TINY)) {
                Ui.text(g, font, line, ax + 6, ay + 1, Ui.GOLD, TINY);
                ay += 7;
            }
        }
        // the keys
        int ky = y + H - PAD - KEY_H;
        int kx = x + PAD;
        boolean admitted = view.admitted();
        int mainW = 64;
        switch (state) {
            case NOT_ASSEMBLED -> {
                if (admitted) {
                    Ui.key(g, font, Tr.t("key.assemble"), kx, ky, 64, KEY_H, Ui.TEAL, Ui.INK, SMALL);
                    hits.add(new Ui.Hit(kx, ky, 64, KEY_H, () -> send(CoreActionPacket.Action.ASSEMBLE, "")));
                } else {
                    lockedKey(g, Tr.t("key.assemble"), kx, ky);
                    mainW = 104;
                }
            }
            case PARKED, LIVE -> {
                if (!admitted) {
                    lockedKey(g, Tr.t("key.release"), kx, ky);
                    mainW = 104;
                } else if (armed(SURE_RELEASE)) {
                    mainW = 80;
                    Ui.key(g, font, Tr.t("key.sure"), kx, ky, 80, KEY_H, Ui.SURE_BG, Ui.SURE_FG, SMALL);
                    Ui.frame(g, kx, ky, 80, KEY_H, Ui.SURE_LINE);
                    hits.add(new Ui.Hit(kx, ky, 80, KEY_H, () -> {
                        sureUntil = 0;
                        send(CoreActionPacket.Action.RELEASE, "");
                    }));
                } else {
                    Ui.key(g, font, Tr.t("key.release"), kx, ky, 64, KEY_H, Ui.DIM, Ui.TEXT, SMALL);
                    hits.add(new Ui.Hit(kx, ky, 64, KEY_H, () -> arm(SURE_RELEASE)));
                }
            }
            case MOVING -> {
                Ui.key(g, font, Tr.t("key.release"), kx, ky, 64, KEY_H, Ui.DIM, 0xFF5A6270, SMALL);
                Ui.textTo(g, font, Tr.t(admitted ? "stop_first" : "locked_hint"), kx + 68, ky + 4, admitted ? Ui.MUTED : Ui.VIOLET, TINY, 36);
                mainW = 104;
            }
        }
        int ox = kx + mainW + 14;
        Ui.ghostKey(g, font, Tr.t("key.outline"), ox, ky, 72, KEY_H, ClientCore.keep() ? Ui.TEAL : Ui.MUTED, SMALL);
        hits.add(new Ui.Hit(ox, ky, 72, KEY_H, () -> ClientCore.setKeep(!ClientCore.keep())));
        // the lock's own key at the right end (D29 UNLOCK for those admitted, D31 STEAL for anyone else)
        if (view.locked()) {
            int lw = 64, lx = x + W - PAD - lw;
            if (view.stealLeft() > 0) {
                Ui.key(g, font, Tr.t("key.stealing"), lx, ky, lw, KEY_H, Ui.SURE_BG, Ui.SURE_FG, SMALL);
                Ui.frame(g, lx, ky, lw, KEY_H, Ui.SURE_LINE);
            } else if (admitted) {
                if (armed(SURE_LOCK)) {
                    lw = 84;
                    lx = x + W - PAD - lw;
                    Ui.key(g, font, Tr.t("key.sure_unlock"), lx, ky, lw, KEY_H, Ui.SURE_BG, Ui.SURE_FG, SMALL);
                    Ui.frame(g, lx, ky, lw, KEY_H, Ui.SURE_LINE);
                    hits.add(new Ui.Hit(lx, ky, lw, KEY_H, () -> {
                        sureUntil = 0;
                        send(CoreActionPacket.Action.UNLOCK, "");
                    }));
                } else {
                    Ui.ghostKey(g, font, Tr.t("key.unlock"), lx, ky, lw, KEY_H, Ui.VIOLET, SMALL);
                    hits.add(new Ui.Hit(lx, ky, lw, KEY_H, () -> arm(SURE_LOCK)));
                }
            } else {
                if (armed(SURE_LOCK)) {
                    lw = 84;
                    lx = x + W - PAD - lw;
                    Ui.key(g, font, Tr.t("key.sure_steal"), lx, ky, lw, KEY_H, Ui.SURE_BG, Ui.SURE_FG, SMALL);
                    Ui.frame(g, lx, ky, lw, KEY_H, Ui.SURE_LINE);
                    hits.add(new Ui.Hit(lx, ky, lw, KEY_H, () -> {
                        sureUntil = 0;
                        send(CoreActionPacket.Action.STEAL, "");
                    }));
                } else {
                    Ui.key(g, font, Tr.t("key.steal"), lx, ky, lw, KEY_H, Ui.DIM, Ui.BAD, SMALL);
                    hits.add(new Ui.Hit(lx, ky, lw, KEY_H, () -> arm(SURE_LOCK)));
                }
            }
        }
        // the steal's progress, seen by everyone with the screen open
        if (view.locked() && view.stealLeft() > 0 && view.stealTotal() > 0) {
            int sw = W - 2 * PAD;
            g.fill(x + PAD, ky - 23, x + PAD + sw, ky - 20, Ui.DIM);
            float done = 1f - view.stealLeft() / (float) view.stealTotal();
            g.fill(x + PAD, ky - 23, x + PAD + Math.round(sw * done), ky - 20, Ui.BAD);
            String left = clock(view.stealLeft());
            String line = view.stealOutside() ? Tr.t("steal.paused", view.thiefName(), left) : Tr.t("steal.line", view.thiefName(), left);
            Ui.text(g, font, Ui.fit(font, line, sw, TINY), x + PAD, ky - 18, Ui.BAD, TINY);
        }
        drawNote(g, x, ky);
    }

    private void drawBlocks(GuiGraphics g, int x, int y) {
        Ui.text(g, font, Ui.fit(font, Tr.t("blocks.header", Gather.Result.shownCount(view.count(), view.unloaded()), view.allowance(), view.kinds().size()).toUpperCase(Locale.ROOT), 220, TINY),
                x + PAD, y + 24, Ui.MUTED, TINY);
        int refusedCount = view.refused().stream().mapToInt(CoreViewPacket.Refused::count).sum();
        if (refusedCount > 0) {
            String s = Tr.t("blocks.left_out", refusedCount).toUpperCase(Locale.ROOT);
            Ui.textRight(g, font, s, x + W - PAD, y + 24, Ui.BAD, TINY, W - 2 * PAD - 224);
        }
        int lx = x + PAD, ly = y + 34, lw = W - 2 * PAD - 6, lh = H - 34 - PAD - 22;
        Ui.inset(g, lx, ly, lw, lh);
        if (rowsFor != view) {
            // the rows, worked out once a view rather than every frame: up to 1,024 names looked up (MB-22f, audit F1)
            List<String[]> built = new ArrayList<>();
            for (CoreViewPacket.Refused r : view.refused()) {
                built.add(new String[]{blockName(r.block()) + " · " + reason(r.reason()), Integer.toString(r.count()), "bad"});
            }
            for (CoreViewPacket.Kind k : view.kinds()) {
                built.add(new String[]{blockName(k.block()), Integer.toString(k.count()), ""});
            }
            blockRows = built;
            rowsFor = view;
        }
        List<String[]> rows = blockRows;
        int visible = lh / ROW_H;
        listScroll = Mth.clamp(listScroll, 0, Math.max(0, rows.size() - visible));
        Ui.scissor(g, lx, ly, lx + lw, ly + lh);
        for (int i = listScroll; i < Math.min(rows.size(), listScroll + visible); i++) {
            int ry = ly + (i - listScroll) * ROW_H;
            if (i > listScroll) {
                g.fill(lx + 1, ry, lx + lw - 1, ry + 1, Ui.ROW_LINE);
            }
            boolean bad = rows.get(i)[2].equals("bad");
            Ui.text(g, font, Ui.fit(font, rows.get(i)[0], lw - 40, SMALL), lx + 6, ry + 3, bad ? Ui.SURE_FG : Ui.TEXT, SMALL);
            String n = rows.get(i)[1];
            Ui.text(g, font, n, lx + lw - 6 - Ui.width(font, n, SMALL), ry + 3, bad ? Ui.BAD : Ui.TEAL, SMALL);
        }
        g.disableScissor();
        // the scroll bar
        int sx = lx + lw + 2;
        g.fill(sx, ly, sx + 4, ly + lh, Ui.DIM);
        if (rows.size() > visible) {
            int th = Math.max(8, lh * visible / rows.size());
            int ty = ly + (lh - th) * listScroll / Math.max(1, rows.size() - visible);
            g.fill(sx, ty, sx + 4, ty + th, Ui.MUTED);
        }
        int fy = ly + lh + 4;
        for (String line : Ui.wrap(font, Tr.t("blocks.footer"), W - 2 * PAD, TINY)) {
            Ui.text(g, font, line, x + PAD, fy, Ui.MUTED, TINY);
            fy += 7;
        }
    }

    private void drawUpgrade(GuiGraphics g, int x, int y) {
        Ui.textTo(g, font, Tr.t("upgrade.header").toUpperCase(Locale.ROOT), x + PAD, y + 24, Ui.MUTED, TINY, W - 2 * PAD);
        int lx = x + PAD, ly = y + 34, lw = W - 2 * PAD, rowH = 16;
        int tiers = Math.max(1, view.tiers());
        Ui.inset(g, lx, ly, lw, tiers * rowH + 2);
        for (int t = 1; t <= tiers; t++) {
            int ry = ly + 1 + (t - 1) * rowH;
            boolean cur = t == view.tier();
            if (cur) {
                g.fill(lx + 1, ry, lx + lw - 1, ry + rowH, 0xFF132A28);
                g.fill(lx + 1, ry, lx + 3, ry + rowH, Ui.TEAL);
            } else if (t > 1) {
                g.fill(lx + 1, ry, lx + lw - 1, ry + 1, Ui.ROW_LINE);
            }
            for (int p = 0; p < tiers; p++) {
                g.fill(lx + 8 + p * 9, ry + 5, lx + 15 + p * 9, ry + 10, p < t ? Ui.TEAL : Ui.DIM);
            }
            Ui.textTo(g, font, Tr.t("upgrade.tier", MobileCoreItem.roman(t)), lx + 8 + tiers * 9 + 6, ry + 4, Ui.TEXT, SMALL, 52);
            String blocks = t == view.tier() ? Tr.t("upgrade.blocks", view.allowance()) : t == view.tier() + 1 ? Tr.t("upgrade.blocks", view.nextAllowance()) : "";
            Ui.textTo(g, font, blocks, lx + 8 + tiers * 9 + 60, ry + 4, Ui.MUTED, SMALL, lw - 8 - tiers * 9 - 60 - 132);
            if (cur) {
                Ui.textRight(g, font, Tr.t("upgrade.this"), lx + lw - 8, ry + 4, Ui.TEAL, SMALL, 120);
            } else if (t > view.tier()) {
                Prices.Coins p = price(t);
                if (!p.isNone()) {
                    String s = Ui.fit(font, coinsText(p), 120, SMALL);
                    Ui.text(g, font, s, lx + lw - 8 - Ui.width(font, s, SMALL), ry + 4, t == view.tier() + 1 ? Ui.TEXT : Ui.MUTED, SMALL);
                }
            }
        }
        // the coins the viewer carries, and what the next step needs
        boolean top = view.tier() >= tiers;
        Prices.Coins next = top ? Prices.Coins.NONE : price(view.tier() + 1);
        boolean enough = view.admitted() && view.coins() && !next.isNone() && view.worth() >= next.value();
        int fy = ly + tiers * rowH + 8;
        String carried = view.carried().isEmpty() ? Tr.t("upgrade.carried_none") : Tr.t("upgrade.carried", carriedText(view.carried()));
        Ui.text(g, font, Ui.fit(font, carried, lw, SMALL), lx, fy, enough ? Ui.TEAL : Ui.TEXT, SMALL);
        fy += 10;
        String hint = !view.admitted() ? Tr.t("upgrade.locked") : !view.coins() ? Tr.t("upgrade.no_coins") : top ? Tr.t("upgrade.at_top")
                : enough ? Tr.t("upgrade.enough") : Tr.t("upgrade.short");
        for (String line : Ui.wrap(font, hint, lw, TINY)) {
            Ui.text(g, font, line, lx, fy, Ui.MUTED, TINY);
            fy += 7;
        }
        // BUY, with SURE? (two clicks within three seconds, as RELEASE)
        int ky = y + H - PAD - KEY_H;
        String roman = MobileCoreItem.roman(Math.min(tiers, view.tier() + 1));
        if (top) {
            Ui.key(g, font, Tr.t("upgrade.top"), lx, ky, 100, KEY_H, Ui.DIM, 0xFF5A6270, SMALL);
        } else if (!enough) {
            Ui.key(g, font, Tr.t("upgrade.key", roman), lx, ky, 100, KEY_H, Ui.DIM, 0xFF5A6270, SMALL);
        } else if (armed(SURE_BUY)) {
            Ui.key(g, font, Tr.t("upgrade.sure", roman), lx, ky, 120, KEY_H, Ui.SURE_BG, Ui.SURE_FG, SMALL);
            Ui.frame(g, lx, ky, 120, KEY_H, Ui.SURE_LINE);
            hits.add(new Ui.Hit(lx, ky, 120, KEY_H, () -> {
                sureUntil = 0;
                send(CoreActionPacket.Action.UPGRADE, "");
            }));
        } else {
            Ui.key(g, font, Tr.t("upgrade.key", roman), lx, ky, 100, KEY_H, Ui.TEAL, Ui.INK, SMALL);
            hits.add(new Ui.Hit(lx, ky, 100, KEY_H, () -> arm(SURE_BUY)));
        }
        drawNote(g, x, ky);
    }

    /** The price of reaching {@code tier}, from the view's ladder (Tier I to II first). */
    private Prices.Coins price(int tier) {
        int i = tier - 2;
        return i < 0 || i >= view.prices().size() ? Prices.Coins.NONE : view.prices().get(i);
    }

    /** "6 Gold Shatter Coins", "1 Illyrium Shatter Coin". */
    private static String coinsText(Prices.Coins c) {
        String name = Tr.t("coin." + c.tier());
        return c.count() == 1 ? Tr.t("coins.one", c.count(), name) : Tr.t("coins.many", c.count(), name);
    }

    /** "1 Diamond, 2 Gold" for the coins-carried line. */
    private static String carriedText(List<Prices.Coins> list) {
        StringBuilder sb = new StringBuilder();
        for (Prices.Coins c : list) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(c.count()).append(' ').append(Tr.t("coin." + c.tier()));
        }
        return sb.toString();
    }

    /** Tonnes with one decimal below ten, whole above. */
    private static String tonnes(double t) {
        return String.format(Locale.ROOT, t < 10 ? "%.1f" : "%.0f", t);
    }

    /** The HELM tab (D42, Layout 1): speed, heading and driver readouts, the helms and the anchor, one key. */
    private void drawHelm(GuiGraphics g, int x, int y) {
        ConstructState state = state();
        boolean assembled = state != ConstructState.NOT_ASSEMBLED;
        String header = Tr.t(state == ConstructState.MOVING ? "helm.header_way" : "helm.header_still", view.name());
        Ui.text(g, font, Ui.fit(font, header.toUpperCase(Locale.ROOT), W - 2 * PAD, TINY), x + PAD, y + 24, Ui.MUTED, TINY);
        int bx = x + PAD, by = y + 34, bw = (W - 2 * PAD - 12) / 3, bh = 44;
        Ui.inset(g, bx, by, bw, bh);
        Ui.textTo(g, font, Tr.t("helm.speed").toUpperCase(Locale.ROOT), bx + 6, by + 5, Ui.MUTED, TINY, bw - 12);
        Ui.text(g, font, String.format(Locale.ROOT, "%.1f", view.speed()), bx + 6, by + 13, state == ConstructState.MOVING ? Ui.GOLD : Ui.TEXT, 1.6f);
        Ui.text(g, font, Ui.fit(font, Tr.t("helm.speed_unit", String.format(Locale.ROOT, "%.0f", view.topSpeed())), bw - 12, TINY), bx + 6, by + 33, Ui.MUTED, TINY);
        int hx = bx + bw + 6;
        Ui.inset(g, hx, by, bw, bh);
        Ui.textTo(g, font, Tr.t("helm.heading").toUpperCase(Locale.ROOT), hx + 6, by + 5, Ui.MUTED, TINY, bw - 12);
        Ui.textTo(g, font, view.heading() < 0 ? "-" : Tr.t("helm.degrees", view.heading()), hx + 6, by + 13, Ui.TEXT, 1.6f, bw - 12);
        if (view.heading() >= 0) {
            Ui.text(g, font, Ui.fit(font, Tr.t("compass." + compass(view.heading())), bw - 12, TINY), hx + 6, by + 33, Ui.MUTED, TINY);
        }
        int dx = hx + bw + 6;
        Ui.inset(g, dx, by, bw, bh);
        Ui.textTo(g, font, Tr.t("helm.driver").toUpperCase(Locale.ROOT), dx + 6, by + 5, Ui.MUTED, TINY, bw - 12);
        boolean driven = !view.driverName().isEmpty();
        Ui.text(g, font, Ui.fit(font, driven ? view.driverName() : Tr.t("helm.driver_none"), bw - 12, 1f), dx + 6, by + 16, driven ? Ui.TEXT : Ui.MUTED, 1f);
        if (driven) {
            Ui.text(g, font, Ui.fit(font, Tr.t("helm.at_helm"), bw - 12, TINY), dx + 6, by + 33, Ui.MUTED, TINY);
        }
        int ly = by + bh + 6, lw = W - 2 * PAD, ky = y + H - PAD - KEY_H, lh = ky - 10 - ly;
        Ui.inset(g, bx, ly, lw, lh);
        List<String> lines = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        if (view.unloaded()) {
            lines.add(Tr.t("note.fail.not_loaded")); // the parts counted below are only those loaded (D177)
            colours.add(Ui.BAD);
        } else if (!assembled) {
            lines.add(Tr.t("helm.not_assembled"));
            colours.add(Ui.TEXT);
        }
        if (view.helms() == 0) {
            lines.add(Tr.t("helm.helms_none"));
        } else {
            lines.add(Tr.t("helm.helms", view.helms()) + " · " + Tr.t(view.locked() ? "helm.locked_drive" : "helm.anyone"));
        }
        colours.add(Ui.TEXT);
        // parked or live (B4): what MAKE LIVE means, in gold while parked
        lines.add(view.anchored() ? Tr.t("helm.parked") : Tr.t("helm.live"));
        colours.add(Ui.TEXT);
        if (assembled && view.anchored()) {
            lines.add(Tr.t("helm.live_hint"));
            colours.add(Ui.GOLD);
        }
        if (view.helms() > 0 && assembled) {
            lines.add(Tr.t("helm.forward"));
            colours.add(Ui.MUTED);
        }
        if (!view.driverName().isEmpty()) {
            // the keys the server receives from the engine, for the driver to check against what they press (B10)
            StringBuilder keys = new StringBuilder();
            String[] names = {"W", "S", "A", "D", Tr.t("helm.key_space"), Tr.t("helm.key_sprint"), Tr.t("helm.key_down")};
            for (int i = 0; i < names.length; i++) {
                if ((view.keys() & (1 << i)) != 0) {
                    keys.append(keys.length() == 0 ? "" : " · ").append(names[i]);
                }
            }
            lines.add(keys.length() == 0 ? Tr.t("helm.keys_none") : Tr.t("helm.keys", keys.toString()));
            colours.add(Ui.MUTED);
        }
        if (view.closedRegion()) {
            lines.add(Tr.t("helm.closed_region"));
            colours.add(Ui.TEXT);
        }
        if (view.engines() + view.floaters() + view.balloons() + view.wings() + view.jets() > 0) {
            lines.add(Tr.t("helm.parts", view.engines(), view.floaters(), view.balloons(), view.wings(), view.jets()));
        } else {
            lines.add(Tr.t("helm.parts_none"));
        }
        colours.add(Ui.TEXT);
        // the flight figures (MB-15a): weight, lift, thrust, balance, and how hard the lift is working
        boolean liftShort = assembled && view.liftCapacity() > 0 && view.liftCapacity() < view.mass();
        if (assembled) {
            String mass = tonnes(view.mass());
            CoreViewPacket.Flight flight = view.flight();
            if (view.liftCapacity() > 0) {
                lines.add(liftShort ? Tr.t("helm.lift_short", tonnes(view.liftCapacity()), mass) : Tr.t("helm.lift_holds", tonnes(view.liftCapacity()), mass));
                colours.add(liftShort ? Ui.GOLD : Ui.TEAL);
            }
            if (flight.thrust() > 0) {
                lines.add(Tr.t("helm.thrust", String.format(Locale.ROOT, "%.0f", flight.thrust()), mass));
                colours.add(Ui.TEXT);
            }
            if (flight.balance() >= 0.5) {
                lines.add(Tr.t("helm.balance", String.format(Locale.ROOT, "%.1f", flight.balance())));
                colours.add(flight.balance() >= 1.5 ? Ui.GOLD : Ui.MUTED);
            }
            if (flight.liftUse() >= 0) {
                lines.add(Tr.t("helm.lift_use", String.format(Locale.ROOT, "%.0f%%", Math.min(999, flight.liftUse() * 100))));
                colours.add(flight.liftUse() > 1 ? Ui.GOLD : Ui.MUTED);
            }
            if (flight.fuel() >= 0) {
                lines.add(flight.burn() > 0 ? Tr.t("helm.fuel_minutes", String.format(Locale.ROOT, "%.0f", flight.fuel()),
                        String.format(Locale.ROOT, "%.0f", flight.fuel() / flight.burn() / 60)) : Tr.t("helm.fuel", String.format(Locale.ROOT, "%.0f", flight.fuel())));
                colours.add(flight.fuel() <= 0 ? Ui.GOLD : Ui.TEXT);
                if (flight.starved() > 0) {
                    lines.add(Tr.t("helm.starved", flight.starved()));
                    colours.add(Ui.GOLD);
                }
            }
            if (flight.safeSpeed() > 0) {
                boolean strained = flight.strain() >= 0.8;
                lines.add(Tr.t(strained ? "helm.strain" : "helm.safe_speed", String.format(Locale.ROOT, "%.0f", flight.safeSpeed()),
                        String.format(Locale.ROOT, "%.0f%%", Math.min(999, flight.strain() * 100))));
                colours.add(strained ? Ui.GOLD : Ui.MUTED);
            }
            if (flight.rough() >= 0.05) {
                lines.add(Tr.t(flight.rough() >= 0.5 ? "helm.rough_strong" : "helm.rough"));
                colours.add(flight.rough() >= 0.5 ? Ui.GOLD : Ui.MUTED);
            }
            if (flight.aboveGround() >= 0) {
                lines.add(Tr.t("helm.ground", String.format(Locale.ROOT, "%.0f", flight.aboveGround())));
                colours.add(Ui.MUTED);
            }
            if (view.liftCapacity() > 0) {
                lines.add(view.ceiling() >= 0 ? Tr.t("helm.height", view.height(), view.ceiling()) : Tr.t("helm.height_free", view.height()));
                colours.add(Ui.TEXT);
            }
        }
        if (view.totems() > 0) {
            lines.add(Tr.t("helm.totem_cap", String.format(Locale.ROOT, "%.0f", view.topSpeed())));
            colours.add(Ui.TEXT);
        }
        boolean table = helmTable && !view.table().isEmpty();
        int ty = ly + 6;
        if (table) {
            drawTable(g, bx, ly, lw, lh);
            lines.clear();
        }
        for (int i = 0; i < lines.size(); i++) {
            for (String line : Ui.wrap(font, lines.get(i), lw - 12, SMALL)) {
                Ui.text(g, font, line, bx + 6, ty, colours.get(i), SMALL);
                ty += 9;
            }
        }
        // MAKE LIVE opens the pre-flight check, which makes it live (D133, in place of the SURE? step), or PARK (B4, D40 amended)
        if (assembled && view.admitted()) {
            if (!view.anchored()) {
                Ui.key(g, font, Tr.t("key.park"), bx, ky, 84, KEY_H, Ui.DIM, Ui.TEXT, SMALL);
                hits.add(new Ui.Hit(bx, ky, 84, KEY_H, () -> send(CoreActionPacket.Action.ANCHOR, "down")));
            } else {
                Ui.key(g, font, Tr.t("key.make_live"), bx, ky, 84, KEY_H, Ui.DIM, Ui.TEXT, SMALL);
                hits.add(new Ui.Hit(bx, ky, 84, KEY_H, () -> preflight = true));
            }
        } else {
            Ui.key(g, font, Tr.t(view.anchored() ? "key.make_live" : "key.park"), bx, ky, 84, KEY_H, Ui.DIM, 0xFF5A6270, SMALL);
            if (assembled) {
                Ui.textTo(g, font, Tr.t("locked_hint"), bx + 88, ky + 4, Ui.VIOLET, TINY, 40);
            }
        }
        // CHECK: the pre-flight check on asking, live or parked (DS48)
        if (!view.checks().isEmpty()) {
            int cw = 56, cx = x + W - PAD - 64 - 6 - cw;
            Ui.key(g, font, Tr.t("key.check"), cx, ky, cw, KEY_H, Ui.DIM, Ui.TEXT, SMALL);
            hits.add(new Ui.Hit(cx, ky, cw, KEY_H, () -> preflight = true));
            // OVERLAY: the build overlay for this construct, on or off (MB-19f, D137); lit while it shows
            int ox = cx - 6 - cw;
            boolean on = BuildOverlayRenderer.showing();
            Ui.key(g, font, Tr.t("helm.overlay"), ox, ky, cw, KEY_H, on ? Ui.TEAL : Ui.DIM, on ? Ui.INK : Ui.TEXT, SMALL);
            hits.add(new Ui.Hit(ox, ky, cw, KEY_H, () -> send(CoreActionPacket.Action.OVERLAY, "")));
        }
        // PARTS or DETAILS: which the info box shows (D130)
        if (!view.table().isEmpty()) {
            int tw = 64, tx = x + W - PAD - tw;
            Ui.key(g, font, Tr.t(helmTable ? "helm.show_details" : "helm.show_parts"), tx, ky, tw, KEY_H, Ui.DIM, Ui.TEXT, SMALL);
            hits.add(new Ui.Hit(tx, ky, tw, KEY_H, () -> {
                helmTable = !helmTable;
                listScroll = 0;
            }));
        }
        drawNote(g, x, ky);
    }

    private static final String[] KINDS = {"engine", "jet", "wing", "balloon", "pontoon", "propeller", "paddlewheel", "marine", "rotor", "rudder", "elevator", "aileron", "flap", "ships_rudder", "rigid_cell"};

    /**
     * The pre-flight check (MB-19d, C3, DS48 Look B): a 260-wide panel in the middle over the dimmed screen, every
     * check with a tick (teal) or a cross (red when the construct would fall or stand still, gold when something is
     * wasted) and a failing one's hint under it; MAKE LIVE (teal, all passing) or MAKE LIVE ANYWAY (gold) for a parked
     * construct its viewer may drive, and BACK. While it is open only its keys answer.
     */
    private void drawPreflight(GuiGraphics g) {
        hits.clear();
        List<CoreViewPacket.Check> checks = view.checks();
        if (checks.isEmpty()) {
            preflight = false; // released or broken up while open
            return;
        }
        g.fill(0, 0, width, height, 0x59000000);
        int w = 260, h = 30 + checks.size() * 18 + 26, px = (width - w) / 2, py = (height - h) / 2;
        g.fill(px, py, px + w, py + h, 0xE610151C);
        Ui.frame(g, px, py, w, h, Ui.DIM);
        Ui.textTo(g, font, Tr.t("preflight.title"), px + 8, py + 6, Ui.TEAL, SMALL, w - 16);
        boolean failing = false;
        Preflight.Check[] all = Preflight.Check.values();
        for (int i = 0; i < checks.size(); i++) {
            CoreViewPacket.Check c = checks.get(i);
            Preflight.Check which = all[Mth.clamp(c.check(), 0, all.length - 1)];
            String id = which.name().toLowerCase(Locale.ROOT);
            int ry = py + 22 + i * 18;
            int mark = c.ok() ? Ui.TEAL : which.red() ? Ui.BAD : Ui.GOLD;
            g.fill(px + 8, ry + 1, px + 15, ry + 8, mark);
            Ui.text(g, font, c.ok() ? "v" : "x", px + 10, ry + 2, Ui.INK, TINY);
            Ui.text(g, font, Ui.fit(font, Tr.t("preflight." + id), w - 28, SMALL), px + 20, ry + 1, c.ok() ? Ui.MUTED : Ui.TEXT, SMALL);
            if (!c.ok()) {
                failing = true;
                Ui.text(g, font, Ui.fit(font, hint(which, c), w - 28, TINY), px + 20, ry + 10, Ui.MUTED, TINY);
            }
        }
        int by = py + h - 18;
        if (view.anchored() && view.admitted()) {
            String label = Tr.t(failing ? "preflight.anyway" : "key.make_live");
            Ui.key(g, font, label, px + 8, by, 110, 13, failing ? Ui.GOLD : Ui.TEAL, Ui.INK, SMALL);
            hits.add(new Ui.Hit(px + 8, by, 110, 13, () -> {
                preflight = false;
                send(CoreActionPacket.Action.ANCHOR, "up");
            }));
        }
        Ui.key(g, font, Tr.t("preflight.back"), px + w - 70, by, 62, 13, Ui.DIM, Ui.TEXT, SMALL);
        hits.add(new Ui.Hit(px + w - 70, by, 62, 13, () -> preflight = false));
    }

    /** A failing check's one line of what to do. */
    private static String hint(Preflight.Check which, CoreViewPacket.Check c) {
        return switch (which) {
            case LIFT -> Tr.t("preflight.lift_hint", c.a());
            case CANCEL -> Tr.t("preflight.cancel_hint", c.a(), Channels.name(Mth.clamp(c.b(), 0, 15)).getString());
            case TANK -> c.a() > 0 ? Tr.t("preflight.tank_hint", c.a()) : Tr.t("preflight.tank_dry_hint", c.b());
            case FUEL -> c.a() > 0 ? Tr.t("preflight.fuel_bus_hint") : Tr.t("preflight.fuel_hint");
            case DISC -> c.a() > 0 ? Tr.t("preflight.disc_hint", c.a()) : Tr.t("preflight.disc_engine_hint", c.b());
        };
    }

    /**
     * The parts table (MB-19c, C4, DS49 Look A) in the HELM tab's info box: the FUEL line, the column heads, a row per
     * thrusting or lifting part (kind and number, its channel's dye or a dash, its output, its health: teal, gold under
     * half, red under a quarter; every other row on the slot colour), scrolling with a bar when long; the WEATHER line
     * at the foot.
     */
    private void drawTable(GuiGraphics g, int bx, int ly, int lw, int lh) {
        CoreViewPacket.Flight f = view.flight();
        int lx = bx + 6;
        if (f.busFill() >= 0 && f.fuel() >= 0) {
            // BUS: the energy bus where a machine is aboard or charge is left (MB-60b, D327)
            Ui.textTo(g, font, Tr.t("helm.bus_label"), lx, ly + 5, Ui.MUTED, TINY, 28);
            // low as the HUD's warning: the bus and the tanks behind it both low
            boolean low = f.starved() > 0 || ((f.busFill() < 0.25 || (f.busMinutes() >= 0 && f.busMinutes() < 2)) && f.fill() < 0.25);
            int bar = 70;
            g.fill(lx + 30, ly + 6, lx + 30 + bar, ly + 10, Ui.DIM);
            g.fill(lx + 30, ly + 6, lx + 30 + (int) Math.round(bar * Math.min(1, f.busFill())), ly + 10, low ? Ui.GOLD : Ui.TEAL);
            String pct = Math.round(f.busFill() * 100) + "%";
            String in = String.format(Locale.ROOT, "%.0f", f.feIn()), out = String.format(Locale.ROOT, "%.0f", f.feOut());
            String text = f.busMinutes() >= 0
                    ? Tr.t("helm.bus_drawing", pct, String.format(Locale.ROOT, "%.0f", f.busMinutes()), in, out)
                    : Tr.t("helm.bus_idle", pct, in, out);
            if (f.starved() > 0) {
                text += " · " + Tr.t("helm.fuel_starved", f.starved());
            }
            Ui.text(g, font, Ui.fit(font, text, lw - 116, TINY), lx + 106, ly + 5, low ? Ui.GOLD : Ui.TEAL, TINY);
        } else {
            // FUEL: the tanks (D131)
            Ui.textTo(g, font, Tr.t("helm.fuel_label"), lx, ly + 5, Ui.MUTED, TINY, 28);
            if (f.fuel() < 0) {
                Ui.textTo(g, font, Tr.t("helm.fuel_none"), lx + 30, ly + 5, Ui.MUTED, TINY, lw - 36);
            } else {
                double fill = Math.max(0, f.fill());
                double minutes = f.burn() > 0 ? f.fuel() / f.burn() / 60 : -1;
                boolean low = f.starved() > 0 || (f.fill() >= 0 && fill < 0.25) || (minutes >= 0 && minutes < 2);
                int bar = 70;
                g.fill(lx + 30, ly + 6, lx + 30 + bar, ly + 10, Ui.DIM);
                g.fill(lx + 30, ly + 6, lx + 30 + (int) Math.round(bar * Math.min(1, fill)), ly + 10, low ? Ui.GOLD : Ui.TEAL);
                String pct = f.fill() >= 0 ? Math.round(fill * 100) + "%" : "-";
                String text = minutes >= 0
                        ? Tr.t("helm.fuel_burning", pct, String.format(Locale.ROOT, "%.0f", minutes), String.format(Locale.ROOT, "%.1f", f.burn()))
                        : Tr.t("helm.fuel_idle", pct);
                if (f.starved() > 0) {
                    text += " · " + Tr.t("helm.fuel_starved", f.starved());
                }
                Ui.text(g, font, Ui.fit(font, text, lw - 116, TINY), lx + 106, ly + 5, low ? Ui.GOLD : Ui.TEAL, TINY);
            }
        }
        // the heads
        int chX = lx + 84, outX = lx + 104, outW = lw - 104 - 60, hpX = bx + lw - 10;
        int hy = ly + 16;
        Ui.textTo(g, font, Tr.t("helm.col_part"), lx, hy, Ui.MUTED, TINY, chX - lx - 2);
        Ui.textTo(g, font, Tr.t("helm.col_channel"), chX, hy, Ui.MUTED, TINY, outX - chX - 2);
        Ui.textTo(g, font, Tr.t("helm.col_output"), outX, hy, Ui.MUTED, TINY, Math.max(10, outW));
        Ui.textRight(g, font, Tr.t("helm.col_health"), hpX, hy, Ui.MUTED, TINY, 40);
        // the rows
        List<CoreViewPacket.Row> rows = view.table();
        int top = ly + 26, foot = ly + lh - 12, rowH = 10, shown = Math.max(1, (foot - top) / rowH);
        int first = Mth.clamp(listScroll, 0, Math.max(0, rows.size() - shown));
        listScroll = first;
        for (int i = 0; i < shown && first + i < rows.size(); i++) {
            CoreViewPacket.Row r = rows.get(first + i);
            int ry = top + i * rowH;
            if ((first + i) % 2 == 1) {
                g.fill(bx + 2, ry - 1, bx + lw - 2, ry + rowH - 1, Ui.SLOT);
            }
            String kind = Tr.t("helm.kind." + KINDS[Mth.clamp(r.kind(), 0, KINDS.length - 1)]) + " " + r.number();
            Ui.text(g, font, Ui.fit(font, kind, 76, TINY), lx, ry + 1, Ui.TEXT, TINY);
            if (r.channel() >= 0 && r.channel() < 16) {
                g.fill(chX + 2, ry + 1, chX + 8, ry + 7, 0xFF000000 | (Channels.colour(r.channel()) & 0xFFFFFF));
            } else {
                Ui.text(g, font, "-", chX + 3, ry + 1, Ui.MUTED, TINY);
            }
            g.fill(outX, ry + 2, outX + outW, ry + 6, Ui.DIM);
            g.fill(outX, ry + 2, outX + outW * Mth.clamp(r.output(), 0, 100) / 100, ry + 6, Ui.TEAL);
            int hp = Mth.clamp(r.health(), 0, 100);
            String hs = hp + "%";
            Ui.text(g, font, hs, hpX - Ui.width(font, hs, TINY), ry + 1, hp < 25 ? Ui.BAD : hp < 50 ? Ui.GOLD : Ui.TEAL, TINY);
        }
        if (rows.size() > shown) {
            int barX = bx + lw - 5, barH = shown * rowH;
            g.fill(barX, top, barX + 2, top + barH, Ui.DIM);
            int thumb = Math.max(6, barH * shown / rows.size());
            int ty = top + (barH - thumb) * first / Math.max(1, rows.size() - shown);
            g.fill(barX, ty, barX + 2, ty + thumb, Ui.MUTED);
        }
        // WEATHER
        Ui.textTo(g, font, Tr.t("helm.weather_label"), lx, foot + 2, Ui.MUTED, TINY, 42);
        boolean rough = f.rough() >= 0.05;
        String weather = rough ? Tr.t("helm.weather_rough", String.format(Locale.ROOT, "%.0f", f.roughSpeed())) : Tr.t("helm.weather_calm");
        Ui.text(g, font, Ui.fit(font, weather, lw - 60, TINY), lx + 44, foot + 2, rough ? Ui.GOLD : Ui.TEAL, TINY);
    }

    /** The PLAN tab (D67, Layout 1): the waypoints, the cruise height, ADD HERE, REMOVE, GO or STOP. */
    private void drawPlan(GuiGraphics g, int x, int y) {
        int n = view.plan().length;
        String header = view.planRunning() ? Tr.t("plan.header_way", view.planNext() + 1, n) : Tr.t("plan.header", n);
        Ui.text(g, font, Ui.fit(font, header.toUpperCase(Locale.ROOT), 200, TINY), x + PAD, y + 24, Ui.MUTED, TINY);
        Ui.textRight(g, font, Tr.t("plan.cruise").toUpperCase(Locale.ROOT), x + W - PAD - 44, y + 24, Ui.MUTED, TINY, W - 2 * PAD - 204 - 44);
        Ui.inset(g, x + W - PAD - 42, y + 20, 42, 15);
        int lx = x + PAD, ly = y + 38, lw = W - 2 * PAD, ky = y + H - PAD - KEY_H, lh = ky - 24 - ly;
        Ui.inset(g, lx, ly, lw, lh);
        if (n == 0) {
            int ty = ly + 6;
            for (String line : Ui.wrap(font, Tr.t("plan.empty"), lw - 12, SMALL)) {
                Ui.text(g, font, line, lx + 6, ty, Ui.MUTED, SMALL);
                ty += 9;
            }
        } else {
            int visible = lh / ROW_H;
            listScroll = Mth.clamp(listScroll, 0, Math.max(0, n - visible));
            Ui.scissor(g, lx, ly, lx + lw, ly + lh);
            for (int i = listScroll; i < Math.min(n, listScroll + visible); i++) {
                int ry = ly + (i - listScroll) * ROW_H;
                net.minecraft.core.BlockPos p = net.minecraft.core.BlockPos.of(view.plan()[i]);
                boolean cur = view.planRunning() && i == view.planNext(), passed = view.planRunning() && i < view.planNext();
                if (cur) {
                    g.fill(lx + 1, ry, lx + lw - 1, ry + ROW_H, 0xFF132A28);
                    g.fill(lx + 1, ry, lx + 3, ry + ROW_H, Ui.TEAL);
                } else if (i > listScroll) {
                    g.fill(lx + 1, ry, lx + lw - 1, ry + 1, Ui.ROW_LINE);
                }
                int colour = passed ? Ui.MUTED : Ui.TEXT;
                Ui.text(g, font, Integer.toString(i + 1), lx + 6, ry + 3, colour, SMALL);
                Ui.textTo(g, font, Tr.t("plan.row", p.getX(), p.getY(), p.getZ()), lx + 22, ry + 3, colour, SMALL, lw - 22 - 76);
                String right = passed ? Tr.t("plan.passed") : cur && view.planDistance() >= 0 ? Tr.t("plan.blocks", view.planDistance())
                        : i == n - 1 ? Tr.t("plan.landing") : "";
                Ui.textRight(g, font, right, lx + lw - 6, ry + 3, cur ? Ui.GOLD : Ui.MUTED, SMALL, 70);
            }
            g.disableScissor();
        }
        int hy = ly + lh + 4;
        for (String line : Ui.wrap(font, Tr.t("plan.hint"), lw, TINY)) {
            Ui.text(g, font, line, lx, hy, Ui.MUTED, TINY);
            hy += 7;
        }
        boolean may = view.admitted();
        Ui.key(g, font, Tr.t("key.plan_add"), lx, ky, 64, KEY_H, may ? Ui.DIM : Ui.DIM, may ? Ui.TEXT : 0xFF5A6270, SMALL);
        Ui.ghostKey(g, font, Tr.t("key.plan_remove"), lx + 70, ky, 56, KEY_H, may && n > 0 ? Ui.MUTED : 0xFF5A6270, SMALL);
        if (may) {
            hits.add(new Ui.Hit(lx, ky, 64, KEY_H, () -> send(CoreActionPacket.Action.PLAN_ADD, "")));
            hits.add(new Ui.Hit(lx + 70, ky, 56, KEY_H, () -> send(CoreActionPacket.Action.PLAN_REMOVE, "")));
        }
        int gx = x + W - PAD - 64;
        if (view.planRunning()) {
            Ui.key(g, font, Tr.t("key.plan_stop"), gx, ky, 64, KEY_H, Ui.SURE_BG, Ui.SURE_FG, SMALL);
            Ui.frame(g, gx, ky, 64, KEY_H, Ui.SURE_LINE);
            if (may) {
                hits.add(new Ui.Hit(gx, ky, 64, KEY_H, () -> send(CoreActionPacket.Action.PLAN_STOP, "")));
            }
        } else {
            boolean can = may && n > 0 && view.helms() > 0 && state() != ConstructState.NOT_ASSEMBLED;
            Ui.key(g, font, Tr.t("key.plan_go"), gx, ky, 64, KEY_H, can ? Ui.TEAL : Ui.DIM, can ? Ui.INK : 0xFF5A6270, SMALL);
            if (can) {
                hits.add(new Ui.Hit(gx, ky, 64, KEY_H, () -> send(CoreActionPacket.Action.PLAN_GO, "")));
            }
        }
        drawNote(g, x, ky);
    }

    private static String compass(int deg) {
        String[] k = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        return k[(int) Math.round(deg / 45.0) % 8];
    }

    private static String blockName(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Block block = rl == null ? null : ForgeRegistries.BLOCKS.getValue(rl);
        return block == null ? id : block.getName().getString();
    }

    private static String reason(int ordinal) {
        Gather.Reason[] all = Gather.Reason.values();
        return Tr.t("reason." + all[Mth.clamp(ordinal, 0, all.length - 1)].name().toLowerCase(Locale.ROOT));
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (preflight && key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            preflight = false; // Esc closes the check first, then the screen
            return true;
        }
        if (cruiseBox != null && cruiseBox.isFocused() && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
            cruiseBox.setFocused(false);
            setFocused(null);
            if (cruiseDirty) {
                sendCruise();
            }
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (Ui.Hit hit : hits) {
                if (hit.contains(mx, my)) {
                    hit.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (tab == BLOCKS || tab == PLAN || tab == HELM) {
            listScroll -= (int) Math.signum(delta);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }
}
