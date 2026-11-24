package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.HitResult;

import java.util.function.Supplier;

/**
 * A gyro's filler (MB-20f): {@code slice} 1 to n³ − 1 of its cube. Mining or blasting it breaks the whole gyro once,
 * from the controller's next tick; a creative player's mining takes it away without a drop. A signal on it reaches the
 * controller's {@code power}. One class per cube size (its slice range), a block per gyro.
 */
public abstract class GyroPartBlock extends Block {
    private final Supplier<? extends GyroBlock> controller;

    protected GyroPartBlock(Supplier<? extends GyroBlock> controller) {
        super(Properties.of().mapColor(MapColor.METAL).strength(4.0F, 6.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK).noLootTable());
        this.controller = controller;
        registerDefaultState(stateDefinition.any().setValue(GyroBlock.FACING, Direction.NORTH).setValue(slice(), 1));
    }

    public abstract IntegerProperty slice();

    public abstract int size();

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GyroBlock.FACING, slice());
    }

    public BlockState state(Direction facing, int slice) {
        return defaultBlockState().setValue(GyroBlock.FACING, facing).setValue(slice(), slice);
    }

    /** Where this filler's controller stands. */
    public BlockPos controllerPos(BlockPos pos, BlockState state) {
        int n = size(), i = state.getValue(slice());
        Direction facing = state.getValue(GyroBlock.FACING);
        return pos.relative(facing, -(i % n)).relative(facing.getClockWise(), -((i / n) % n)).relative(Direction.UP, -(i / (n * n)));
    }

    private boolean controllerAt(Level level, BlockPos ctrl) {
        return level.getBlockState(ctrl).is(controller.get());
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
            BlockPos ctrl = controllerPos(pos, state);
            if (controllerAt(level, ctrl)) {
                level.removeBlock(ctrl, false);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            BlockPos ctrl = controllerPos(pos, state);
            if (controllerAt(level, ctrl)) {
                level.scheduleTick(ctrl, level.getBlockState(ctrl).getBlock(), 1);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        BlockPos ctrl = controllerPos(pos, state);
        if (!level.isClientSide && controllerAt(level, ctrl)) {
            controller.get().readPower(level, ctrl, level.getBlockState(ctrl));
        }
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(controller.get());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(GyroBlock.FACING, rotation.rotate(state.getValue(GyroBlock.FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(GyroBlock.FACING, mirror.mirror(state.getValue(GyroBlock.FACING)));
    }

    /** A 2×2×2 gyro's fillers. */
    public static class Eight extends GyroPartBlock {
        public static final IntegerProperty SLICE = IntegerProperty.create("slice", 1, 7);

        public Eight(Supplier<? extends GyroBlock> controller) {
            super(controller);
        }

        @Override
        public IntegerProperty slice() {
            return SLICE;
        }

        @Override
        public int size() {
            return 2;
        }
    }

    /** A 3×3×3 gyro's fillers. */
    public static class TwentySeven extends GyroPartBlock {
        public static final IntegerProperty SLICE = IntegerProperty.create("slice", 1, 26);

        public TwentySeven(Supplier<? extends GyroBlock> controller) {
            super(controller);
        }

        @Override
        public IntegerProperty slice() {
            return SLICE;
        }

        @Override
        public int size() {
            return 3;
        }
    }
}
