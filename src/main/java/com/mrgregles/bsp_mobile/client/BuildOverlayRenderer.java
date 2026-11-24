package com.mrgregles.bsp_mobile.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.BuildOverlay;
import com.mrgregles.bsp_mobile.network.OverlayPacket;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The build overlay (MB-19f, C2, DS47 Look B Ghost): ring markers facing the viewer (gold the centre of mass, teal the
 * centre of lift, blue the centre of buoyancy), dashed teal vectors out of each engine and jet by its force, a dashed gold
 * net thrust from the centre of mass, and a red lever bar from mass to lift with an UNBALANCED tag when they part. Drawn
 * through the hull (no depth test) so it shows inside the construct; the hull itself stays solid (D136). From the
 * server's {@link OverlayPacket}s, forgotten two seconds after the last (it sends twice a second while it is on).
 */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, value = Dist.CLIENT)
public final class BuildOverlayRenderer {
    private static final int TEAL = 0x19D3B0, GOLD = 0xFFD23A, BLUE = 0x5AA9FF, RED = 0xE5484D;
    private static final long KEPT_MS = 2000;
    @Nullable
    private static OverlayPacket last;
    private static long at;

    private BuildOverlayRenderer() {}

    public static void accept(OverlayPacket p) {
        if (!p.on()) {
            if (last != null && last.shipId() == p.shipId()) {
                last = null;
            }
            return;
        }
        last = p;
        at = System.currentTimeMillis();
    }

    /** True while an overlay is showing (the HELM tab's OVERLAY key is lit). */
    public static boolean showing() {
        return last != null && System.currentTimeMillis() - at <= KEPT_MS;
    }

