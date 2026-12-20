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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A Ducted Marine Propeller's ring block (MB-30h, D400): {@code slice} 1 to 8 of the ring round its hub. Mining or blasting
 * it breaks the whole propeller once, from the hub's next tick; a creative player's mining takes it away without a drop. A
 * dye on it sets the propeller's channel. As tough as the hub (D403).
 */
public class DuctedMarinePropellerPartBlock extends Block {
    public static final IntegerProperty SLICE = IntegerProperty.create("slice", 1, 8);

    public DuctedMarinePropellerPartBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F * 1.25F, 6.0F * 1.25F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK).noLootTable());
        registerDefaultState(stateDefinition.any().setValue(AirPropellerBlock.FACING, Direction.NORTH).setValue(AirPropellerBlock.ROLL, Direction.NORTH).setValue(SLICE, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AirPropellerBlock.FACING, AirPropellerBlock.ROLL, SLICE);
    }

    public BlockState state(Direction facing, Direction roll, int slice) {
        return defaultBlockState().setValue(AirPropellerBlock.FACING, facing).setValue(AirPropellerBlock.ROLL, roll).setValue(SLICE, slice);
    }

    /** Where this ring block's hub stands. */
    public static BlockPos controllerPos(BlockPos pos, BlockState state) {
        Direction[] e = DuctedMarinePropellerBlock.edges(state.getValue(AirPropellerBlock.FACING), state.getValue(AirPropellerBlock.ROLL));
        int[] o = DuctedMarinePropellerBlock.RING[state.getValue(SLICE) - 1];
        return pos.relative(e[0], -o[0]).relative(e[1], -o[1]);
    }

    private static boolean hubAt(Level level, BlockPos hub) {
        return level.getBlockState(hub).getBlock() instanceof DuctedMarinePropellerBlock;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
            BlockPos hub = controllerPos(pos, state);
            if (hubAt(level, hub)) {
                level.removeBlock(hub, false);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            BlockPos hub = controllerPos(pos, state);
            if (hubAt(level, hub)) {
                level.scheduleTick(hub, level.getBlockState(hub).getBlock(), 1);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos hub = controllerPos(pos, state);
        if (!hubAt(level, hub)) {
            return InteractionResult.PASS;
        }
        return Channels.dye(level, hub, level.getBlockState(hub), player, player.getItemInHand(hand));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED.get());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(AirPropellerBlock.FACING, rotation.rotate(state.getValue(AirPropellerBlock.FACING))).setValue(AirPropellerBlock.ROLL, rotation.rotate(state.getValue(AirPropellerBlock.ROLL)));
    }

    /** Mirrored, it takes the slice of its mirrored place in the ring, so it still finds its hub (B206). */
    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        Direction f = state.getValue(AirPropellerBlock.FACING), r = state.getValue(AirPropellerBlock.ROLL);
        Direction nf = mirror.mirror(f), nr = mirror.mirror(r);
        int slice = CentredFillers.mirrored(DuctedMarinePropellerBlock.RING, state.getValue(SLICE), DuctedMarinePropellerBlock.edges(f, r),
                DuctedMarinePropellerBlock.edges(nf, nr), mirror);
        return state.setValue(AirPropellerBlock.FACING, nf).setValue(AirPropellerBlock.ROLL, nr).setValue(SLICE, slice);
    }
}
