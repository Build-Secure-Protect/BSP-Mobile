package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.function.Supplier;

/**
 * A block under an id that changed (DR19's id list, section 4): it becomes its new block when it is set down or when its
 * chunk loads ({@link com.mrgregles.bsp_mobile.registry.Renames}). The helm, the throttle and the fuel line (MB-22h, D165)
 * use the stand-ins here: each the real block under its old id, so an old save reads whole with every property and its
 * block entity, then swapped for the {@code _t1} block with the same properties and the block entity's data.
 */
public interface Renamed {
    void renew(Level level, BlockPos pos, BlockState old);

    /** Swaps the stand-in at {@code pos} for {@code to}: every property they share carried over, and the block entity's data. */
    static void swap(Level level, BlockPos pos, BlockState old, Block to) {
        CompoundTag tag = level.getBlockEntity(pos) != null ? level.getBlockEntity(pos).saveWithoutMetadata() : null;
        BlockState now = to.defaultBlockState();
        for (Property<?> p : old.getProperties()) {
            if (now.hasProperty(p)) {
                now = copy(now, old, p);
            }
        }
        level.setBlock(pos, now, Block.UPDATE_ALL);
        var be = level.getBlockEntity(pos);
        if (tag != null && be != null) {
            be.load(tag);
            be.setChanged();
        }
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState to, BlockState from, Property<T> p) {
        return to.setValue(p, from.getValue(p));
    }

    /** The helm under {@code mobile_helm}. */
    final class Helm extends HelmBlock implements Renamed {
        private final Supplier<? extends Block> target;

        public Helm(Supplier<? extends Block> target) {
            this.target = target;
        }

        @Override
        public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
            super.onPlace(state, level, pos, old, moving);
            if (!level.isClientSide) {
                level.scheduleTick(pos, this, 1);
            }
        }

        @Override
        public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            renew(level, pos, state);
        }

        @Override
        public void renew(Level level, BlockPos pos, BlockState old) {
            swap(level, pos, old, target.get());
        }
    }

    /** The throttle under {@code mobile_throttle}. */
    final class Throttle extends ThrottleBlock implements Renamed {
        private final Supplier<? extends Block> target;

        public Throttle(Supplier<? extends Block> target) {
            this.target = target;
        }

        @Override
        public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
            super.onPlace(state, level, pos, old, moving);
            if (!level.isClientSide) {
                level.scheduleTick(pos, this, 1);
            }
        }

        @Override
        public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            renew(level, pos, state);
        }

        @Override
        public void renew(Level level, BlockPos pos, BlockState old) {
            swap(level, pos, old, target.get());
        }
    }

    /** The fuel line under {@code mobile_fuel_line}. */
    final class FuelLine extends FuelLineBlock implements Renamed {
        private final Supplier<? extends Block> target;

        public FuelLine(Supplier<? extends Block> target) {
            this.target = target;
        }

        @Override
        public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
            super.onPlace(state, level, pos, old, moving);
            if (!level.isClientSide) {
                level.scheduleTick(pos, this, 1);
            }
        }

        @Override
        public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            renew(level, pos, state);
        }

        @Override
        public void renew(Level level, BlockPos pos, BlockState old) {
            swap(level, pos, old, target.get());
        }
    }
}