    private static boolean real(Vec3 v) {
        return v != null && !Double.isNaN(v.x);
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || !showing()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        OverlayPacket p = last;
        if (mc.level == null || p == null) {
            return;
        }
        BuildOverlay.Data d = p.data();
        Vec3 anchor = real(d.mass()) ? d.mass() : !d.vectors().isEmpty() ? new Vec3(d.vectors().get(0).x(), d.vectors().get(0).y(), d.vectors().get(0).z()) : null;
        if (anchor == null) {
            return;
        }
        Matrix4d toWorld = ValkyrienSkiesBridge.renderMatrix(mc.level, BlockPos.containing(anchor)).orElse(null);
        if (toWorld == null) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        Vector3f left = new Vector3f(camera.getLeftVector()), up = new Vector3f(camera.getUpVector());
        Draw draw = new Draw(event.getPoseStack().last().pose(), toWorld, cam, left, up);

        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        draw.b = b;
        for (BuildOverlay.Vector v : d.vectors()) {
            double sign = v.share() < 0 ? -1 : 1;
            draw.arrow(new Vec3(v.x(), v.y(), v.z()), new Vec3(v.dx() * sign, v.dy() * sign, v.dz() * sign), 0.4 + 2.2 * Math.abs(v.share()), TEAL);
        }
        if (real(d.mass()) && d.net() != null && d.net().lengthSqr() > 1e-6) {
            draw.arrow(d.mass(), d.net(), 0.6 + 3 * Math.min(1, d.net().length()), GOLD);
        }
        if (d.unbalanced() && real(d.mass()) && real(d.lift())) {
            draw.ribbon(draw.world(d.mass()), draw.world(d.lift()), 0.08f, RED, 0.9f);
        }
        if (real(d.mass())) {
            draw.ring(draw.world(d.mass()), GOLD);
        }
        if (real(d.lift())) {
            draw.ring(draw.world(d.lift()), TEAL);
        }
        if (real(d.buoyancy())) {
            draw.ring(draw.world(d.buoyancy()), BLUE);
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();

        if (d.unbalanced() && real(d.lift())) {
            tag(event.getPoseStack(), camera, draw.world(d.lift()).add(0, 1.2f, 0), mc.font);
        }
    }

    /** The UNBALANCED tag above the centre of lift, facing the viewer, through the hull. */
    private static void tag(PoseStack pose, Camera camera, Vector3f at, Font font) {
        String s = Tr.t("overlay.unbalanced");
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(camera.rotation());
        pose.scale(-0.025f, -0.025f, 0.025f);
        font.drawInBatch(s, -font.width(s) / 2f, 0, 0xFF000000 | RED, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0xE610151C, 0xF000F0);
        buffers.endBatch();
        pose.popPose();
    }

    /** Camera-relative quads from shipyard figures. */
    private static final class Draw {
        final Matrix4f pose;
        final Matrix4d toWorld;
        final Vec3 cam;
        final Vector3f left, up;
        BufferBuilder b;

        Draw(Matrix4f pose, Matrix4d toWorld, Vec3 cam, Vector3f left, Vector3f up) {
            this.pose = pose;
            this.toWorld = toWorld;
            this.cam = cam;
            this.left = left;
            this.up = up;
        }

        /** A shipyard point, camera-relative. */
        Vector3f world(Vec3 shipyard) {
            Vector3d w = toWorld.transformPosition(new Vector3d(shipyard.x, shipyard.y, shipyard.z));
            return new Vector3f((float) (w.x - cam.x), (float) (w.y - cam.y), (float) (w.z - cam.z));
        }

        Vector3f direction(Vec3 shipyard) {
            Vector3d w = toWorld.transformDirection(new Vector3d(shipyard.x, shipyard.y, shipyard.z));
            double n = w.length();
            return n < 1e-9 ? new Vector3f() : new Vector3f((float) (w.x / n), (float) (w.y / n), (float) (w.z / n));
        }

        void vertex(Vector3f p, int rgb, float alpha) {
            b.vertex(pose, p.x, p.y, p.z).color((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha).endVertex();
        }

        /** A flat strip from a to b, turned to the viewer. */
        void ribbon(Vector3f a, Vector3f c, float width, int rgb, float alpha) {
            Vector3f dir = new Vector3f(c).sub(a);
            Vector3f mid = new Vector3f(a).add(c).mul(0.5f);
            Vector3f side = new Vector3f(dir).cross(mid);
            if (side.lengthSquared() < 1e-9) {
                side.set(up);
            }
            side.normalize().mul(width / 2);
            vertex(new Vector3f(a).add(side), rgb, alpha);
            vertex(new Vector3f(a).sub(side), rgb, alpha);
            vertex(new Vector3f(c).sub(side), rgb, alpha);
            vertex(new Vector3f(c).add(side), rgb, alpha);
        }

        /** A dashed arrow from a shipyard point along a shipyard direction, {@code length} blocks, with a head. */
        void arrow(Vec3 from, Vec3 dir, double length, int rgb) {
            Vector3f a = world(from), u = direction(dir);
            if (u.lengthSquared() < 1e-9) {
                return;
            }
            float len = (float) length;
            for (float s = 0; s < len; s += 0.45f) {
                float e = Math.min(len, s + 0.3f);
                ribbon(new Vector3f(u).mul(s).add(a), new Vector3f(u).mul(e).add(a), 0.06f, rgb, 0.95f);
            }
            Vector3f tip = new Vector3f(u).mul(len).add(a);
            Vector3f back = new Vector3f(u).mul(len - 0.25f).add(a);
            Vector3f across = new Vector3f(u).cross(tip);
            if (across.lengthSquared() < 1e-9) {
                across.set(left);
            }
            across.normalize().mul(0.14f);
            ribbon(new Vector3f(back).add(across), tip, 0.06f, rgb, 0.95f);
            ribbon(new Vector3f(back).sub(across), tip, 0.06f, rgb, 0.95f);
        }

        /** A ring facing the viewer, 0.35 across the middle of its band. */
        void ring(Vector3f c, int rgb) {
            int n = 20;
            float r0 = 0.28f, r1 = 0.42f;
            for (int i = 0; i < n; i++) {
                double t0 = 2 * Math.PI * i / n, t1 = 2 * Math.PI * (i + 1) / n;
                vertex(at(c, t0, r1), rgb, 1f);
                vertex(at(c, t0, r0), rgb, 1f);
                vertex(at(c, t1, r0), rgb, 1f);
                vertex(at(c, t1, r1), rgb, 1f);
            }
        }

        private Vector3f at(Vector3f c, double t, float r) {
            return new Vector3f(left).mul((float) (Math.cos(t) * r)).add(new Vector3f(up).mul((float) (Math.sin(t) * r))).add(c);
        }
    }
}
