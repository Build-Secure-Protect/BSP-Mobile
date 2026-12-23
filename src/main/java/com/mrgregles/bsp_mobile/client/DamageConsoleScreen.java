package com.mrgregles.bsp_mobile.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.mrgregles.bsp_mobile.construct.ConsoleSummary;
import com.mrgregles.bsp_mobile.construct.DamageConsole;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.network.ConsoleRequestPacket;
import com.mrgregles.bsp_mobile.network.ConsoleViewPacket;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The Damage Control screen (MB-15i, D93; Layout 1 of tools/preview/console_concepts.html): the construct as a small
 * turning model, every block's outer faces coloured by its health, beside a list by kind with counts, average health
 * and bars; clicking a kind greys the others. Asks for fresh data every two seconds while open.
 */
public class DamageConsoleScreen extends Screen {
    private static final int W = 300, H = 190, PAD = 8, BOX = 150, ROW = 26;
    private static final float TINY = 0.75f, SMALL = 0.85f;
    private static final int[][] FACES = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
    private ConsoleViewPacket data;
    private ConsoleSummary.Kind[] kinds;
    private float[] quads = new float[0];
    private int[] colours = new int[0];
    private int quadCount;
    private float centreX, centreY, centreZ, scale = 1;
    private float yaw = 35, pitch = 25;
    private boolean dragging;
    private int filter = -1, ticks;
    /** Ticks since the server last sent data; past {@link #STALE} the console is out of reach or gone, and the screen closes (C12). */
    private int stale;
    private static final int STALE = 100;

    DamageConsoleScreen(ConsoleViewPacket data) {
        super(Component.translatable("gui.bsp_mobile.console.title"));
        take(data);
    }

