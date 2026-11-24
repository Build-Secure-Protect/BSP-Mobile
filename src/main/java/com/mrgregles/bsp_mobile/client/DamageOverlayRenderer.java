package com.mrgregles.bsp_mobile.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.network.HealthPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * The damage overlay (MB-18a, DR5, DS26): a damaged block aboard a construct is drawn again with its band's overlay,
 * the way the game draws a block being mined, so it works on any mod's block and is projected once per face. Band 1
 * below three quarters of its health, 2 below a half, 3 below a quarter, from the bands the server sends (MB-15f).
 * The overlays are the design's {@code textures/block/damage/band_1..3.png}; until those exist, the game's own crack
 * stages stand in (3, 6 and 9). Drawn with the game's crumbling blend (it multiplies: mid-grey leaves the block as it is,
 * darker darkens it). Within {@link #REACH} blocks of the camera, at most {@link #CAP} blocks a frame.
 */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, value = Dist.CLIENT)
public final class DamageOverlayRenderer {
    private static final double REACH = 32;
    private static final int CAP = 256;
    private static final RenderType[] BANDS = new RenderType[4];
    private static boolean looked;

    private DamageOverlayRenderer() {}

    /** The overlay for a band (1 to 3): the design's texture when it is in the resources, else the game's crack stage. */
    static RenderType band(int band) {
        if (!looked) {
            looked = true;
            var resources = Minecraft.getInstance().getResourceManager();
            String[] stand = {"", "destroy_stage_3", "destroy_stage_6", "destroy_stage_9"};
            for (int b = 1; b <= 3; b++) {
                ResourceLocation own = new ResourceLocation(BSPMobile.MODID, "textures/block/damage/band_" + b + ".png");
                ResourceLocation tex = resources.getResource(own).isPresent() ? own : new ResourceLocation("minecraft", "textures/block/" + stand[b] + ".png");
                BANDS[b] = RenderType.crumbling(tex);
            }
        }
        return BANDS[Math.max(1, Math.min(3, band))];
    }

    /** Looks for the design's textures again (a resource pack reload). */
    public static void forget() {
        looked = false;
    }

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
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().crumblingBufferSource();
        var blocks = mc.getBlockRenderer();
        int drawn = 0;
        for (HealthPacket p : ClientHealth.all()) {
            if (p.at().length == 0) {
                continue;
            }
            // one matrix a construct, in doubles from the camera, as the plating is drawn (MB-16d)
            org.joml.Matrix4d toWorld = ValkyrienSkiesBridge.renderMatrix(mc.level, BlockPos.of(p.at()[0])).orElse(null);
            if (toWorld == null) {
                continue;
            }
            for (int i = 0; i < p.at().length && drawn < CAP; i++) {
                BlockPos at = BlockPos.of(p.at()[i]);
                BlockState state = mc.level.getBlockState(at);
                if (state.isAir() || state.getRenderShape() != RenderShape.MODEL) {
                    continue;
                }
                org.joml.Matrix4d m = new org.joml.Matrix4d().translation(-cam.x, -cam.y, -cam.z).mul(toWorld).translate(at.getX(), at.getY(), at.getZ());
                if (m.m30() * m.m30() + m.m31() * m.m31() + m.m32() * m.m32() > REACH * REACH) {
                    continue;
                }
                pose.pushPose();
                pose.mulPoseMatrix(new Matrix4f(m));
                PoseStack.Pose last = pose.last();
                VertexConsumer decal = new SheetedDecalTextureGenerator(buffers.getBuffer(band(p.bands()[i])), last.pose(), last.normal(), 1.0F);
                blocks.renderBreakingTexture(state, at, mc.level, pose, decal);
                pose.popPose();
                drawn++;
            }
        }
        if (drawn > 0) {
            buffers.endBatch();
        }
    }
}
