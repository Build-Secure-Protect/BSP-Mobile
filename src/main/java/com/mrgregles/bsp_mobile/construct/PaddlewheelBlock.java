package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Paddlewheel (MB-20c, DS29 Stern Wheel; D110, DR9; a stand-in look until the hand-over: D142): a wheel 3 (Small) or 5
 * (Large) across whose tiles are its axle. Tiles side by side along the axle join into one wheel up to {@link #CAP} wide
 * ({@code along}, the axle; DS21). It pushes toward {@code facing} (the way its placer looked; the axle runs across it).
 * A Mobile Engine touching any of its tiles turns it, and pushes nothing of its own; full thrust takes an engine tile per
 * tile of a Small wheel, two per tile of a Large. Each tile sweeps a disc square to the axle that must be clear of the
 * construct's blocks (DR9), and pushes by how deep the paddles at the bottom of its disc lie in the world's water. The
 * wheel's channel is in its tiles' block entities, the same for the whole wheel; {@code boxed} fits the paddle box, a
 * look the Engineer's Wrench switches (DR8).
 */
public class PaddlewheelBlock extends Block implements EntityBlock, Grown.Tile, Steering.Switched {
    public static final BooleanProperty BOXED = BooleanProperty.create("boxed");
    /** The widest wheel at T1. */
    public static final int CAP = 3;
    private final boolean large;

    public PaddlewheelBlock(boolean large) {
        super(Properties.of().mapColor(MapColor.WOOD).strength(2.5F, 4.0F).sound(SoundType.WOOD).noOcclusion());
        this.large = large;
        registerDefaultState(stateDefinition.any().setValue(Grown.FACING, Direction.NORTH).setValue(Grown.ALONG, Grown.Place.SINGLE)
                .setValue(Grown.FORMED, true).setValue(BOXED, false));
    }

    public boolean large() {
        return large;
    }

    /** The disc's radius in blocks: 1 for the Small, 2 for the Large. */
    public int radius() {
        return large ? 2 : 1;
    }

    /** One tile's full thrust, newtons. */
    public double thrust() {
        return 1000 * (large ? MobileConfig.partsPaddlewheelLargeThrust() : MobileConfig.partsPaddlewheelSmallThrust());
    }

    /** The engine tiles a tile takes for full thrust. */
    public int needs() {
        return large ? 2 : 1;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Grown.FACING, Grown.ALONG, Grown.FORMED, BOXED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(Grown.FACING, ctx.getHorizontalDirection());
    }

    @Override
    public boolean joins(BlockState a, BlockState b) {
        return a.getValue(Grown.FACING) == b.getValue(Grown.FACING);
    }

    /** A wheel grows only along its axle: its box keeps its tiles' facing (MB-22c). */
    @Override
    public boolean turns(BlockState state) {
        return false;
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        return axis == facing.getCounterClockWise().getAxis() ? CAP : 1; // it grows along its axle only
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        return state.setValue(Grown.ALONG, spot.acrossPlace()).setValue(Grown.FORMED, true);
    }

    /** Its own frame: {@code along} is the axle, from the left. */
    @Override
    public @Nullable EnumProperty<Grown.Place> placeToward(BlockState state, Direction toward) {
        return toward == state.getValue(Grown.FACING).getCounterClockWise() ? Grown.ALONG : null;
    }

    /** The wheel takes the channel and the paddle box most of its tiles had. */
    @Override
    public void joined(Level level, List<BlockPos> cells) {
        PartChannelEntity.agree(level, cells);
        Steering.agree(level, cells);
        int boxed = 0;
        for (BlockPos p : cells) {
            if (level.getBlockState(p).is(this) && level.getBlockState(p).getValue(BOXED)) {
                boxed++;
            }
        }
        setBoxed(level, cells, boxed * 2 > cells.size());
    }

    /** Fits or takes off the paddle box on every tile of a wheel. */
    public static void setBoxed(Level level, List<BlockPos> cells, boolean boxed) {
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof PaddlewheelBlock && s.getValue(BOXED) != boxed) {
                level.setBlock(p, s.setValue(BOXED, boxed), 2 | 16);
            }
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Channels.dye(level, pos, state, player, player.getItemInHand(hand));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this)) {
            Grown.reform(level, this, List.of(pos));
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        boolean gone = !state.is(newState.getBlock());
        super.onRemove(state, level, pos, newState, moving);
        if (gone) {
            Grown.reformAround(level, this, pos);
        }
    }

    private static final VoxelShape HUB = Block.box(3, 3, 3, 13, 13, 13);

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return HUB;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(Grown.FACING, rotation.rotate(state.getValue(Grown.FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return state.setValue(Grown.FACING, mirror.mirror(state.getValue(Grown.FACING))).setValue(Grown.ALONG, state.getValue(Grown.ALONG).flipped());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PartChannelEntity.Paddlewheel(pos, state);
    }

    /** The engine tiles that turn the wheel the tile at {@code pos} belongs to: the first engine touching any of its tiles, whole. */
    public static List<BlockPos> engine(Level level, BlockPos pos) {
        for (BlockPos c : Grown.box(level, pos)) {
            for (Direction d : Direction.values()) {
                BlockPos n = c.relative(d);
                if (level.getBlockState(n).getBlock() instanceof EngineBlock) {
                    return Grown.box(level, n);
                }
            }
        }
        return List.of();
    }

    /** The cells a tile's disc sweeps besides its hub: a round disc square to the axle. */
    public List<BlockPos> sweep(BlockPos pos, Direction facing) {
        int r = radius();
        List<BlockPos> out = new ArrayList<>();
        for (int i = -r; i <= r; i++) {
            for (int j = -r; j <= r; j++) {
                if ((i != 0 || j != 0) && i * i + j * j <= r * r + r) {
                    out.add(pos.relative(facing, i).relative(Direction.UP, j));
                }
            }
        }
        return out;
    }

    /** True when nothing of the construct stands in the tile's disc: air, water, or what a placement would replace. */
    public boolean clear(BlockGetter level, BlockPos pos, BlockState state) {
        // the engine turning the wheel does not count (D163)
        java.util.Set<BlockPos> own = level instanceof Level l ? new java.util.HashSet<>(engine(l, pos)) : java.util.Set.of();
        for (BlockPos c : sweep(pos, state.getValue(Grown.FACING))) {
            BlockState s = level.getBlockState(c);
            if (!s.isAir() && !s.canBeReplaced() && !own.contains(c)) {
                return false;
            }
        }
        return true;
    }

    /** A tile's share of full thrust: 0 blocked or with no engine, else the engine's tiles against what the wheel needs (at most 1). */
    public double share(Level level, BlockPos pos, BlockState state) {
        List<BlockPos> engine = engine(level, pos);
        if (engine.isEmpty() || !clear(level, pos, state)) {
            return 0;
        }
        int tiles = Grown.box(level, pos).size();
        return Math.min(1, (double) engine.size() / (tiles * needs()));
    }
}
