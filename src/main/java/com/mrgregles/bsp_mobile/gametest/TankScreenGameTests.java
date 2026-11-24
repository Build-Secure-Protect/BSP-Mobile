package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-19g: the Fuel Tank's screen figures (C5, DS50, D139, D140). The summary is the whole box's: its fuel, the
 * millibuckets in it and its room across the tiles, the fuel's worth, and the millibuckets put in through a pipe or
 * bucket and taken out by burning, counted for the screen's rates.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class TankScreenGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_tank_screen_reads_the_whole_box(GameTestHelper h) {
        h.setBlock(new BlockPos(3, 2, 3), ModBlocks.MOBILE_FUEL_TANK.get());
        h.setBlock(new BlockPos(3, 3, 3), ModBlocks.MOBILE_FUEL_TANK.get());
        FuelTankBlockEntity a = (FuelTankBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(3, 2, 3)));
        FuelTankBlockEntity b = (FuelTankBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(3, 3, 3)));
        FuelTankBlockEntity.Summary empty = a.summary();
        if (empty.tiles() != 2 || !empty.fluid().isEmpty() || empty.amount() != 0 || empty.capacity() != 2 * a.tank().getCapacity()) {
            h.fail("two tiles stacked are one tank with both rooms, empty: " + empty);
            return;
        }
        IFluidHandler pipe = b.getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(IllegalStateException::new);
        int in = pipe.fill(new FluidStack(Fluids.LAVA, 3000), IFluidHandler.FluidAction.EXECUTE);
        pipe.fill(new FluidStack(Fluids.LAVA, 500), IFluidHandler.FluidAction.SIMULATE); // a pipe asking costs nothing
        FuelTankBlockEntity.Summary full = a.summary();
        if (in != 3000 || full.amount() != 3000 || !full.fluid().equals("minecraft:lava") || full.filled() != 3000 || full.drained() != 0
                || full.worth() != Fuel.worth(Fluids.LAVA)) {
            h.fail("3000 mB of lava through a pipe, read from the other tile, counted in: " + full);
            return;
        }
        double gave = a.burn(Fuel.worth(Fluids.LAVA) * 200);
        FuelTankBlockEntity.Summary burnt = b.summary();
        long tookOut = burnt.drained();
        if (gave <= 0 || burnt.amount() + tookOut != 3000 || tookOut <= 0) {
            h.fail("burning takes fuel out and is counted: " + burnt + " gave " + gave);
            return;
        }
        h.succeed();
    }
}
