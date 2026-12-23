package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Drive;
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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * MB-30e (D222 to D226): the Vectoring Nozzle T4. On every exhaust tile of a Built Jet T4 it makes the jet's push
 * vector (its tiles' parts carry the swing); on a Built Jet T3 it does not, nor on a T4 jet whose other exhaust tile
 * has a T3 nozzle; it is a quarter tougher than the T3, its card says T4 and 20 degrees, and it is crafted from a Built
 * Jet T4 tile, Magnatite and a piston.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class VectoringNozzleT4GameTests {
    private static BlockState north(net.minecraft.world.level.block.Block b) {
        return b.defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t4_nozzle_vectors_a_t4_jet_and_only_a_t4_jet(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // a T4 jet 2 wide and 3 long, exhausting north, with a T4 nozzle on each exhaust tile
        List<BlockPos> jet = new ArrayList<>();
        for (int x = 3; x <= 4; x++) {
            for (int z = 4; z <= 6; z++) {
                BlockPos p = h.absolutePos(new BlockPos(x, 2, z));
                level.setBlock(p, north(ModBlocks.MOBILE_BUILT_JET_T4.get()), 3);
                jet.add(p);
            }
        }
        BlockPos n1 = h.absolutePos(new BlockPos(3, 2, 3)), n2 = h.absolutePos(new BlockPos(4, 2, 3));
        level.setBlock(n1, north(ModBlocks.MOBILE_VECTORING_NOZZLE_T4.get()), 3);
        level.setBlock(n2, north(ModBlocks.MOBILE_VECTORING_NOZZLE_T4.get()), 3);
        List<Drive.Part> push = Parts.count(level, new HashSet<>(jet)).thrusters();
        if (!VectoringNozzleBlock.vectored(level, jet.get(0), level.getBlockState(jet.get(0))) || push.size() != 6 || push.stream().anyMatch(p -> !p.vector())) {
            h.fail("T4 nozzles on both exhaust tiles of a T4 jet: every tile's push vectors: " + push);
            return;
        }
        level.setBlock(n2, north(ModBlocks.MOBILE_VECTORING_NOZZLE.get()), 3); // a T3 nozzle on the other exhaust tile
        if (VectoringNozzleBlock.vectored(level, jet.get(0), level.getBlockState(jet.get(0)))
                || Parts.count(level, new HashSet<>(jet)).thrusters().stream().anyMatch(Drive.Part::vector)) {
            h.fail("a T3 nozzle on one exhaust tile of a T4 jet: it does not vector");
            return;
        }
        // a T4 nozzle on a T3 jet
        List<BlockPos> t3 = new ArrayList<>();
        for (int z = 4; z <= 6; z++) {
            BlockPos p = h.absolutePos(new BlockPos(9, 2, z));
            level.setBlock(p, north(ModBlocks.MOBILE_BUILT_JET.get()), 3);
            t3.add(p);
        }
        BlockPos n3 = h.absolutePos(new BlockPos(9, 2, 3));
        level.setBlock(n3, north(ModBlocks.MOBILE_VECTORING_NOZZLE_T4.get()), 3);
        if (VectoringNozzleBlock.vectored(level, t3.get(0), level.getBlockState(t3.get(0)))) {
            h.fail("a T4 nozzle does not vector a T3 jet");
            return;
        }
        for (BlockPos p : jet) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        for (BlockPos p : t3) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        for (BlockPos p : new BlockPos[]{n1, n2, n3}) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t4_nozzle_is_tougher_says_t4_and_is_crafted_from_a_t4_tile(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        float t3 = ModBlocks.MOBILE_VECTORING_NOZZLE.get().defaultBlockState().getDestroySpeed(level, at);
        float t4 = ModBlocks.MOBILE_VECTORING_NOZZLE_T4.get().defaultBlockState().getDestroySpeed(level, at);
        if (Math.abs(t4 - t3 * 1.25F) > 1e-4) {
            h.fail("a quarter harder than the T3: " + t3 + " " + t4);
            return;
        }
        PartCards.Card c3 = PartCards.of(ModBlocks.MOBILE_VECTORING_NOZZLE_ITEM.get()), c4 = PartCards.of(ModBlocks.MOBILE_VECTORING_NOZZLE_T4_ITEM.get());
        if (c3 == null || c3.tier() != 3 || c4 == null || c4.tier() != 4 || c4.stats().get(0).value() != Drive.VECTOR_DEGREES) {
            h.fail("the T3's card says T3; the T4's says T4 and the same swing: " + c4);
            return;
        }
        Recipe<?> r = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_vectoring_nozzle_t4")).orElse(null);
        if (r == null) {
            h.fail("a recipe for the T4 nozzle");
            return;
        }
        List<Ingredient> in = r.getIngredients();
        ItemStack out = r.getResultItem(level.registryAccess());
        Item magnatite = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "magnatite_ingot"));
        if (magnatite == null || magnatite == net.minecraft.world.item.Items.AIR) { // an unknown id gives air, not null (MB-30m)
            h.fail("BSP-Core's magnatite_ingot is registered: the recipe needs it");
            return;
        }
        boolean shape = in.size() == 6 && in.get(1).test(new ItemStack(Items.PISTON)) && in.get(4).test(new ItemStack(ModBlocks.MOBILE_BUILT_JET_T4_ITEM.get()))
                && ((in.get(0).test(new ItemStack(magnatite)) && in.get(5).test(new ItemStack(magnatite))));
        if (!out.is(ModBlocks.MOBILE_VECTORING_NOZZLE_T4_ITEM.get()) || out.getCount() != 1 || !shape) {
            h.fail("one T4 nozzle from a Built Jet T4 tile, Magnatite and a piston: " + out);
            return;
        }
        h.succeed();
    }
}
