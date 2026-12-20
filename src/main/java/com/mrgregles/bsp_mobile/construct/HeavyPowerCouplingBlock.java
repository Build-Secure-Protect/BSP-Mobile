package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.mrgregles.bsp_mobile.construct.PowerCouplingBlock.FACING;
import static com.mrgregles.bsp_mobile.construct.PowerCouplingBlock.STATE;

/**
 * The Heavy Power Coupling (MB-60e; D346): an upright 2 × 2 × 1 plate facing its placer, this controller (bottom left,
 * seen from the front) and three {@link HeavyPowerCouplingPartBlock} fillers (the Lift Rotor's pattern). It is placed as
 * one where the room to its right and above is clear; breaking any of its blocks breaks the whole and gives back its
 * item once. Each of its four blocks trades as a Power Coupling does (front out, back and sides in), sharing
 * {@code coupling.heavyRate}, 4,000 FE a tick each way.
 */
public class HeavyPowerCouplingBlock extends BaseEntityBlock implements EnergyBus.Machine {
    public HeavyPowerCouplingBlock() {
        super(PowerCouplingBlock.props().pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATE, PowerCouplingBlock.Flow.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STATE);
    }

    /** The plate's cells: the controller (slice 0), its right (1), above it (2), above its right (3); right as seen from the front. */
    public static List<BlockPos> cells(BlockPos controller, Direction facing) {
        Direction right = facing.getCounterClockWise();
        return List.of(controller, controller.relative(right), controller.above(), controller.above().relative(right));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        return fits(ctx.getLevel(), ctx.getClickedPos(), facing) ? defaultBlockState().setValue(FACING, facing) : null;
    }

    /** True when the plate's other cells are free. */
    public static boolean fits(LevelReader level, BlockPos controller, Direction facing) {
        List<BlockPos> cells = cells(controller, facing);
        for (int i = 1; i < cells.size(); i++) {
            if (level.isOutsideBuildHeight(cells.get(i)) || !level.getBlockState(cells.get(i)).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        placeFillers(level, pos, state.getValue(FACING));
    }

    public static void placeFillers(Level level, BlockPos controller, Direction facing) {
        List<BlockPos> cells = cells(controller, facing);
        for (int i = 1; i < cells.size(); i++) {
            level.setBlock(cells.get(i), ModBlocks.MOBILE_HEAVY_POWER_COUPLING_PART.get().state(facing, i), Block.UPDATE_ALL);
        }
    }

    /** Sets a whole Heavy down when it fits; for tests and commands. */
    public static boolean place(Level level, BlockPos controller, Direction facing) {
        if (!fits(level, controller, facing)) {
            return false;
        }
        level.setBlock(controller, ModBlocks.MOBILE_HEAVY_POWER_COUPLING.get().defaultBlockState().setValue(FACING, facing), Block.UPDATE_ALL);
        placeFillers(level, controller, facing);
        return true;
    }

    /** True when every filler stands where it should. */
    public static boolean whole(LevelReader level, BlockPos controller, BlockState state) {
        List<BlockPos> cells = cells(controller, state.getValue(FACING));
        for (int i = 1; i < cells.size(); i++) {
            if (!level.getBlockState(cells.get(i)).is(ModBlocks.MOBILE_HEAVY_POWER_COUPLING_PART.get())) {
                return false;
            }
        }
        return true;
    }

    /** A filler went: the plate breaks and drops its item once. */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!whole(level, pos, state)) {
            level.destroyBlock(pos, com.mrgregles.bsp_mobile.construct.WholeBreak.drops(level, pos)); // by damage's roll when damage broke a filler (B326)
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            List<BlockPos> cells = cells(pos, state.getValue(FACING));
            for (int i = 1; i < cells.size(); i++) {
                if (level.getBlockState(cells.get(i)).is(ModBlocks.MOBILE_HEAVY_POWER_COUPLING_PART.get())) {
                    level.removeBlock(cells.get(i), false);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return PowerCouplingBlock.open(level, pos, player, hand);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerCouplingBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlocks.MOBILE_POWER_COUPLING_ENTITY.get(), PowerCouplingBlockEntity::serverTick);
    }
}
