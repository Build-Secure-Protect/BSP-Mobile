package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.AirPropellerBlock;
import com.mrgregles.bsp_mobile.construct.BridgeConsolePartBlock;
import com.mrgregles.bsp_mobile.construct.BuiltJetBlock;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.LiftRotorBlock;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.PressureSphere;
import com.mrgregles.bsp_mobile.construct.RateLimit;
import com.mrgregles.bsp_mobile.construct.Where;
import com.mrgregles.bsp_mobile.construct.WholeBreak;
import com.mrgregles.bsp_mobile.network.ConsoleRequestPacket;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * MB-24c: the audit of the merged main (2026-12-23). One test per fix that can run headless: the driver's keys made
 * safe (B11), STEER and flaps in a closed region (B12, B17), the Bridge Console's right desk refreshed as a console
 * (B13), the wrench's and the tank screen's rate limits (B14), a grown jet fed through any tile and nothing billed when
 * fuel is not required (B19, B20), a tank keeping what it burnt past a bill (B21), the propeller with an engine behind
 * it claiming first (B22), one Combustion Chamber for a split jet (B27), a turned or mirrored Pressure Sphere's fillers
 * (B28), and damage's drop roll on every multiblock, a stale note meaning nothing (B30, B31).
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class AuditGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_driver_s_keys_are_kept_within_one_and_never_not_a_number(GameTestHelper h) {
        float[][] cases = {{5f, 1f}, {-3f, -1f}, {Float.NaN, 0f}, {Float.POSITIVE_INFINITY, 0f}, {Float.NEGATIVE_INFINITY, 0f}, {0.4f, 0.4f}, {-1f, -1f}};
        for (float[] c : cases) {
            if (ValkyrienSkiesBridge.key(c[0]) != c[1]) {
                h.fail("a key sent as " + c[0] + " reads " + c[1] + ", not " + ValkyrienSkiesBridge.key(c[0]));
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_closed_region_takes_steer_from_forward_jets_and_keeps_flaps(GameTestHelper h) {
        // a jet pushing north (the helm's forward) with STEER, an engine doing the same (reversible), a jet pushing up
        Drive.Part jet = new Drive.Part(Drive.Kind.JET, 2, 0, 0, 0, 0, -1, 1000, -1, false, false, 1, 1L, true, false);
        Drive.Part engine = new Drive.Part(Drive.Kind.ENGINE, -2, 0, 0, 0, 0, -1, 1000, -1, true, false, 1, 2L, true, false);
        Drive.Part lifter = new Drive.Part(Drive.Kind.JET, 0, 0, 0, 0, 1, 0, 1000, -1, false, false, 1, 3L, true, false);
        List<Drive.Part> out = Where.closedSteer(List.of(jet, engine, lifter), Direction.NORTH);
        if (out.get(0).steer() || !out.get(1).steer() || !out.get(2).steer() || out.get(0).force() != 1000) {
            h.fail("in a closed region the forward jet loses STEER, keeping its push; the reversible engine and the lifter keep it: " + out);
            return;
        }
        // a flap on channel 3 with no helm aboard (no forward to tell): it keeps its force, as lift does (D164)
        Drive.Part flap = new Drive.Part(Drive.Kind.FLAP, 0, 0, 0, 0, 0, 0, 500, 3, false, false, 1, 4L);
        Drive.Part sideEngine = new Drive.Part(Drive.Kind.ENGINE, 0, 0, 0, 1, 0, 0, 1000, 3, true, false, 1, 5L);
        List<Drive.Part> closed = Where.closedChannels(List.of(flap, sideEngine), null);
        if (closed.get(0).force() != 500 || closed.get(1).force() != 0) {
            h.fail("with no helm in a closed region a flap keeps its force and a level channel engine pushes nothing: " + closed);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_bridge_console_s_right_desk_is_refreshed_like_a_console(GameTestHelper h) {
        var part = ModBlocks.MOBILE_BRIDGE_CONSOLE_T3_PART.get().defaultBlockState();
        if (!ConsoleRequestPacket.console(part.setValue(BridgeConsolePartBlock.SLICE, BridgeConsolePartBlock.RIGHT))
                || ConsoleRequestPacket.console(part.setValue(BridgeConsolePartBlock.SLICE, BridgeConsolePartBlock.LEFT))
                || !ConsoleRequestPacket.console(ModBlocks.MOBILE_DAMAGE_CONTROL.get().defaultBlockState())
                || ConsoleRequestPacket.console(Blocks.STONE.defaultBlockState())) {
            h.fail("the right desk and the console answer a refresh; the left desk and stone do not");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_wrench_and_the_tank_screen_are_rate_limited(GameTestHelper h) {
        UUID who = UUID.randomUUID();
        long t = 1_000_000L;
        boolean wrench = RateLimit.WRENCH.allow(who, t) && !RateLimit.WRENCH.allow(who, t) && !RateLimit.WRENCH.allow(who, t + 1) && RateLimit.WRENCH.allow(who, t + 2);
        boolean tank = RateLimit.TANK.allow(who, t) && !RateLimit.TANK.allow(who, t + 4) && RateLimit.TANK.allow(who, t + 5);
        if (!wrench || !tank) {
            h.fail("one wrench action every 2 ticks, one tank ask every 5: " + wrench + " " + tank);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_tank_keeps_what_it_burnt_past_a_bill(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlock(at, ModBlocks.MOBILE_FUEL_TANK.get().defaultBlockState(), 3);
        FuelTankBlockEntity tank = (FuelTankBlockEntity) level.getBlockEntity(at);
        tank.tank().fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
        double gave = 0;
        for (int i = 0; i < 4; i++) {
            gave += tank.burn(0.4); // lava is worth 1 a millibucket
        }
        if (Math.abs(gave - 1.6) > 1e-9 || tank.tank().getFluidAmount() != 998) {
            h.fail("four bills of 0.4 give 1.6 and take 2 millibuckets, not 4: " + gave + " " + tank.tank().getFluidAmount());
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_propeller_with_its_engine_behind_it_claims_it_first(GameTestHelper h) {
        // an engine; propeller A behind it (to its south, facing south: the engine is behind A); propeller B above the
        // engine facing north, touching it only from the side, and sorting first by its place
        BlockPos engine = new BlockPos(4, 3, 5), a = new BlockPos(4, 3, 6), b = new BlockPos(4, 4, 5);
        h.setBlock(engine, ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.NORTH));
        h.setBlock(a, ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.SOUTH));
        h.setBlock(b, ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        Set<BlockPos> blocks = new HashSet<>(List.of(h.absolutePos(engine), h.absolutePos(a), h.absolutePos(b)));
        if (h.absolutePos(b).asLong() > h.absolutePos(a).asLong()) {
            h.fail("the side-mounted propeller sorts first by its place (the case this test is for)");
            return;
        }
        double forceA = -1, forceB = -1;
        for (Drive.Part p : Parts.count(h.getLevel(), blocks).thrusters()) {
            if (p.block() == h.absolutePos(a).asLong()) {
                forceA = p.force();
            } else if (p.block() == h.absolutePos(b).asLong()) {
                forceB = p.force();
            }
        }
        if (forceA <= 0 || forceB != 0) {
            h.fail("the propeller with the engine behind it turns; the one beside it waits (D147): " + forceA + " " + forceB);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_built_jet_split_by_new_tiles_keeps_one_combustion_chamber(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var tile = ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH);
        BlockPos a = h.absolutePos(new BlockPos(6, 2, 6)), b = h.absolutePos(new BlockPos(6, 2, 7));
        level.setBlock(a, tile, 3);
        level.setBlock(b, tile, 3);
        BuiltJetBlock.setChamber(level, Grown.box(level, a), true, 3);
        List<BlockPos> all = new ArrayList<>(List.of(a, b));
        for (int x = 6; x <= 8; x++) {
            for (int z = 4; z <= 6; z++) {
                BlockPos p = h.absolutePos(new BlockPos(x, 2, z));
                if (!all.contains(p)) {
                    level.setBlock(p, tile, 3);
                    all.add(p);
                }
            }
        }
        Set<BlockPos> chambered = new HashSet<>();
        for (BlockPos p : all) {
            if (level.getBlockState(p).getValue(BuiltJetBlock.CHAMBER)) {
                chambered.add(Grown.box(level, p).stream().min(java.util.Comparator.comparingLong(BlockPos::asLong)).orElse(p));
            }
        }
        if (chambered.size() != 1) {
            h.fail("after the jet grows and splits, one jet holds the chamber, not " + chambered.size());
            return;
        }
        for (BlockPos p : all) {
            if (level.getBlockState(p).is(ModBlocks.MOBILE_BUILT_JET.get())) {
                level.destroyBlock(p, true);
            }
        }
        int chambers = 0;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(3, 0, 2)), h.absolutePos(new BlockPos(12, 6, 11))))) {
            if (e.getItem().is(ModBlocks.MOBILE_COMBUSTION_CHAMBER.get())) {
                chambers += e.getItem().getCount();
            }
            e.discard();
        }
        if (chambers != 1) {
            h.fail("every tile mined with drops gives the one chamber back once, not " + chambers);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_turned_or_mirrored_pressure_sphere_s_fillers_point_at_its_controller(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(100, 64, -40);
        for (Rotation r : Rotation.values()) {
            for (Mirror m : Mirror.values()) {
                List<BlockPos> cells = PressureSphere.cells(ctrl);
                for (int i = 0; i < PressureSphere.CELLS; i++) {
                    // the structure about the controller: mirrored, then turned (as a template places it)
                    BlockPos o = cells.get(i).subtract(ctrl);
                    int x = m == Mirror.FRONT_BACK ? -o.getX() : o.getX(), z = m == Mirror.LEFT_RIGHT ? -o.getZ() : o.getZ();
                    BlockPos moved = ctrl.offset(new BlockPos(x, o.getY(), z).rotate(r));
                    int slice = PressureSphere.moved(PressureSphere.moved(i, Rotation.NONE, m), r, Mirror.NONE);
                    if (!PressureSphere.controllerPos(moved, slice).equals(ctrl)) {
                        h.fail("slice " + i + " " + r + " " + m + " points at " + PressureSphere.controllerPos(moved, slice));
                        return;
                    }
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 60)
    public void a_rotor_broken_by_damage_through_a_filler_drops_by_the_roll(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos ctrl = h.absolutePos(new BlockPos(4, 2, 4));
        if (!LiftRotorBlock.place(level, ctrl, Direction.UP, Direction.NORTH)) {
            h.fail("a rotor fits on open ground");
            return;
        }
        BlockPos filler = LiftRotorBlock.base(ctrl, Direction.UP, Direction.NORTH).get(1);
        if (!ctrl.equals(WholeBreak.controllerOf(level, filler))) {
            h.fail("the rotor's filler is known to the drop roll (B30)");
            return;
        }
        // damage breaks the filler with a failed roll: the rotor goes, and nothing drops
        WholeBreak.note(level, filler, false);
        level.destroyBlock(filler, false);
        h.runAfterDelay(5, () -> {
            boolean gone = !level.getBlockState(ctrl).is(ModBlocks.MOBILE_LIFT_ROTOR.get());
            int items = level.getEntitiesOfClass(ItemEntity.class, new AABB(ctrl).inflate(4)).size();
            if (!gone || items != 0) {
                h.fail("broken through a filler with a failed roll, the rotor goes and drops nothing: gone " + gone + ", items " + items);
                return;
            }
            h.succeed();
        });
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_propulsor_gives_no_more_than_its_engine_allows(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10), engine = new BlockPos(4, 4, 4), prop = new BlockPos(4, 4, 3);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(engine, ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));
        h.setBlock(prop, ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        BlockPos e = h.absolutePos(engine), p = h.absolutePos(prop);
        List<Drive.Part> parts = Parts.count(level, new HashSet<>(List.of(e, p))).thrusters();
        if (!Parts.engineTiles(level, p).contains(e)) {
            h.fail("the propeller's engine is the engine behind it");
            return;
        }
        // the engine at half its health: the propeller gives half (D175)
        be.healthLost().put(be.key(e), com.mrgregles.bsp_mobile.construct.Health.maxAt(level, be, e) / 2);
        double out = com.mrgregles.bsp_mobile.construct.Health.apply(level, be, parts, 0).get(0).output();
        if (Math.abs(out - 0.5) > 1e-6) {
            h.fail("an engine at half health lets its propeller give half: " + out);
            return;
        }
        // the propeller at 60% as well: the lower counts (0.5), never the two multiplied (0.3)
        be.healthLost().put(be.key(p), com.mrgregles.bsp_mobile.construct.Health.maxAt(level, be, p) * 0.4f);
        out = com.mrgregles.bsp_mobile.construct.Health.apply(level, be, parts, 0).get(0).output();
        if (Math.abs(out - 0.5) > 1e-6) {
            h.fail("the lower of the engine's and the propeller's outputs counts: " + out);
            return;
        }
        be.healthLost().clear();
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_wide_paddlewheel_wears_its_engine_once_as_a_narrow_one_does(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var north = ModBlocks.MOBILE_PADDLEWHEEL_SMALL.get().defaultBlockState().setValue(Grown.FACING, Direction.NORTH);
        var engine = ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH);
        // a wheel three tiles wide on a one-tile engine, and one a tile wide on its own one-tile engine
        BlockPos wideEngine = h.absolutePos(new BlockPos(4, 4, 4)), narrowEngine = h.absolutePos(new BlockPos(4, 4, 14));
        level.setBlock(wideEngine, engine, 3);
        level.setBlock(narrowEngine, engine, 3);
        Set<BlockPos> wide = new HashSet<>(List.of(wideEngine)), narrow = new HashSet<>(List.of(narrowEngine));
        for (int x = 5; x <= 7; x++) {
            BlockPos t = h.absolutePos(new BlockPos(x, 4, 4));
            level.setBlock(t, north, 3);
            wide.add(t);
        }
        BlockPos lone = h.absolutePos(new BlockPos(5, 4, 14));
        level.setBlock(lone, north, 3);
        narrow.add(lone);
        List<Drive.Part> wideParts = Parts.count(level, wide).thrusters(), narrowParts = Parts.count(level, narrow).thrusters();
        if (wideParts.size() != 3 || narrowParts.size() != 1 || wideParts.stream().anyMatch(p -> p.force() <= 0)) {
            h.fail("a part a tile, every one turned: " + wideParts.size() + " " + narrowParts.size());
            return;
        }
        double[] fullWide = {1, 1, 1}, ones = {1, 1, 1};
        var w = com.mrgregles.bsp_mobile.construct.HelmService.wearing(level, wideParts, fullWide, ones);
        var n = com.mrgregles.bsp_mobile.construct.HelmService.wearing(level, narrowParts, new double[]{1}, new double[]{1});
        if (w.size() != 1 || n.size() != 1 || w.getOrDefault(wideEngine, 0.0) != 1.0 || n.getOrDefault(narrowEngine, 0.0) != 1.0) {
            h.fail("each engine wears once a second at full, however wide its wheel (B37): " + w + " " + n);
            return;
        }
        // tiles at different throttles and shares of power: the engine wears by the hardest-run of them
        w = com.mrgregles.bsp_mobile.construct.HelmService.wearing(level, wideParts, new double[]{0.3, 0.8, 0.5}, new double[]{1, 0.5, 1});
        if (w.size() != 1 || Math.abs(w.get(wideEngine) - 0.5) > 1e-9) {
            h.fail("the engine wears by the hardest-run tile (0.8 at half its power is 0.4; 0.5 at full is 0.5): " + w);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void a_built_jet_is_fed_through_any_tile_and_nothing_burns_when_fuel_is_not_required(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 4; x <= 12; x++) {
            for (int z = 9; z <= 11; z++) {
                h.setBlock(new BlockPos(x, 2, z), Blocks.OAK_PLANKS);
            }
        }
        var tile = ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().setValue(JetBlock.FACING, Direction.SOUTH);
        for (int z = 9; z <= 11; z++) {
            h.setBlock(new BlockPos(5, 3, z), tile); // a 3-long jet; only its middle tile touches the line
        }
        h.setBlock(new BlockPos(6, 3, 10), ModBlocks.MOBILE_FUEL_LINE.get());
        h.setBlock(new BlockPos(7, 3, 10), ModBlocks.MOBILE_FUEL_TANK.get());
        ((FuelTankBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(7, 3, 10)))).tank().fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
        BlockPos corePos = h.absolutePos(core);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome o = CoreService.assemble(level, corePos);
            if (!o.ok()) {
                h.fail("assembly refused: " + o.reason());
                return;
            }
            long id = o.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
                String fail = fed(level, id, be);
                ValkyrienSkiesBridge.remove(level, id, true);
                Fuel.forget(id);
                if (!fail.isEmpty()) {
                    h.fail(fail);
                    return;
                }
                h.succeed();
            }, () -> {
                ValkyrienSkiesBridge.remove(level, id, true);
                h.fail("the construct never loaded");
            });
        });
    }

    private static String fed(ServerLevel level, long id, MobileCoreBlockEntity be) {
        ConstructCache.Entry e = ConstructCache.of(level, be);
        List<Drive.Part> parts = e.parts().thrusters();
        int net = -2, jets = 0;
        for (int i = 0; i < parts.size(); i++) {
            if (parts.get(i).kind() != Drive.Kind.JET) {
                continue;
            }
            jets++;
            int n = e.fuel().partNet()[i];
            if (n < 0 || (net != -2 && n != net)) {
                return "every tile of the jet joins the tank's network through the one tile the line touches (B19): " + java.util.Arrays.toString(e.fuel().partNet());
            }
            net = n;
        }
        if (jets != 3) {
            return "three jet tiles: " + jets;
        }
        FuelTankBlockEntity tank = (FuelTankBlockEntity) level.getBlockEntity(BlockPos.of(e.fuel().tanks().get(net)[0]));
        double[] full = new double[parts.size()];
        java.util.Arrays.fill(full, 1);
        boolean was = MobileConfig.fuelRequired();
        try {
            MobileConfig.FUEL_REQUIRED.set(false);
            Fuel.burn(level, id, e, be, full);
        } finally {
            MobileConfig.FUEL_REQUIRED.set(was);
        }
        if (tank.tank().getFluidAmount() != 1000) {
            return "with fuel not required nothing burns (B20): " + tank.tank().getFluidAmount();
        }
        Fuel.burn(level, id, e, be, full);
        if (tank.tank().getFluidAmount() >= 1000 || Fuel.dry(id, 0)) {
            return "with fuel required the jet burns the tank through its middle tile: " + tank.tank().getFluidAmount();
        }
        return "";
    }
}
