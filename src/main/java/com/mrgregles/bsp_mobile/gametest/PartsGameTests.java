package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.Inputs;
import com.mrgregles.bsp_mobile.construct.ConstructRules;
import com.mrgregles.bsp_mobile.construct.CoreService;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.HelmService;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** MB-7 and MB-15a: the parts counted aboard and listed where they push, the helm's command from them, and the parts' recipes. */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class PartsGameTests {
    private static final BlockPos CORE = new BlockPos(10, 2, 10);

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_parts_aboard_are_counted_and_add_up(GameTestHelper h) {
        h.setBlock(CORE, ModBlocks.MOBILE_CORE.get());
        h.setBlock(CORE.east(), ModBlocks.MOBILE_ENGINE.get());
        h.setBlock(CORE.east(2), ModBlocks.MOBILE_ENGINE.get());
        h.setBlock(CORE.west(), ModBlocks.MOBILE_FLOATER.get());
        h.setBlock(CORE.north(), ModBlocks.MOBILE_BALLOON.get());
        h.setBlock(CORE.north(2), ModBlocks.MOBILE_BALLOON.get());
        h.setBlock(CORE.south(), ModBlocks.MOBILE_WING.get());
        h.setBlock(CORE.above(), ModBlocks.MOBILE_JET_ENGINE.get());
        Gather.Result g = Gather.gather(h.getLevel(), h.absolutePos(CORE), 200);
        CoreService.Aboard aboard = CoreService.aboard(h.getLevel(), g);
        Parts p = aboard.parts();
        if (p.engines() != 2 || p.floaters() != 1 || p.balloons() != 2 || p.wings() != 1 || p.jets() != 1 || p.wingPositions().size() != 1
                || !p.wingPositions().get(0).equals(h.absolutePos(CORE.south()))) {
            h.fail("the parts must be counted from the gather: " + p);
            return;
        }
        // every part that pushes is listed where it stands: two engines, two balloons, one jet (MB-15a)
        double buoy = MobileConfig.driveBuoyancy();
        if (p.thrusters().size() != 6 || p.buoyancy() != buoy || !p.hasLift()) {
            h.fail("five parts push and the floater floats, the balloons lift: " + p.thrusters());
            return;
        }
        double balloons = 2 * 1000 * MobileConfig.partsBalloonLift();
        if (Math.abs(p.lift(1) - balloons) > 1e-6) {
            h.fail("the lift aboard at sea level is the balloons' (the jet and engines placed by hand face north): " + p.lift(1));
            return;
        }
        Drive.Command cmd = HelmService.command(new Inputs(1, 0, 1, false), Direction.NORTH, p, ConstructRules.of(1), false, 70, 100, ValkyrienSkiesBridge.Air.DEFAULT);
        if (cmd.parts() != p.thrusters() || cmd.maxSpeed() != MobileConfig.totemMaxSpeed() || cmd.buoyancy() != buoy || cmd.up() != 1 || cmd.y() != 70
                || cmd.ceilingY() != 100 || cmd.gravity() != 10 || Math.abs(cmd.airDensity() - Drive.airDensity(70, 62, 2000)) > 1e-12) {
            h.fail("the helm's command must carry the parts, the world's gravity and air, and the totem's cap: " + cmd);
            return;
        }
        Drive.Command closed = HelmService.command(new Inputs(1, 0, 0, false), Direction.NORTH, Parts.NONE, ConstructRules.FREE, true, 70, Integer.MAX_VALUE, ValkyrienSkiesBridge.Air.DEFAULT);
        if (closed.forward() != 0 || !closed.parts().isEmpty()) {
            h.fail("without parts nothing pushes, and a closed region clamps forward: " + closed);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_parts_have_their_recipes(GameTestHelper h) {
        Map<String, Integer> expected = Map.ofEntries(Map.entry("mobile_engine", 1),
                Map.entry("mobile_pontoon_t1", 1),
                Map.entry("mobile_balloon_t1", 1),
                Map.entry("mobile_wing_t1", 2),
                Map.entry("mobile_small_jet_t3", 1),
                Map.entry("mobile_helm_t1", 1),
                Map.entry("mobile_throttle_t1", 1),
                Map.entry("mobile_channel_receiver", 1),
                Map.entry("mobile_structural_frame", 4),
                Map.entry("mobile_hull_plating", 8), Map.entry("mobile_repair_wrench", 1),
                Map.entry("mobile_fuel_tank_t1", 1), Map.entry("mobile_fuel_line_t1", 8), Map.entry("mobile_damage_control", 1), Map.entry("mobile_wheel", 1), Map.entry("mobile_track", 2),
                Map.entry("mobile_fuel_valve", 1), Map.entry("mobile_flow_gauge", 1),
                Map.entry("mobile_air_propeller_light_t1", 1), Map.entry("mobile_air_propeller_heavy_t1", 1),
                Map.entry("mobile_paddlewheel_small", 1), Map.entry("mobile_paddlewheel_large", 1),
                Map.entry("mobile_marine_propeller", 1), Map.entry("mobile_marine_propeller_large", 1),
                Map.entry("mobile_lift_rotor", 1), Map.entry("mobile_gyro", 1), Map.entry("mobile_gyro_medium", 1), Map.entry("mobile_gyro_large", 1),
                Map.entry("mobile_control_moment_gyro", 1), Map.entry("mobile_jet_t3", 4), Map.entry("mobile_combustion_chamber", 1),
                Map.entry("mobile_vectoring_nozzle_t3", 1), Map.entry("mobile_lift_fan_t3", 4));
        for (var e : expected.entrySet()) {
            ResourceLocation id = new ResourceLocation(BSPMobile.MODID, e.getKey());
            Optional<? extends Recipe<?>> recipe = h.getLevel().getRecipeManager().byKey(id);
            if (recipe.isEmpty()) {
                h.fail("no recipe " + id);
                return;
            }
            var result = recipe.get().getResultItem(h.getLevel().registryAccess());
            if (!id.equals(ForgeRegistries.ITEMS.getKey(result.getItem())) || result.getCount() != e.getValue()) {
                h.fail(id + " must make " + e.getValue() + ", makes " + result);
                return;
            }
        }
        List<String> parts = List.of("mobile_engine", "mobile_pontoon_t1", "mobile_balloon_t1", "mobile_wing_t1", "mobile_small_jet_t3", "mobile_jet_engine", "mobile_jet_engine_medium", "mobile_jet_engine_large",
                "mobile_jet_engine_medium_part", "mobile_jet_engine_large_part");
        for (String name : parts) {
            if (!ForgeRegistries.BLOCKS.containsKey(new ResourceLocation(BSPMobile.MODID, name))) { // getValue gives air for an unknown id (MB-22g)
                h.fail("the block " + name + " is not registered");
                return;
            }
        }
        h.succeed();
    }

    /**
     * The core's own ticker sends the standing lift of a live construct with parts and no helm (D53 amended, B6), and
     * stops once a helm stands aboard (its ticker takes over). The shipyard's tickers do not run on the headless
     * server, so the tick is called by hand.
     */
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void a_live_construct_with_balloons_and_no_helm_gets_its_standing_lift_from_the_core(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.setBlock(CORE, ModBlocks.MOBILE_CORE.get());
        h.setBlock(CORE.east(), Blocks.OAK_PLANKS);
        h.setBlock(CORE.east(2), Blocks.OAK_PLANKS);
        h.setBlock(CORE.west(), Blocks.OAK_PLANKS);
        h.setBlock(CORE.north(), ModBlocks.MOBILE_BALLOON.get());
        h.setBlock(CORE.south(), ModBlocks.MOBILE_BALLOON.get());
        h.setBlock(CORE.above(), ModBlocks.MOBILE_BALLOON.get());
        BlockPos corePos = h.absolutePos(CORE);
        double expected = 3 * 1000 * MobileConfig.partsBalloonLift();
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false)
                    && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity core = CoreService.coreOf(level, id).orElseThrow();
                ValkyrienSkiesBridge.setParked(level, id, false);
                HelmService.tickCore(level, core);
                Optional<Drive.Command> cmd = ValkyrienSkiesBridge.commandOf(id);
                double lift = cmd.map(k -> k.parts().stream().filter(Drive.Part::worldUp).mapToDouble(Drive.Part::force).sum()).orElse(0.0);
                if (cmd.isEmpty() || Math.abs(lift - expected) > 1e-6 || cmd.get().up() != 0 || cmd.get().forward() != 0) {
                    ValkyrienSkiesBridge.remove(level, id, true);
                    h.fail("the core must send the standing lift of three balloons with no input: " + cmd);
                    return;
                }
                // a helm placed aboard: at the next refresh the core leaves the driving to the helm's own ticker
                level.setBlockAndUpdate(core.getBlockPos().east(2).above(), ModBlocks.MOBILE_HELM.get().defaultBlockState());
                com.mrgregles.bsp_mobile.construct.ConstructCache.of(level, core, level.getGameTime() + com.mrgregles.bsp_mobile.construct.ConstructCache.MIN_TICKS);
                for (int i = 0; i < 45; i++) {
                    HelmService.tickCore(level, core);
                }
                boolean handedOver = ValkyrienSkiesBridge.commandOf(id).isEmpty() && core.helmsAboard() == 1;
                ValkyrienSkiesBridge.remove(level, id, true);
                if (!handedOver) {
                    h.fail("with a helm aboard the core must stop sending the command: helms " + core.helmsAboard());
                    return;
                }
                h.succeed();
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the core never arrived in the shipyard, or the engine never loaded the construct");
            });
        });
    }

    /** MB-15a (D97): an engine pushes toward the side it was placed from, from its own block's middle. */
    @GameTest(template = SetupGameTests.EMPTY)
    public void an_engine_pushes_from_its_block_toward_its_grille(GameTestHelper h) {
        h.setBlock(CORE, ModBlocks.MOBILE_CORE.get());
        h.setBlock(CORE.east(), ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(com.mrgregles.bsp_mobile.construct.EngineBlock.FACING, Direction.EAST));
        h.setBlock(CORE.above(), ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(com.mrgregles.bsp_mobile.construct.EngineBlock.FACING, Direction.DOWN));
        Parts p = CoreService.aboard(h.getLevel(), Gather.gather(h.getLevel(), h.absolutePos(CORE), 200)).parts();
        BlockPos east = h.absolutePos(CORE.east());
        Drive.Part west = p.thrusters().stream().filter(t -> t.dx() == -1).findFirst().orElse(null);
        Drive.Part lifts = p.thrusters().stream().filter(t -> t.dy() == 1).findFirst().orElse(null);
        if (west == null || lifts == null || west.x() != east.getX() + 0.5 || west.z() != east.getZ() + 0.5 || !west.reversible()) {
            h.fail("an engine blowing east pushes west from its block's middle; one blowing down lifts: " + p.thrusters());
            return;
        }
        if (west.role(-1, 0) != Drive.Role.FORWARD || lifts.role(0, -1) != Drive.Role.LIFT) {
            h.fail("for a helm facing west the first leads; the second lifts");
            return;
        }
        h.succeed();
    }

    /**
     * MB-15a (D94): the cache gathers a construct once and again only after a part is added aboard, never on every
     * tick. The shipyard's tickers do not run headless, so the cache is asked by hand.
     */
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void the_cache_gathers_a_construct_again_only_when_it_changes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.setBlock(CORE, ModBlocks.MOBILE_CORE.get());
        h.setBlock(CORE.east(), Blocks.OAK_PLANKS);
        h.setBlock(CORE.west(), ModBlocks.MOBILE_ENGINE.get());
        BlockPos corePos = h.absolutePos(CORE);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false), () -> {
                MobileCoreBlockEntity core = CoreService.coreOf(level, id).orElseThrow();
                com.mrgregles.bsp_mobile.construct.ConstructCache.Entry first = com.mrgregles.bsp_mobile.construct.ConstructCache.of(level, core);
                long gathers = com.mrgregles.bsp_mobile.construct.ConstructCache.gathers();
                for (int i = 0; i < 10; i++) {
                    com.mrgregles.bsp_mobile.construct.ConstructCache.of(level, core);
                }
                if (com.mrgregles.bsp_mobile.construct.ConstructCache.gathers() != gathers || first.parts().engines() != 1) {
                    ValkyrienSkiesBridge.remove(level, id, true);
                    h.fail("asked again at once, the cache must not gather: " + (com.mrgregles.bsp_mobile.construct.ConstructCache.gathers() - gathers));
                    return;
                }
                level.setBlock(core.getBlockPos().above(), ModBlocks.MOBILE_ENGINE.get().defaultBlockState(), 3);
                long now = level.getGameTime();
                boolean marked = com.mrgregles.bsp_mobile.construct.ConstructCache.isDirty(id);
                int soon = com.mrgregles.bsp_mobile.construct.ConstructCache.of(level, core, now).parts().engines();
                int later = com.mrgregles.bsp_mobile.construct.ConstructCache.of(level, core, now + com.mrgregles.bsp_mobile.construct.ConstructCache.MIN_TICKS).parts().engines();
                ValkyrienSkiesBridge.remove(level, id, true);
                com.mrgregles.bsp_mobile.construct.ConstructCache.forget(id);
                if (!marked || soon != 1 || later != 2) {
                    h.fail("an engine placed aboard marks the construct and is counted a second later, not at once: marked " + marked + ", " + soon + " then " + later);
                    return;
                }
                h.succeed();
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the core never arrived in the shipyard");
            });
        });
    }
}
