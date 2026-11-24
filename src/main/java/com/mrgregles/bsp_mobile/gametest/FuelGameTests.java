package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-15h: fuel. A tank takes only listed fuels, burns by worth and empties; tanks and lines that touch make a
 * network an engine touching it draws from; an engine joined to no tank, or to a dry one, starves; cutting the line
 * starves the engines past the cut.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class FuelGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_tank_takes_only_fuel_burns_by_worth_and_shows_its_level(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(at, ModBlocks.MOBILE_FUEL_TANK.get().defaultBlockState(), 3);
        FuelTankBlockEntity tank = (FuelTankBlockEntity) level.getBlockEntity(at);
        int water = tank.tank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        int lava = tank.tank().fill(new FluidStack(Fluids.LAVA, 8000), IFluidHandler.FluidAction.EXECUTE);
        if (water != 0 || lava != MobileConfig.fuelTankCapacity() || Fuel.worth(Fluids.LAVA) != 1 || tank.tank().getFluidAmount() != MobileConfig.fuelTankCapacity()) {
            h.fail("water refused, lava taken, the tank full: " + water + " " + lava);
            return;
        }
        double burnt = tank.burn(100);
        if (burnt != 100 || tank.tank().getFluidAmount() != lava - 100) {
            h.fail("burning 100 worth of lava takes 100 millibuckets: " + burnt + " " + tank.tank().getFluidAmount());
            return;
        }
        tank.tank().drain(lava, IFluidHandler.FluidAction.EXECUTE);
        if (tank.tank().getFluidAmount() != 0 || tank.burn(10) != 0) {
            h.fail("empty, nothing burns");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void an_engine_draws_through_lines_and_starves_alone_dry_or_cut_off(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 4; x <= 14; x++) {
            h.setBlock(new BlockPos(x, 2, 10), Blocks.OAK_PLANKS);
        }
        // fed: an engine at x 5, a line at x 6 and 7, the tank at x 8; alone: an engine at x 13
        h.setBlock(new BlockPos(5, 3, 10), ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));
        h.setBlock(new BlockPos(6, 3, 10), ModBlocks.MOBILE_FUEL_LINE.get());
        h.setBlock(new BlockPos(7, 3, 10), ModBlocks.MOBILE_FUEL_LINE.get());
        h.setBlock(new BlockPos(8, 3, 10), ModBlocks.MOBILE_FUEL_TANK.get());
        h.setBlock(new BlockPos(13, 3, 10), ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));
        ((FuelTankBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(8, 3, 10)))).tank().fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
        BlockPos corePos = h.absolutePos(core);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
                String fail = check(level, id, be);
                ValkyrienSkiesBridge.remove(level, id, true);
                Fuel.forget(id);
                if (!fail.isEmpty()) {
                    h.fail(fail);
                    return;
                }
                h.succeed();
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the construct never loaded");
            });
        });
    }

    private static String check(ServerLevel level, long id, MobileCoreBlockEntity be) {
        ConstructCache.Entry e = ConstructCache.of(level, be);
        List<Drive.Part> parts = e.parts().thrusters();
        int fed = -1, alone = -1;
        BlockPos c = be.getBlockPos();
        for (int i = 0; i < parts.size(); i++) {
            BlockPos at = BlockPos.of(parts.get(i).block());
            if (at.getX() < c.getX()) {
                fed = i;
            } else {
                alone = i;
            }
        }
        if (fed < 0 || alone < 0 || e.fuel().partNet()[fed] < 0 || e.fuel().partNet()[alone] >= 0) {
            return "the engine behind the lines joins the tank's network, the other none";
        }
        double[] full = new double[parts.size()];
        java.util.Arrays.fill(full, 1);
        Fuel.burn(level, id, e, be, full);
        FuelTankBlockEntity tank = (FuelTankBlockEntity) level.getBlockEntity(BlockPos.of(e.fuel().tanks().get(e.fuel().partNet()[fed])[0]));
        if (Fuel.dry(id, fed) || !Fuel.dry(id, alone) || tank.tank().getFluidAmount() != 1000 - (int) MobileConfig.fuelEngineRate()) {
            return "a second at full: the fed engine burns 10, the lone one starves: " + Fuel.dry(id, fed) + " " + Fuel.dry(id, alone) + " " + tank.tank().getFluidAmount();
        }
        // cut the line: after the gather the fed engine joins nothing and starves too
        level.setBlock(c.west(3), Blocks.AIR.defaultBlockState(), 3);
        ConstructCache.Entry cut = ConstructCache.of(level, be, level.getGameTime() + ConstructCache.MIN_TICKS);
        Fuel.burn(level, id, cut, be, full);
        if (!Fuel.dry(id, fed)) {
            return "with the line cut the engine past the cut starves";
        }
        return "";
    }
}
