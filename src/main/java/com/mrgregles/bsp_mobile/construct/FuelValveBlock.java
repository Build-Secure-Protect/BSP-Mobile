package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Fuel Valve (MB-20a, DR15, D118; DS39's gate valve, a stand-in look until the hand-over: D142): a fuel line that
 * can shut. Right-click it with an empty hand to open or shut it ({@code open}); a redstone signal shuts it whatever
 * the hand set ({@code powered}). A shut valve is no part of the fuel network ({@link Fuel#networks}): the line splits
 * there, and the engines past it starve once their side runs dry. Its arms join as a line's do.
 */
public class FuelValveBlock extends FuelLineBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN, POWERED = BlockStateProperties.POWERED;

    public FuelValveBlock() {
        registerDefaultState(defaultBlockState().setValue(OPEN, true).setValue(POWERED, false));
    }

    /** True when fuel passes: open by hand and no signal. */
    public static boolean passes(BlockState state) {
        return state.getBlock() instanceof FuelValveBlock && state.getValue(OPEN) && !state.getValue(POWERED);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OPEN, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        return s == null ? null : s.setValue(POWERED, ctx.getLevel().hasNeighborSignal(ctx.getClickedPos()));
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_ALL);
            sound(level, pos, passes(state.setValue(POWERED, powered)));
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS; // a block in hand still places against it
        }
        if (Channels.lockedOut(level, pos, player)) {
            return InteractionResult.CONSUME; // only those the lock admits turn it (D159)
        }
        if (!level.isClientSide) {
            BlockState next = state.setValue(OPEN, !state.getValue(OPEN));
            level.setBlock(pos, next, Block.UPDATE_ALL);
            sound(level, pos, passes(next));
            String key = !next.getValue(OPEN) ? "shut" : next.getValue(POWERED) ? "held" : "open";
            player.displayClientMessage(Component.translatable("message.bsp_mobile.valve." + key), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The valve's lever clacks as it opens or shuts (MB-21b, {@code control.lever}), higher opening. */
    private static void sound(Level level, BlockPos pos, boolean open) {
        com.mrgregles.bsp_mobile.registry.ModSounds.play(level, pos, "control.lever", 0.6f, open ? 1.2f : 0.9f);
    }
}
