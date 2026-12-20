package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CombustorBlock;
import com.mrgregles.bsp_mobile.construct.CombustorBlockEntity;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.EnergyBus;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * MB-60d: the Combustors (D324, D335 to D339). A T2 cell gives 100 FE a tick at its most, a T3 150; both have recipes.
 * Cells in a row join into a bank up to 5 (T2) or 7 (T3), the rest split off; tiers and stacked cells never join. Off a
 * construct a Combustor does nothing. Aboard, a bank joined to a tank by a Fuel Line burns its cells' most a second into
 * the bus while it has room, only the room's worth when it is nearly full, holds at its pilot when it is full and is
 * off when the tank is dry; a cell touching no line or tank is off.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class CombustorGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_cell_gives_one_hundred_at_t2_and_one_fifty_at_t3(GameTestHelper h) {
        if (CombustorBlockEntity.cellOutput(2) != 100 || CombustorBlockEntity.cellOutput(3) != 150
                || ModBlocks.MOBILE_COMBUSTOR_T2.get().cap() != 5 || ModBlocks.MOBILE_COMBUSTOR_T3.get().cap() != 7) {
            h.fail("100 FE a tick a T2 cell, 150 a T3; banks of 5 and 7: " + CombustorBlockEntity.cellOutput(2) + " " + CombustorBlockEntity.cellOutput(3));
            return;
        }
        var recipes = h.getLevel().getRecipeManager();
        if (recipes.byKey(new ResourceLocation(BSPMobile.MODID, "mobile_combustor_t2")).isEmpty()) {
            h.fail("the T2 Combustor has a recipe");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 400)
    public void cells_in_a_row_join_into_a_bank_up_to_its_cap(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // six T2 cells in a row across a north front (along x): a bank of 5 and a lone cell
        List<BlockPos> row = new ArrayList<>();
        for (int x = 2; x <= 7; x++) {
            BlockPos p = h.absolutePos(new BlockPos(x, 2, 3));
            level.setBlock(p, ModBlocks.MOBILE_COMBUSTOR_T2.get().defaultBlockState(), 3);
            row.add(p);
        }
        long controllers = row.stream().filter(p -> CombustorBlock.controller(level.getBlockState(p))).count();
        boolean five = row.stream().anyMatch(p -> Grown.box(level, p).size() == 5);
        if (controllers != 2 || !five) {
            h.fail("six cells: a bank of 5 and one more, two controllers: " + controllers);
            return;
        }
        // a T3 cell at the row's end and a T2 cell on top stay apart
        BlockPos t3 = h.absolutePos(new BlockPos(8, 2, 3)), top = h.absolutePos(new BlockPos(2, 3, 3));
        level.setBlock(t3, ModBlocks.MOBILE_COMBUSTOR_T3.get().defaultBlockState(), 3);
        level.setBlock(top, ModBlocks.MOBILE_COMBUSTOR_T2.get().defaultBlockState(), 3);
        if (Grown.box(level, t3).size() != 1 || Grown.box(level, top).size() != 1) {
            h.fail("a T3 beside a T2 bank and a cell stacked on one stay lone");
            return;
        }
        // off a construct: nothing burns
        Waits.afterTicking(h, 30, () -> {
            CombustorBlockEntity be = (CombustorBlockEntity) level.getBlockEntity(t3);
            boolean off = be.status() == CombustorBlockEntity.Status.NO_BUS && level.getBlockState(t3).getValue(CombustorBlock.BURN) == 0;
            for (BlockPos p : row) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(t3, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(top, Blocks.AIR.defaultBlockState(), 3);
            if (!off) {
                h.fail("off a construct a Combustor is off: " + be.status());
                return;
            }
            h.succeed();
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void aboard_a_bank_burns_its_tanks_into_the_bus_as_far_as_the_room(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 3; x <= 14; x++) {
            h.setBlock(new BlockPos(x, 2, 10), Blocks.OAK_PLANKS);
        }
        // a bank of two T2 cells at x 5..6, a line at x 7, a tank of lava at x 8; a lone cell at x 13 touching no fuel
        h.setBlock(new BlockPos(5, 3, 10), ModBlocks.MOBILE_COMBUSTOR_T2.get());
        h.setBlock(new BlockPos(6, 3, 10), ModBlocks.MOBILE_COMBUSTOR_T2.get());
        h.setBlock(new BlockPos(7, 3, 10), ModBlocks.MOBILE_FUEL_LINE.get());
        h.setBlock(new BlockPos(8, 3, 10), ModBlocks.MOBILE_FUEL_TANK.get());
        h.setBlock(new BlockPos(13, 3, 10), ModBlocks.MOBILE_COMBUSTOR_T2.get());
        ((FuelTankBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(8, 3, 10)))).tank().fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
        BlockPos corePos = h.absolutePos(core);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            // a ship's block entities do not tick on the headless test server: the test ticks the Combustors itself
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
                String fail = aboard(level, be, ConstructCache.of(level, be));
                EnergyBus.set(be, 0);
                ValkyrienSkiesBridge.remove(level, id, true);
                Fuel.forget(id);
                if (!fail.isEmpty()) {
                    h.fail(fail);
                    return;
                }
                h.succeed();
            }, () -> {
                ValkyrienSkiesBridge.remove(h.getLevel(), id, true);
                h.fail("the construct never loaded");
            });
        });
    }

    private static String aboard(ServerLevel level, MobileCoreBlockEntity be, ConstructCache.Entry e) {
        CombustorBlockEntity bank = null, lone = null;
        FuelTankBlockEntity tank = null;
        for (long b : e.blocks()) {
            BlockPos p = BlockPos.of(b);
            if (CombustorBlock.controller(level.getBlockState(p)) && level.getBlockEntity(p) instanceof CombustorBlockEntity c) {
                if (Grown.box(level, p).size() == 2) {
                    bank = c;
                } else {
                    lone = c;
                }
            }
            if (level.getBlockEntity(p) instanceof FuelTankBlockEntity t) {
                tank = t;
            }
        }
        if (bank == null || lone == null || tank == null || EnergyBus.machines(level, e) != 3) {
            return "aboard: a bank of 2, a lone cell, a tank; three machines";
        }
        EnergyBus.set(be, 0);
        tick(level, e);
        if (bank.status() != CombustorBlockEntity.Status.FULL || bank.burnt() != 40 || tank.tank().getFluidAmount() != 960 || EnergyBus.charge(be) != 4000
                || bank.getBlockState().getValue(CombustorBlock.BURN) != 3) {
            return "a second at its most: 40 worth of lava for 4,000 FE: " + bank.status() + " " + bank.burnt() + " " + tank.tank().getFluidAmount() + " " + EnergyBus.charge(be);
        }
        if (lone.status() != CombustorBlockEntity.Status.DRY || lone.getBlockState().getValue(CombustorBlock.BURN) != 0) {
            return "a cell touching no line or tank is off: " + lone.status();
        }
        // nearly full: only the room's worth
        EnergyBus.set(be, EnergyBus.capacity(be) - 1000);
        tick(level, e);
        if (bank.status() != CombustorBlockEntity.Status.BURNING || bank.burnt() != 10 || tank.tank().getFluidAmount() != 950 || EnergyBus.charge(be) != EnergyBus.capacity(be)
                || bank.getBlockState().getValue(CombustorBlock.BURN) != 2) {
            return "1,000 FE of room: 10 worth burnt: " + bank.status() + " " + bank.burnt() + " " + tank.tank().getFluidAmount();
        }
        // B322: 750 FE of room is 7.5 worth: 7 millibuckets burnt, none past the room, 50 FE of room left
        EnergyBus.set(be, EnergyBus.capacity(be) - 750);
        tick(level, e);
        if (bank.burnt() != 7 || tank.tank().getFluidAmount() != 943 || EnergyBus.charge(be) != EnergyBus.capacity(be) - 50) {
            return "750 FE of room: 7 whole millibuckets, nothing lost: " + bank.burnt() + " " + tank.tank().getFluidAmount() + " " + EnergyBus.charge(be);
        }
        // less room than one millibucket's worth: the pilot, nothing burnt
        tick(level, e);
        if (bank.status() != CombustorBlockEntity.Status.PILOT || tank.tank().getFluidAmount() != 943) {
            return "50 FE of room: the pilot waits: " + bank.status() + " " + tank.tank().getFluidAmount();
        }
        // full: the pilot, nothing burnt
        EnergyBus.set(be, EnergyBus.capacity(be));
        tick(level, e);
        if (bank.status() != CombustorBlockEntity.Status.PILOT || tank.tank().getFluidAmount() != 943 || bank.getBlockState().getValue(CombustorBlock.BURN) != 1) {
            return "a full bus: the pilot, nothing burnt: " + bank.status() + " " + tank.tank().getFluidAmount();
        }
        // the tank dry: off
        tank.tank().drain(10000, IFluidHandler.FluidAction.EXECUTE);
        EnergyBus.set(be, 0);
        tick(level, e);
        if (bank.status() != CombustorBlockEntity.Status.DRY || bank.getBlockState().getValue(CombustorBlock.BURN) != 0 || EnergyBus.charge(be) != 0) {
            return "a dry tank: off: " + bank.status();
        }
        return "";
    }

    /** One second of every Combustor cell aboard, as the server would tick them (the work comes once in 20 ticks). */
    private static void tick(ServerLevel level, ConstructCache.Entry e) {
        for (int i = 0; i < 20; i++) {
            for (long b : e.blocks()) {
                BlockPos p = BlockPos.of(b);
                if (level.getBlockEntity(p) instanceof CombustorBlockEntity c) {
                    CombustorBlockEntity.serverTick(level, p, level.getBlockState(p), c);
                }
            }
        }
    }
}
