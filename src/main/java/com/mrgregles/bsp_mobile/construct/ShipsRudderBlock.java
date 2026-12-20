package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * The Ship's Rudder, T1 (MB-40e, D271 to D277): a rudder for water. Tiles stack up to {@link #TALL} high into one rudder
 * (DR19: grown {@code up}), one thick and one deep, always upright; {@code facing} points toward the trailing edge (aft),
 * the way its placer looked. It swings with the helm's A and D and each tile turns the construct by how deep it lies
 * in the water and the speed through it ({@link Surfaces#shipsRudder}). Every tile keeps a {@link SurfaceEntity} with
 * the swing for the clients.
 */
public class ShipsRudderBlock extends PartBlock implements EntityBlock, Grown.Tile {
    /** The tallest a ship's rudder grows (D273). */
    public static final int TALL = 3;
    private static final VoxelShape ALONG_X = Block.box(0, 0, 6, 16, 16, 10), ALONG_Z = Block.box(6, 0, 0, 10, 16, 16);

    public ShipsRudderBlock() {
        super(Kind.SURFACE);
        registerDefaultState(stateDefinition.any().setValue(Grown.FACING, Direction.NORTH).setValue(Grown.UP, Grown.Place.SINGLE).setValue(Grown.FORMED, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Grown.FACING, Grown.UP, Grown.FORMED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(Grown.FACING, ctx.getHorizontalDirection());
    }

    /** One tile's side force fully under water, newtons for each (block a second) squared of speed through it (D274). */
    public static double forcePerTile() {
        return MobileConfig.partsShipsRudderForce();
    }

    /** Tiles stack only with the same facing: one post, one trailing edge. */
    @Override
    public boolean joins(BlockState a, BlockState b) {
        return a.getValue(Grown.FACING) == b.getValue(Grown.FACING);
    }

    @Override
    public boolean turns(BlockState state) {
        return false;
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        return axis == Direction.Axis.Y ? TALL : 1;
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        return state.setValue(Grown.UP, spot.upPlace()).setValue(Grown.FORMED, true);
    }

    @Override
    public net.minecraft.world.level.block.state.properties.EnumProperty<Grown.Place> placeToward(BlockState state, Direction toward) {
        return toward == Direction.DOWN ? Grown.UP : null;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(Grown.FACING).getAxis() == Direction.Axis.Z ? ALONG_Z : ALONG_X;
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

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(Grown.FACING, rotation.rotate(state.getValue(Grown.FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : state.setValue(Grown.FACING, mirror.mirror(state.getValue(Grown.FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SurfaceEntity(pos, state);
    }
}
