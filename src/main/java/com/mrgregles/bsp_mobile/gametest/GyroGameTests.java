package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.GyroBlock;
import com.mrgregles.bsp_mobile.construct.GyroPartBlock;
import com.mrgregles.bsp_mobile.construct.LiftRotorBlock;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;

/**
 * MB-20f: the gyros (DS37, DR11, D151). A Gyro 2×2×2 set down whole, its fillers finding their controller (and a Large's
 * far corner too); its steadying carried as a part that pushes nothing; a redstone signal on a filler takes it to
 * nothing and off again restores it; in the force maths a tilted construct gets the gyro's righting torque on top of
 * the core's; a filler mined breaks the whole gyro.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class GyroGameTests {
    private static final Drive.Tuning BARE = new Drive.Tuning(30, 0, 0, 0, 1000, 6, 0.6, 0, 0);

    private static Drive.Command still(List<Drive.Part> parts) {
        return new Drive.Command(parts, 10, 0, 0, 0, false, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE, Drive.NO_CHANNELS, 0, Double.NaN,
                Drive.NO_WATER, false, 0, 0, 20);
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 40)
    public void a_gyro_steadies_and_redstone_lowers_it(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        GyroBlock medium = ModBlocks.MOBILE_GYRO_MEDIUM.get();
        BlockPos ctrl = h.absolutePos(new BlockPos(3, 2, 6));
        if (!medium.place(level, ctrl, Direction.NORTH)) {
            h.fail("a Gyro 2×2×2 fits on open ground");
            return;
        }
        List<BlockPos> cells = medium.cells(ctrl, level.getBlockState(ctrl));
        for (int i = 1; i < cells.size(); i++) {
            BlockState s = level.getBlockState(cells.get(i));
            if (!(s.getBlock() instanceof GyroPartBlock part) || !part.controllerPos(cells.get(i), s).equals(ctrl)) {
                h.fail("every filler of the cube finds its controller: slice " + i);
                return;
            }
        }
        GyroBlock large = ModBlocks.MOBILE_GYRO_LARGE.get();
        BlockPos big = h.absolutePos(new BlockPos(6, 2, 6));
        List<BlockPos> lc = GyroBlock.cells(big, Direction.EAST, 3);
        if (!large.place(level, big, Direction.EAST) || !((GyroPartBlock) level.getBlockState(lc.get(26)).getBlock()).controllerPos(lc.get(26), level.getBlockState(lc.get(26))).equals(big)) {
            h.fail("a Large Gyro's far corner finds its controller");
            return;
        }
        Parts p = Parts.count(level, Set.copyOf(cells));
        Drive.Part gyro = p.thrusters().get(0);
        if (p.thrusters().size() != 1 || gyro.kind() != Drive.Kind.GYRO || gyro.force() != 1000 * MobileConfig.partsGyroMedium() || gyro.dx() != 0 || gyro.dy() != 0 || gyro.dz() != 0) {
            h.fail("one part carrying the Gyro 2×2×2's steadying, pushing nowhere: " + p.thrusters());
            return;
        }
        BlockPos beside = cells.get(7).above();
        level.setBlock(beside, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        if (level.getBlockState(ctrl).getValue(GyroBlock.POWER) != 15 || Parts.count(level, Set.copyOf(cells)).thrusters().get(0).force() != 0) {
            h.fail("a full signal on a filler takes the gyro to nothing: " + level.getBlockState(ctrl).getValue(GyroBlock.POWER));
            return;
        }
        level.setBlock(beside, Blocks.AIR.defaultBlockState(), 3);
        if (level.getBlockState(ctrl).getValue(GyroBlock.POWER) != 0 || GyroBlock.share(5) != 10 / 15.0) {
            h.fail("the signal gone, it steadies again; a signal of 5 leaves two thirds");
            return;
        }
        // tilted a tenth toward +x and not spinning: the gyro adds its steadying times the tilt about z, against it
        Drive.Body tilted = new Drive.Body(1000, 1000, 1000, 1000, 0, 0, 0, 0, 0, 0, 0.1, Math.sqrt(0.99), 0, 0, 0, 0);
        double without = Drive.forces(tilted, still(List.of())).tz(), with = Drive.forces(tilted, still(List.of(gyro))).tz();
        Drive.Forces f = Drive.forces(tilted, still(List.of(gyro)));
        if (Math.abs((with - without) + gyro.force() * 0.1) > 1e-6 || f.fx() != 0 || f.fz() != 0) {
            h.fail("the righting torque is the steadying times the tilt, against it, and no push: " + (with - without));
            return;
        }
        level.destroyBlock(cells.get(5), false);
        h.succeedWhen(() -> {
            if (level.getBlockState(ctrl).is(medium) || level.getBlockState(cells.get(1)).getBlock() instanceof GyroPartBlock) {
                throw new GameTestAssertException("a filler mined breaks the whole gyro");
            }
        });
    }

    /**
     * MB-22a (audit A2): pistons cannot move a gyro or a lift rotor. A piston beside each is powered; a control piston
     * pushing stone shows the pistons have run; the gyro and the rotor are still whole where they were set down.
     */
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 400)
    public void pistons_cannot_move_a_gyro_or_a_lift_rotor(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        GyroBlock medium = ModBlocks.MOBILE_GYRO_MEDIUM.get();
        BlockPos gyro = h.absolutePos(new BlockPos(4, 2, 14));
        BlockPos rotor = h.absolutePos(new BlockPos(14, 2, 14));
        if (!medium.place(level, gyro, Direction.NORTH) || !LiftRotorBlock.place(level, rotor, Direction.UP, Direction.NORTH)) {
            h.fail("a Gyro 2×2×2 and a lift rotor fit on open ground");
            return;
        }
        List<BlockPos> gyroCells = medium.cells(gyro, level.getBlockState(gyro));
        List<BlockPos> rotorCells = LiftRotorBlock.base(rotor, Direction.UP, Direction.NORTH);
        BlockState gyroBefore = level.getBlockState(gyro), rotorBefore = level.getBlockState(rotor);
        pistonAt(level, gyro, gyroCells);
        pistonAt(level, rotor, rotorCells);
        BlockPos stone = h.absolutePos(new BlockPos(20, 2, 4));
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
        pistonAt(level, stone, List.of(stone));
        Waits.pollThen(h, 300, () -> level.getBlockState(stone).is(Blocks.PISTON_HEAD), () -> h.runAfterDelay(4, () -> {
            if (!level.getBlockState(gyro).equals(gyroBefore) || !medium.whole(level, gyro, gyroBefore)) {
                h.fail("a piston cannot move a gyro: it stands whole where it was set down");
                return;
            }
            if (!level.getBlockState(rotor).equals(rotorBefore) || !LiftRotorBlock.whole(level, rotor, rotorBefore)) {
                h.fail("a piston cannot move a lift rotor: it stands whole where it was set down");
                return;
            }
            h.succeed();
        }), () -> h.fail("the control piston never pushed its stone"));
    }

    /** A piston beside {@code target} on a side no cell of its shape takes, facing it, with a redstone block behind. */
    private static void pistonAt(ServerLevel level, BlockPos target, List<BlockPos> shape) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos at = target.relative(d), power = target.relative(d, 2);
            if (!shape.contains(at) && !shape.contains(power)) {
                level.setBlock(at, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, d.getOpposite()), 3);
                level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                return;
            }
        }
    }
}
