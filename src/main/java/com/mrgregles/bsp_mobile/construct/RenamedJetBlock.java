package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * The small jet under its old id, {@code mobile_jet_engine} (MB-20k, the id list's renames): what older worlds, saved
 * constructs and structure files hold. It carries the jet's facing, roll and channel so old saves read whole, and becomes
 * the {@code mobile_small_jet_t3} with them when set down or when its chunk loads ({@link com.mrgregles.bsp_mobile.registry.Renames}).
 * Not in the creative tab; drops nothing.
 */
public class RenamedJetBlock extends Block implements Renamed {
    public RenamedJetBlock(Properties props) {
        super(props.noLootTable());
        registerDefaultState(stateDefinition.any().setValue(JetBlock.FACING, Direction.NORTH).setValue(JetBlock.ROLL, Direction.NORTH)
                .setValue(Channels.PART_CHANNEL, Channels.HELM));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(JetBlock.FACING, JetBlock.ROLL, Channels.PART_CHANNEL);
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

    /** Becomes the small jet under its new id, facing, roll and channel kept. */
    @Override
    public void renew(Level level, BlockPos pos, BlockState old) {
        level.setBlock(pos, ModBlocks.MOBILE_JET_ENGINE.get().defaultBlockState().setValue(JetBlock.FACING, old.getValue(JetBlock.FACING))
                .setValue(JetBlock.ROLL, old.getValue(JetBlock.ROLL)).setValue(Channels.PART_CHANNEL, old.getValue(Channels.PART_CHANNEL)), Block.UPDATE_ALL);
    }
}
