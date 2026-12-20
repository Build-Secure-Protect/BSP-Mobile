package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;

/** A Coaxial Lift Rotor's base filler (MB-30g): the Lift Rotor's filler, picking the Coaxial. */
public class CoaxialLiftRotorPartBlock extends LiftRotorPartBlock {
    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL.get());
    }
}
