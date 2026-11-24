package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.construct.PartStates;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mrgregles.bsp_mobile.construct.JetBlockEntity;
import com.mrgregles.bsp_mobile.construct.JetSize;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The moving parts of a jet engine (D79, D80): the fan with its spinner cone, the Large's counter-turning turbine
 * wheel, and the exhaust glow, drawn in the engine's local frame (facing north, the controller's cell at the origin)
 * turned to its facing. The fan turns by what the server says the engine is doing (MB-17a): windmilling at idle, up to
 * full speed with its throttle, with a short spool between; the glow follows the spin. Parked, starving or unassembled
 * engines spool down and stand still.
 * The shell itself is the blocks' models.
 */
public class JetRenderer implements BlockEntityRenderer<JetBlockEntity> {
    private static final ResourceLocation WHITE = new ResourceLocation("minecraft", "textures/misc/white.png");
    /** Turns a second: live and idle, and at full throttle. */
    private static final double IDLE_TURNS = 0.6, FULL_TURNS = 8.0;
    private static final int BLADE = 0x9AA3B1, BLADE_BACK = 0x5B6270, SPINNER = 0xEEF1F5, SPINNER_DARK = 0xC9D0DA,
            TURBINE = 0x6B7280, TURBINE_BACK = 0x3B4250, GLOW = 0xFF9A2A;
    private static final int SEGMENTS = 3;

    public JetRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(JetBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        JetSize.Geometry g = be.size().geometry;
        Direction facing = be.facing();
        // what the server says the engine is doing (MB-17a): still when parked, starving or not heard of, windmilling at
        // idle, up to full spin with its throttle
        ClientParts.Part state = ClientParts.at(be.getBlockPos());
        double target = state == null ? 0 : switch (state.state()) {
            case PartStates.RUNNING -> IDLE_TURNS + (FULL_TURNS - IDLE_TURNS) * Math.min(1, state.spin());
            case PartStates.IDLE -> IDLE_TURNS;
            default -> 0;
        };
        float angle = (float) be.advance(level.getGameTime() + partialTick, target);
        float throttle = (float) Math.min(1, be.rate() / FULL_TURNS);

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        JetSize.Orientation o = JetSize.orientation(facing, be.roll());
        pose.mulPose(Axis.YP.rotationDegrees(-o.yRot()));
        pose.mulPose(Axis.XP.rotationDegrees(-o.xRot()));
        pose.translate(-0.5, -0.5, -0.5);
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(WHITE));

        pose.pushPose();
        pose.translate(g.cx() / 16, g.cy() / 16, g.fanZ() / 16);
        pose.mulPose(Axis.ZP.rotation(angle));
        fan(pose, solid, light, overlay, g.fanR() / 16, g.hubR() / 16, g.blades(), BLADE, BLADE_BACK, 1);
        spinner(pose, solid, light, overlay, g.hubR() / 16 * 1.15, g.spinner() / 16);
        pose.popPose();

        if (g.coreR() > 0) {
            pose.pushPose();
            pose.translate(g.cx() / 16, g.cy() / 16, g.coreZ() / 16);
            pose.mulPose(Axis.ZP.rotation(-angle * 1.6f));
            fan(pose, solid, light, overlay, g.coreR() / 16, g.coreHub() / 16, g.coreBlades(), TURBINE, TURBINE_BACK, -1);
            pose.popPose();
        }

