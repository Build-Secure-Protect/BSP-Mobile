package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The gyros (MB-20f, DS37 Armillary, DR11; D151; stand-in looks until the hand-over: D142): steadying beyond the core's
 * own gyroscope (D73). Each adds a righting torque against pitch and roll ({@link #steadying()}, newton-metres a radian
 * of tilt, with damping against the spin) that does not grow with the construct, so it counts most on big or
 * unbalanced builds. A redstone signal on any of its blocks lowers it ({@code power}: at 15 it gives nothing), as the
 * design's rings lean less. Sizes: the Gyro 1×1×1 (T2), the Gyro 2×2×2 (T2), the Large Gyro 3×3×3 (T3) and the Control
 * Moment Gyro 2×2×2 (T4); the bigger ones are this controller and {@link GyroPartBlock} fillers in a cube that grows
 * the way its placer looked, to their right and up. No engine turns them and they burn nothing.
 */
public class GyroBlock extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty POWER = BlockStateProperties.POWER;
    private final int size, tier;
    private final Supplier<Double> kilonewtonMetres;
    private final Supplier<? extends GyroPartBlock> part;

    public GyroBlock(int size, int tier, Supplier<Double> kilonewtonMetres, @Nullable Supplier<? extends GyroPartBlock> part) {
        super(Properties.of().mapColor(MapColor.METAL).strength(4.0F, 6.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
        this.size = size;
        this.tier = tier;
        this.kilonewtonMetres = kilonewtonMetres;
        this.part = part;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWER, 0));
    }

    public int size() {
        return size;
    }

    public int tier() {
        return tier;
    }

    /** Its full steadying, newton-metres a radian of tilt (the config's kilonewton-metres). */
    public double steadying() {
        return 1000 * kilonewtonMetres.get();
    }

    /** What it gives under a signal of {@code power}: full at 0, none at 15. */
    public static double share(int power) {
        return Math.max(0, Math.min(1, (15 - power) / 15.0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWER);
    }

    /** The cube's cells from the controller: index a + b·n + c·n² along the facing, its right and up (0 the controller). */
    public static List<BlockPos> cells(BlockPos controller, Direction facing, int n) {
        List<BlockPos> out = new ArrayList<>();
        Direction right = facing.getClockWise();
        for (int c = 0; c < n; c++) {
            for (int b = 0; b < n; b++) {
                for (int a = 0; a < n; a++) {
                    out.add(controller.relative(facing, a).relative(right, b).relative(Direction.UP, c));
                }
            }
        }
        return out;
    }

    public List<BlockPos> cells(BlockPos controller, BlockState state) {
        return cells(controller, state.getValue(FACING), size);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection();
        if (!fits(ctx.getLevel(), ctx.getClickedPos(), facing)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(POWER, ctx.getLevel().getBestNeighborSignal(ctx.getClickedPos()));
    }

    public boolean fits(LevelReader level, BlockPos controller, Direction facing) {
        List<BlockPos> cells = cells(controller, facing, size);
        for (int i = 1; i < cells.size(); i++) {
            if (!FillerCells.free(level, cells.get(i))) { // nobody standing there either (MB-30l)
                return false;
            }
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        placeFillers(level, pos, state.getValue(FACING));
    }

    public void placeFillers(Level level, BlockPos controller, Direction facing) {
        if (part == null) {
            return;
        }
        List<BlockPos> cells = cells(controller, facing, size);
        for (int i = 1; i < cells.size(); i++) {
            level.setBlock(cells.get(i), part.get().state(facing, i), Block.UPDATE_ALL);
        }
    }

    /** Sets a whole gyro down when it fits; for tests and commands. */
    public boolean place(Level level, BlockPos controller, Direction facing) {
        if (!fits(level, controller, facing)) {
            return false;
        }
        level.setBlock(controller, defaultBlockState().setValue(FACING, facing), Block.UPDATE_ALL);
        placeFillers(level, controller, facing);
        return true;
    }

    public boolean whole(LevelReader level, BlockPos controller, BlockState state) {
        if (part == null) {
            return true;
        }
        List<BlockPos> cells = cells(controller, state);
        for (int i = 1; i < cells.size(); i++) {
            if (!level.getBlockState(cells.get(i)).is(part.get())) {
                return false;
            }
        }
        return true;
    }

    /** Reads the strongest signal on any of its blocks into {@code power}, so the construct sees the change. */
    public void readPower(Level level, BlockPos controller, BlockState state) {
        int p = 0;
        for (BlockPos c : cells(controller, state)) {
            p = Math.max(p, level.getBestNeighborSignal(c));
        }
        if (p != state.getValue(POWER)) {
            level.setBlock(controller, state.setValue(POWER, p), Block.UPDATE_ALL);
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (!level.isClientSide) {
            readPower(level, pos, state);
        }
    }

    /** A filler went: if the cube really misses a cell, the gyro breaks and drops its item once (as a jet, MB-16a). */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!whole(level, pos, state)) {
            level.destroyBlock(pos, WholeBreak.drops(level, pos)); // by damage's roll when damage broke a filler (B326, B30)
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && part != null) {
            List<BlockPos> cells = cells(pos, state);
            for (int i = 1; i < cells.size(); i++) {
                if (level.getBlockState(cells.get(i)).is(part.get())) {
                    level.removeBlock(cells.get(i), false);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    /** The middle of the cube (shipyard coordinates). */
    public double[] middle(BlockPos controller, BlockState state) {
        double x = 0, y = 0, z = 0;
        List<BlockPos> cells = cells(controller, state);
        for (BlockPos c : cells) {
            x += c.getX() + 0.5;
            y += c.getY() + 0.5;
            z += c.getZ() + 0.5;
        }
        return new double[]{x / cells.size(), y / cells.size(), z / cells.size()};
    }
}
