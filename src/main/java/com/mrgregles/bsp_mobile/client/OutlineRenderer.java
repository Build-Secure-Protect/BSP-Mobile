package com.mrgregles.bsp_mobile.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.network.CoreOutlinePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The outline in the world (D17, B3): while the core's screen is open, and afterwards with KEEP OUTLINE on, every block
 * the core takes is boxed in teal and every block it refuses in red. Shipyard positions are drawn where the construct
 * is seen. A kept outline goes when the core is farther than {@link #KEEP_RANGE} blocks, the dimension changes or the
 * player logs out.
 */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, value = Dist.CLIENT)
public final class OutlineRenderer {
    private static final float[] TEAL = {0x19 / 255f, 0xD3 / 255f, 0xB0 / 255f}, RED = {0xFF / 255f, 0x6B / 255f, 0x5C / 255f};
    static final double KEEP_RANGE = 64;

    private OutlineRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        CoreOutlinePacket outline = ClientCore.outline();
        if (outline == null || mc.level == null) {
            return;
        }
        if (!(mc.screen instanceof CoreScreen)) {
            if (!ClientCore.keep()) {
                return;
            }
            Vec3 core = ValkyrienSkiesBridge.toWorld(mc.level, Vec3.atCenterOf(outline.pos()));
            if (mc.player == null || mc.level.dimension() != ClientCore.outlineDimension() || mc.player.position().distanceTo(core) > KEEP_RANGE) {
                ClientCore.clearOutline();
                return;
            }
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        draw(pose, lines, mc.level, cam, outline.taken(), TEAL, 0.9f);
        draw(pose, lines, mc.level, cam, outline.refused(), RED, 1.0f);
        buffers.endBatch(RenderType.lines());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientCore.setKeep(false);
        ClientCore.clearOutline();
    }

    /**
     * Boxes every block in its own space (MB-22e, audit C11): the construct's matrix once, worked in doubles from the
     * camera and then moved to each block, so a construct at any angle is boxed square to its blocks (two corners turned
     * into the world and boxed square to the world's axes collapse at 45 degrees). Blocks in the world use no matrix.
     */
    private static void draw(PoseStack pose, VertexConsumer lines, Level level, Vec3 cam, long[] positions, float[] rgb, float alpha) {
        if (positions.length == 0) {
            return;
        }
        org.joml.Matrix4d toWorld = ValkyrienSkiesBridge.renderMatrix(level, BlockPos.of(positions[0])).orElse(null);
        org.joml.Matrix4d base = new org.joml.Matrix4d().translation(-cam.x, -cam.y, -cam.z);
        if (toWorld != null) {
            base.mul(toWorld);
        }
        org.joml.Matrix4d m = new org.joml.Matrix4d();
        org.joml.Matrix4f f = new org.joml.Matrix4f();
        for (long packed : positions) {
            BlockPos p = BlockPos.of(packed);
            m.set(base).translate(p.getX(), p.getY(), p.getZ());
            pose.pushPose();
            pose.mulPoseMatrix(f.set(m));
            LevelRenderer.renderLineBox(pose, lines, 0.01, 0.01, 0.01, 0.99, 0.99, 0.99, rgb[0], rgb[1], rgb[2], alpha);
            pose.popPose();
        }
    }
}
