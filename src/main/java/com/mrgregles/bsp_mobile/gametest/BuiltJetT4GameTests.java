package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.BuiltJetBlock;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.VectoringNozzleBlock;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashSet;
import java.util.List;

/**
 * MB-30d (D216 to D221): the Built Jet T4. Its tiles push and burn the T4's figures (the T3's push per fuel); it forms up
 * to 7 long and 4 across (8 in a row split into 7 and 1); a T3 tile beside a T4 tile never joins it; a 2-long T4 takes the Combustion
 * Chamber and then pushes; a T3 Vectoring Nozzle does not vector a T4 jet, as it does a T3; it is a quarter tougher,
 * its card says T4 with its figures and caps, and four tiles are crafted round a Small Jet T4 with iron and Magnatite.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class BuiltJetT4GameTests {
    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6 * Math.max(1, Math.abs(b));
    }

    private static Parts parts(GameTestHelper h, BlockPos... abs) {
        return Parts.count(h.getLevel(), new HashSet<>(List.of(abs)));
    }

    private static BlockState t4(Direction facing) {
        return ModBlocks.MOBILE_BUILT_JET_T4.get().defaultBlockState().setValue(JetBlock.FACING, facing);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t4_built_jet_pushes_and_burns_its_tiers_figures(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos[] line = {h.absolutePos(new BlockPos(3, 2, 3)), h.absolutePos(new BlockPos(3, 2, 4)), h.absolutePos(new BlockPos(3, 2, 5))};
        for (BlockPos p : line) {
            level.setBlock(p, t4(Direction.NORTH), 3);
        }
        Parts p = parts(h, line);
        double tile = 1000 * MobileConfig.partsBuiltJetT4Thrust(), rate = MobileConfig.fuelBuiltJetT4Rate();
        if (Grown.box(level, line[0]).size() != 3 || p.jets() != 1 || p.thrusters().size() != 3
                || p.thrusters().stream().anyMatch(x -> x.kind() != Drive.Kind.JET || !near(x.force(), tile) || x.dz() != 1 || !near(Fuel.rate(x, level), rate))) {
            h.fail("three T4 tiles are one jet, each pushing south with the T4's thrust and burning the T4's rate: " + p.thrusters());
            return;
        }
        double t3PerFuel = MobileConfig.partsBuiltJetThrust() / MobileConfig.fuelBuiltJetRate();
        if (!near(MobileConfig.partsBuiltJetT4Thrust() / rate, t3PerFuel)) {
            h.fail("a T4 tile's push per fuel is a T3 tile's");
            return;
        }
        for (BlockPos x : line) {
            level.setBlock(x, Blocks.AIR.defaultBlockState(), 3);
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t4_built_jet_grows_to_its_caps_and_never_joins_a_t3(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos[] line = new BlockPos[8];
        for (int i = 0; i < 8; i++) {
            line[i] = h.absolutePos(new BlockPos(2, 2, 2 + i));
        }
        for (int i = 0; i < 7; i++) {
            level.setBlock(line[i], t4(Direction.NORTH), 3);
        }
        if (Grown.box(level, line[0]).size() != 7 || !level.getBlockState(line[3]).getValue(Grown.FORMED)) {
            h.fail("seven T4 tiles in a row form one jet: " + Grown.box(level, line[0]).size());
            return;
        }
        level.setBlock(line[7], t4(Direction.NORTH), 3);
        int first = Grown.box(level, line[0]).size(), last = Grown.box(level, line[7]).size();
        if (Math.max(first, last) != 7 || Math.min(first, last) != 1) {
            h.fail("eight in a row is over the T4's 7-long cap: a jet of 7 and a lone tile: " + first + " " + last);
            return;
        }
        BlockPos[] across = new BlockPos[4];
        for (int i = 0; i < 4; i++) {
            across[i] = h.absolutePos(new BlockPos(8 + i, 2, 4));
            level.setBlock(across[i], t4(Direction.NORTH), 3);
        }
        if (Grown.box(level, across[0]).size() != 4 || !level.getBlockState(across[1]).getValue(Grown.FORMED)) {
            h.fail("four T4 tiles side by side form one jet 4 across");
            return;
        }
        // a T3 tile behind a T4 tile, the same way: two jets of one tile, neither pushing
        BlockPos a = h.absolutePos(new BlockPos(16, 2, 4)), b = h.absolutePos(new BlockPos(16, 2, 5));
        level.setBlock(a, t4(Direction.NORTH), 3);
        level.setBlock(b, ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH), 3);
        if (Grown.box(level, a).size() != 1 || Grown.box(level, b).size() != 1 || parts(h, a, b).thrusters().stream().anyMatch(x -> x.force() != 0)) {
            h.fail("a T3 tile never joins a T4 tile: two lone tiles, pushing nothing");
            return;
        }
        for (BlockPos p : line) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        for (BlockPos p : across) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(a, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_short_t4_takes_the_chamber_and_a_t3_nozzle_does_not_vector_it(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos a = h.absolutePos(new BlockPos(4, 2, 3)), b = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlock(a, t4(Direction.NORTH), 3);
        level.setBlock(b, t4(Direction.NORTH), 3);
        if (parts(h, a, b).thrusters().stream().anyMatch(x -> x.force() != 0)) {
            h.fail("a 2-long T4 without a chamber pushes nothing");
            return;
        }
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MOBILE_COMBUSTION_CHAMBER.get()));
        player.getItemInHand(InteractionHand.MAIN_HAND).useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(a), Direction.UP, a, false)));
        double tile = 1000 * MobileConfig.partsBuiltJetT4Thrust();
        if (!level.getBlockState(a).getValue(BuiltJetBlock.CHAMBER) || !player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()
                || parts(h, a, b).thrusters().stream().anyMatch(x -> !near(x.force(), tile))) {
            h.fail("the Combustion Chamber fits the 2-long T4, which then pushes with the T4's thrust");
            return;
        }
        // a T3 nozzle on the exhaust of a 3-long T4 jet, and of a 3-long T3 jet
        BlockState nozzle = ModBlocks.MOBILE_VECTORING_NOZZLE.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH);
        BlockPos[] four = {h.absolutePos(new BlockPos(8, 2, 4)), h.absolutePos(new BlockPos(8, 2, 5)), h.absolutePos(new BlockPos(8, 2, 6))};
        BlockPos[] three = {h.absolutePos(new BlockPos(12, 2, 4)), h.absolutePos(new BlockPos(12, 2, 5)), h.absolutePos(new BlockPos(12, 2, 6))};
        for (int i = 0; i < 3; i++) {
            level.setBlock(four[i], t4(Direction.NORTH), 3);
            level.setBlock(three[i], ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH), 3);
        }
        level.setBlock(four[0].north(), nozzle, 3);
        level.setBlock(three[0].north(), nozzle, 3);
        if (VectoringNozzleBlock.vectored(level, four[1], level.getBlockState(four[1])) || !VectoringNozzleBlock.vectored(level, three[1], level.getBlockState(three[1]))) {
            h.fail("a T3 nozzle vectors a T3 jet but not a T4 jet");
            return;
        }
        for (BlockPos p : new BlockPos[]{a, b, four[0], four[1], four[2], three[0], three[1], three[2], four[0].north(), three[0].north()}) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t4_built_jet_is_tougher_its_card_says_t4_and_four_are_crafted(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        float t3 = ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().getDestroySpeed(level, at);
        float t4 = ModBlocks.MOBILE_BUILT_JET_T4.get().defaultBlockState().getDestroySpeed(level, at);
        if (Math.abs(t4 - t3 * 1.25F) > 1e-4) {
            h.fail("a quarter harder than the T3: " + t3 + " " + t4);
            return;
        }
        PartCards.Card c3 = PartCards.of(ModBlocks.MOBILE_BUILT_JET_ITEM.get()), c4 = PartCards.of(ModBlocks.MOBILE_BUILT_JET_T4_ITEM.get());
        int most = c4 == null ? 0 : c4.sizes().size();
        if (c3 == null || c3.tier() != 3 || c4 == null || c4.tier() != 4 || !near(c4.stats().get(0).value(), MobileConfig.partsBuiltJetT4Thrust())
                || !near(c4.stats().get(1).value(), MobileConfig.fuelBuiltJetT4Rate()) || most != 7 || c4.sizes().get(most - 1).tiles() != 4 * 4 * 7) {
            h.fail("the T3's card says T3; the T4's says T4, its figures a tile, and grows to 4 x 4 x 7: " + c4);
            return;
        }
        Recipe<?> r = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_jet_t4")).orElse(null);
        if (r == null) {
            h.fail("a recipe for the T4 tiles");
            return;
        }
        List<Ingredient> in = r.getIngredients();
        ItemStack out = r.getResultItem(level.registryAccess());
        Item magnatite = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "magnatite_ingot"));
        if (magnatite == null || magnatite == net.minecraft.world.item.Items.AIR) { // an unknown id gives air, not null (MB-30m)
            h.fail("BSP-Core's magnatite_ingot is registered: the recipe needs it");
            return;
        }
        boolean shape = in.size() == 9 && in.get(4).test(new ItemStack(ModBlocks.MOBILE_SMALL_JET_T4_ITEM.get()))
                && in.get(0).test(new ItemStack(Items.IRON_INGOT)) && in.get(8).test(new ItemStack(Items.IRON_INGOT))
                && ((in.get(1).test(new ItemStack(magnatite)) && in.get(3).test(new ItemStack(magnatite))));
        if (!out.is(ModBlocks.MOBILE_BUILT_JET_T4_ITEM.get()) || out.getCount() != 4 || !shape) {
            h.fail("four T4 tiles from iron and Magnatite round a Small Jet T4: " + out);
            return;
        }
        h.succeed();
    }
}
