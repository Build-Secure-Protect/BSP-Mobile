package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Mobile Channel Receiver (MB-15b, D85; Look A of tools/preview/controls_concepts.html): the redstone signal it
 * receives, over fifteen, is its channel's power. Right-click with a dye to choose the channel.
 */
public class ChannelBlock extends Block {
    public static final IntegerProperty POWER = IntegerProperty.create("power", 0, 15);

    public ChannelBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops());
        registerDefaultState(stateDefinition.any().setValue(POWER, 0).setValue(Channels.CONTROL_CHANNEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWER, Channels.CONTROL_CHANNEL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(POWER, ctx.getLevel().getBestNeighborSignal(ctx.getClickedPos()));
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        int power = level.getBestNeighborSignal(pos);
        if (power != state.getValue(POWER)) {
            level.setBlock(pos, state.setValue(POWER, power), 2);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int ch = Channels.ofDye(player.getItemInHand(hand));
        if (ch < 0) {
            return InteractionResult.PASS;
        }
        if (Channels.lockedOut(level, pos, player)) {
            return InteractionResult.CONSUME; // only those the lock admits (D159)
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(Channels.CONTROL_CHANNEL, ch), 3);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.bsp_mobile.channel.receiver", Channels.name(ch)), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
