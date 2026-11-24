package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.BuildOverlay;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-19f: the build overlay (C2, DS47, D136 to D138). The centre of lift at the balloons, of buoyancy at the pontoons;
 * a vector per engine, at full force while parked with no net arrow, by throttle while live with the net thrust;
 * unbalanced when mass and lift part by 1.5 blocks across; the overlay switched on, off, and over to another construct.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class BuildOverlayGameTests {
    private static boolean near(Vec3 a, Vec3 b) {
        return a.distanceTo(b) < 1e-6;
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_build_overlay_finds_the_centres_and_pushes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 2; x <= 9; x++) {
            for (int z = 2; z <= 6; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.OAK_PLANKS);
            }
        }
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(4, 2, 2), ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.NORTH));
        h.setBlock(new BlockPos(6, 2, 2), ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));
        h.setBlock(new BlockPos(5, 2, 4), ModBlocks.MOBILE_BALLOON.get());
        h.setBlock(new BlockPos(8, 2, 2), ModBlocks.MOBILE_FLOATER.get());
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        Vec3 balloon = Vec3.atCenterOf(h.absolutePos(new BlockPos(5, 2, 4)));
        Vec3 pontoon = Vec3.atCenterOf(h.absolutePos(new BlockPos(8, 2, 2)));
        Vec3 coreAt = Vec3.atCenterOf(h.absolutePos(core));

        BuildOverlay.Data parked = BuildOverlay.compute(parts, coreAt, false, new double[0], 1);
        if (!near(parked.lift(), balloon) || !near(parked.buoyancy(), pontoon) || !near(parked.mass(), coreAt)) {
            h.fail("lift at the balloon, buoyancy at the pontoon, mass as given: " + parked);
            return;
        }
        if (parked.vectors().size() != 2 || parked.vectors().stream().anyMatch(v -> v.share() != 1) || parked.net() != null) {
            h.fail("parked: one vector per engine at full force, no net arrow: " + parked);
            return;
        }
        if (!parked.unbalanced() || Math.abs(parked.apart() - Math.hypot(3, 2)) > 1e-6) {
            h.fail("lift 3 and 2 blocks off the mass across: unbalanced, " + parked.apart());
            return;
        }
        double[] half = new double[parts.thrusters().size()];
        java.util.Arrays.fill(half, 0.5);
        BuildOverlay.Data live = BuildOverlay.compute(parts, new Vec3(balloon.x, coreAt.y, balloon.z), true, half, 1);
        if (live.vectors().stream().anyMatch(v -> Math.abs(v.share() - 0.5) > 1e-9) || live.net() == null || live.net().length() > 1e-9) {
            h.fail("live at half: vectors at half, the two opposed engines' net thrust nothing: " + live);
            return;
        }
        if (live.unbalanced() || live.apart() != 0) {
            h.fail("mass under the lift: balanced");
            return;
        }

        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        boolean on = BuildOverlay.toggle(player, 7);
        boolean off = !BuildOverlay.toggle(player, 7);
        BuildOverlay.toggle(player, 8);
        BuildOverlay.toggle(player, 9);
        long now = BuildOverlay.watching(player).orElse(-1L);
        BuildOverlay.toggle(player, 9);
        if (!on || !off || now != 9 || BuildOverlay.watching(player).isPresent()) {
            h.fail("on, off again, and over to another construct: " + on + " " + off + " " + now);
            return;
        }
        h.succeed();
    }
}
