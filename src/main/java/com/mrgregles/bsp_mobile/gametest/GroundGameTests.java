package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Ground;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-15d: the ground sensor. The ground is the world's surface (water counts) or a construct's top beneath, whichever
 * is higher; the look-ahead finds a pillar along the course before the construct reaches it; a construct is never its
 * own ground. MB-16e (C4): a cliff taller than the construct counts at its top; under a roof the floor counts.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class GroundGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_ground_counts_water_and_the_look_ahead_finds_a_pillar(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos floor = h.absolutePos(new BlockPos(2, 1, 2));
        double plain = Ground.at(level, floor.getX() + 0.5, floor.getZ() + 0.5, floor.getY() + 6, 0);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.WATER);
        BlockPos water = h.absolutePos(new BlockPos(4, 2, 4));
        double wet = Ground.at(level, water.getX() + 0.5, water.getZ() + 0.5, water.getY() + 6, 0);
        if (wet != water.getY() + 1 || wet <= plain) {
            h.fail("water is ground: its top " + wet + " over the floor's " + plain + "; water at " + water.getY() + " is " + level.getBlockState(water)
                    + ", heightmaps " + level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, water.getX(), water.getZ())
                    + " / " + level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, water.getX(), water.getZ()) + ", floor at " + floor.getY()
                    + " is " + level.getBlockState(floor) + ", below it " + level.getBlockState(floor.below()));
            return;
        }
        for (int y = 2; y <= 8; y++) {
            h.setBlock(new BlockPos(2, y, 12), Blocks.STONE);
        }
        Vec3 at = Vec3.atCenterOf(floor).add(0, 9, 0);
        double still = Ground.ahead(level, at, Vec3.ZERO, Ground.AHEAD, 0);
        double going = Ground.ahead(level, at, new Vec3(0, 0, 4), Ground.AHEAD, 0); // 4 a second south: the pillar 10 south within 3 s
        if (still != plain || going != h.absolutePos(new BlockPos(2, 9, 12)).getY()) {
            h.fail("standing still the ground is the floor; flying toward the pillar the look-ahead finds its top: " + still + ", " + going);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_hill_taller_than_the_construct_is_ground_and_an_overhang_is_not(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // within the test's ten-block box: a cliff from the floor to 8, and a roof at 8 over open floor
        for (int y = 0; y <= 8; y++) {
            h.setBlock(new BlockPos(6, y, 14), Blocks.STONE);
        }
        h.setBlock(new BlockPos(14, 8, 6), Blocks.STONE);
        BlockPos floor = h.absolutePos(new BlockPos(18, 0, 6)); // an open column beside the roof
        double plain = Ground.at(level, floor.getX() + 0.5, floor.getZ() + 0.5, floor.getY() + 9.5, 0);
        BlockPos roof = h.absolutePos(new BlockPos(14, 8, 6)), cliff = h.absolutePos(new BlockPos(6, 8, 14));
        double under = Ground.at(level, roof.getX() + 0.5, roof.getZ() + 0.5, roof.getY() - 4.5, 0);
        double wall = Ground.at(level, cliff.getX() + 0.5, cliff.getZ() + 0.5, cliff.getY() - 4.5, 0);
        if (under != plain || wall != cliff.getY() + 1) {
            h.fail("under the roof the floor is ground (" + under + " against " + plain + "); at the cliff its top (" + wall + " against " + (cliff.getY() + 1) + ")");
            return;
        }
        // flying south at 4 a second toward the cliff, lower than its top: the look-ahead sees how high it is (C4)
        Vec3 at = new Vec3(cliff.getX() + 0.5, cliff.getY() - 4.5, cliff.getZ() - 9.5);
        double ahead = Ground.ahead(level, at, new Vec3(0, 0, 4), Ground.AHEAD, 0);
        if (ahead != cliff.getY() + 1) {
            h.fail("the look-ahead finds the cliff's top, not the construct's own height: " + ahead);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void a_construct_below_is_ground_for_another_but_never_for_itself(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 4, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(core.east(), Blocks.OAK_PLANKS);
        h.setBlock(core.east().above(), Blocks.OAK_PLANKS);
        BlockPos corePos = h.absolutePos(core);
        double floor = Ground.at(level, corePos.getX() + 1.5, corePos.getZ() + 0.5, corePos.getY() - 1, 0);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, 600, () -> ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                double x = corePos.getX() + 1.5, z = corePos.getZ() + 0.5;
                double other = Ground.at(level, x, z, corePos.getY() + 6, 0);
                double self = Ground.at(level, x, z, corePos.getY() + 6, id);
                ValkyrienSkiesBridge.remove(level, id, true);
                if (other < corePos.getY() + 2 - 0.5 || Math.abs(self - floor) > 1e-6) {
                    h.fail("from above, the construct's top (" + (corePos.getY() + 2) + ") is the ground: " + other + "; for itself the floor: " + self + " vs " + floor);
                    return;
                }
                h.succeed();
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the construct never loaded");
            });
        });
    }
}
