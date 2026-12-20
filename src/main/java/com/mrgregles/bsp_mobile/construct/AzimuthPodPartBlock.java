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
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * An Azimuth Pod's mount (MB-30i, D409): the block above its pod, carrying the pod's facing. Mining or blasting it breaks
 * the whole pod once, from the pod's next tick; a creative player's mining takes it away without a drop. A dye on it sets
 * the pod's channel. As tough as the pod (D412).
 */
public class AzimuthPodPartBlock extends Block {
    public AzimuthPodPartBlock() {
        super(Properties.of().mapColor(MapColor.SNOW).strength(3.0F * 1.25F * 1.25F, 6.0F * 1.25F * 1.25F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK).noLootTable());
        registerDefaultState(stateDefinition.any().setValue(AirPropellerBlock.FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AirPropellerBlock.FACING);
    }

    public BlockState state(Direction facing) {
        return defaultBlockState().setValue(AirPropellerBlock.FACING, facing);
    }

    /** Where this mount's pod hangs. */
    public static BlockPos controllerPos(BlockPos pos) {
        return pos.below();
    }

    private static boolean podAt(Level level, BlockPos pod) {
        return level.getBlockState(pod).getBlock() instanceof AzimuthPodBlock;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
            BlockPos pod = controllerPos(pos);
            if (podAt(level, pod)) {
                level.removeBlock(pod, false);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            BlockPos pod = controllerPos(pos);
            if (podAt(level, pod)) {
                level.scheduleTick(pod, level.getBlockState(pod).getBlock(), 1);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos pod = controllerPos(pos);
        if (!podAt(level, pod)) {
            return InteractionResult.PASS;
        }
        return Channels.dye(level, pod, level.getBlockState(pod), player, player.getItemInHand(hand));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(ModBlocks.MOBILE_AZIMUTH_POD.get());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(AirPropellerBlock.FACING, rotation.rotate(state.getValue(AirPropellerBlock.FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(AirPropellerBlock.FACING, mirror.mirror(state.getValue(AirPropellerBlock.FACING)));
    }
}
