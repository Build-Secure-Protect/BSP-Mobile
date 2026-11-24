package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Mobile Engine, T1 (MB-15a, D97; grown since MB-17f, DS27, D117, D120 to D123): a part with a facing, the way its
 * nozzle blows (it pushes the other way; any of six ways, half power backward). {@code turn} turns it a quarter at a
 * time about its front (clockwise looking along {@code facing}), from its top up, or, facing up or down, from its top
 * toward its placer; with the facing that is all 24 ways it can sit (D117; the Engineer's Wrench will step it).
 * Engines facing and turned alike join into one engine: {@code along} its cylinders, from the front, up to
 * {@link #CYLINDERS}; {@code across} its banks, from its left, 1 or 2 (the V); one tile from its plinth to its top.
 * {@code bay} alternates hatch and louvre down the plinth. Every tile pushes where it stands. The engine's dye channel
 * is kept by its tiles' block entities (DR19), the same for the whole engine.
 */
public class EngineBlock extends PartBlock implements EntityBlock, Grown.Tile, Steering.Switched {
    public enum Bay implements StringRepresentable {
        HATCH, LOUVRE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 3);
    public static final EnumProperty<Bay> BAY = EnumProperty.create("bay", Bay.class);
    /** The most cylinders and banks at T1 (D121; a V is two banks). */
    public static final int CYLINDERS = 3, BANKS = 2;

    public EngineBlock() {
        super(Kind.ENGINE);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TURN, 0).setValue(Grown.ALONG, Grown.Place.SINGLE)
                .setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.FORMED, true).setValue(BAY, Bay.HATCH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TURN, Grown.ALONG, Grown.ACROSS, Grown.FORMED, BAY);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getNearestLookingDirection();
        // facing up or down, its top points back toward whoever placed it
        int turn = facing.getAxis().isVertical() ? turnFor(facing, ctx.getHorizontalDirection().getOpposite()) : 0;
        return defaultBlockState().setValue(FACING, facing).setValue(TURN, turn);
    }

    /** Where the engine's top points for a facing and a turn. */
    public static Direction top(Direction facing, int turn) {
        Direction u = facing.getAxis().isVertical() ? Direction.NORTH : Direction.UP;
        for (int i = 0; i < (turn & 3); i++) {
            u = cross(facing, u); // a quarter clockwise, looking along the facing
        }
        return u;
    }

    /** The turn that points the top {@code top} for a facing (0 when it cannot: a top along the facing). */
    public static int turnFor(Direction facing, Direction top) {
        for (int t = 0; t < 4; t++) {
            if (top(facing, t) == top) {
                return t;
            }
        }
        return 0;
    }

    private static Direction cross(Direction a, Direction b) {
        var x = a.getNormal().cross(b.getNormal());
        Direction d = Direction.fromDelta(x.getX(), x.getY(), x.getZ());
        return d == null ? b : d;
    }

    /** The engine's own frame: its front the facing, its bottom under the plinth, its left from the two. */
    @Override
    public Grown.Frame frame(BlockState state) {
        Direction f = state.getValue(FACING), up = top(f, state.getValue(TURN));
        return new Grown.Frame(f, cross(up, f), up.getOpposite());
    }

    @Override
    public boolean joins(BlockState a, BlockState b) {
        return a.getValue(FACING) == b.getValue(FACING) && a.getValue(TURN) == b.getValue(TURN);
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        Grown.Frame f = frame(state);
        return axis == f.front().getAxis() ? CYLINDERS : axis == f.left().getAxis() ? BANKS : 1;
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        return state.setValue(Grown.ALONG, spot.alongPlace()).setValue(Grown.ACROSS, spot.acrossPlace()).setValue(Grown.FORMED, true)
                .setValue(BAY, spot.along() % 2 == 0 ? Bay.HATCH : Bay.LOUVRE);
    }

    /** The engine takes the channel most of its tiles had (ties: the lowest). */
    @Override
    public void joined(Level level, List<BlockPos> cells) {
        PartChannelEntity.agree(level, cells);
        Steering.agree(level, cells);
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

    /** Points an engine a new way (the old-engine pass, later the wrench): it leaves its engine and joins the ones it now matches. */
    public static void point(Level level, BlockPos pos, Direction facing, int turn) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof EngineBlock engine)) {
            return;
        }
        level.setBlock(pos, s.setValue(FACING, facing).setValue(TURN, turn & 3).setValue(Grown.ALONG, Grown.Place.SINGLE).setValue(Grown.ACROSS, Grown.Place.SINGLE),
                Block.UPDATE_ALL);
        Grown.reform(level, engine, List.of(pos));
        Grown.reformAround(level, engine, pos);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        Direction f = rotation.rotate(state.getValue(FACING)), up = rotation.rotate(top(state.getValue(FACING), state.getValue(TURN)));
        return state.setValue(FACING, f).setValue(TURN, turnFor(f, up));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        // a mirror keeps the top where it was mirrored to and swaps left and right
        Direction f = mirror.mirror(state.getValue(FACING)), up = mirror.mirror(top(state.getValue(FACING), state.getValue(TURN)));
        return state.setValue(FACING, f).setValue(TURN, turnFor(f, up)).setValue(Grown.ACROSS, state.getValue(Grown.ACROSS).flipped());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PartChannelEntity.Engine(pos, state);
    }
}