    public static void receive(ConsoleViewPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof DamageConsoleScreen s && s.data.pos().equals(p.pos())) {
            s.take(p);
        } else if (p.open()) {
            mc.setScreen(new DamageConsoleScreen(p));
        }
    }

    private void take(ConsoleViewPacket p) {
        data = p;
        stale = 0;
        kinds = ConsoleSummary.summarise(p.kinds(), p.health());
        mesh();
    }

    /** The outer faces of every block, coloured by health (grey when its kind is not shown), shaded by the face's side. */
    private void mesh() {
        int n = data.kinds().length;
        Set<Long> at = new HashSet<>(n * 2);
        int maxX = 0, maxY = 0, maxZ = 0;
        short[] xyz = data.xyz();
        for (int i = 0; i < n; i++) {
            at.add(key(xyz[i * 3], xyz[i * 3 + 1], xyz[i * 3 + 2]));
            maxX = Math.max(maxX, xyz[i * 3]);
            maxY = Math.max(maxY, xyz[i * 3 + 1]);
            maxZ = Math.max(maxZ, xyz[i * 3 + 2]);
        }
        centreX = (maxX + 1) / 2f;
        centreY = (maxY + 1) / 2f;
        centreZ = (maxZ + 1) / 2f;
        float extent = Math.max(maxX + 1, Math.max(maxY + 1, maxZ + 1));
        scale = (BOX - 24) / (extent * 1.6f);
        quads = new float[n * 6 * 12];
        colours = new int[n * 6];
        quadCount = 0;
        for (int i = 0; i < n; i++) {
            int x = xyz[i * 3], y = xyz[i * 3 + 1], z = xyz[i * 3 + 2];
            boolean shown = filter < 0 || data.kinds()[i] == filter;
            int base = shown ? ConsoleSummary.colour(data.health()[i]) : 0xFF3B4250;
            for (int f = 0; f < 6; f++) {
                int[] d = FACES[f];
                if (at.contains(key(x + d[0], y + d[1], z + d[2]))) {
                    continue;
                }
                float shade = f == 0 ? 1f : f == 1 ? 0.5f : f < 4 ? 0.8f : 0.68f;
                colours[quadCount] = shadeOf(base, shade);
                corners(quads, quadCount * 12, x, y, z, f);
                quadCount++;
            }
        }
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0xFFFF) << 32) | ((long) (y & 0xFFFF) << 16) | (z & 0xFFFF);
    }

    private static int shadeOf(int argb, float s) {
        int r = (int) (((argb >> 16) & 0xFF) * s), g = (int) (((argb >> 8) & 0xFF) * s), b = (int) ((argb & 0xFF) * s);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static void corners(float[] q, int o, int x, int y, int z, int face) {
        float[][] c = switch (face) {
            case 0 -> new float[][]{{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}};
            case 1 -> new float[][]{{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}};
            case 2 -> new float[][]{{1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 1}};
            case 3 -> new float[][]{{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}};
            case 4 -> new float[][]{{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}};
            default -> new float[][]{{0, 0, 0}, {0, 1, 0}, {1, 1, 0}, {1, 0, 0}};
        };
        for (int k = 0; k < 4; k++) {
            q[o + k * 3] = x + c[k][0];
            q[o + k * 3 + 1] = y + c[k][1];
            q[o + k * 3 + 2] = z + c[k][2];
        }
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    public void tick() {
        if (++ticks % 40 == 0) {
            MobileNetwork.CHANNEL.sendToServer(new ConsoleRequestPacket(data.pos()));
        }
        if (++stale > STALE) {
            onClose(); // asked twice and answered by neither: walked away, broken or released
            return;
        }
        if (!dragging) {
            yaw += 0.6f;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int x = left(), y = top();
        g.fill(x, y, x + W, y + H, Ui.PANEL);
        Ui.frame(g, x - 1, y - 1, W + 2, H + 2, Ui.TEAL);
        String title = Tr.t("console.title").toUpperCase(Locale.ROOT) + " · " + data.name();
        Ui.text(g, font, Ui.fit(font, title, W - 2 * PAD, 1f), x + PAD, y + 7, Ui.TEAL, 1f);
        int bx = x + PAD, by = y + 22;
        Ui.inset(g, bx, by, BOX, BOX);
        model(g, bx, by);
        // the kinds
        int lx = bx + BOX + 8, lw = W - BOX - 3 * PAD;
        String[] names = {Tr.t("console.kind.hull"), Tr.t("console.kind.engines"), Tr.t("console.kind.fuel"), Tr.t("console.kind.controls"), Tr.t("console.kind.lift")};
        for (int k = 0; k < DamageConsole.KINDS; k++) {
            int ry = by + k * ROW;
            boolean on = filter < 0 || filter == k;
            ConsoleSummary.Kind kd = kinds[k];
            Ui.text(g, font, Ui.fit(font, names[k].toUpperCase(Locale.ROOT), lw / 2, SMALL), lx, ry + 2, on ? Ui.TEXT : Ui.MUTED, SMALL);
            String figures = kd.count() == 0 ? data.unloaded() ? Gather.Result.shownCount(0, true) : Tr.t("console.none")
                    : Gather.Result.shownCount(kd.count(), data.unloaded()) + " · " + String.format(Locale.ROOT, "%.0f%%", kd.average());
            Ui.text(g, font, Ui.fit(font, figures, lw / 2, TINY), lx + lw / 2, ry + 3, Ui.MUTED, TINY);
            g.fill(lx, ry + 13, lx + lw, ry + 17, Ui.DIM);
            if (kd.count() > 0) {
                g.fill(lx, ry + 13, lx + (int) (lw * kd.average() / 100), ry + 17, on ? ConsoleSummary.colour(kd.average()) : 0xFF5A6270);
            }
        }
        int hurt = 0;
        for (ConsoleSummary.Kind kd : kinds) {
            hurt += kd.damaged();
        }
        // never "every block is sound" of a construct only partly loaded (D177)
        String foot = data.unloaded() ? Tr.t("note.fail.not_loaded") : (hurt == 0 ? Tr.t("console.sound") : Tr.t("console.hurt", hurt)) + " · " + Tr.t("console.hint");
        for (String line : Ui.wrap(font, foot, W - 2 * PAD, TINY)) {
            Ui.text(g, font, line, x + PAD, y + H - 14, data.unloaded() ? Ui.BAD : hurt == 0 ? Ui.MUTED : Ui.GOLD, TINY);
            break;
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void model(GuiGraphics g, int bx, int by) {
        if (quadCount == 0) {
            return;
        }
        Ui.scissor(g, bx + 1, by + 1, bx + BOX - 1, by + BOX - 1);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(bx + BOX / 2f, by + BOX / 2f, 150);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(-centreX, -centreY, -centreZ);
        Matrix4f m = pose.last().pose();
        RenderSystem.enableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int q = 0; q < quadCount; q++) {
            int c = colours[q];
            int r = (c >> 16) & 0xFF, gr = (c >> 8) & 0xFF, b = c & 0xFF;
            for (int k = 0; k < 4; k++) {
                int o = q * 12 + k * 3;
                buf.vertex(m, quads[o], quads[o + 1], quads[o + 2]).color(r, gr, b, 255).endVertex();
            }
        }
        BufferUploader.drawWithShader(buf.end());
        RenderSystem.disableDepthTest();
        pose.popPose();
        g.disableScissor();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int bx = left() + PAD, by = top() + 22;
        if (mx >= bx && mx < bx + BOX && my >= by && my < by + BOX) {
            dragging = true;
            return true;
        }
        int lx = bx + BOX + 8;
        for (int k = 0; k < DamageConsole.KINDS; k++) {
            int ry = by + k * ROW;
            if (mx >= lx && mx < left() + W - PAD && my >= ry && my < ry + ROW - 4) {
                filter = filter == k ? -1 : k;
                mesh();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) {
            yaw += (float) dx * 1.5f;
            pitch = Math.max(-80, Math.min(80, pitch + (float) dy * 1.5f));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
