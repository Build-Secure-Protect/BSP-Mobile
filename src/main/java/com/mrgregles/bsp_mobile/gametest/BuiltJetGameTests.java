package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.BuiltJetBlock;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * MB-20h: the Built Jet (DS23, DR4, D152). Three tiles in a line facing north (exhaust north) are one jet: turbine at the
 * exhaust, combustion, intake at the back; each tile pushes south at the config's thrust and burns its share; it counts
 * as one jet. Cut to 2 long it pushes nothing until a Combustion Chamber is fitted; a 3-long jet refuses one; broken,
 * the jet gives its chamber back once and the tile left holds none. Four long: intake, combustion, turbine, nozzle.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class BuiltJetGameTests {
    private static Parts parts(GameTestHelper h, BlockPos... abs) {
        return Parts.count(h.getLevel(), new HashSet<>(List.of(abs)));
    }

    private static BuiltJetBlock.Stage stage(GameTestHelper h, BlockPos abs) {
        return h.getLevel().getBlockState(abs).getValue(BuiltJetBlock.STAGE);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_built_jet_grows_its_stages_and_takes_a_chamber_when_short(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var north = ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH);
        BlockPos a = h.absolutePos(new BlockPos(4, 2, 3)), b = h.absolutePos(new BlockPos(4, 2, 4)), c = h.absolutePos(new BlockPos(4, 2, 5));
        level.setBlock(a, north, 3);
        level.setBlock(b, north, 3);
        level.setBlock(c, north, 3);
        if (Grown.box(level, a).size() != 3 || stage(h, a) != BuiltJetBlock.Stage.TURBINE || stage(h, b) != BuiltJetBlock.Stage.COMBUSTION || stage(h, c) != BuiltJetBlock.Stage.INTAKE) {
            h.fail("three tiles are one jet: turbine at the exhaust, combustion, intake at the back: " + stage(h, a) + " " + stage(h, b) + " " + stage(h, c));
            return;
        }
        Parts p = parts(h, a, b, c);
        double tile = BuiltJetBlock.thrust();
        if (p.jets() != 1 || p.thrusters().size() != 3 || p.thrusters().stream().anyMatch(x -> x.kind() != Drive.Kind.JET || x.force() != tile || x.dz() != 1)
                || Fuel.rate(p.thrusters().get(0), level) != MobileConfig.fuelBuiltJetRate()) {
            h.fail("one jet, three tiles pushing south at the config's thrust, each burning its share: " + p.thrusters());
            return;
        }
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MOBILE_COMBUSTION_CHAMBER.get(), 2));
        UseOnContext onLong = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(b), Direction.UP, b, false));
        player.getItemInHand(InteractionHand.MAIN_HAND).useOn(onLong);
        if (level.getBlockState(b).getValue(BuiltJetBlock.CHAMBER) || player.getItemInHand(InteractionHand.MAIN_HAND).getCount() != 2) {
            h.fail("a 3-long jet refuses a chamber and keeps the item");
            return;
        }
        level.setBlock(c, Blocks.AIR.defaultBlockState(), 3);
        if (stage(h, b) != BuiltJetBlock.Stage.INTAKE || stage(h, a) != BuiltJetBlock.Stage.TURBINE || parts(h, a, b).thrusters().stream().anyMatch(x -> x.force() != 0)) {
            h.fail("2 long: an intake and a turbine, pushing nothing without a chamber");
            return;
        }
        UseOnContext onShort = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(a), Direction.UP, a, false));
        player.getItemInHand(InteractionHand.MAIN_HAND).useOn(onShort);
        if (!level.getBlockState(a).getValue(BuiltJetBlock.CHAMBER) || !level.getBlockState(b).getValue(BuiltJetBlock.CHAMBER)
                || player.getItemInHand(InteractionHand.MAIN_HAND).getCount() != 1 || parts(h, a, b).thrusters().stream().anyMatch(x -> x.force() != tile)) {
            h.fail("the chamber fitted to the 2-long jet: both tiles hold it, the item is used, and it pushes");
            return;
        }
        level.destroyBlock(b, true);
        AABB around = new AABB(b).inflate(2);
        long chambers = level.getEntitiesOfClass(ItemEntity.class, around).stream().filter(e -> e.getItem().is(ModBlocks.MOBILE_COMBUSTION_CHAMBER.get()))
                .mapToInt(e -> e.getItem().getCount()).sum();
        if (chambers != 1 || level.getBlockState(a).getValue(BuiltJetBlock.CHAMBER)) {
            h.fail("broken, the jet gives its chamber back once and the tile left holds none: " + chambers);
            return;
        }
        level.getEntitiesOfClass(ItemEntity.class, around).forEach(e -> e.discard());
        BlockPos[] four = {h.absolutePos(new BlockPos(7, 2, 3)), h.absolutePos(new BlockPos(7, 2, 4)), h.absolutePos(new BlockPos(7, 2, 5)), h.absolutePos(new BlockPos(7, 2, 6))};
        for (BlockPos x : four) {
            level.setBlock(x, north, 3);
        }
        if (stage(h, four[0]) != BuiltJetBlock.Stage.NOZZLE || stage(h, four[1]) != BuiltJetBlock.Stage.TURBINE || stage(h, four[2]) != BuiltJetBlock.Stage.COMBUSTION
                || stage(h, four[3]) != BuiltJetBlock.Stage.INTAKE) {
            h.fail("four long: nozzle, turbine, combustion, intake from the exhaust");
            return;
        }
        h.succeed();
    }

    /**
     * MB-22a (audit A1): the chamber leaves with its tile however the tile goes. A chambered 2-long jet grown to 5 long
     * holds it on every tile; its middle broken with no drops (a hand break, creative, damage's lost roll) leaves two
     * 2-long halves holding none, and no chamber comes back, so one chamber can never become two.
     */
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_chamber_leaves_with_its_tile_however_it_breaks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var north = ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH);
        BlockPos[] line = new BlockPos[5];
        for (int i = 0; i < 5; i++) {
            line[i] = h.absolutePos(new BlockPos(12, 2, 3 + i));
        }
        level.setBlock(line[0], north, 3);
        level.setBlock(line[1], north, 3);
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MOBILE_COMBUSTION_CHAMBER.get()));
        player.getItemInHand(InteractionHand.MAIN_HAND).useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(line[0]), Direction.UP, line[0], false)));
        for (int i = 2; i < 5; i++) {
            level.setBlock(line[i], north, 3);
        }
        for (BlockPos p : line) {
            if (!level.getBlockState(p).getValue(BuiltJetBlock.CHAMBER)) {
                h.fail("the chamber fitted to the 2-long jet goes with it as it grows to 5 long");
                return;
            }
        }
        level.destroyBlock(line[2], false);
        if (Grown.box(level, line[0]).size() != 2 || Grown.box(level, line[4]).size() != 2) {
            h.fail("the middle gone, two 2-long jets are left");
            return;
        }
        for (BlockPos p : List.of(line[0], line[1], line[3], line[4])) {
            if (level.getBlockState(p).getValue(BuiltJetBlock.CHAMBER)) {
                h.fail("a break that drops nothing takes the chamber with it: no half holds one");
                return;
            }
        }
        AABB around = new AABB(line[2]).inflate(4);
        if (level.getEntitiesOfClass(ItemEntity.class, around).stream().anyMatch(e -> e.getItem().is(ModBlocks.MOBILE_COMBUSTION_CHAMBER.get()))) {
            h.fail("no chamber comes back from a break that drops nothing");
            return;
        }
        for (BlockPos p : List.of(line[0], line[1], line[3], line[4])) {
            level.destroyBlock(p, true);
        }
        long chambers = level.getEntitiesOfClass(ItemEntity.class, around).stream().filter(e -> e.getItem().is(ModBlocks.MOBILE_COMBUSTION_CHAMBER.get()))
                .mapToInt(e -> e.getItem().getCount()).sum();
        level.getEntitiesOfClass(ItemEntity.class, around).forEach(e -> e.discard());
        if (chambers != 0) {
            h.fail("the halves, mined, give no chamber back: " + chambers);
            return;
        }
        h.succeed();
    }

    /** MB-22c (audit B7): a Built Jet too short to work pushes nothing and burns nothing. */
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_jet_that_pushes_nothing_burns_nothing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos lone = h.absolutePos(new BlockPos(18, 2, 18));
        level.setBlock(lone, ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH), 3);
        Parts p = parts(h, lone);
        if (p.thrusters().size() != 1 || p.thrusters().get(0).force() != 0 || Fuel.rate(p.thrusters().get(0), level) != 0) {
            h.fail("a lone tile pushes nothing and burns nothing: " + p.thrusters());
            return;
        }
        h.succeed();
    }
}
