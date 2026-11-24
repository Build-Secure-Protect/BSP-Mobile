package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.AirPropellerBlock;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Preflight;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;

/**
 * MB-20b: the Air Propeller (DS28, D110, DR9, D142). Mounted on an engine it pulls the way it faces with its full
 * thrust and burns for the engine, which pushes nothing itself; a block in its disc, or no engine, and it does not turn,
 * and the pre-flight check names it; a Heavy on a one-tile engine gives half; it joins the fuel network through its
 * engine.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class AirPropellerGameTests {
    private static Parts parts(GameTestHelper h, BlockPos... rel) {
        Set<BlockPos> blocks = new java.util.HashSet<>();
        for (BlockPos r : rel) {
            blocks.add(h.absolutePos(r));
        }
        return Parts.count(h.getLevel(), blocks);
    }

    private static Preflight.Result disc(GameTestHelper h, Parts p) {
        return Preflight.run(h.getLevel(), p, Fuel.Networks.NONE, 0, 1).stream().filter(r -> r.check() == Preflight.Check.DISC).findFirst().orElseThrow();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_propeller_is_turned_by_its_engine_and_needs_a_clear_disc(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos engine = new BlockPos(4, 4, 4), prop = new BlockPos(4, 4, 3), tank = new BlockPos(4, 4, 5);
        h.setBlock(engine, ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));
        h.setBlock(prop, ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        Parts p = parts(h, engine, prop);
        List<Drive.Part> push = p.thrusters();
        double light = 1000 * MobileConfig.partsPropellerLightThrust();
        if (push.size() != 1 || push.get(0).kind() != Drive.Kind.PROPELLER || push.get(0).force() != light || push.get(0).dz() != -1) {
            h.fail("one part: the propeller at full thrust pulling north; the engine turning it pushes nothing: " + push);
            return;
        }
        if (Fuel.rate(push.get(0), level) != MobileConfig.fuelEngineRate() || !disc(h, p).ok()) {
            h.fail("it burns for its one-tile engine; its disc is clear");
            return;
        }
        h.setBlock(new BlockPos(3, 4, 3), Blocks.OAK_PLANKS); // in the disc
        Parts blocked = parts(h, engine, prop, new BlockPos(3, 4, 3));
        Preflight.Result d = disc(h, blocked);
        if (blocked.thrusters().get(0).force() != 0 || d.ok() || d.a() != 1) {
            h.fail("a plank in the disc: it does not turn and the check names it: " + blocked.thrusters() + " " + d);
            return;
        }
        h.setBlock(new BlockPos(3, 4, 3), Blocks.AIR);
        h.setBlock(new BlockPos(3, 6, 3), Blocks.OAK_PLANKS); // two above the hub: outside a Light's disc
        if (parts(h, engine, prop).thrusters().get(0).force() != light) {
            h.fail("a block outside the disc does not stop it");
            return;
        }
        h.setBlock(prop, ModBlocks.MOBILE_AIR_PROPELLER_HEAVY.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        Parts heavy = parts(h, engine, prop);
        if (heavy.thrusters().get(0).force() != 0) {
            h.fail("the Heavy's wider disc reaches the plank two above: it does not turn");
            return;
        }
        h.setBlock(new BlockPos(3, 6, 3), Blocks.AIR);
        heavy = parts(h, engine, prop);
        if (Math.abs(heavy.thrusters().get(0).force() - 500 * MobileConfig.partsPropellerHeavyThrust()) > 1e-6) {
            h.fail("a Heavy on a one-tile engine gives half its thrust: " + heavy.thrusters());
            return;
        }
        h.setBlock(tank, ModBlocks.MOBILE_FUEL_TANK.get());
        Parts fed = parts(h, engine, prop, tank);
        java.util.Set<BlockPos> all = java.util.Set.of(h.absolutePos(engine), h.absolutePos(prop), h.absolutePos(tank));
        Fuel.Networks nets = Fuel.networks(level, all, fed.thrusters());
        int net = nets.partNet().length > 0 ? nets.partNet()[0] : -1;
        if (net < 0 || nets.tanks().get(net).length != 1) {
            h.fail("a tank on its engine feeds the propeller");
            return;
        }
        h.setBlock(engine, Blocks.AIR);
        Parts alone = parts(h, prop);
        Preflight.Result none = disc(h, alone);
        if (alone.thrusters().get(0).force() != 0 || none.ok() || none.b() != 1) {
            h.fail("no engine: it does not turn and the check says so: " + none);
            return;
        }
        h.succeed();
    }

    /**
     * MB-22c (D162, D163, audit B6, B7, C4). One engine with a Light propeller behind-mounted on two faces turns only
     * one of them (the lower position): the other pushes nothing, burns nothing and the pre-flight check counts it
     * unturned. A propeller turned by an engine beside its hub (in a 3-wide disc's ring) is not blocked by that engine.
     */
    @GameTest(template = SetupGameTests.EMPTY)
    public void an_engine_turns_one_propeller_and_does_not_block_its_disc(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        double light = 1000 * MobileConfig.partsPropellerLightThrust();
        BlockPos engine = new BlockPos(6, 4, 6), north = engine.north(), east = engine.east();
        h.setBlock(engine, ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.UP));
        h.setBlock(north, ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        h.setBlock(east, ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.EAST));
        Parts two = parts(h, engine, north, east);
        List<Drive.Part> push = two.thrusters();
        long turned = push.stream().filter(p -> p.force() == light).count(), idle = push.stream().filter(p -> p.force() == 0).count();
        BlockPos lower = h.absolutePos(north).asLong() < h.absolutePos(east).asLong() ? h.absolutePos(north) : h.absolutePos(east);
        Drive.Part first = push.stream().filter(p -> p.block() == lower.asLong()).findFirst().orElse(null);
        if (push.size() != 2 || turned != 1 || idle != 1 || first == null || first.force() != light) {
            h.fail("one engine turns one propeller, the one at the lower position; the other pushes nothing: " + push);
            return;
        }
        Drive.Part other = push.stream().filter(p -> p.force() == 0).findFirst().orElseThrow();
        Preflight.Result d = disc(h, two);
        if (Fuel.rate(other, level) != 0 || d.ok() || d.b() != 1 || d.a() != 0) {
            h.fail("the propeller left without an engine burns nothing and the check counts it unturned: " + d);
            return;
        }
        // a propeller turned from the side: the engine sits in its 3-wide disc's ring
        BlockPos hub = new BlockPos(14, 4, 14), side = hub.east();
        h.setBlock(hub, ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        h.setBlock(side, ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.UP));
        Parts sideways = parts(h, hub, side);
        if (sideways.thrusters().size() != 1 || sideways.thrusters().get(0).force() != light || !disc(h, sideways).ok()) {
            h.fail("the engine turning it from the side does not block its disc: " + sideways.thrusters() + " " + disc(h, sideways));
            return;
        }
        h.succeed();
    }
}
