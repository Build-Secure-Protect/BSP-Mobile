package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.List;

/**
 * The Mobile Pontoon, T1 (once the Mobile Floater, MB-15c; grown since MB-17e, DS35, D120 to D123): the water lifts each
 * tile where it stands, by how deep it lies. Pontoons side by side join into one hull, a box up to {@link #CAP} tiles
 * each way (D121); its bow is {@code facing}, the way its placer looked. Two looks (DS35): {@code cask} for floating
 * fortresses, the default, and {@code sponson} for ships, the same for the whole hull (tiles that join take the look
 * most of them had); the Engineer's Wrench will switch it (DR8).
 */
public class PontoonBlock extends PartBlock implements Grown.Tile {
    public enum Style implements StringRepresentable {
        CASK, SPONSON;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Style> STYLE = EnumProperty.create("style", Style.class);
    /** The longest side at T1 (D121). */
    public static final int CAP = 3;

    public PontoonBlock() {
        super(Kind.FLOATER);
        registerDefaultState(stateDefinition.any().setValue(Grown.FACING, Direction.NORTH).setValue(Grown.ALONG, Grown.Place.SINGLE)
                .setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.UP, Grown.Place.SINGLE).setValue(Grown.FORMED, true).setValue(STYLE, Style.CASK));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Grown.FACING, Grown.ALONG, Grown.ACROSS, Grown.UP, Grown.FORMED, STYLE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(Grown.FACING, ctx.getHorizontalDirection());
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        return CAP;
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        return state.setValue(Grown.ALONG, spot.alongPlace()).setValue(Grown.ACROSS, spot.acrossPlace()).setValue(Grown.UP, spot.upPlace())
                .setValue(Grown.FORMED, true);
    }

    /** The hull takes the look most of its tiles had (ties: the cask). */
    @Override
    public void joined(Level level, List<BlockPos> cells) {
        int sponson = 0, cask = 0;
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (s.is(this)) {
                if (s.getValue(STYLE) == Style.SPONSON) {
                    sponson++;
                } else {
                    cask++;
                }
            }
        }
        setStyle(level, cells, sponson > cask ? Style.SPONSON : Style.CASK);
    }

    /** Gives every tile of the hull the look (a redraw only); the wrench's way in (DR8). */
    public void setStyle(Level level, List<BlockPos> cells, Style style) {
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (s.is(this) && s.getValue(STYLE) != style) {
                level.setBlock(p, s.setValue(STYLE, style), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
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
        if (mirror == Mirror.NONE) {
            return state;
        }
        return state.setValue(Grown.FACING, mirror.mirror(state.getValue(Grown.FACING))).setValue(Grown.ACROSS, state.getValue(Grown.ACROSS).flipped());
    }
}
