package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EnergyBus;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.HelmHud;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Preflight;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-60b: the energy bus (D320 to D322, D327). The bus is sized by the core's tier, takes no more than its room and
 * gives no more than its charge; the charge is saved with the core and never put on its item. Engines (and the
 * propulsors they turn) draw from it first and burn their tanks for the rest, so an engine joined to no tank runs on
 * the bus and starves only when it is empty; jets burn tanks only. The HUD warns only when the bus and the tanks
 * behind it are both low; the pre-flight check counts the bus's charge for engines and not for jets.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class EnergyBusGameTests {
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 200)
    public void fe_in_is_shared_over_the_ticks_since_the_last_bill(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(at, ModBlocks.MOBILE_CORE.get().defaultBlockState(), 3);
        MobileCoreBlockEntity core = (MobileCoreBlockEntity) level.getBlockEntity(at);
        long id = core.shipId();
        // both bills once the area ticks, so the wait for that is not counted between them
        Waits.afterTicking(h, 1, () -> {
            EnergyBus.forget(id);
            EnergyBus.bill(id, core, 0, 20);
            EnergyBus.offer(core, 800, false);
            // B324: the next bill comes 40 ticks later: 800 FE over 40 ticks is 20 a tick, not 40
            h.runAfterDelay(40, () -> {
                EnergyBus.bill(id, core, 0, 20);
                double in = EnergyBus.flow(id)[0];
                EnergyBus.forget(id);
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                if (Math.abs(in - 20) > 1e-6) {
                    h.fail("800 FE in over the 40 ticks since the last bill reads 20 FE a tick: " + in);
                    return;
                }
                h.succeed();
            });
        });
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_bus_is_sized_by_tier_and_its_charge_stays_off_the_core_item(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(at, ModBlocks.MOBILE_CORE.get().defaultBlockState(), 3);
        MobileCoreBlockEntity core = (MobileCoreBlockEntity) level.getBlockEntity(at);
        if (EnergyBus.capacity(1) != 200000 || EnergyBus.capacity(2) != 300000 || EnergyBus.capacity(5) != 600000 || EnergyBus.capacity(9) != 600000) {
            h.fail("200,000 FE at T1, 300,000 at T2, 600,000 at T5 and past it: " + EnergyBus.capacity(1) + " " + EnergyBus.capacity(2) + " " + EnergyBus.capacity(5));
            return;
        }
        long took = EnergyBus.offer(core, 150000, false);
        long more = EnergyBus.offer(core, 100000, false);
        if (took != 150000 || more != 50000 || EnergyBus.charge(core) != 200000 || EnergyBus.fill(core) != 1) {
            h.fail("a T1 bus takes 200,000 and no more: " + took + " " + more + " " + EnergyBus.charge(core));
            return;
        }
        long gave = EnergyBus.take(core, 50000, false);
        long rest = EnergyBus.take(core, 999999, false);
        if (gave != 50000 || rest != 150000 || EnergyBus.charge(core) != 0) {
            h.fail("it gives what it holds and no more: " + gave + " " + rest);
            return;
        }
        // a T2 core's bus is bigger; a T1 core keeps no more than its own size
        core.setTier(2);
        EnergyBus.offer(core, 1000000, false);
        if (EnergyBus.charge(core) != 300000) {
            h.fail("a T2 bus holds 300,000: " + EnergyBus.charge(core));
            return;
        }
        // saved with the core, but not sent to clients and not on the item it drops
        CompoundTag saved = core.saveWithoutMetadata();
        MobileCoreBlockEntity copy = new MobileCoreBlockEntity(at, core.getBlockState());
        copy.load(saved);
        if (copy.busCharge() != 300000 || core.getUpdateTag().contains("Bus")) {
            h.fail("the charge is saved and kept out of the update tag: " + copy.busCharge());
            return;
        }
        List<ItemStack> drops = Block.getDrops(core.getBlockState(), level, at, core);
        CompoundTag item = drops.isEmpty() ? null : drops.get(0).getTagElement("BlockEntityTag");
        if (drops.isEmpty() || item == null || item.contains("Bus") || item.getInt("Tier") != 2) {
            h.fail("the dropped core keeps its tier and not its charge: " + drops);
            return;
        }
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void engines_and_what_they_turn_draw_from_the_bus_and_jets_do_not(GameTestHelper h) {
        Drive.Part engine = new Drive.Part(Drive.Kind.ENGINE, 0, 0, 0, 0, 0, 1, 40000, -1, false, false, 1, 0);
        Drive.Part propeller = new Drive.Part(Drive.Kind.PROPELLER, 0, 0, 0, 0, 0, 1, 120000, -1, false, false, 1, 0);
        Drive.Part jet = new Drive.Part(Drive.Kind.JET, 0, 0, 0, 0, 0, 1, 500000, -1, false, false, 1, 0);
        double rate = MobileConfig.fuelEngineRate();
        if (EnergyBus.engines(engine, rate) != 1 || EnergyBus.engines(propeller, 2 * rate) != 2 || EnergyBus.engines(jet, MobileConfig.fuelJetRate()) != 0
                || EnergyBus.engines(engine, 0) != 0) {
            h.fail("an engine draws as one, a propeller turned by two as two, a jet and an idle part as none");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void an_engine_draws_the_bus_first_its_tanks_after_and_starves_only_when_both_are_empty(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 4; x <= 14; x++) {
            h.setBlock(new BlockPos(x, 2, 10), Blocks.OAK_PLANKS);
        }
        // fed: an engine at x 5, a line at x 6 and 7, the tank at x 8; alone: an engine at x 13 (the bus only)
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
                ValkyrienSkiesBridge.remove(h.getLevel(), id, true);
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
        FuelTankBlockEntity tank = (FuelTankBlockEntity) level.getBlockEntity(BlockPos.of(e.fuel().tanks().get(e.fuel().partNet()[fed])[0]));
        double[] full = new double[parts.size()];
        java.util.Arrays.fill(full, 1);
        // no machine aboard and no charge: the bus is not shown, and the lone engine starves as before
        EnergyBus.set(be, 0);
        if (EnergyBus.shown(level, e, be)) {
            return "with no machine aboard and no charge the bus is not shown";
        }
        Fuel.burn(level, id, e, be, full);
        if (Fuel.dry(id, fed) || !Fuel.dry(id, alone) || tank.tank().getFluidAmount() != 1000 - (int) MobileConfig.fuelEngineRate()) {
            return "an empty bus: the fed engine burns its tank, the lone one starves: " + Fuel.dry(id, fed) + " " + Fuel.dry(id, alone) + " " + tank.tank().getFluidAmount();
        }
        int lava = tank.tank().getFluidAmount();
        // a second at full asks two engines' 40 FE a tick: 1,600 FE; 2,000 in the bus gives it all and the tank rests
        long ask = (long) (2 * MobileConfig.busEngineDraw() * 20);
        EnergyBus.set(be, ask + 400);
        if (!EnergyBus.shown(level, e, be)) {
            return "charge in the bus shows it";
        }
        Fuel.burn(level, id, e, be, full);
        if (Fuel.dry(id, fed) || Fuel.dry(id, alone) || tank.tank().getFluidAmount() != lava || EnergyBus.charge(be) != 400
                || Math.abs(EnergyBus.flow(id)[1] - ask / 20.0) > 1e-6) {
            return "a charged bus feeds both engines and the tank rests: " + Fuel.dry(id, fed) + " " + Fuel.dry(id, alone) + " " + tank.tank().getFluidAmount()
                    + " " + EnergyBus.charge(be) + " " + EnergyBus.flow(id)[1];
        }
        // B320: exactly what they ask (machines feeding the engines one for one): it empties, yet nobody starved
        EnergyBus.set(be, ask);
        Fuel.burn(level, id, e, be, full);
        if (Fuel.dry(id, fed) || Fuel.dry(id, alone) || EnergyBus.charge(be) != 0 || tank.tank().getFluidAmount() != lava) {
            return "a bill met in full leaves the bus empty and both engines fed: " + Fuel.dry(id, fed) + " " + Fuel.dry(id, alone) + " " + EnergyBus.charge(be);
        }
        // the next second it has a quarter of what they ask: it empties, the tank gives the fed engine the other three
        // quarters, and the lone engine pushes on the quarter it got (D174), never starved while it gets anything
        EnergyBus.set(be, ask / 4);
        Fuel.burn(level, id, e, be, full);
        int drawn = lava - tank.tank().getFluidAmount();
        if (EnergyBus.charge(be) != 0 || drawn != (int) Math.ceil(MobileConfig.fuelEngineRate() * 0.75) || Fuel.dry(id, fed) || Fuel.dry(id, alone)
                || Fuel.supply(id, fed) != 1 || Math.abs(Fuel.supply(id, alone) - 0.25) > 1e-9) {
            return "the bus runs dry: the tank gives the fed engine the rest, the lone engine gets its quarter: " + EnergyBus.charge(be) + " " + drawn + " "
                    + Fuel.supply(id, fed) + " " + Fuel.supply(id, alone);
        }
        // the bus empty and nothing coming in: the lone engine gets nothing from either and starves
        EnergyBus.set(be, 0);
        Fuel.burn(level, id, e, be, full);
        if (!Fuel.dry(id, alone) || Fuel.supply(id, alone) != 0 || Fuel.dry(id, fed)) {
            return "with nothing from the bus or a tank the lone engine starves; the fed one runs on its tank: " + Fuel.supply(id, alone);
        }
        // idle with the bus charged: nothing drawn, nobody starved
        EnergyBus.set(be, 1000);
        Fuel.burn(level, id, e, be, new double[parts.size()]);
        if (EnergyBus.charge(be) != 1000 || Fuel.dry(id, alone) || EnergyBus.flow(id)[1] != 0) {
            return "idle engines draw nothing and a charged bus keeps the lone one ready";
        }
        EnergyBus.set(be, 0);
        return "";
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_hud_warns_only_when_the_bus_and_its_tanks_are_both_low(GameTestHelper h) {
        HelmHud.Figures tanksFull = new HelmHud.Figures(0.9, 30, 0, 0, 1.2, 10, 0, 20, 0.1, 0, 0);
        HelmHud.Figures tanksLow = new HelmHud.Figures(0.1, 30, 0, 0, 1.2, 10, 0, 20, 0.1, 0, 0);
        int fuelBits = HelmHud.LOW_FUEL | HelmHud.OUT_OF_FUEL;
        if ((HelmHud.warnings(tanksFull.withBus(0.1, 1, 0, 80)) & fuelBits) != 0) {
            h.fail("a low bus over full tanks: no warning (the engines fall back on the tanks)");
            return;
        }
        if ((HelmHud.warnings(tanksLow.withBus(0.1, 1, 0, 80)) & fuelBits) != HelmHud.LOW_FUEL) {
            h.fail("a low bus over low tanks: low fuel");
            return;
        }
        if ((HelmHud.warnings(tanksLow.withBus(0.9, 40, 0, 80)) & fuelBits) != 0) {
            h.fail("a full bus over low tanks: no warning");
            return;
        }
        HelmHud.Figures starved = new HelmHud.Figures(0, -1, 0, 1, 1.2, 10, 0, 20, 0.1, 0, 0);
        if ((HelmHud.warnings(starved.withBus(0, -1, 0, 0)) & fuelBits) != HelmHud.OUT_OF_FUEL) {
            h.fail("a starved engine: out of fuel");
            return;
        }
        // without the bus the old rules hold
        if ((HelmHud.warnings(tanksLow) & fuelBits) != HelmHud.LOW_FUEL || tanksLow.busFill() != -1) {
            h.fail("with the bus not shown, low tanks warn as before");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_preflight_check_counts_the_bus_for_engines_and_not_for_jets(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 2; x <= 9; x++) {
            for (int z = 2; z <= 6; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.OAK_PLANKS);
            }
        }
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        // an engine joined to no tank
        h.setBlock(new BlockPos(5, 2, 4), ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));
        Gather.Result g = Gather.gather(level, h.absolutePos(core), 200);
        Parts parts = CoreService.aboard(level, g).parts();
        Fuel.Networks nets = Fuel.networks(level, g.blocks(), parts.thrusters());
        Preflight.Result tank = of(Preflight.run(level, parts, nets, 0, 1), Preflight.Check.TANK);
        Preflight.Result fuel = of(Preflight.run(level, parts, nets, 0, 1), Preflight.Check.FUEL);
        if (tank.ok() || fuel.ok() || fuel.a() != 0) {
            h.fail("no bus: the lone engine wants a line and fuel");
            return;
        }
        tank = of(Preflight.run(level, parts, nets, 0, 1, 5000, true), Preflight.Check.TANK);
        fuel = of(Preflight.run(level, parts, nets, 0, 1, 5000, true), Preflight.Check.FUEL);
        if (!tank.ok() || !fuel.ok()) {
            h.fail("a charged bus: the lone engine needs no line and is fuelled");
            return;
        }
        // B321: a tank that feeds only a Combustor is not lonely; a tank feeding nothing still is
        h.setBlock(new BlockPos(7, 2, 6), ModBlocks.MOBILE_FUEL_TANK.get());
        h.setBlock(new BlockPos(8, 2, 6), ModBlocks.MOBILE_COMBUSTOR_T2.get());
        g = Gather.gather(level, h.absolutePos(core), 200);
        parts = CoreService.aboard(level, g).parts();
        nets = Fuel.networks(level, g.blocks(), parts.thrusters());
        if (!of(Preflight.run(level, parts, nets, 0, 1, 5000, true), Preflight.Check.TANK).ok()) {
            h.fail("a tank feeding a Combustor passes the line check");
            return;
        }
        h.setBlock(new BlockPos(8, 2, 6), Blocks.AIR);
        g = Gather.gather(level, h.absolutePos(core), 200);
        parts = CoreService.aboard(level, g).parts();
        nets = Fuel.networks(level, g.blocks(), parts.thrusters());
        if (of(Preflight.run(level, parts, nets, 0, 1, 5000, true), Preflight.Check.TANK).ok()) {
            h.fail("the Combustor gone, the tank feeds nothing: the line check fails");
            return;
        }
        h.setBlock(new BlockPos(7, 2, 6), Blocks.AIR);
        g = Gather.gather(level, h.absolutePos(core), 200);
        parts = CoreService.aboard(level, g).parts();
        nets = Fuel.networks(level, g.blocks(), parts.thrusters());
        fuel = of(Preflight.run(level, parts, nets, 0, 1, 0, true), Preflight.Check.FUEL);
        if (fuel.ok() || fuel.a() != 1) {
            h.fail("the bus shown and empty, no tanks: fuel fails with the bus's hint");
            return;
        }
        // a jet needs fuel in a tank whatever the bus holds
        h.setBlock(new BlockPos(5, 2, 4), Blocks.AIR);
        h.setBlock(new BlockPos(7, 2, 4), ModBlocks.MOBILE_JET_ENGINE.get());
        g = Gather.gather(level, h.absolutePos(core), 200);
        parts = CoreService.aboard(level, g).parts();
        nets = Fuel.networks(level, g.blocks(), parts.thrusters());
        if (of(Preflight.run(level, parts, nets, 0, 1, 5000, true), Preflight.Check.FUEL).ok()
                || of(Preflight.run(level, parts, nets, 0, 1, 5000, true), Preflight.Check.TANK).ok()) {
            h.fail("a jet with empty tanks fails fuel and wants a line, bus or no bus");
            return;
        }
        h.succeed();
    }

    private static Preflight.Result of(List<Preflight.Result> all, Preflight.Check which) {
        return all.stream().filter(r -> r.check() == which).findFirst().orElseThrow();
    }
}
