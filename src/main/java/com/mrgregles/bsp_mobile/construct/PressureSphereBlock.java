package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/**
 * The Mobile Pressure Sphere's controller (MB-60i, D358; DS38's T4 sphere): the middle of the bottom layer of a fixed
 * 3 × 3 × 3 block ({@link PressureSphere}). It holds {@code fuel.sphereCapacity} millibuckets (1,000 buckets) of any fuel
 * a tank takes, in a tank's block entity, so engines, Combustors, pre-flight and the tank's screen treat it as a tank;
 * it never joins a drum. 200 health a block; it leaks below half (its most damaged block) and, broken with fuel in it,
 * bursts as one with a blast of at most 6. Placed and broken as one with one item back.
 */
public class PressureSphereBlock extends BaseEntityBlock implements FuelStore {
    public PressureSphereBlock() {
        super(Properties.of().mapColor(MapColor.SNOW).strength(PressureSphere.HARDNESS, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(Grown.FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, Grown.FORMED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return PressureSphere.fits(ctx.getLevel(), ctx.getClickedPos())
                ? defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite()) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            form(level, pos, state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        }
    }

    /** Sets the fillers and marks the controller formed. */
    public static void form(Level level, BlockPos pos, Direction facing) {
        PressureSphere.placeFillers(level, pos, facing);
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof PressureSphereBlock) {
            level.setBlock(pos, s.setValue(Grown.FORMED, true), Block.UPDATE_ALL);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!PressureSphere.whole(level, pos)) {
            level.destroyBlock(pos, com.mrgregles.bsp_mobile.construct.WholeBreak.drops(level, pos)); // by damage's roll when damage broke a filler (B326)
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            PressureSphere.controllerRemoved(level, pos);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return use(level, pos, pos, player, hand, hit);
    }

    /** Buckets fill and empty it from any of its blocks; an empty hand opens the tank's screen on its controller. */
    static InteractionResult use(Level level, BlockPos pos, BlockPos controller, Player player, InteractionHand hand, BlockHitResult hit) {
        // a bucket or other container aboard a locked construct: only those the lock admits fill or empty it (D176); the
        // screen stays open to anyone (D159), and pipes and hoppers are unchanged
        if (net.minecraftforge.fluids.FluidUtil.getFluidHandler(player.getItemInHand(hand)).isPresent() && Channels.lockedOut(level, pos, player)) {
            return InteractionResult.CONSUME;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()) {
            if (level.isClientSide) {
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                        () -> () -> com.mrgregles.bsp_mobile.client.TankScreen.open(controller));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FuelTankBlockEntity(pos, state);
    }
}
