package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.LiftFanBlock;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * MB-30f (D227 to D230): the Lift Fan T4. Its fan tiles lift with the T4's thrust and burn a Built Jet T4 tile's rate
 * (the T3's push per fuel), half as much again at 2 thick; its panel grows to 6 by 6 but not 7, and no thicker than 2;
 * a T3 tile beside a T4 tile never joins it; it is a quarter tougher, its card says T4 and grows to 6 x 6 x 2, and four
 * tiles are crafted from Magnatite and iron round a Heavy Air Propeller T2.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class LiftFanT4GameTests {
    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6 * Math.max(1, Math.abs(b));
    }

    private static BlockState down(net.minecraft.world.level.block.Block b) {
        return b.defaultBlockState().setValue(JetBlock.FACING, Direction.DOWN).setValue(JetBlock.ROLL, Direction.NORTH);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t4_lift_fan_lifts_and_burns_its_tiers_figures(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Set<BlockPos> panel = new HashSet<>();
        for (int x = 3; x <= 4; x++) {
            for (int z = 3; z <= 4; z++) {
                BlockPos p = h.absolutePos(new BlockPos(x, 5, z));
                level.setBlock(p, down(ModBlocks.MOBILE_LIFT_FAN_T4.get()), 3);
                panel.add(p);
            }
        }
        double tile = 1000 * MobileConfig.partsLiftFanT4Thrust(), rate = MobileConfig.fuelBuiltJetT4Rate();
        List<Drive.Part> push = Parts.count(level, panel).thrusters();
        if (Grown.box(level, panel.iterator().next()).size() != 4 || push.size() != 4
                || push.stream().anyMatch(x -> x.dy() != 1 || !near(x.force(), tile) || !near(Fuel.rate(x, level), rate))) {
            h.fail("a 2x2 T4 panel blowing down: four fan tiles lifting with the T4's thrust, burning a Built Jet T4 tile's rate: " + push);
            return;
        }
        if (!near(MobileConfig.partsLiftFanT4Thrust() / rate, MobileConfig.partsLiftFanThrust() / MobileConfig.fuelBuiltJetRate())) {
            h.fail("a T4 fan tile's push per fuel is a T3's");
            return;
        }
        Set<BlockPos> thick = new HashSet<>(panel);
        for (int x = 3; x <= 4; x++) {
            for (int z = 3; z <= 4; z++) {
                BlockPos p = h.absolutePos(new BlockPos(x, 4, z));
                level.setBlock(p, down(ModBlocks.MOBILE_LIFT_FAN_T4.get()), 3);
                thick.add(p);
            }
        }
        List<Drive.Part> deep = Parts.count(level, thick).thrusters();
        if (deep.size() != 4 || deep.stream().anyMatch(x -> !near(x.force(), tile * LiftFanBlock.DEEP) || !near(Fuel.rate(x, level), rate * LiftFanBlock.DEEP))) {
            h.fail("2 thick: four columns pushing and burning half as much again: " + deep);
            return;
        }
        for (BlockPos p : thick) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t4_lift_fan_grows_to_six_by_six_and_never_joins_a_t3(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Set<BlockPos> six = new HashSet<>();
        for (int x = 2; x <= 7; x++) {
            for (int z = 2; z <= 7; z++) {
                BlockPos p = h.absolutePos(new BlockPos(x, 5, z));
                level.setBlock(p, down(ModBlocks.MOBILE_LIFT_FAN_T4.get()), 3);
                six.add(p);
            }
        }
        BlockPos corner = h.absolutePos(new BlockPos(2, 5, 2));
        if (Grown.box(level, corner).size() != 36) {
            h.fail("a 6 x 6 T4 panel forms whole: " + Grown.box(level, corner).size());
            return;
        }
        // a seventh row splits off; a third layer below splits off
        Set<BlockPos> extra = new HashSet<>();
        for (int x = 2; x <= 7; x++) {
            BlockPos p = h.absolutePos(new BlockPos(x, 5, 8));
            level.setBlock(p, down(ModBlocks.MOBILE_LIFT_FAN_T4.get()), 3);
            extra.add(p);
        }
        if (Grown.box(level, corner).size() != 36) {
            h.fail("a seventh row is past the 6-wide cap: the panel stays 6 x 6: " + Grown.box(level, corner).size());
            return;
        }
        for (BlockPos p : extra) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        for (int layer = 4; layer >= 3; layer--) {
            for (int x = 2; x <= 7; x++) {
                for (int z = 2; z <= 7; z++) {
                    BlockPos p = h.absolutePos(new BlockPos(x, layer, z));
                    level.setBlock(p, down(ModBlocks.MOBILE_LIFT_FAN_T4.get()), 3);
                    extra.add(p);
                }
            }
        }
        if (Grown.box(level, corner).size() > 72) {
            h.fail("no thicker than 2 at T4: " + Grown.box(level, corner).size());
            return;
        }
        for (BlockPos p : six) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        for (BlockPos p : extra) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        // a T3 tile beside a T4 tile, blowing the same way: two lone tiles
        BlockPos a = h.absolutePos(new BlockPos(14, 5, 14)), b = h.absolutePos(new BlockPos(15, 5, 14));
        level.setBlock(a, down(ModBlocks.MOBILE_LIFT_FAN_T4.get()), 3);
        level.setBlock(b, down(ModBlocks.MOBILE_LIFT_FAN.get()), 3);
        if (Grown.box(level, a).size() != 1 || Grown.box(level, b).size() != 1) {
            h.fail("a T3 tile never joins a T4 tile");
            return;
        }
        level.setBlock(a, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t4_lift_fan_is_tougher_says_t4_and_four_are_crafted(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        float t3 = ModBlocks.MOBILE_LIFT_FAN.get().defaultBlockState().getDestroySpeed(level, at);
        float t4 = ModBlocks.MOBILE_LIFT_FAN_T4.get().defaultBlockState().getDestroySpeed(level, at);
        if (Math.abs(t4 - t3 * 1.25F) > 1e-4) {
            h.fail("a quarter harder than the T3: " + t3 + " " + t4);
            return;
        }
        PartCards.Card c3 = PartCards.of(ModBlocks.MOBILE_LIFT_FAN_ITEM.get()), c4 = PartCards.of(ModBlocks.MOBILE_LIFT_FAN_T4_ITEM.get());
        int n = c4 == null ? 0 : c4.sizes().size();
        if (c3 == null || c3.tier() != 3 || c4 == null || c4.tier() != 4 || !near(c4.stats().get(0).value(), MobileConfig.partsLiftFanT4Thrust())
                || !near(c4.stats().get(1).value(), MobileConfig.partsLiftFanT4Thrust() * LiftFanBlock.DEEP) || n != 6 || c4.sizes().get(n - 1).tiles() != 6 * 6 * 2) {
            h.fail("the T3's card says T3; the T4's says T4, its thrust a fan tile and at 2 thick, and grows to 6 x 6 x 2: " + c4);
            return;
        }
        Recipe<?> r = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_lift_fan_t4")).orElse(null);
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
        boolean shape = in.size() == 9 && in.get(4).test(new ItemStack(ModBlocks.MOBILE_AIR_PROPELLER_HEAVY_T2_ITEM.get()))
                && in.get(1).test(new ItemStack(Items.IRON_INGOT)) && in.get(3).test(new ItemStack(Items.IRON_INGOT))
                && ((in.get(0).test(new ItemStack(magnatite)) && in.get(8).test(new ItemStack(magnatite))));
        if (!out.is(ModBlocks.MOBILE_LIFT_FAN_T4_ITEM.get()) || out.getCount() != 4 || !shape) {
            h.fail("four T4 tiles from Magnatite and iron round a Heavy Air Propeller T2: " + out);
            return;
        }
        h.succeed();
    }
}