        if (throttle > 0.01f) {
            VertexConsumer glow = buffers.getBuffer(RenderType.beaconBeam(WHITE, true));
            pose.pushPose();
            pose.translate(g.cx() / 16, g.cy() / 16, g.glowZ() / 16);
            disc(pose, glow, g.glowR() / 16, GLOW, (int) (60 + 195 * throttle));
            pose.popPose();
        }
        pose.popPose();
    }

    /** {@code n} blades from the hub to the rim, each three twisted quads: steep at the root, flatter at the tip. */
    private static void fan(PoseStack pose, VertexConsumer vc, int light, int overlay, double r, double hub, int n, int front, int back, double pitchSign) {
        for (int i = 0; i < n; i++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotation((float) (i * 2 * Math.PI / n)));
            for (int s = 0; s < SEGMENTS; s++) {
                float[] a = edge(hub + (r - hub) * s / SEGMENTS, r, pitchSign);
                float[] b = edge(hub + (r - hub) * (s + 1) / SEGMENTS, r, pitchSign);
                quad(pose, vc, light, overlay, front, back, a[0], a[1], a[2], a[3], a[4], a[5], b[3], b[4], b[5], b[0], b[1], b[2]);
            }
            pose.popPose();
        }
    }

    /** The two corners of a blade's cross-section at radius {@code r}: half the chord each way, pitched. */
    private static float[] edge(double r, double rim, double pitchSign) {
        double t = r / rim;
        double half = rim * (0.09 + 0.08 * t);
        double pitch = Math.toRadians(55 - 25 * t) * pitchSign;
        double x = half * Math.cos(pitch), z = half * Math.sin(pitch);
        return new float[]{(float) -x, (float) r, (float) z, (float) x, (float) r, (float) -z};
    }

    /** An eight-sided cone from a base ring at z 0 to a tip at z {@code len}, every other side a shade darker. */
    private static void spinner(PoseStack pose, VertexConsumer vc, int light, int overlay, double base, double len) {
        for (int i = 0; i < 8; i++) {
            double a0 = i * Math.PI / 4, a1 = (i + 1) * Math.PI / 4;
            float x0 = (float) (base * Math.cos(a0)), y0 = (float) (base * Math.sin(a0));
            float x1 = (float) (base * Math.cos(a1)), y1 = (float) (base * Math.sin(a1));
            int c = i % 2 == 0 ? SPINNER : SPINNER_DARK;
            quad(pose, vc, light, overlay, c, c, x0, y0, 0, x1, y1, 0, 0, 0, (float) len, 0, 0, (float) len);
        }
        // the base, closing the cone against the hub
        for (int i = 0; i < 8; i++) {
            double a0 = i * Math.PI / 4, a1 = (i + 1) * Math.PI / 4;
            quad(pose, vc, light, overlay, SPINNER_DARK, SPINNER_DARK, 0, 0, 0, (float) (base * Math.cos(a1)), (float) (base * Math.sin(a1)), 0,
                    (float) (base * Math.cos(a0)), (float) (base * Math.sin(a0)), 0, 0, 0, 0);
        }
    }

    /** A full-bright translucent octagon at z 0, seen from both sides. */
    private static void disc(PoseStack pose, VertexConsumer vc, double r, int rgb, int alpha) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int cr = (rgb >> 16) & 0xFF, cg = (rgb >> 8) & 0xFF, cb = rgb & 0xFF;
        for (int i = 0; i < 8; i++) {
            double a0 = i * Math.PI / 4, a1 = (i + 1) * Math.PI / 4;
            float x0 = (float) (r * Math.cos(a0)), y0 = (float) (r * Math.sin(a0)), x1 = (float) (r * Math.cos(a1)), y1 = (float) (r * Math.sin(a1));
            float[][] p = {{0, 0}, {x0, y0}, {x1, y1}, {0, 0}};
            for (int pass = 0; pass < 2; pass++) {
                for (int k = 0; k < 4; k++) {
                    float[] v = p[pass == 0 ? k : 3 - k];
                    vc.vertex(m, v[0], v[1], 0).color(cr, cg, cb, alpha).uv(0, 0).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 0, pass == 0 ? 1 : -1).endVertex();
                }
            }
        }
    }

    /** A lit quad drawn with both windings: {@code front} on the side its normal faces, {@code back} on the other. */
    private static void quad(PoseStack pose, VertexConsumer vc, int light, int overlay, int front, int back,
                             float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        Vector3f normal = new Vector3f(x1 - x0, y1 - y0, z1 - z0).cross(new Vector3f(x2 - x0, y2 - y0, z2 - z0));
        if (normal.lengthSquared() < 1e-12f) {
            normal = new Vector3f(x2 - x0, y2 - y0, z2 - z0).cross(new Vector3f(x3 - x0, y3 - y0, z3 - z0));
        }
        if (normal.lengthSquared() < 1e-12f) {
            return;
        }
        normal.normalize();
        float[][] p = {{x0, y0, z0}, {x1, y1, z1}, {x2, y2, z2}, {x3, y3, z3}};
        for (int pass = 0; pass < 2; pass++) {
            int rgb = pass == 0 ? front : back;
            int cr = (rgb >> 16) & 0xFF, cg = (rgb >> 8) & 0xFF, cb = rgb & 0xFF;
            float sign = pass == 0 ? 1 : -1;
            for (int k = 0; k < 4; k++) {
                float[] v = p[pass == 0 ? k : 3 - k];
                vc.vertex(m, v[0], v[1], v[2]).color(cr, cg, cb, 255).uv(0, 0).overlayCoords(overlay).uv2(light)
                        .normal(n, normal.x * sign, normal.y * sign, normal.z * sign).endVertex();
            }
        }
    }
}
