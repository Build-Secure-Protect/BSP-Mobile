package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * The Pressure Sphere's shape (MB-60i, D358): a fixed 3 × 3 × 3 block whose controller stands at the middle of its
 * bottom layer, where it was placed. Its 26 fillers carry {@code slice}, their place in the cube (layer by layer from
 * the bottom, north to south, west to east; the controller's is 4), so each finds its controller. Placed and broken as
 * one, one item back. The controller holds the fuel ({@link FuelTankBlockEntity}); the fillers pass buckets, pipes and
 * lines through to it.
 */
public final class PressureSphere {
    private PressureSphere() {}

    /** A filler's place in the cube, 0 to 26 (4 is the controller's). */
    public static final IntegerProperty SLICE = IntegerProperty.create("slice", 0, 26);
    public static final int CONTROLLER = 4, CELLS = 27;
    /** Hardness for 200 health a block (20 plus 10 a point, D358). */
    public static final float HARDNESS = 18.0F;
    /** Its blast's greatest strength when broken with fuel in it (D358; a tank's is 4). */
    public static final float BLAST = 6.0F;

    /** {@code p} moved by slice {@code i}'s place from the controller (the controller's, 4, is no move), or back by it. */
    private static BlockPos offset(BlockPos p, int i, int sign) {
        return p.offset(sign * (i % 3 - 1), sign * (i / 9), sign * ((i % 9) / 3 - 1));
    }

    /** The cube's 27 blocks, by slice, for a controller at {@code controller}. */
    public static List<BlockPos> cells(BlockPos controller) {
        List<BlockPos> out = new ArrayList<>(CELLS);
        for (int i = 0; i < CELLS; i++) {
            out.add(offset(controller, i, 1));
        }
        return out;
    }

    /**
     * A filler's slice after the structure it stands in is turned or mirrored (B28): its place from the controller turns
     * with it, so it still points at its controller after a release at a quarter turn or a rotated paste.
     */
    public static int moved(int slice, net.minecraft.world.level.block.Rotation rotation, net.minecraft.world.level.block.Mirror mirror) {
        BlockPos o = new BlockPos(slice % 3 - 1, 0, (slice % 9) / 3 - 1).rotate(rotation);
        int x = o.getX(), z = o.getZ();
        if (mirror == net.minecraft.world.level.block.Mirror.LEFT_RIGHT) {
            z = -z;
        } else if (mirror == net.minecraft.world.level.block.Mirror.FRONT_BACK) {
            x = -x;
        }
        return (slice / 9) * 9 + (z + 1) * 3 + (x + 1);
    }

    /** Where a filler's controller stands. */
    public static BlockPos controllerPos(BlockPos pos, int slice) {
        return offset(pos, slice, -1);
    }

    /** The sphere's controller for any of its blocks, or the block itself. */
    public static BlockPos root(LevelReader level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof PressureSpherePartBlock ? controllerPos(pos, s.getValue(SLICE)) : pos;
    }

    /** True when the sphere's other 26 cells are free. */
    public static boolean fits(LevelReader level, BlockPos controller) {
        List<BlockPos> cells = cells(controller);
        for (int i = 0; i < CELLS; i++) {
            if (i != CONTROLLER && !FillerCells.free(level, cells.get(i))) { // nobody standing there either (MB-30l)
                return false;
            }
        }
        return true;
    }

    /** Sets the 26 fillers round a controller at {@code controller}. */
    public static void placeFillers(Level level, BlockPos controller, Direction facing) {
        List<BlockPos> cells = cells(controller);
        BlockState part = ModBlocks.MOBILE_PRESSURE_SPHERE_PART.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(Grown.FORMED, true);
        for (int i = 0; i < CELLS; i++) {
            if (i != CONTROLLER) {
                level.setBlock(cells.get(i), part.setValue(SLICE, i), Block.UPDATE_ALL);
            }
        }
    }

    /** True when every filler stands where it should. */
    public static boolean whole(LevelReader level, BlockPos controller) {
        List<BlockPos> cells = cells(controller);
        for (int i = 0; i < CELLS; i++) {
            if (i == CONTROLLER) {
                continue;
            }
            BlockState s = level.getBlockState(cells.get(i));
            if (!(s.getBlock() instanceof PressureSpherePartBlock) || s.getValue(SLICE) != i) {
                return false;
            }
        }
        return true;
    }

    /** Its health as a whole aboard: its most damaged block's share (it leaks below half, D358). */
    public static double fraction(ServerLevel level, MobileCoreBlockEntity core, BlockPos controller) {
        double least = 1;
        for (BlockPos p : cells(controller)) {
            if (level.getBlockState(p).getBlock() instanceof PressureSphereBlock || level.getBlockState(p).getBlock() instanceof PressureSpherePartBlock) {
                least = Math.min(least, Health.fraction(level, core, p));
            }
        }
        return least;
    }

    /** A filler went: the sphere breaks and drops its item once (on the controller's scheduled tick). */
    static void fillerRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide) {
            return;
        }
        BlockPos ctrl = controllerPos(pos, state.getValue(SLICE));
        if (level.getBlockState(ctrl).getBlock() instanceof PressureSphereBlock) {
            level.scheduleTick(ctrl, level.getBlockState(ctrl).getBlock(), 1);
        }
    }

    /** A creative player (or one without the tool) mining a filler takes the sphere away with no drop. */
    static void fillerMined(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
            BlockPos ctrl = controllerPos(pos, state.getValue(SLICE));
            if (level.getBlockState(ctrl).getBlock() instanceof PressureSphereBlock) {
                level.removeBlock(ctrl, false);
            }
        }
    }

    /** The controller went: its fillers go with it. */
    static void controllerRemoved(Level level, BlockPos pos) {
        List<BlockPos> cells = cells(pos);
        for (int i = 0; i < CELLS; i++) {
            if (i != CONTROLLER && level.getBlockState(cells.get(i)).getBlock() instanceof PressureSpherePartBlock) {
                level.removeBlock(cells.get(i), false);
            }
        }
    }
}
