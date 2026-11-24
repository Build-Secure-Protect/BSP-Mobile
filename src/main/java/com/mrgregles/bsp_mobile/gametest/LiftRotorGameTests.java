package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.LiftRotorBlock;
import com.mrgregles.bsp_mobile.construct.LiftRotorPartBlock;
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
 * MB-20e: the Lift Rotor (DS33, D110, DR9, D150). Set down whole, a 2×2 base whose fillers find their controller; a
 * one-tile engine touching the base turns it at a quarter (four tiles for full), lifting from the base's middle, and
 * pushes nothing itself; a block over the base (the mast) or in the 5-wide disc stops it and the check counts it, one
 * beyond the disc's round edge does not; a filler mined breaks the whole rotor.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class LiftRotorGameTests {
    private static Parts parts(GameTestHelper h, List<BlockPos> abs) {
        return Parts.count(h.getLevel(), Set.copyOf(abs));
    }

    private static Preflight.Result disc(GameTestHelper h, Parts p) {
        return Preflight.run(h.getLevel(), p, Fuel.Networks.NONE, 0, 1).stream().filter(r -> r.check() == Preflight.Check.DISC).findFirst().orElseThrow();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 40)
    public void a_lift_rotor_lifts_when_its_engine_turns_it_and_its_disc_is_clear(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos ctrl = h.absolutePos(new BlockPos(4, 2, 4));
        if (!LiftRotorBlock.place(level, ctrl, Direction.UP, Direction.NORTH)) {
            h.fail("a rotor fits on open ground");
            return;
        }
        List<BlockPos> base = LiftRotorBlock.base(ctrl, Direction.UP, Direction.NORTH);
        for (int i = 1; i < 4; i++) {
            var s = level.getBlockState(base.get(i));
            if (!s.is(ModBlocks.MOBILE_LIFT_ROTOR_PART.get()) || !LiftRotorPartBlock.controllerPos(base.get(i), s).equals(ctrl)) {
                h.fail("every filler of the 2×2 base finds its controller: slice " + i);
                return;
            }
        }
        BlockPos engine = h.absolutePos(new BlockPos(3, 2, 4));
        level.setBlock(engine, ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH), 3);
        List<BlockPos> blocks = new java.util.ArrayList<>(base);
        blocks.add(engine);
        Parts p = parts(h, blocks);
        Drive.Part rotor = p.thrusters().get(0);
        if (p.thrusters().size() != 1 || rotor.kind() != Drive.Kind.ROTOR || Math.abs(rotor.force() - 0.25 * LiftRotorBlock.thrust()) > 1e-6 || rotor.dy() != 1
                || Math.abs(rotor.x() - (ctrl.getX() + 1)) > 1e-9 || Math.abs(rotor.z() - ctrl.getZ()) > 1e-9) {
            h.fail("one part, lifting up from the base's middle at a quarter on a one-tile engine: " + p.thrusters());
            return;
        }
        if (Fuel.rate(rotor, level) != MobileConfig.fuelEngineRate() || !disc(h, p).ok() || Drive.strength(rotor, 0.5) != rotor.force() * 0.5) {
            h.fail("it burns for its engine, its disc is clear, and it thins with the air");
            return;
        }
        BlockPos mast = ctrl.above(), inDisc = ctrl.offset(2, 2, -2), beyond = ctrl.offset(3, 2, -3);
        level.setBlock(mast, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        Preflight.Result d = disc(h, parts(h, blocks));
        if (parts(h, blocks).thrusters().get(0).force() != 0 || d.ok() || d.a() != 1) {
            h.fail("a block over the base, where the mast stands, stops it and the check counts it: " + d);
            return;
        }
        level.setBlock(mast, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(inDisc, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        if (parts(h, blocks).thrusters().get(0).force() != 0) {
            h.fail("a block in the 5-wide disc stops it");
            return;
        }
        level.setBlock(inDisc, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(beyond, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        if (parts(h, blocks).thrusters().get(0).force() == 0) {
            h.fail("a block beyond the disc's round edge leaves it turning");
            return;
        }
        level.destroyBlock(base.get(3), false);
        h.succeedWhen(() -> {
            if (level.getBlockState(ctrl).is(ModBlocks.MOBILE_LIFT_ROTOR.get()) || level.getBlockState(base.get(1)).is(ModBlocks.MOBILE_LIFT_ROTOR_PART.get())) {
                throw new net.minecraft.gametest.framework.GameTestAssertException("a filler mined breaks the whole rotor");
            }
        });
    }
}
