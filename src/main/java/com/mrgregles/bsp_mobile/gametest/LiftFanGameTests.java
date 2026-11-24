package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.LiftFanBlock;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * MB-20j: the Lift Fan (DS24, D154). The fan layout: every tile of a 1×1, 2×2 or 3×3 square a fan; a 4×4's corners
 * housing plates; a 3×5 one fan with two spare rows of plates; a 2×5 two fans and a spare row. A 2×2 panel blowing down
 * lifts with four fan tiles at the config's thrust; made 2 thick, the push comes from the blowing layer only, half as
 * much again a tile, and burns half as much again.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class LiftFanGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_lift_fan_panel_lifts_by_its_fans(GameTestHelper h) {
        if (!LiftFanBlock.fan(0, 0, 1, 1) || !LiftFanBlock.fan(1, 1, 2, 2) || !LiftFanBlock.fan(0, 0, 3, 3) || LiftFanBlock.fan(0, 0, 4, 4)
                || !LiftFanBlock.fan(1, 1, 4, 4) || !LiftFanBlock.fan(1, 1, 5, 3) || LiftFanBlock.fan(3, 1, 5, 3) || LiftFanBlock.fan(4, 0, 5, 3)
                || !LiftFanBlock.fan(3, 1, 5, 2) || LiftFanBlock.fan(4, 1, 5, 2)) {
            h.fail("fans as big as the short side, repeated along the long side, corners and spare rows plates");
            return;
        }
        ServerLevel level = h.getLevel();
        var down = ModBlocks.MOBILE_LIFT_FAN.get().defaultBlockState().setValue(JetBlock.FACING, Direction.DOWN).setValue(JetBlock.ROLL, Direction.NORTH);
        Set<BlockPos> panel = new HashSet<>();
        for (int x = 3; x <= 4; x++) {
            for (int z = 3; z <= 4; z++) {
                BlockPos p = h.absolutePos(new BlockPos(x, 4, z));
                level.setBlock(p, down, 3);
                panel.add(p);
            }
        }
        double tile = 1000 * MobileConfig.partsLiftFanThrust();
        List<Drive.Part> push = Parts.count(level, panel).thrusters();
        if (Grown.box(level, panel.iterator().next()).size() != 4 || push.size() != 4 || push.stream().anyMatch(x -> x.dy() != 1 || x.force() != tile)) {
            h.fail("a 2×2 panel blowing down: four fan tiles lifting at the config's thrust: " + push);
            return;
        }
        Set<BlockPos> thick = new HashSet<>(panel);
        for (int x = 3; x <= 4; x++) {
            for (int z = 3; z <= 4; z++) {
                BlockPos p = h.absolutePos(new BlockPos(x, 3, z));
                level.setBlock(p, down, 3);
                thick.add(p);
            }
        }
        List<Drive.Part> deep = Parts.count(level, thick).thrusters();
        int blowingY = h.absolutePos(new BlockPos(0, 3, 0)).getY();
        if (Grown.box(level, panel.iterator().next()).size() != 8 || deep.size() != 4 || deep.stream().anyMatch(x -> Math.abs(x.force() - tile * LiftFanBlock.DEEP) > 1e-6
                || (int) Math.floor(x.y()) != blowingY) || Math.abs(Fuel.rate(deep.get(0), level) - MobileConfig.fuelBuiltJetRate() * LiftFanBlock.DEEP) > 1e-9) {
            h.fail("2 thick: four columns pushing from the blowing layer, half as much again, burning half as much again: " + deep);
            return;
        }
        h.succeed();
    }

    /** MB-22c (audit C5): a construct whose only lift is a Lift Fan counts as having parts, so the core holds it up with no helm aboard. */
    @GameTest(template = SetupGameTests.EMPTY)
    public void lift_fans_alone_count_as_parts(GameTestHelper h) {
        BlockPos fan = h.absolutePos(new BlockPos(18, 4, 18));
        h.getLevel().setBlock(fan, ModBlocks.MOBILE_LIFT_FAN.get().defaultBlockState().setValue(com.mrgregles.bsp_mobile.construct.JetBlock.FACING, Direction.DOWN), 3);
        Parts p = Parts.count(h.getLevel(), java.util.Set.of(fan));
        if (p.thrusters().isEmpty() || !p.any() || p.jets() != 1) {
            h.fail("a lone Lift Fan tile pushes, counts as a part and as one jet on the core's screen: " + p.thrusters() + " jets " + p.jets());
            return;
        }
        h.succeed();
    }
}
