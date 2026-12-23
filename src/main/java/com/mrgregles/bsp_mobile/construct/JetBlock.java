package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.Nullable;

/**
 * A Mobile Jet Engine of one size (D74 to D81): the controller of its engine, which for the Small is the whole of it.
 * Faces the way the exhaust points, away from the placer, so the intake faces them and the engine pushes toward
 * them (D97): any of six ways, so one placed looking down blows downward and lifts; a vertical engine also keeps a
 * roll, the way its top points. Placing a multiblock needs its footprint free (else the item refuses); the fillers go
 * down with it and come away with it, and breaking any of them drops the item once (D78). Pushes from its middle
 * along its intake (MB-15a).
 * The shell is this block's model (a slice of it on each filler); the fan, spinner and glow are the renderer's.
 */
public class JetBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Which way a vertical engine's top points (ignored, and kept north, while it lies level). */
    public static final DirectionProperty ROLL = DirectionProperty.create("roll", Direction.Plane.HORIZONTAL);
    private final JetSize size;
    private final int tier;

    public JetBlock(JetSize size) {
        this(size, 3);
    }

    /** A jet of a tier (MB-30c, D211): the Small Jet T4 pushes and burns its own figures and is a quarter tougher than the T3. */
    public JetBlock(JetSize size, int tier) {
        super(Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0F * (1 + 0.25F * (tier - 3)), 6.0F * (1 + 0.25F * (tier - 3))).sound(SoundType.METAL).noOcclusion()
                .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
        this.size = size;
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ROLL, Direction.NORTH).setValue(Channels.PART_CHANNEL, Channels.HELM)
                .setValue(Steering.STEER, false).setValue(Steering.REV, false));
    }

    public JetSize size() {
        return size;
    }

    /** Its tier: 3, or 4 for the Small Jet T4 (MB-30c). */
    public int tier() {
        return tier;
    }

    /** Its full thrust, newtons: its size's, or the T4's own figure (D211). */
    public double thrust() {
        return size == JetSize.SMALL && tier >= 4 ? 1000 * MobileConfig.partsJetT4Thrust() : size.thrust();
    }

    /** What it burns at full throttle, worth a second (D211). */
    public double rate() {
        return switch (size) {
            case SMALL -> tier >= 4 ? MobileConfig.fuelJetT4Rate() : MobileConfig.fuelJetRate();
            case MEDIUM -> MobileConfig.fuelJetMediumRate();
            case LARGE -> MobileConfig.fuelJetLargeRate();
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ROLL, Channels.PART_CHANNEL, Steering.STEER, Steering.REV);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getNearestLookingDirection();
        Direction roll = facing.getAxis().isVertical() ? ctx.getHorizontalDirection() : Direction.NORTH;
        return fits(ctx.getLevel(), ctx.getClickedPos(), facing, roll) ? defaultBlockState().setValue(FACING, facing).setValue(ROLL, roll) : null;
    }

    /** True when every other cell of the footprint is free (air or something a block replaces, like grass or water). */
    public boolean fits(LevelReader level, BlockPos controller, Direction facing, Direction roll) {
        for (int i = 1; i < size.blocks(); i++) {
            BlockPos p = size.cell(controller, i, facing, roll);
            if (!FillerCells.free(level, p)) { // nobody standing there either (MB-30l)
                return false;
            }
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        placeFillers(level, pos, state.getValue(FACING), state.getValue(ROLL));
        if (size != JetSize.SMALL && !level.isClientSide) {
            level.scheduleTick(pos, this, 1); // an old Medium or Large becomes a Built Jet (MB-20k)
        }
    }

    /**
     * An old Medium or Large, whole, becomes Built Jet tiles in the same box, facing, roll and channel kept (MB-20k, the id
     * list: "re-form as built jets of those sizes"); false when it is not whole. The tiles join as they are set.
     */
    public boolean toBuilt(Level level, BlockPos controller, BlockState state) {
        if (size == JetSize.SMALL || !loaded(level, controller, state) || !whole(level, controller, state)) {
            return false; // a cell's chunk not loaded: left as it is until its chunk comes (MB-22d, audit D6)
        }
        Direction facing = state.getValue(FACING), roll = state.getValue(ROLL);
        int channel = state.getValue(Channels.PART_CHANNEL);
        BlockState tile = ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().setValue(FACING, facing).setValue(ROLL, roll);
        boolean steer = state.getValue(Steering.STEER), rev = state.getValue(Steering.REV);
        java.util.List<BlockPos> cells = new java.util.ArrayList<>();
        for (int i = 1; i < size.blocks(); i++) {
            cells.add(size.cell(controller, i, facing, roll));
        }
        cells.add(controller); // the controller last, so its removal finds no fillers left to take
        for (BlockPos c : cells) {
            level.setBlock(c, tile, Block.UPDATE_ALL);
        }
        if (channel != Channels.HELM) {
            Wrench.setChannel(level, controller, channel);
        }
        if (steer) {
            Steering.set(level, controller, Steering.STEER, true); // the Built Jet keeps them in its tiles (D166)
        }
        if (rev) {
            Steering.set(level, controller, Steering.REV, true);
        }
        return true;
    }

    /** Sets the fillers of an engine whose controller stands at {@code controller}. */
    public void placeFillers(Level level, BlockPos controller, Direction facing, Direction roll) {
        JetPartBlock filler = ModBlocks.jetPart(size);
        if (filler == null) {
            return;
        }
        for (int i = 1; i < size.blocks(); i++) {
            level.setBlock(size.cell(controller, i, facing, roll), filler.state(facing, roll, i), Block.UPDATE_ALL);
        }
    }

    /** Sets a whole engine down, controller and fillers, when it fits; for commands and tests. */
    public static boolean place(Level level, BlockPos controller, Direction facing, JetSize size) {
        return place(level, controller, facing, Direction.NORTH, size);
    }

    public static boolean place(Level level, BlockPos controller, Direction facing, Direction roll, JetSize size) {
        JetBlock block = ModBlocks.jet(size);
        Direction r = facing.getAxis().isVertical() ? roll : Direction.NORTH;
        if (!block.fits(level, controller, facing, r)) {
            return false;
        }
        level.setBlock(controller, block.defaultBlockState().setValue(FACING, facing).setValue(ROLL, r), Block.UPDATE_ALL);
        block.placeFillers(level, controller, facing, r);
        return true;
    }

    /** True when every cell of the engine at {@code controller} lies in a loaded chunk, so reading it loads nothing. */
    public boolean loaded(Level level, BlockPos controller, BlockState state) {
        for (int i = 1; i < size.blocks(); i++) {
            if (!level.isLoaded(size.cell(controller, i, state.getValue(FACING), state.getValue(ROLL)))) {
                return false;
            }
        }
        return true;
    }

    /** True when every filler of the engine at {@code controller} stands where it should. */
    public boolean whole(LevelReader level, BlockPos controller, BlockState state) {
        JetPartBlock filler = ModBlocks.jetPart(size);
        for (int i = 1; filler != null && i < size.blocks(); i++) {
            if (!level.getBlockState(size.cell(controller, i, state.getValue(FACING), state.getValue(ROLL))).is(filler)) {
                return false;
            }
        }
        return true;
    }

    /** A filler went: if the engine is really missing a cell, it breaks and drops its item once (MB-16a). */
    @Override
    public void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!loaded(level, pos, state)) {
            return; // never judged (or broken) by a chunk that is not loaded (MB-22d)
        }
        if (!whole(level, pos, state)) {
            level.destroyBlock(pos, WholeBreak.drops(level, pos)); // by damage's roll when damage broke a filler (B326, B30)
        } else if (size != JetSize.SMALL) {
            toBuilt(level, pos, state);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            // the controller goes, so the fillers go, quietly: this block's loot table drops the item
            JetPartBlock filler = ModBlocks.jetPart(size);
            Direction facing = state.getValue(FACING), roll = state.getValue(ROLL);
            for (int i = 1; filler != null && i < size.blocks(); i++) {
                BlockPos p = size.cell(pos, i, facing, roll);
                if (level.getBlockState(p).is(filler)) {
                    level.removeBlock(p, false);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** A dye puts the whole engine on a channel (MB-15b); the channel lives on the controller. */
    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
                                                     net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        return Channels.dye(level, pos, state, player, player.getItemInHand(hand));
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING))).setValue(ROLL, rotation.rotate(state.getValue(ROLL)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new JetBlockEntity(pos, state);
    }
}
