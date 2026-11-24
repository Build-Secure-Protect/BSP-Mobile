package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * MB-20i: the Vectoring Nozzle (DR4, D153). A nozzle behind a 1-wide Built Jet's exhaust vectors every tile of the jet;
 * taken away, none; a 2-wide jet with one nozzle is not vectored, with two it is. In the force maths, W and A held, a
 * vectored jet behind the centre of mass swings its push sideways by the nozzle's angle and turns the construct left
 * harder than the same jet unvectored.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class VectoringNozzleGameTests {
    private static final Drive.Tuning BARE = new Drive.Tuning(30, 0, 0, 0, 1000, 6, 0.6, 0, 0);

    private static boolean allVectored(ServerLevel level, Set<BlockPos> blocks) {
        return Parts.count(level, blocks).thrusters().stream().allMatch(Drive.Part::vector);
    }

    private static boolean noneVectored(ServerLevel level, Set<BlockPos> blocks) {
        return Parts.count(level, blocks).thrusters().stream().noneMatch(Drive.Part::vector);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_vectoring_nozzle_swings_the_whole_jet(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var jet = ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH);
        var nozzle = ModBlocks.MOBILE_VECTORING_NOZZLE.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH);
        Set<BlockPos> tiles = new HashSet<>();
        for (int z = 4; z <= 6; z++) {
            BlockPos p = h.absolutePos(new BlockPos(3, 2, z));
            level.setBlock(p, jet, 3);
            tiles.add(p);
        }
        BlockPos n1 = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(n1, nozzle, 3);
        if (!allVectored(level, tiles)) {
            h.fail("a nozzle behind the exhaust vectors every tile of a 1-wide jet");
            return;
        }
        level.setBlock(n1, Blocks.AIR.defaultBlockState(), 3);
        if (!noneVectored(level, tiles)) {
            h.fail("without its nozzle, no tile is vectored");
            return;
        }
        for (int z = 4; z <= 6; z++) {
            BlockPos p = h.absolutePos(new BlockPos(4, 2, z));
            level.setBlock(p, jet, 3);
            tiles.add(p);
        }
        level.setBlock(n1, nozzle, 3);
        if (!noneVectored(level, tiles)) {
            h.fail("a 2-wide jet with a nozzle on one exhaust tile only is not vectored");
            return;
        }
        level.setBlock(h.absolutePos(new BlockPos(4, 2, 3)), nozzle, 3);
        if (!allVectored(level, tiles)) {
            h.fail("with a nozzle on both exhaust tiles, it is");
            return;
        }
        // the force maths: a jet 3 behind the centre of mass pushing north, W and A held
        Drive.Part plain = new Drive.Part(Drive.Kind.JET, 0, 0, 3, 0, 0, -1, 100_000, -1, false, false, 0L);
        Drive.Body still = new Drive.Body(1000, 1000, 1000, 1000, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0);
        Drive.Command wa = new Drive.Command(List.of(plain.withVector(true)), 10, 1, 1, 0, false, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE,
                Drive.NO_CHANNELS, 0, Double.NaN, Drive.NO_WATER, false, 0, 0, 20);
        Drive.Command waPlain = new Drive.Command(List.of(plain), 10, 1, 1, 0, false, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE,
                Drive.NO_CHANNELS, 0, Double.NaN, Drive.NO_WATER, false, 0, 0, 20);
        Drive.Forces v = Drive.forces(still, wa), p = Drive.forces(still, waPlain);
        double side = 0.6 * 100_000 * Math.sin(Math.toRadians(Drive.VECTOR_DEGREES));
        if (Math.abs(v.fx() - side) > 1e-6 || p.fx() != 0 || v.ty() <= p.ty() || Math.abs((v.ty() - p.ty()) - 3 * side) > 1e-6) {
            h.fail("the push swings sideways by the nozzle's angle and turns the construct left harder: " + v.fx() + " " + (v.ty() - p.ty()));
            return;
        }
        h.succeed();
    }
}
