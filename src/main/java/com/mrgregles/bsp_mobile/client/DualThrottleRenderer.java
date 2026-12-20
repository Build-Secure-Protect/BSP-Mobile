package com.mrgregles.bsp_mobile.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.DualThrottleBlock;
import com.mrgregles.bsp_mobile.construct.DualThrottleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.model.data.ModelData;

import java.util.ArrayList;
import java.util.List;

/**
 * The Dual Throttle's two levers and lamps (MB-50d, D299): the single throttle's own handle model at each lever's level
 * and its lamp (off, gold on HOLD, red while the lift falls short), drawn from the block entity in the block's frame
 * (built facing north, turned to its facing), the left lever 4 pixels toward the facing's counter-clockwise side and
 * the right 4 toward its clockwise side. The body, slots and plates are the block's baked model. Drawn into the fixed
 * solid block sheet only.
 */
public class DualThrottleRenderer implements BlockEntityRenderer<DualThrottleBlockEntity> {
    private static final ResourceLocation[] HANDLES = new ResourceLocation[11];
    private static final ResourceLocation LAMP_OFF = model("mobile_throttle_lamp_off"), LAMP_HOLD = model("mobile_throttle_lamp_hold"),
            LAMP_SHORT = model("mobile_throttle_lamp_short");
    /** Where each lever's handle and lamp sit, in pixels across from the single throttle's (left, right). */
    private static final float[] HANDLE_DX = {-4, 4}, LAMP_DX = {-6, 2};

    static {
        for (int i = 0; i <= 10; i++) {
            HANDLES[i] = model("mobile_throttle_handle_" + i);
        }
    }

    private static ResourceLocation model(String name) {
        return ResourceLocation.tryParse(BSPMobile.MODID + ":block/" + name);
    }

    /** The models this renderer draws, loaded beside the blocks' own (they are parts of the throttle's blockstate only). */
    public static List<ResourceLocation> models() {
        List<ResourceLocation> out = new ArrayList<>(List.of(HANDLES));
        out.add(LAMP_OFF);
        out.add(LAMP_HOLD);
        out.add(LAMP_SHORT);
        return out;
    }

    public DualThrottleRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(DualThrottleBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!(be.getBlockState().getBlock() instanceof DualThrottleBlock)) {
            return;
        }
        Direction facing = be.getBlockState().getValue(DualThrottleBlock.FACING);
        ModelBlockRenderer renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180)); // the model is built facing north
        pose.translate(-0.5, -0.5, -0.5);
        for (int lever = 0; lever < 2; lever++) {
            draw(renderer, pose, buffers, HANDLES[be.level(lever)], HANDLE_DX[lever], light, overlay);
            ResourceLocation lamp = !be.hold(lever) ? LAMP_OFF : be.shortOf(lever) ? LAMP_SHORT : LAMP_HOLD;
            draw(renderer, pose, buffers, lamp, LAMP_DX[lever], light, overlay);
        }
        pose.popPose();
    }

    private static void draw(ModelBlockRenderer renderer, PoseStack pose, MultiBufferSource buffers, ResourceLocation id, float dx, int light, int overlay) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
        pose.pushPose();
        pose.translate(dx / 16f, 0, 0);
        renderer.renderModel(pose.last(), buffers.getBuffer(Sheets.solidBlockSheet()), null, model, 1f, 1f, 1f, light, overlay, ModelData.EMPTY, RenderType.solid());
        pose.popPose();
    }
}
