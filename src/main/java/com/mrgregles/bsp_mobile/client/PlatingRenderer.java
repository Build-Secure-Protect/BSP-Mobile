package com.mrgregles.bsp_mobile.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.network.HealthPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Hull Plating drawn over its blocks (MB-15g, Look A): a riveted iron rim on every face, the block showing through,
 * turned with the construct. Within 64 blocks of the camera, from the plating the server sends with the bands.
 */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, value = Dist.CLIENT)
public final class PlatingRenderer {
    private static final ResourceLocation TEXTURE = new ResourceLocation(BSPMobile.MODID, "textures/block/mobile_plating_overlay.png");
    private static final double REACH = 64;
    private static final float E = 0.004f;
    /** The most plated blocks drawn a frame (MB-22e). */
    private static final int MAX_DRAWN = 512;
    private static final org.joml.Matrix4d scratch = new org.joml.Matrix4d();
    private static final Matrix4f scratchF = new Matrix4f();

    private PlatingRenderer() {}

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean any = false;
        int drawn = 0;
        for (HealthPacket p : ClientHealth.all()) {
            if (p.plated().length == 0) {
                continue;
            }
            // one matrix a construct; worked out in doubles from the camera, since shipyard positions are millions out
            // and a float cannot place a block there to better than a block or two (MB-16d)
            org.joml.Matrix4d toWorld = ValkyrienSkiesBridge.renderMatrix(mc.level, BlockPos.of(p.plated()[0])).orElse(null);
            if (toWorld == null) {
                continue;
            }
            org.joml.Matrix4d base = new org.joml.Matrix4d().translation(-cam.x, -cam.y, -cam.z).mul(toWorld);
            for (long packed : p.plated()) {
                if (drawn >= MAX_DRAWN) {
                    break; // at most so many plated blocks a frame, as the damage overlay (MB-22e, audit D3)
                }
                BlockPos at = BlockPos.of(packed);
                scratch.set(base).translate(at.getX(), at.getY(), at.getZ());
                if (scratch.m30() * scratch.m30() + scratch.m31() * scratch.m31() + scratch.m32() * scratch.m32() > REACH * REACH) {
                    continue;
                }
                Vec3 world = new Vec3(scratch.m30() + cam.x, scratch.m31() + cam.y, scratch.m32() + cam.z);
                pose.pushPose();
                pose.mulPoseMatrix(scratchF.set(scratch));
                VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
                cube(pose, vc, LevelRenderer.getLightColor(mc.level, BlockPos.containing(world)));
                pose.popPose();
                any = true;
                drawn++;
            }
        }
        if (any) {
            buffers.endBatch(RenderType.entityCutoutNoCull(TEXTURE));
        }
    }

    private static void cube(PoseStack pose, VertexConsumer vc, int light) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float a = -E, b = 1 + E;
        quad(vc, m, n, light, 0, 0, -1, a, a, a, a, b, a, b, b, a, b, a, a);
        quad(vc, m, n, light, 0, 0, 1, b, a, b, b, b, b, a, b, b, a, a, b);
        quad(vc, m, n, light, -1, 0, 0, a, a, b, a, b, b, a, b, a, a, a, a);
        quad(vc, m, n, light, 1, 0, 0, b, a, a, b, b, a, b, b, b, b, a, b);
        quad(vc, m, n, light, 0, 1, 0, a, b, a, a, b, b, b, b, b, b, b, a);
        quad(vc, m, n, light, 0, -1, 0, a, a, b, a, a, a, b, a, a, b, a, b);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, int light, float nx, float ny, float nz, float... v) {
        float[][] uv = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};
        for (int i = 0; i < 4; i++) {
            vc.vertex(m, v[i * 3], v[i * 3 + 1], v[i * 3 + 2]).color(255, 255, 255, 255).uv(uv[i][0], uv[i][1])
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        }
    }
}
