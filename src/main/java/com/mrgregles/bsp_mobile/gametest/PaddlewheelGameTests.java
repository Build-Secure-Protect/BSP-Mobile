package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.PaddlewheelBlock;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Preflight;
import com.mrgregles.bsp_mobile.construct.Water;
import com.mrgregles.bsp_mobile.construct.Wrench;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;

/**
 * MB-20c: the Paddlewheel (DS29, D110, DR9, D142, D148). Two Small tiles side by side along the axle join into one
 * wheel turned by the engine at its end, which pushes nothing itself: a part per tile at the bottom of its disc, pushing
 * the way it faces, half thrust each with one engine tile for two; a plank in one tile's disc stops that tile and the
 * check counts the wheel once; a dye puts the whole wheel on a channel; the wrench's LOOK fits the paddle box; the water
 * under the bottom paddles is sampled for the bite; without an engine it does not turn.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class PaddlewheelGameTests {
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
    public void a_paddlewheel_is_turned_by_its_engine_and_bites_the_water(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos engine = new BlockPos(4, 4, 4), a = new BlockPos(5, 4, 4), b = new BlockPos(6, 4, 4);
        h.setBlock(engine, ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));
        var north = ModBlocks.MOBILE_PADDLEWHEEL_SMALL.get().defaultBlockState().setValue(Grown.FACING, Direction.NORTH);
        h.setBlock(a, north);
        h.setBlock(b, north);
        if (Grown.box(level, h.absolutePos(a)).size() != 2) {
            h.fail("two tiles side by side along the axle are one wheel");
            return;
        }
        Parts p = parts(h, engine, a, b);
        List<Drive.Part> push = p.thrusters();
        double half = 500 * MobileConfig.partsPaddlewheelSmallThrust();
        if (push.size() != 2 || push.stream().anyMatch(x -> x.kind() != Drive.Kind.PADDLEWHEEL || Math.abs(x.force() - half) > 1e-6 || x.dz() != -1
                || Math.abs(x.y() - (h.absolutePos(a).getY() + 0.5 - 1)) > 1e-9)) {
            h.fail("a part per tile at the bottom of its disc, pushing north at half (one engine tile for two): " + push);
            return;
        }
        if (Math.abs(Fuel.rate(push.get(0), level) - MobileConfig.fuelEngineRate() / 2) > 1e-9 || !disc(h, p).ok()) {
            h.fail("each tile burns half the one-tile engine; the discs are clear");
            return;
        }
        h.setBlock(new BlockPos(6, 3, 5), Blocks.OAK_PLANKS); // in the second tile's disc
        Parts blocked = parts(h, engine, a, b, new BlockPos(6, 3, 5));
        Preflight.Result d = disc(h, blocked);
        long stopped = blocked.thrusters().stream().filter(x -> x.force() == 0).count();
        if (stopped != 1 || d.ok() || d.a() != 1) {
            h.fail("a plank in one tile's disc stops that tile; the check counts the wheel once: " + stopped + " " + d);
            return;
        }
        h.setBlock(new BlockPos(6, 3, 5), Blocks.AIR);
        BlockPos at = h.absolutePos(a);
        Channels.dye(level, at, level.getBlockState(at), MockPlayers.serverPlayer(h, GameType.SURVIVAL), new ItemStack(Items.ORANGE_DYE));
        if (parts(h, engine, a, b).thrusters().stream().anyMatch(x -> x.channel() != DyeColor.ORANGE.getId())) {
            h.fail("a dye on one tile puts the whole wheel on orange");
            return;
        }
        Wrench.View v = Wrench.view(level, at);
        PaddlewheelBlock.setBoxed(level, Grown.box(level, at), true);
        if (v == null || !"look.bsp_mobile.open_wheel".equals(v.look()) || !h.getBlockState(b).getValue(PaddlewheelBlock.BOXED)
                || !"look.bsp_mobile.boxed".equals(Wrench.view(level, at).look())) {
            h.fail("the wrench shows the open wheel and the paddle box fits the whole wheel");
            return;
        }
        h.setBlock(new BlockPos(5, 3, 4), Blocks.WATER); // under the first tile's hub, at its bottom paddles
        float[] water = Water.sample(level, parts(h, engine, a, b).thrusters());
        if (water.length != 2 || Float.isNaN(water[0]) && Float.isNaN(water[1])) {
            h.fail("the water at the bottom paddles is sampled for the bite");
            return;
        }
        if (!disc(h, parts(h, engine, a, b)).ok()) {
            h.fail("water in the disc does not block it");
            return;
        }
        h.setBlock(engine, Blocks.AIR);
        Parts alone = parts(h, a, b);
        Preflight.Result none = disc(h, alone);
        if (alone.thrusters().stream().anyMatch(x -> x.force() != 0) || none.ok() || none.b() != 1) {
            h.fail("no engine: it does not turn and the check counts the wheel once: " + none);
            return;
        }
        h.succeed();
    }

    /**
     * MB-22c (audit C7): paddlewheels set one behind another (the same facing, in a line front to back) are separate
     * wheels and keep their facing; a wheel only grows along its axle and is never turned to make a box fit.
     */
    @GameTest(template = SetupGameTests.EMPTY)
    public void paddlewheels_in_a_row_front_to_back_keep_their_facing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos[] row = {h.absolutePos(new BlockPos(18, 4, 14)), h.absolutePos(new BlockPos(18, 4, 15)), h.absolutePos(new BlockPos(18, 4, 16))};
        for (BlockPos p : row) {
            level.setBlock(p, ModBlocks.MOBILE_PADDLEWHEEL_SMALL.get().defaultBlockState().setValue(Grown.FACING, Direction.NORTH), 3);
        }
        for (BlockPos p : row) {
            if (level.getBlockState(p).getValue(Grown.FACING) != Direction.NORTH || Grown.box(level, p).size() != 1) {
                h.fail("each wheel stays facing north and alone: " + level.getBlockState(p) + " box " + Grown.box(level, p).size());
                return;
            }
        }
        h.succeed();
    }
}
