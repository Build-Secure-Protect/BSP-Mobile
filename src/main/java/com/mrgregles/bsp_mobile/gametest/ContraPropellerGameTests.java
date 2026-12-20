package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.AirPropellerBlock;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Preflight;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;

/**
 * MB-30b (D205 to D210): the Contra-rotating Air Propeller T2. On a 3-tile engine it pulls with its full thrust, on a
 * 2-tile engine two thirds, and its engine burns 1.5 times a tile's rate a tile, so its push per fuel is the Heavy T1's;
 * a block in either of its discs (the hub's plane, or a block in front with its middle cell) stops it and the pre-flight
 * check counts it, while a block two in front does not; it is a quarter tougher than a T1, its card says T2 with a
 * 3-tile engine, and it is crafted from two Heavy T2s round a gold block.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class ContraPropellerGameTests {
    private static Parts parts(GameTestHelper h, List<BlockPos> rel) {
        Set<BlockPos> blocks = new java.util.HashSet<>();
        for (BlockPos r : rel) {
            blocks.add(h.absolutePos(r));
        }
        return Parts.count(h.getLevel(), blocks);
    }

    private static Preflight.Result disc(GameTestHelper h, Parts p) {
        return Preflight.run(h.getLevel(), p, Fuel.Networks.NONE, 0, 1).stream().filter(r -> r.check() == Preflight.Check.DISC).findFirst().orElseThrow();
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6 * Math.max(1, Math.abs(b));
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_contra_propeller_on_three_engine_tiles_pulls_its_full_thrust(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos prop = new BlockPos(8, 5, 5);
        List<BlockPos> engine = List.of(new BlockPos(8, 5, 6), new BlockPos(8, 5, 7), new BlockPos(8, 5, 8));
        BlockState eng = ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH);
        h.setBlock(engine.get(0), eng);
        h.setBlock(engine.get(1), eng);
        h.setBlock(prop, ModBlocks.MOBILE_AIR_PROPELLER_CONTRA_T2.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        double rate = MobileConfig.fuelEngineRate(), full = 1000 * MobileConfig.partsPropellerContraThrust();
        double burn = MobileConfig.partsPropellerContraThrust() / (MobileConfig.partsPropellerHeavyThrust() / 2 * 3);
        Drive.Part two = parts(h, List.of(engine.get(0), engine.get(1), prop)).thrusters().get(0);
        if (two.kind() != Drive.Kind.PROPELLER || !near(two.force(), full * 2 / 3) || two.dz() != -1 || !near(Fuel.rate(two, level), 2 * rate * burn)) {
            h.fail("on a 2-tile engine it pulls north with two thirds of its thrust, both tiles burning x" + burn + ": " + two + " " + Fuel.rate(two, level));
            return;
        }
        h.setBlock(engine.get(2), eng);
        if (Grown.box(level, h.absolutePos(engine.get(0))).size() != 3) {
            h.fail("three engine tiles in a row are one engine of three tiles");
            return;
        }
        List<BlockPos> all = List.of(engine.get(0), engine.get(1), engine.get(2), prop);
        List<Drive.Part> push = parts(h, all).thrusters();
        if (push.size() != 1 || !near(push.get(0).force(), full) || !near(Fuel.rate(push.get(0), level), 3 * rate * burn)) {
            h.fail("on a 3-tile engine it pulls with its full thrust and is the only part pushing; the tiles burn x" + burn + ": " + push);
            return;
        }
        double heavyPerFuel = 1000 * MobileConfig.partsPropellerHeavyThrust() / (2 * rate);
        if (!near(push.get(0).force() / Fuel.rate(push.get(0), level), heavyPerFuel)) {
            h.fail("its push per fuel is the Heavy T1's: " + push.get(0).force() / Fuel.rate(push.get(0), level) + " against " + heavyPerFuel);
            return;
        }
        for (BlockPos p : all) {
            h.setBlock(p, Blocks.AIR);
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_block_in_either_of_its_discs_stops_it(GameTestHelper h) {
        BlockPos prop = new BlockPos(8, 5, 5);
        List<BlockPos> engine = List.of(new BlockPos(8, 5, 6), new BlockPos(8, 5, 7), new BlockPos(8, 5, 8));
        BlockState eng = ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH);
        for (BlockPos e : engine) {
            h.setBlock(e, eng);
        }
        h.setBlock(prop, ModBlocks.MOBILE_AIR_PROPELLER_CONTRA_T2.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        List<BlockPos> base = List.of(engine.get(0), engine.get(1), engine.get(2), prop);
        if (parts(h, base).thrusters().get(0).force() <= 0 || !disc(h, parts(h, base)).ok()) {
            h.fail("clear discs: it pulls and the check passes");
            return;
        }
        // in the hub's plane two above, in front of the hub, two above that, and two in front (outside both discs)
        BlockPos[] blocking = {prop.above(2), prop.north(), prop.north().above(2), prop.north().east(2)};
        for (BlockPos b : blocking) {
            h.setBlock(b, Blocks.OAK_PLANKS);
            List<BlockPos> with = new java.util.ArrayList<>(base);
            with.add(b);
            Parts p = parts(h, with);
            Preflight.Result d = disc(h, p);
            if (p.thrusters().get(0).force() != 0 || d.ok() || d.a() != 1) {
                h.fail("a plank at " + b + " is in a disc: it does not turn and the check counts it: " + p.thrusters() + " " + d);
                return;
            }
            h.setBlock(b, Blocks.AIR);
        }
        BlockPos clear = prop.north(2);
        h.setBlock(clear, Blocks.OAK_PLANKS);
        List<BlockPos> with = new java.util.ArrayList<>(base);
        with.add(clear);
        if (parts(h, with).thrusters().get(0).force() <= 0) {
            h.fail("a plank two in front of the hub is outside both discs");
            return;
        }
        h.setBlock(clear, Blocks.AIR);
        for (BlockPos p : base) {
            h.setBlock(p, Blocks.AIR);
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_contra_propeller_is_t2_and_crafted_from_two_heavy_t2s(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        float t1 = ModBlocks.MOBILE_AIR_PROPELLER_HEAVY.get().defaultBlockState().getDestroySpeed(level, at);
        float contra = ModBlocks.MOBILE_AIR_PROPELLER_CONTRA_T2.get().defaultBlockState().getDestroySpeed(level, at);
        if (Math.abs(contra - t1 * 1.25F) > 1e-4) {
            h.fail("a quarter harder than a T1: " + t1 + " " + contra);
            return;
        }
        PartCards.Card card = PartCards.of(ModBlocks.MOBILE_AIR_PROPELLER_CONTRA_T2_ITEM.get());
        if (card == null || card.tier() != 2 || !near(card.stats().get(0).value(), MobileConfig.partsPropellerContraThrust())
                || card.stats().get(1).value() != 5 || card.stats().get(2).value() != 3) {
            h.fail("its card: T2, its thrust, a disc 5 across, a 3-tile engine: " + card);
            return;
        }
        Recipe<?> r = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_air_propeller_contra_t2")).orElse(null);
        if (r == null) {
            h.fail("a recipe for it");
            return;
        }
        List<Ingredient> in = r.getIngredients();
        ItemStack heavy = new ItemStack(ModBlocks.MOBILE_AIR_PROPELLER_HEAVY_T2_ITEM.get());
        ItemStack out = r.getResultItem(level.registryAccess());
        boolean shape = in.size() == 9 && in.get(1).test(heavy) && in.get(7).test(heavy) && in.get(4).test(new ItemStack(Items.GOLD_BLOCK))
                && in.get(3).test(new ItemStack(Items.IRON_INGOT)) && in.get(5).test(new ItemStack(Items.IRON_INGOT))
                && in.get(0).test(new ItemStack(Items.COPPER_INGOT)) && in.get(8).test(new ItemStack(Items.COPPER_INGOT));
        if (!out.is(ModBlocks.MOBILE_AIR_PROPELLER_CONTRA_T2_ITEM.get()) || out.getCount() != 1 || !shape) {
            h.fail("one, from two Heavy T2s above and below a gold block, iron either side, copper in the corners: " + out);
            return;
        }
        h.succeed();
    }
}
