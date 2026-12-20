package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * The Vectoring Nozzle, T3 (MB-20i, DS23, DR4; D153; a stand-in look until the hand-over: D142): fitted behind a Built
 * Jet's exhaust, one on each exhaust tile, facing as the jet (placed on its exhaust face). While every exhaust tile of a
 * jet has one, the whole jet's push swings sideways with the helm's A and D, up to {@link Drive#VECTOR_DEGREES}, the way
 * that turns the construct. It pushes nothing itself.
 * <p>
 * The T4 (MB-30e, D222 to D226) does the same for a Built Jet T4, a quarter tougher; a nozzle swings only a jet of its own
 * tier (D219). Pitch vectoring waits (D222): Space and V already climb, descend or work the elevator.
 */
public class VectoringNozzleBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(2, 2, 2, 14, 14, 14);

    private final int tier;

    public VectoringNozzleBlock() {
        this(3);
    }

    /** A nozzle of a tier: it vectors only a Built Jet of its own tier (MB-30d, D219). */
    public VectoringNozzleBlock(int tier) {
        super(Properties.of().mapColor(MapColor.METAL).strength(4.0F * (1 + 0.25F * (tier - 3)), 6.0F * (1 + 0.25F * (tier - 3))).sound(SoundType.METAL)
                .noOcclusion().requiresCorrectToolForDrops());
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(JetBlock.FACING, Direction.NORTH).setValue(JetBlock.ROLL, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(JetBlock.FACING, JetBlock.ROLL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getClickedFace();
        Direction roll = facing.getAxis().isVertical() ? ctx.getHorizontalDirection() : Direction.NORTH;
        return defaultBlockState().setValue(JetBlock.FACING, facing).setValue(JetBlock.ROLL, roll);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    /** Its tier (MB-30d). */
    public int tier() {
        return tier;
    }

    /** True when every exhaust tile of the Built Jet at {@code pos} has a nozzle of its tier behind it facing the jet's way (D219). */
    public static boolean vectored(Level level, BlockPos pos, BlockState jet) {
        Direction facing = jet.getValue(JetBlock.FACING);
        int tier = jet.getBlock() instanceof BuiltJetBlock built ? built.tier() : 3;
        List<BlockPos> box = Grown.box(level, pos);
        boolean any = false;
        for (BlockPos c : box) {
            BlockPos behind = c.relative(facing);
            if (box.contains(behind)) {
                continue; // not on the exhaust face
            }
            BlockState n = level.getBlockState(behind);
            if (!(n.getBlock() instanceof VectoringNozzleBlock nozzle) || nozzle.tier() != tier || n.getValue(JetBlock.FACING) != facing) {
                return false;
            }
            any = true;
        }
        return any;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(JetBlock.FACING, rotation.rotate(state.getValue(JetBlock.FACING))).setValue(JetBlock.ROLL, rotation.rotate(state.getValue(JetBlock.ROLL)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(JetBlock.FACING, mirror.mirror(state.getValue(JetBlock.FACING))).setValue(JetBlock.ROLL, mirror.mirror(state.getValue(JetBlock.ROLL)));
    }
}
