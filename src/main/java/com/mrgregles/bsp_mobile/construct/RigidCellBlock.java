package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Mobile Rigid Cell, T2 and T3 (MB-40g, D364 to D368): a gas cell in a riveted iron lattice, grown as the balloon
 * (one envelope a box, one dye channel kept in every tile's {@link Entity}). It lifts fully while above half its health
 * (the frame takes the scrapes); below half it is {@link #POPPED}: it lifts nothing and only the frame shows, and mended
 * above half again it fills and lifts fully. It never sags. At no health the frame breaks as any block does. Tiles join
 * only tiles of their own block: a T2 never joins a T3 or a balloon.
 */
public class RigidCellBlock extends PartBlock implements EntityBlock, Grown.Tile {
    public static final BooleanProperty POPPED = BooleanProperty.create("popped");
    /** The longest side at T2 and T3 (D365, by D278). */
    public static final int CAP_T2 = 4, CAP_T3 = 5;
    /** Below this share of its health a cell is popped (D364). */
    public static final double HOLED = 0.5;
    private final int tier;

    public RigidCellBlock(int tier) {
        super(Kind.BALLOON, Properties.of().mapColor(MapColor.METAL).strength(tier >= 3 ? 4.25F : 3.0F, tier >= 3 ? 7.5F : 6.0F)
                .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion());
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(Grown.FACING, Direction.NORTH).setValue(Grown.ALONG, Grown.Place.SINGLE)
                .setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.UP, Grown.Place.SINGLE).setValue(Grown.FORMED, true).setValue(POPPED, false));
    }

    public int tier() {
        return tier;
    }

    /** One tile's lift at sea level while whole, kilonewtons (D365). */
    public double liftPerTile() {
        return tier >= 3 ? MobileConfig.partsRigidCellT3Lift() : MobileConfig.partsRigidCellT2Lift();
    }

    /** A cell's output for its share of health: full while above half, nothing once holed (D364). */
    public static double output(double fraction) {
        return fraction < HOLED ? 0 : 1;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Grown.FACING, Grown.ALONG, Grown.ACROSS, Grown.UP, Grown.FORMED, POPPED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(Grown.FACING, ctx.getHorizontalDirection());
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        return tier >= 3 ? CAP_T3 : CAP_T2;
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        return state.setValue(Grown.ALONG, spot.alongPlace()).setValue(Grown.ACROSS, spot.acrossPlace()).setValue(Grown.UP, spot.upPlace())
                .setValue(Grown.FORMED, true);
    }

    /** The envelope takes the channel most of its tiles had (ties: the lowest channel). */
    @Override
    public void joined(Level level, List<BlockPos> cells) {
        PartChannelEntity.agree(level, cells);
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

    /**
     * A cell's health changed: popped below half (with the balloon's pop and shreds for the players near it, when
     * {@code shipId} names its construct), whole again above it. A redraw only.
     */
    public static void health(ServerLevel level, long shipId, BlockPos pos, double fraction) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof RigidCellBlock)) {
            return;
        }
        boolean popped = fraction < HOLED;
        if (s.getValue(POPPED) == popped) {
            return;
        }
        if (popped && shipId != 0) {
            Losses.pop(level, shipId, pos, s);
        }
        level.setBlock(pos, s.setValue(POPPED, popped), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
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
        return state.setValue(Grown.FACING, mirror.mirror(state.getValue(Grown.FACING))).setValue(Grown.ACROSS, state.getValue(Grown.ACROSS).flipped());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    /** A rigid cell tile's channel, the same for its whole envelope. */
    public static class Entity extends PartChannelEntity {
        public Entity(BlockPos pos, BlockState state) {
            super(ModBlocks.MOBILE_RIGID_CELL_ENTITY.get(), pos, state);
        }
    }
}
