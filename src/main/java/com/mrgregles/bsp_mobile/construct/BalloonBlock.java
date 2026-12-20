package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Mobile Balloon, T1 (MB-7, MB-15a; grown since MB-17c, DS34, D120 to D123): lift where each tile stands. Tiles
 * side by side join into one envelope, a box up to {@link #CAP} tiles each way (D121); a lone tile is the Gas Cell.
 * Its nose is the way its placer looked ({@code facing}). The envelope shares one dye channel, kept by its tiles'
 * block entities (a dye on any tile sets it for all of them; tiles that join take the channel most of them had).
 * {@code slack} shows while the tile is below half its health (holed).
 * <p>
 * The Balloon T2 (MB-40f, D360 to D363) is the same family as its own block ({@link #t2}): Stream L's tier rule (D278)
 * gives it half the T1's lift again a tile, a cap one block longer each way and a quarter more health; tiles join only
 * tiles of their own block, so a T1 never joins a T2.
 */
public class BalloonBlock extends PartBlock implements EntityBlock, Grown.Tile {
    public static final BooleanProperty SLACK = BooleanProperty.create("slack");
    /** The longest side at T1 (D121). */
    public static final int CAP = 3;
    /** The longest side at T2 (D278: one block more a tier). */
    public static final int CAP_T2 = 4;
    private final int tier;

    public BalloonBlock() {
        super(Kind.BALLOON);
        this.tier = 1;
        defaults();
    }

    private BalloonBlock(int tier, Properties properties) {
        super(Kind.BALLOON, properties);
        this.tier = tier;
        defaults();
    }

    /** The Balloon T2: a quarter more health than the T1 (D360: 35 points against 28, hardness 1.5). */
    public static BalloonBlock t2() {
        return new BalloonBlock(2, Properties.of().mapColor(net.minecraft.world.level.material.MapColor.COLOR_LIGHT_GRAY).strength(1.5F, 1.0F)
                .sound(net.minecraft.world.level.block.SoundType.WOOL));
    }

    public int tier() {
        return tier;
    }

    /** One tile's lift at sea level, kilonewtons, by its tier (D360). */
    public static double lift(BlockState state) {
        if (state.getBlock() instanceof RigidCellBlock cell) {
            return cell.liftPerTile(); // MB-40g
        }
        return state.getBlock() instanceof BalloonBlock b && b.tier >= 2 ? com.mrgregles.bsp_mobile.MobileConfig.partsBalloonT2Lift()
                : com.mrgregles.bsp_mobile.MobileConfig.partsBalloonLift();
    }

    private void defaults() {
        registerDefaultState(stateDefinition.any().setValue(Grown.FACING, Direction.NORTH).setValue(Grown.ALONG, Grown.Place.SINGLE)
                .setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.UP, Grown.Place.SINGLE).setValue(Grown.FORMED, true).setValue(SLACK, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Grown.FACING, Grown.ALONG, Grown.ACROSS, Grown.UP, Grown.FORMED, SLACK);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(Grown.FACING, ctx.getHorizontalDirection());
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        return tier >= 2 ? CAP_T2 : CAP;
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

    /** A balloon tile's health changed: slack below half (a redraw only). */
    public static void health(Level level, BlockPos pos, double fraction) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof BalloonBlock && s.getValue(SLACK) != fraction < 0.5) {
            level.setBlock(pos, s.setValue(SLACK, fraction < 0.5), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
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
        return new BalloonBlockEntity(pos, state);
    }
}
