package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A balloon tile's channel (MB-17c), the same for its whole envelope. */
public class BalloonBlockEntity extends PartChannelEntity {
    public BalloonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_BALLOON_ENTITY.get(), pos, state);
    }
}
