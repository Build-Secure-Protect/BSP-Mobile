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
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import static com.mrgregles.bsp_mobile.construct.PowerCouplingBlock.FACING;
import static com.mrgregles.bsp_mobile.construct.PowerCouplingBlock.STATE;

/**
 * A Heavy Power Coupling's filler (MB-60e): {@code slice} 1 to 3 of the 2 × 2 plate. It has a block entity so cables
 * reach the coupling through it, with the controller's budget. Mining or blasting it breaks the whole plate once, from
 * its controller's next tick; a creative player's mining takes it away without a drop.
 */
public class HeavyPowerCouplingPartBlock extends BaseEntityBlock implements EnergyBus.Machine {
    public static final IntegerProperty SLICE = IntegerProperty.create("slice", 1, 3);

    public HeavyPowerCouplingPartBlock() {
        super(PowerCouplingBlock.props().pushReaction(PushReaction.BLOCK).noLootTable());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATE, PowerCouplingBlock.Flow.NONE).setValue(SLICE, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STATE, SLICE);
    }

    public BlockState state(Direction facing, int slice) {
        return defaultBlockState().setValue(FACING, facing).setValue(SLICE, slice);
    }

    /** Where this filler's controller stands. */
    public static BlockPos controllerPos(BlockPos pos, BlockState state) {
        int s = state.getValue(SLICE);
        BlockPos p = pos;
        if (s == 1 || s == 3) {
            p = p.relative(state.getValue(FACING).getClockWise()); // back from the right
        }
        if (s == 2 || s == 3) {
            p = p.below();
        }
        return p;
    }

    private static boolean controllerAt(Level level, BlockPos ctrl) {
        return level.getBlockState(ctrl).getBlock() instanceof HeavyPowerCouplingBlock;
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
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return PowerCouplingBlock.open(level, pos, player, hand);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(ModBlocks.MOBILE_HEAVY_POWER_COUPLING.get());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerCouplingBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlocks.MOBILE_POWER_COUPLING_ENTITY.get(), PowerCouplingBlockEntity::serverTick);
    }
}
