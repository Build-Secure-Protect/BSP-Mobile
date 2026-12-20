package com.mrgregles.bsp_mobile.compat.create;

import com.mrgregles.bsp_mobile.construct.DriveCoupling;
import com.mrgregles.bsp_mobile.construct.EnergyBus;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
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
 * Create's side of the Drive and Gearbox Couplings (MB-60f, D350): the three blocks as Create kinetic blocks and their
 * block-entity type. {@code registry/ModBlocks} asks here only when Create is loaded; nothing else in the mod names a
 * Create class. The shapes, modes and figures are {@link DriveCoupling}'s, shared with the blocks used without Create.
 */
public final class CreateCouplings {
    private CreateCouplings() {}

    public static Block drive() {
        return new Drive();
    }

    public static Block gearbox() {
        return new Gearbox();
    }

    public static Block gearboxPart() {
        return new GearboxPart();
    }

    /** The block-entity type for all three. */
    @SuppressWarnings("DataFlowIssue")
    public static BlockEntityType<?> type() {
        return BlockEntityType.Builder.of((pos, state) -> new CreateDriveCouplingBlockEntity(entityType(), pos, state),
                ModBlocks.MOBILE_DRIVE_COUPLING.get(), ModBlocks.MOBILE_GEARBOX_COUPLING.get(), ModBlocks.MOBILE_GEARBOX_COUPLING_PART.get()).build(null);
    }

    @SuppressWarnings("unchecked")
    static BlockEntityType<CreateDriveCouplingBlockEntity> entityType() {
        return (BlockEntityType<CreateDriveCouplingBlockEntity>) ModBlocks.MOBILE_DRIVE_COUPLING_ENTITY.get();
    }

    static Block.Properties props() {
        return Block.Properties.of().mapColor(MapColor.STONE).strength(3.5F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion();
    }

    static InteractionResult use(Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (player.isShiftKeyDown() && player.getItemInHand(hand).getItem() instanceof BlockItem) {
            return InteractionResult.PASS;
        }
        CreateDriveCouplingBlockEntity.open(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The Drive Coupling: one shaft port on its front, facing any of six ways. */
    public static class Drive extends DirectionalKineticBlock implements IBE<CreateDriveCouplingBlockEntity>, EnergyBus.Machine {
        public Drive() {
            super(props());
            registerDefaultState(defaultBlockState().setValue(MODE, DriveCoupling.Mode.IN).setValue(STATE, DriveCoupling.Turn.NONE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(MODE, STATE);
        }

        @Override
        public Direction.Axis getRotationAxis(BlockState state) {
            return state.getValue(FACING).getAxis();
        }

        @Override
        public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
            return face == state.getValue(FACING);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            return CreateCouplings.use(level, pos, player, hand);
        }

        @Override
        public Class<CreateDriveCouplingBlockEntity> getBlockEntityClass() {
            return CreateDriveCouplingBlockEntity.class;
        }

        @Override
        public BlockEntityType<? extends CreateDriveCouplingBlockEntity> getBlockEntityType() {
            return entityType();
        }
    }

    /** The Gearbox Coupling's controller: front, left, bottom of a 2 × 2 × 2 block, with a port on its front. */
    public static class Gearbox extends KineticBlock implements IBE<CreateDriveCouplingBlockEntity>, DriveCoupling.Gearbox, EnergyBus.Machine {
        public Gearbox() {
            super(props().pushReaction(PushReaction.BLOCK));
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(MODE, DriveCoupling.Mode.IN)
                    .setValue(STATE, DriveCoupling.Turn.NONE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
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
            super.setPlacedBy(level, pos, state, placer, stack);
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
        public Direction.Axis getRotationAxis(BlockState state) {
            return state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis();
        }

        @Override
        public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
            return face == state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            return CreateCouplings.use(level, pos, player, hand);
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }

        @Override
        public Class<CreateDriveCouplingBlockEntity> getBlockEntityClass() {
            return CreateDriveCouplingBlockEntity.class;
        }

        @Override
        public BlockEntityType<? extends CreateDriveCouplingBlockEntity> getBlockEntityType() {
            return entityType();
        }
    }

    /** A Gearbox Coupling's filler, {@code slice} 1 to 7; the three other front blocks carry a port each. */
    public static class GearboxPart extends KineticBlock implements IBE<CreateDriveCouplingBlockEntity>, EnergyBus.Machine {
        public GearboxPart() {
            super(props().pushReaction(PushReaction.BLOCK).noLootTable());
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(MODE, DriveCoupling.Mode.IN)
                    .setValue(STATE, DriveCoupling.Turn.NONE).setValue(SLICE, 1));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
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
        public Direction.Axis getRotationAxis(BlockState state) {
            return state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis();
        }

        @Override
        public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
            return DriveCoupling.front(state.getValue(SLICE)) && face == state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            return CreateCouplings.use(level, pos, player, hand);
        }

        @Override
        public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
            return new ItemStack(ModBlocks.MOBILE_GEARBOX_COUPLING.get());
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }

        @Override
        public Class<CreateDriveCouplingBlockEntity> getBlockEntityClass() {
            return CreateDriveCouplingBlockEntity.class;
        }

        @Override
        public BlockEntityType<? extends CreateDriveCouplingBlockEntity> getBlockEntityType() {
            return entityType();
        }
    }
}
