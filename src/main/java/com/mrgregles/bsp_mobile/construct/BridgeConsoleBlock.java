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
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * The Bridge Console (MB-50f, D302 to D305; DR19, DS43): a fixed row of three, that tier's helm in the middle (this
 * block: it drives as a helm, its {@code live} gauge included) and a desk to its left and right ({@link BridgeConsolePartBlock},
 * slices 1 and 2, left and right looking the way it faces, as the driver does). One item places all three when both sides
 * are free; breaking any of them breaks the console and drops the one item, as a gyro. The desks follow the helm's
 * {@code live}. T3 and T4.
 */
public class BridgeConsoleBlock extends HelmBlock {
    private final Supplier<? extends BridgeConsolePartBlock> part;

    public BridgeConsoleBlock(int tier, Supplier<? extends BridgeConsolePartBlock> part) {
        super(tier);
        this.part = part;
    }

    /** The console's cells: the middle, then the left desk (slice 1), then the right (slice 2). */
    public static List<BlockPos> cells(BlockPos middle, Direction facing) {
        return List.of(middle, middle.relative(facing.getCounterClockWise()), middle.relative(facing.getClockWise()));
    }

    public boolean fits(LevelReader level, BlockPos middle, Direction facing) {
        List<BlockPos> cells = cells(middle, facing);
        for (int i = 1; i < cells.size(); i++) {
            if (!FillerCells.free(level, cells.get(i))) { // nobody standing there either (MB-30l)
                return false;
            }
        }
        return true;
    }

    /** Refused (nothing placed) when a desk's place is not free (D303). */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        if (s == null || !fits(ctx.getLevel(), ctx.getClickedPos(), s.getValue(FACING))) {
            if (ctx.getPlayer() != null && !ctx.getLevel().isClientSide) {
                ctx.getPlayer().displayClientMessage(net.minecraft.network.chat.Component.translatable("message.bsp_mobile.bridge.no_room"), true);
            }
            return null;
        }
        return s;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        placeDesks(level, pos, state);
    }

    private void placeDesks(Level level, BlockPos middle, BlockState state) {
        List<BlockPos> cells = cells(middle, state.getValue(FACING));
        for (int i = 1; i < cells.size(); i++) {
            level.setBlock(cells.get(i), part.get().state(state.getValue(FACING), i, state.getValue(LIVE)), Block.UPDATE_ALL);
        }
    }

    /** Sets a whole console down when it fits; for tests and commands. */
    public boolean place(Level level, BlockPos middle, Direction facing) {
        if (!fits(level, middle, facing)) {
            return false;
        }
        BlockState s = defaultBlockState().setValue(FACING, facing);
        level.setBlock(middle, s, Block.UPDATE_ALL);
        placeDesks(level, middle, s);
        return true;
    }

    public boolean whole(LevelReader level, BlockPos middle, BlockState state) {
        List<BlockPos> cells = cells(middle, state.getValue(FACING));
        for (int i = 1; i < cells.size(); i++) {
            BlockState d = level.getBlockState(cells.get(i));
            if (!d.is(part.get()) || d.getValue(BridgeConsolePartBlock.SLICE) != i) {
                return false;
            }
        }
        return true;
    }

    /** The desks light and go dark with the helm (D305): a redraw only. */
    void desksLive(Level level, BlockPos middle, BlockState state, boolean live) {
        List<BlockPos> cells = cells(middle, state.getValue(FACING));
        for (int i = 1; i < cells.size(); i++) {
            BlockState d = level.getBlockState(cells.get(i));
            if (d.is(part.get()) && d.getValue(LIVE) != live) {
                level.setBlock(cells.get(i), d.setValue(LIVE, live), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** A desk went: if the row really misses one, the console breaks and drops its item once (as a gyro). */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!whole(level, pos, state)) {
            level.destroyBlock(pos, WholeBreak.drops(level, pos)); // by damage's roll when damage broke a filler (B326, B30)
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            List<BlockPos> cells = cells(pos, state.getValue(FACING));
            for (int i = 1; i < cells.size(); i++) {
                if (level.getBlockState(cells.get(i)).is(part.get())) {
                    level.removeBlock(cells.get(i), false);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
