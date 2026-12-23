package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.JetBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Set;

/**
 * MB-30c (D211 to D215, B201): the Small Jet T4. It pushes its own thrust toward its intake and burns its own rate, so
 * its push per fuel is the T3's; it carries the jets' block entity (the channel, the fan); it is a quarter tougher than
 * the T3; the T3's card says T3 and the T4's T4 with its figures; it is crafted from the T3 ringed by Magnatite.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class SmallJetT4GameTests {
    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6 * Math.max(1, Math.abs(b));
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t4_small_jet_pushes_and_burns_its_own_figures(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(6, 3, 6);
        h.setBlock(at, ModBlocks.MOBILE_JET_ENGINE.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH));
        Drive.Part t3 = Parts.count(level, Set.of(h.absolutePos(at))).thrusters().get(0);
        double t3PerFuel = t3.force() / Fuel.rate(t3, level); // read while the T3 stands there
        h.setBlock(at, ModBlocks.MOBILE_SMALL_JET_T4.get().defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH));
        if (!(level.getBlockEntity(h.absolutePos(at)) instanceof JetBlockEntity)) {
            h.fail("the T4 carries the jets' block entity (its channel and fan)");
            return;
        }
        List<Drive.Part> push = Parts.count(level, Set.of(h.absolutePos(at))).thrusters();
        double kn = 1000 * MobileConfig.partsJetT4Thrust(), rate = MobileConfig.fuelJetT4Rate();
        if (push.size() != 1 || push.get(0).kind() != Drive.Kind.JET || !near(push.get(0).force(), kn) || push.get(0).dz() != 1) {
            h.fail("facing north it pushes against its facing, as the T3, with its T4 thrust: " + push);
            return;
        }
        if (!near(Fuel.rate(push.get(0), level), rate) || !near(push.get(0).force() / rate, t3PerFuel)) {
            h.fail("it burns its T4 rate, so its push per fuel is the T3's: " + Fuel.rate(push.get(0), level));
            return;
        }
        h.setBlock(at, Blocks.AIR);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t4_small_jet_is_tougher_its_card_says_t4_and_it_is_crafted_from_the_t3(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        float t3 = ModBlocks.MOBILE_JET_ENGINE.get().defaultBlockState().getDestroySpeed(level, at);
        float t4 = ModBlocks.MOBILE_SMALL_JET_T4.get().defaultBlockState().getDestroySpeed(level, at);
        if (Math.abs(t4 - t3 * 1.25F) > 1e-4) {
            h.fail("a quarter harder than the T3: " + t3 + " " + t4);
            return;
        }
        PartCards.Card c3 = PartCards.of(ModBlocks.jetItem(com.mrgregles.bsp_mobile.construct.JetSize.SMALL));
        PartCards.Card c4 = PartCards.of(ModBlocks.MOBILE_SMALL_JET_T4_ITEM.get());
        if (c3 == null || c3.tier() != 3 || c4 == null || c4.tier() != 4 || !near(c4.stats().get(0).value(), MobileConfig.partsJetT4Thrust())
                || !near(c4.stats().get(1).value(), MobileConfig.fuelJetT4Rate())) {
            h.fail("the T3's card says T3 (B201); the T4's says T4, its thrust and its burn: " + c3 + " " + c4);
            return;
        }
        if (c4.sizes().size() != 1 || !near(c4.sizes().get(0).value(), MobileConfig.partsJetT4Thrust())
                || c3.sizes().size() != 3 || !near(c3.sizes().get(0).value(), MobileConfig.partsJetThrust())) {
            h.fail("B203: the T4's size list is its own Small row at the T4's thrust; the T3's lists the three sizes at the T3's: " + c3.sizes() + " " + c4.sizes());
            return;
        }
        Recipe<?> r = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_small_jet_t4")).orElse(null);
        if (r == null) {
            h.fail("a recipe for the T4");
            return;
        }
        List<Ingredient> in = r.getIngredients();
        ItemStack out = r.getResultItem(level.registryAccess());
        boolean ring = in.size() == 9 && in.get(4).test(new ItemStack(ModBlocks.jetItem(com.mrgregles.bsp_mobile.construct.JetSize.SMALL)));
        Item magnatite = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "magnatite_ingot"));
        if (magnatite == null || magnatite == net.minecraft.world.item.Items.AIR) { // an unknown id gives air, not null (MB-30m)
            h.fail("BSP-Core's magnatite_ingot is registered: the recipe needs it");
            return;
        }
        for (int i = 0; ring && i < 9; i++) {
            if (i != 4) {
                ring = in.get(i).test(new ItemStack(magnatite));
            }
        }
        if (!out.is(ModBlocks.MOBILE_SMALL_JET_T4_ITEM.get()) || out.getCount() != 1 || !ring) {
            h.fail("one T4, from the T3 ringed by eight Magnatite ingots: " + out);
            return;
        }
        h.succeed();
    }
}
