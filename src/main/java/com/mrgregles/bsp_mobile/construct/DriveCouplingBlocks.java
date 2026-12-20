package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import static com.mrgregles.bsp_mobile.construct.DriveCoupling.MODE;
import static com.mrgregles.bsp_mobile.construct.DriveCoupling.SLICE;
import static com.mrgregles.bsp_mobile.construct.DriveCoupling.STATE;

/**
 * The Drive and Gearbox Couplings without Create (MB-60f, D350): the same ids, properties and shape as with Create, so a
 * world keeps them when Create comes or goes; they place, take the wrench's mode and do nothing else, and say so when
 * used. With Create loaded, {@code compat/create} registers the kinetic blocks under these ids instead.
 */
public final class DriveCouplingBlocks {
    private DriveCouplingBlocks() {}

    static Block.Properties props() {
        return Block.Properties.of().mapColor(MapColor.STONE).strength(3.5F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    static InteractionResult needsCreate(Level level, Player player) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.bsp_mobile.drive.needs_create"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The Drive Coupling: one shaft port on its front, facing any of six ways. */
    public static class Drive extends Block {
        public Drive() {
            super(props());
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.FACING, Direction.NORTH).setValue(MODE, DriveCoupling.Mode.IN)
                    .setValue(STATE, DriveCoupling.Turn.NONE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.FACING, MODE, STATE);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(BlockStateProperties.FACING, ctx.getNearestLookingDirection().getOpposite());
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            return needsCreate(level, player);
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(BlockStateProperties.FACING, rotation.rotate(state.getValue(BlockStateProperties.FACING)));
        }

        @Override
        public BlockState mirror(BlockState state, Mirror mirror) {
            return state.setValue(BlockStateProperties.FACING, mirror.mirror(state.getValue(BlockStateProperties.FACING)));
        }
    }

    /** The Gearbox Coupling's controller: a 2 × 2 × 2 block placed as one ({@link DriveCoupling#cells}). */
    public static class Gearbox extends Block implements DriveCoupling.Gearbox {
        public Gearbox() {
            super(props().pushReaction(PushReaction.BLOCK));
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(MODE, DriveCoupling.Mode.IN)
                    .setValue(STATE, DriveCoupling.Turn.NONE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.HORIZONTAL_FACING, MODE, STATE);
        }

        @Nullable
        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            Direction facing = ctx.getHorizontalDirection().getOpposite();
            return DriveCoupling.fits(ctx.getLevel(), ctx.getClickedPos(), facing) ? defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing) : null;
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
            DriveCoupling.placeFillers(level, pos, state.getValue(BlockStateProperties.HORIZONTAL_FACING), ModBlocks.MOBILE_GEARBOX_COUPLING_PART.get(), state.getValue(MODE));
        }

        @Override
        public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (!DriveCoupling.whole(level, pos, state.getValue(BlockStateProperties.HORIZONTAL_FACING), ModBlocks.MOBILE_GEARBOX_COUPLING_PART.get())) {
                level.destroyBlock(pos, com.mrgregles.bsp_mobile.construct.WholeBreak.drops(level, pos)); // by damage's roll when damage broke a filler (B326)
            }
        }

        @Override
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
            if (!state.is(newState.getBlock())) {
                DriveCoupling.controllerRemoved(level, pos, state, ModBlocks.MOBILE_GEARBOX_COUPLING_PART.get());
            }
            super.onRemove(state, level, pos, newState, moving);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            return needsCreate(level, player);
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }
    }

    /** A Gearbox Coupling's filler, {@code slice} 1 to 7. */
    public static class GearboxPart extends Block {
        public GearboxPart() {
            super(props().pushReaction(PushReaction.BLOCK).noLootTable());
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(MODE, DriveCoupling.Mode.IN)
                    .setValue(STATE, DriveCoupling.Turn.NONE).setValue(SLICE, 1));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.HORIZONTAL_FACING, MODE, STATE, SLICE);
        }

        @Override
        public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            DriveCoupling.fillerMined(level, pos, state, player);
            super.playerWillDestroy(level, pos, state, player);
        }

        @Override
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
            if (!state.is(newState.getBlock())) {
                DriveCoupling.fillerRemoved(level, pos, state);
            }
            super.onRemove(state, level, pos, newState, moving);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            return needsCreate(level, player);
        }

        @Override
        public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
            return new ItemStack(ModBlocks.MOBILE_GEARBOX_COUPLING.get());
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }
    }
}
