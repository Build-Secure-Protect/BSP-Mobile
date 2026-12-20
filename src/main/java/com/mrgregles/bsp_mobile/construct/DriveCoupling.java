package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What the Drive Coupling and the Gearbox Coupling share, with Create or without it (MB-60f; D326, D349 to D355): their
 * {@code mode} (IN, Create's rotation feeds the bus; OUT, the bus turns the shaft), their {@code state} (none, turning,
 * slow), D326's figures from the config, and the Gearbox's 2 × 2 × 2 shape: the controller at the front, left, bottom
 * (seen from the front), the fillers {@code slice} 1 right, 2 above, 3 above right, and 4 to 7 the same behind; the four
 * front blocks carry a shaft port each. The mode is the coupling's look for the Engineer's Wrench (D352): {@link #flip}
 * turns IN to OUT and back on every block of it. Server side for the changes.
 */
public final class DriveCoupling {
    public enum Mode implements StringRepresentable {
        IN, OUT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Turn implements StringRepresentable {
        NONE, TURNING, SLOW;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
    public static final EnumProperty<Turn> STATE = EnumProperty.create("state", Turn.class);
    /** A Gearbox filler's place: 1 to 3 the front's other blocks, 4 to 7 the back's. */
    public static final IntegerProperty SLICE = IntegerProperty.create("slice", 1, 7);

    private DriveCoupling() {}

    /** IN: FE a tick a port gives the bus at {@code rpm} (nothing under the slow line). */
    public static int feIn(float rpm) {
        float r = Math.abs(rpm);
        return r < MobileConfig.driveMinRpm() ? 0 : (int) Math.floor(r / MobileConfig.driveRpmPerFe());
    }

    /** IN: the stress a port puts on a shaft at {@code rpm}, SU. */
    public static double stressIn(float rpm) {
        return Math.abs(rpm) * MobileConfig.driveSuPerRpm();
    }

    /** True when a speed is turning but under the slow line. */
    public static boolean slow(float rpm) {
        float r = Math.abs(rpm);
        return r > 0 && r < MobileConfig.driveMinRpm();
    }

    /** The Gearbox's eight cells, slice 0 (the controller) to 7. */
    public static List<BlockPos> cells(BlockPos controller, Direction facing) {
        Direction right = facing.getCounterClockWise(), back = facing.getOpposite();
        List<BlockPos> out = new ArrayList<>(8);
        for (int depth = 0; depth < 2; depth++) {
            BlockPos base = controller.relative(back, depth);
            out.add(base);
            out.add(base.relative(right));
            out.add(base.above());
            out.add(base.above().relative(right));
        }
        return out;
    }

    /** Where a filler's controller stands. */
    public static BlockPos controllerPos(BlockPos pos, Direction facing, int slice) {
        BlockPos p = pos;
        if (slice >= 4) {
            p = p.relative(facing); // forward from the back layer
        }
        int s = slice % 4;
        if (s == 1 || s == 3) {
            p = p.relative(facing.getClockWise()); // back from the right
        }
        if (s == 2 || s == 3) {
            p = p.below();
        }
        return p;
    }

    /** True when a filler's place is on the front face (it carries a shaft port). */
    public static boolean front(int slice) {
        return slice < 4;
    }

    /** True when the Gearbox's other cells are free. */
    public static boolean fits(LevelReader level, BlockPos controller, Direction facing) {
        List<BlockPos> cells = cells(controller, facing);
        for (int i = 1; i < cells.size(); i++) {
            if (level.isOutsideBuildHeight(cells.get(i)) || !level.getBlockState(cells.get(i)).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    /** Sets the fillers of a Gearbox whose controller stands at {@code controller}, in its mode. */
    public static void placeFillers(Level level, BlockPos controller, Direction facing, Block part, Mode mode) {
        List<BlockPos> cells = cells(controller, facing);
        for (int i = 1; i < cells.size(); i++) {
            level.setBlock(cells.get(i), part.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing)
                    .setValue(SLICE, i).setValue(MODE, mode), Block.UPDATE_ALL);
        }
    }

    /** True when every filler of the Gearbox at {@code controller} stands where it should. */
    public static boolean whole(LevelReader level, BlockPos controller, Direction facing, Block part) {
        List<BlockPos> cells = cells(controller, facing);
        for (int i = 1; i < cells.size(); i++) {
            BlockState s = level.getBlockState(cells.get(i));
            if (!s.is(part) || s.getValue(SLICE) != i) {
                return false;
            }
        }
        return true;
    }

    /** The coupling's root: a Gearbox filler's controller, or the block itself. */
    public static BlockPos root(LevelReader level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.hasProperty(SLICE) && s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
            return controllerPos(pos, s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING), s.getValue(SLICE));
        }
        return pos;
    }

    /** The blocks a coupling's mode is kept on: the Gearbox's eight, or the one. */
    public static List<BlockPos> blocks(LevelReader level, BlockPos root) {
        BlockState s = level.getBlockState(root);
        if (s.getBlock() instanceof Gearbox && s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
            return cells(root, s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING));
        }
        return List.of(root);
    }

    /** Turns IN to OUT and back on every block of the coupling at {@code pos} (the wrench's LOOK, D352); returns the new mode. */
    public static Mode flip(Level level, BlockPos pos) {
        BlockPos root = root(level, pos);
        BlockState rs = level.getBlockState(root);
        if (!rs.hasProperty(MODE)) {
            return Mode.IN;
        }
        Mode next = rs.getValue(MODE) == Mode.IN ? Mode.OUT : Mode.IN;
        for (BlockPos p : blocks(level, root)) {
            BlockState s = level.getBlockState(p);
            if (s.hasProperty(MODE)) {
                level.setBlock(p, s.setValue(MODE, next), Block.UPDATE_CLIENTS); // flag 2: no gather; Create's side sees it on its next tick
            }
        }
        return next;
    }

    /** Sets the state on every block of the coupling whose root is {@code root}, with flag 2, when it changed. */
    public static void setState(Level level, BlockPos root, Turn t) {
        for (BlockPos p : blocks(level, root)) {
            BlockState s = level.getBlockState(p);
            if (s.hasProperty(STATE) && s.getValue(STATE) != t) {
                level.setBlock(p, s.setValue(STATE, t), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** A filler went: the Gearbox at {@code controller} breaks and drops its item once (on the controller's scheduled tick). */
    public static void fillerRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide) {
            return;
        }
        BlockPos ctrl = controllerPos(pos, state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING), state.getValue(SLICE));
        if (level.getBlockState(ctrl).getBlock() instanceof Gearbox) {
            level.scheduleTick(ctrl, level.getBlockState(ctrl).getBlock(), 1);
        }
    }

    /** A creative player (or one without the tool) mining a filler takes the Gearbox away with no drop. */
    public static void fillerMined(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        if (!level.isClientSide && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
            BlockPos ctrl = controllerPos(pos, state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING), state.getValue(SLICE));
            if (level.getBlockState(ctrl).getBlock() instanceof Gearbox) {
                level.removeBlock(ctrl, false);
            }
        }
    }

    /** The controller went: its fillers go with it. */
    public static void controllerRemoved(Level level, BlockPos pos, BlockState state, Block part) {
        List<BlockPos> cells = cells(pos, state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING));
        for (int i = 1; i < cells.size(); i++) {
            if (level.getBlockState(cells.get(i)).is(part)) {
                level.removeBlock(cells.get(i), false);
            }
        }
    }

    /** Marks a Gearbox Coupling's controller block, with Create or without it. */
    public interface Gearbox {}
}
