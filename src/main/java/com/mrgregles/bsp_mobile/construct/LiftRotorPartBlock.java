package com.mrgregles.bsp_mobile.construct;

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
 * A Lift Rotor's base filler (MB-20e): {@code slice} 1 to 3 of the 2×2 base. Mining or blasting it breaks the whole
 * rotor once, from its controller's next tick; a creative player's mining takes the rotor away without a drop. A dye
 * on it sets the rotor's channel.
 */
public class LiftRotorPartBlock extends Block {
    public static final IntegerProperty SLICE = IntegerProperty.create("slice", 1, 3);

    public LiftRotorPartBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(5.0F, 6.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK).noLootTable());
        registerDefaultState(stateDefinition.any().setValue(LiftRotorBlock.FACING, Direction.UP).setValue(LiftRotorBlock.ROLL, Direction.NORTH).setValue(SLICE, 1).setValue(LiftRotorBlock.FLIP, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LiftRotorBlock.FACING, LiftRotorBlock.ROLL, SLICE, LiftRotorBlock.FLIP);
    }

    public BlockState state(Direction facing, Direction roll, int slice) {
        return defaultBlockState().setValue(LiftRotorBlock.FACING, facing).setValue(LiftRotorBlock.ROLL, roll).setValue(SLICE, slice);
    }

    /** Where this filler's controller stands. */
    public static BlockPos controllerPos(BlockPos pos, BlockState state) {
        Direction[] e = LiftRotorBlock.edges(state.getValue(LiftRotorBlock.FACING), state.getValue(LiftRotorBlock.ROLL), LiftRotorBlock.flipped(state));
        int s = state.getValue(SLICE);
        BlockPos p = pos;
        if (s == 1 || s == 3) {
            p = p.relative(e[0].getOpposite());
        }
        if (s == 2 || s == 3) {
            p = p.relative(e[1].getOpposite());
        }
        return p;
    }

    private static boolean controllerAt(Level level, BlockPos ctrl) {
        return level.getBlockState(ctrl).getBlock() instanceof LiftRotorBlock;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
            BlockPos ctrl = controllerPos(pos, state);
            if (controllerAt(level, ctrl)) {
                level.removeBlock(ctrl, false);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            BlockPos ctrl = controllerPos(pos, state);
            if (controllerAt(level, ctrl)) {
                level.scheduleTick(ctrl, level.getBlockState(ctrl).getBlock(), 1);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos ctrl = controllerPos(pos, state);
        if (!controllerAt(level, ctrl)) {
            return InteractionResult.PASS;
        }
        return Channels.dye(level, ctrl, level.getBlockState(ctrl), player, player.getItemInHand(hand));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(com.mrgregles.bsp_mobile.registry.ModBlocks.MOBILE_LIFT_ROTOR.get());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(LiftRotorBlock.FACING, rotation.rotate(state.getValue(LiftRotorBlock.FACING))).setValue(LiftRotorBlock.ROLL, rotation.rotate(state.getValue(LiftRotorBlock.ROLL)));
    }

    /** A mirror turns the base's handedness: {@link LiftRotorBlock#FLIP} toggles with it, as on the controller (MB-30k). */
    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return state.setValue(LiftRotorBlock.FACING, mirror.mirror(state.getValue(LiftRotorBlock.FACING))).setValue(LiftRotorBlock.ROLL, mirror.mirror(state.getValue(LiftRotorBlock.ROLL)))
                .setValue(LiftRotorBlock.FLIP, !LiftRotorBlock.flipped(state));
    }
}
