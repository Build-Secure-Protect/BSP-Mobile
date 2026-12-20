package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A Ducted Fan's filler (MB-30j, D415): {@code slice} 1 to 24 of the 5×5 round its hub. Mining or blasting it breaks the
 * whole fan once, from the hub's next tick; a creative player's mining takes it away without a drop. A dye on it sets the
 * fan's channel. As tough as the hub (D419).
 */
public class DuctedFanPartBlock extends Block {
    public static final IntegerProperty SLICE = IntegerProperty.create("slice", 1, 24);

    public DuctedFanPartBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(5.0F * 1.25F, 6.0F * 1.25F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK).noLootTable());
        registerDefaultState(stateDefinition.any().setValue(LiftRotorBlock.FACING, Direction.UP).setValue(LiftRotorBlock.ROLL, Direction.NORTH).setValue(SLICE, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LiftRotorBlock.FACING, LiftRotorBlock.ROLL, SLICE);
    }

    public BlockState state(Direction facing, Direction roll, int slice) {
        return defaultBlockState().setValue(LiftRotorBlock.FACING, facing).setValue(LiftRotorBlock.ROLL, roll).setValue(SLICE, slice);
    }

    /** Where this filler's hub stands. */
    public static BlockPos controllerPos(BlockPos pos, BlockState state) {
        Direction[] e = LiftRotorBlock.edges(state.getValue(LiftRotorBlock.FACING), state.getValue(LiftRotorBlock.ROLL));
        int[] o = DuctedFanBlock.SQUARE[state.getValue(SLICE) - 1];
        return pos.relative(e[0], -o[0]).relative(e[1], -o[1]);
    }

    private static boolean hubAt(Level level, BlockPos hub) {
        return level.getBlockState(hub).getBlock() instanceof DuctedFanBlock;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
            BlockPos hub = controllerPos(pos, state);
            if (hubAt(level, hub)) {
                level.removeBlock(hub, false);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            BlockPos hub = controllerPos(pos, state);
            if (hubAt(level, hub)) {
                level.scheduleTick(hub, level.getBlockState(hub).getBlock(), 1);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos hub = controllerPos(pos, state);
        if (!hubAt(level, hub)) {
            return InteractionResult.PASS;
        }
        return Channels.dye(level, hub, level.getBlockState(hub), player, player.getItemInHand(hand));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(ModBlocks.MOBILE_DUCTED_FAN.get());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(LiftRotorBlock.FACING, rotation.rotate(state.getValue(LiftRotorBlock.FACING))).setValue(LiftRotorBlock.ROLL, rotation.rotate(state.getValue(LiftRotorBlock.ROLL)));
    }

    /** Mirrored, it takes the slice of its mirrored place in the square, so it still finds its hub (B206). */
    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        Direction f = state.getValue(LiftRotorBlock.FACING), r = state.getValue(LiftRotorBlock.ROLL);
        Direction nf = mirror.mirror(f), nr = mirror.mirror(r);
        int slice = CentredFillers.mirrored(DuctedFanBlock.SQUARE, state.getValue(SLICE), LiftRotorBlock.edges(f, r), LiftRotorBlock.edges(nf, nr), mirror);
        return state.setValue(LiftRotorBlock.FACING, nf).setValue(LiftRotorBlock.ROLL, nr).setValue(SLICE, slice);
    }
}
