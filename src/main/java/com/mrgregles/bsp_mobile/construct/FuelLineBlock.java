package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;

/**
 * The Mobile Fuel Line (MB-15h, D92; Look A of tools/preview/fuel_concepts.html): a dark iron pipe with gold
 * couplings, joining any tank, line, engine or jet beside it on any side. A fuel network is the tanks and lines that
 * touch; an engine or jet touching one draws from its tanks. Cut it and the engines past the cut starve.
 * <p>
 * T2 to T4 (MB-60h, D357) carry the same: any flow, joining every tier; a tier is only harder, so it has more health
 * (35, 45, 55, 70). The Valve and the Flow Gauge are T1 lines and serve every tier (D118).
 */
public class FuelLineBlock extends PipeBlock {
    /** Hardness by tier, for health 20 plus 10 a point (D357): 35, 45, 55, 70. */
    private static final float[] HARDNESS = {1.5F, 2.5F, 3.5F, 5.0F};
    private final int tier;

    public FuelLineBlock() {
        this(1);
    }

    public FuelLineBlock(int tier) {
        super(0.1875F, Properties.of().mapColor(MapColor.METAL).strength(HARDNESS[Math.max(1, Math.min(4, tier)) - 1], 6.0F).sound(SoundType.METAL).noOcclusion()
                .requiresCorrectToolForDrops());
        this.tier = Math.max(1, Math.min(4, tier));
        registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
                .setValue(UP, false).setValue(DOWN, false));
    }

    public int tier() {
        return tier;
    }

    /** True for what a line joins: tanks, lines, engines, any block of a jet or of a Pressure Sphere (MB-60i). */
    public static boolean joins(BlockState state) {
        return state.getBlock() instanceof FuelLineBlock || state.getBlock() instanceof FuelTankBlock || state.getBlock() instanceof EngineBlock
                || state.getBlock() instanceof PressureSphereBlock || state.getBlock() instanceof PressureSpherePartBlock
                || state.getBlock() instanceof JetBlock || state.getBlock() instanceof JetPartBlock;
    }

    private BlockState connect(BlockGetter level, BlockPos pos, BlockState state) {
        for (Direction d : Direction.values()) {
            state = state.setValue(PROPERTY_BY_DIRECTION.get(d), joins(level.getBlockState(pos.relative(d))));
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return connect(ctx.getLevel(), ctx.getClickedPos(), defaultBlockState());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(dir), joins(other));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }
}
