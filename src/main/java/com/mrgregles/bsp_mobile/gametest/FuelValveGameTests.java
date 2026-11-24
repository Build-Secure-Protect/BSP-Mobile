package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.FlowGaugeBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelValveBlock;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Set;

/**
 * MB-20a: the fuel line's fittings (DR15, D118, D142, D144). An open valve passes fuel: the engine past it shares the
 * tank's network; shut by hand (an empty hand's right-click) or held shut by redstone, the line splits there and the
 * engine's side has no tank. The flow gauge's comparator reads 0 to 15 against full throttle, at least 1 for any flow.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class FuelValveGameTests {
    private static int[] nets(GameTestHelper h, Set<BlockPos> blocks) {
        ServerLevel level = h.getLevel();
        Parts parts = Parts.count(level, blocks);
        Fuel.Networks n = Fuel.networks(level, blocks, parts.thrusters());
        int engine = n.partNet().length > 0 ? n.partNet()[0] : -1;
        int tanks = engine >= 0 ? n.tanks().get(engine).length : -1;
        return new int[]{engine, tanks};
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_shut_valve_splits_the_line(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.setBlock(new BlockPos(2, 2, 2), ModBlocks.MOBILE_FUEL_TANK.get());
        h.setBlock(new BlockPos(3, 2, 2), ModBlocks.MOBILE_FUEL_LINE.get());
        h.setBlock(new BlockPos(4, 2, 2), ModBlocks.MOBILE_FUEL_VALVE.get());
        h.setBlock(new BlockPos(5, 2, 2), ModBlocks.MOBILE_FUEL_LINE.get());
        h.setBlock(new BlockPos(6, 2, 2), ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.NORTH));
        Set<BlockPos> blocks = new HashSet<>();
        for (int x = 2; x <= 6; x++) {
            blocks.add(h.absolutePos(new BlockPos(x, 2, 2)));
        }
        BlockPos valve = h.absolutePos(new BlockPos(4, 2, 2));
        int[] open = nets(h, blocks);
        if (open[0] < 0 || open[1] != 1) {
            h.fail("an open valve passes: the engine's network holds the tank: " + open[0] + " " + open[1]);
            return;
        }
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        level.getBlockState(valve).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(valve), Direction.UP, valve, false));
        if (level.getBlockState(valve).getValue(FuelValveBlock.OPEN) || FuelValveBlock.passes(level.getBlockState(valve))) {
            h.fail("an empty hand's right-click shuts it");
            return;
        }
        int[] shut = nets(h, blocks);
        if (shut[1] > 0) {
            h.fail("a shut valve splits the line: the engine's side holds no tank: " + shut[0] + " " + shut[1]);
            return;
        }
        level.getBlockState(valve).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(valve), Direction.UP, valve, false));
        h.setBlock(new BlockPos(4, 3, 2), Blocks.REDSTONE_BLOCK);
        if (!level.getBlockState(valve).getValue(FuelValveBlock.OPEN) || !level.getBlockState(valve).getValue(FuelValveBlock.POWERED)
                || FuelValveBlock.passes(level.getBlockState(valve)) || nets(h, blocks)[1] > 0) {
            h.fail("open by hand but held shut by a redstone signal");
            return;
        }
        h.setBlock(new BlockPos(4, 3, 2), Blocks.AIR);
        if (!FuelValveBlock.passes(level.getBlockState(valve)) || nets(h, blocks)[1] != 1) {
            h.fail("the signal gone, it passes again");
            return;
        }
        if (FlowGaugeBlock.signal(new Fuel.Flow(5, 10, 0)) != 8 || FlowGaugeBlock.signal(new Fuel.Flow(0.01, 10, 0)) != 1
                || FlowGaugeBlock.signal(new Fuel.Flow(10, 10, 0)) != 15 || FlowGaugeBlock.signal(Fuel.Flow.NONE) != 0) {
            h.fail("the gauge reads 0 to 15 against full throttle, at least 1 for any flow");
            return;
        }
        h.succeed();
    }
}
