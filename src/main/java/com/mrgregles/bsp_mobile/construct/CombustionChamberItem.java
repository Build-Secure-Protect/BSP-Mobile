package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * The Combustion Chamber (MB-20h, DS23, DR4): installed in a Built Jet 2 long (an intake and a turbine) by using it on
 * the jet, so the jet burns and pushes. A jet holds one; breaking the jet gives it back.
 */
public class CombustionChamberItem extends Item {
    public CombustionChamberItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> lines,
                                net.minecraft.world.item.TooltipFlag flag) {
        lines.add(Component.translatable("item.bsp_mobile.mobile_combustion_chamber.tooltip").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof BuiltJetBlock)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            String why = s.getValue(BuiltJetBlock.CHAMBER) ? "has" : BuiltJetBlock.length(level, pos) != 2 ? "length" : null;
            if (why != null) {
                if (ctx.getPlayer() != null) {
                    ctx.getPlayer().displayClientMessage(Component.translatable("message.bsp_mobile.chamber." + why), true);
                }
                return InteractionResult.FAIL;
            }
            List<BlockPos> box = Grown.box(level, pos);
            BuiltJetBlock.setChamber(level, box, true, net.minecraft.world.level.block.Block.UPDATE_ALL);
            if (ctx.getPlayer() == null || !ctx.getPlayer().isCreative()) {
                ctx.getItemInHand().shrink(1);
            }
            if (ctx.getPlayer() != null) {
                ctx.getPlayer().displayClientMessage(Component.translatable("message.bsp_mobile.chamber.fitted"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
