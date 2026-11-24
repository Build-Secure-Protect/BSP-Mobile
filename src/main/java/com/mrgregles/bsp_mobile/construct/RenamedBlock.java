package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

import java.util.function.Supplier;

/**
 * A block under an id that changed (DR19's id list, section 4; MB-17c): what an older world, saved construct or
 * structure file holds. It becomes its new block when it is set down (a scheduled tick) or when its chunk loads
 * ({@link com.mrgregles.bsp_mobile.registry.Renames}), keeping its dye channel (in the new block's entity for a grown
 * part). Block lookups by name do not follow registry aliases, so the old id has to stay a block. It carries the old
 * channel property so old saves read whole. Not in the creative tab; drops nothing.
 */
public class RenamedBlock extends Block implements Renamed {
    private final Supplier<? extends Block> target;

    public RenamedBlock(Supplier<? extends Block> target, Properties props) {
        super(props.noLootTable());
        this.target = target;
        registerDefaultState(stateDefinition.any().setValue(Channels.PART_CHANNEL, Channels.HELM));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Channels.PART_CHANNEL);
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

    /** Becomes the new block, its channel carried over. */
    @Override
    public void renew(Level level, BlockPos pos, BlockState old) {
        Block to = target.get();
        BlockState now = to.defaultBlockState();
        int channel = old.getValue(Channels.PART_CHANNEL);
        if (now.hasProperty(Channels.PART_CHANNEL)) {
            now = now.setValue(Channels.PART_CHANNEL, channel);
        }
        level.setBlock(pos, now, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof Channels.Holder h && channel != Channels.HELM) {
            h.setChannel(channel);
            if (level.getBlockState(pos).getBlock() instanceof Grown.Tile tile) {
                tile.joined(level, Grown.box(level, pos)); // the envelope it joined agrees on the channel again
            }
        }
    }
}
