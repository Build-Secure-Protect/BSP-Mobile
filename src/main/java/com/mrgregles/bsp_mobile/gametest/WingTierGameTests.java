package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.HelmTable;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.WingBlock;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * MB-40i: the Wing T2 to T4 (D373 to D378). In the world: wings up to four, five and six each way, one thick; fins
 * of every tier; the tiers never join. What the engine is given: each tile's own lift and drag by its tier, the same
 * camber, none on a fin. The screens: a quarter more health a tier, the Wing rows, a card per tier, the recipes.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class WingTierGameTests {
    private static int box(GameTestHelper h, int x, int y, int z) {
        return Grown.box(h.getLevel(), h.absolutePos(new BlockPos(x, y, z))).size();
    }

    private static void row(GameTestHelper h, Block b, int z, int n) {
        for (int x = 1; x <= n; x++) {
            h.setBlock(new BlockPos(x, 2, z), b);
        }
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void wing_tiers_grow_by_tier_stand_as_fins_and_never_join(GameTestHelper h) {
        row(h, ModBlocks.MOBILE_WING_T2.get(), 2, 5);
        row(h, ModBlocks.MOBILE_WING_T3.get(), 4, 6);
        row(h, ModBlocks.MOBILE_WING_T4.get(), 6, 7);
        h.setBlock(new BlockPos(1, 2, 3), ModBlocks.MOBILE_WING.get());
        if (box(h, 1, 2, 2) != 4 || box(h, 5, 2, 2) != 1 || box(h, 1, 2, 4) != 5 || box(h, 6, 2, 4) != 1
                || box(h, 1, 2, 6) != 6 || box(h, 7, 2, 6) != 1 || box(h, 1, 2, 3) != 1) {
            h.fail("a T2 wing stops at four long, a T3 at five, a T4 at six; a T1 between them stays alone: "
                    + box(h, 1, 2, 2) + " " + box(h, 1, 2, 4) + " " + box(h, 1, 2, 6) + " " + box(h, 1, 2, 3));
            return;
        }
        for (int x = 10; x <= 13; x++) {
            for (int z = 10; z <= 13; z++) {
                h.setBlock(new BlockPos(x, 2, z), ModBlocks.MOBILE_WING_T2.get());
            }
        }
        h.setBlock(new BlockPos(11, 3, 11), ModBlocks.MOBILE_WING_T2.get());
        if (box(h, 10, 2, 10) != 16 || box(h, 11, 3, 11) != 1) {
            h.fail("a flat T2 wing is 4 by 4 and one thick: " + box(h, 10, 2, 10));
            return;
        }
        BlockState fin = ModBlocks.MOBILE_WING_T3.get().defaultBlockState().setValue(WingBlock.UPRIGHT, true).setValue(Grown.FACING, Direction.NORTH);
        for (int y = 2; y <= 7; y++) {
            h.setBlock(new BlockPos(16, y, 16), fin);
        }
        if (box(h, 16, 2, 16) != 5 || box(h, 16, 7, 16) != 1 || WingBlock.normal(h.getBlockState(new BlockPos(16, 2, 16))) != Direction.EAST) {
            h.fail("a T3 fin stands up to five tall and lifts across its plane: " + box(h, 16, 2, 16));
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_wing_tier_goes_to_the_engine_with_its_figures_health_card_and_recipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        double camber = Math.toRadians(6);
        BlockState t1 = ModBlocks.MOBILE_WING.get().defaultBlockState(), t2 = ModBlocks.MOBILE_WING_T2.get().defaultBlockState(),
                t3 = ModBlocks.MOBILE_WING_T3.get().defaultBlockState(), t4 = ModBlocks.MOBILE_WING_T4.get().defaultBlockState();
        ValkyrienSkiesBridge.WingSpec s1 = WingBlock.spec(t1, camber), s2 = WingBlock.spec(t2, camber), s4 = WingBlock.spec(t4, camber),
                fin = WingBlock.spec(t3.setValue(WingBlock.UPRIGHT, true), camber);
        if (!s1.equals(new ValkyrienSkiesBridge.WingSpec(Direction.UP, 100, 20, camber)) || !s2.equals(new ValkyrienSkiesBridge.WingSpec(Direction.UP, 150, 30, camber))
                || !s4.equals(new ValkyrienSkiesBridge.WingSpec(Direction.UP, 250, 50, camber))
                || !fin.equals(new ValkyrienSkiesBridge.WingSpec(Direction.EAST, 200, 40, 0))) {
            h.fail("each tile goes to the engine with its tier's lift and drag, the same camber, none on a fin: " + s1 + " " + s2 + " " + s4 + " " + fin);
            return;
        }
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(3, 2, 2), ModBlocks.MOBILE_WING_T2.get());
        h.setBlock(new BlockPos(1, 2, 2), ModBlocks.MOBILE_WING.get());
        h.setBlock(new BlockPos(2, 2, 3), ModBlocks.MOBILE_WING_T4.get());
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        if (parts.wings() != 3 || !parts.wingPositions().contains(h.absolutePos(new BlockPos(3, 2, 2)))) {
            h.fail("every tier counts as a wing aboard: " + parts.wings());
            return;
        }
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        List<HelmTable.Row> rows = HelmTable.rows(level, be, parts, false, new double[parts.thrusters().size()], 0);
        if (rows.stream().filter(r -> r.kind() == HelmTable.WING).count() != 3) {
            h.fail("each wing, of any tier, has a Wing row: " + rows);
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 2));
        float m2 = Health.max(t2, level, at), m3 = Health.max(t3, level, at), m4 = Health.max(t4, level, at);
        if (m2 != 62.5F || m3 != 75 || m4 != 87.5F) {
            h.fail("a quarter more health a tier: 62.5, 75, 87.5: " + m2 + " " + m3 + " " + m4);
            return;
        }
        int[] caps = {4, 5, 6};
        double[] lifts = {150, 200, 250}, drags = {30, 40, 50};
        Block[] blocks = {ModBlocks.MOBILE_WING_T2.get(), ModBlocks.MOBILE_WING_T3.get(), ModBlocks.MOBILE_WING_T4.get()};
        for (int i = 0; i < 3; i++) {
            PartCards.Card c = PartCards.of(blocks[i].asItem());
            if (c == null || c.tier() != i + 2 || !c.rule().equals("card.rule.wing") || c.stats().get(0).value() != lifts[i] || c.stats().get(1).value() != drags[i]
                    || c.sizes().size() != caps[i]) {
                h.fail("the T" + (i + 2) + " card: lift " + lifts[i] + ", drag " + drags[i] + ", up to " + caps[i] + ": " + c);
                return;
            }
        }
        Item tetrium = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "tetrium_ingot"));
        Item magnatite = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "magnatite_ingot"));
        if (!recipe(h, "mobile_wing_t2", ModBlocks.MOBILE_WING.get().asItem(), Items.IRON_INGOT, 4, Items.COPPER_INGOT, 4)
                || tetrium == null || tetrium == Items.AIR || !recipe(h, "mobile_wing_t3", blocks[0].asItem(), tetrium, 8, Items.AIR, 0)
                || magnatite == null || magnatite == Items.AIR || !recipe(h, "mobile_wing_t4", blocks[1].asItem(), magnatite, 8, Items.AIR, 0)) {
            h.fail("the tier below ringed by iron and copper (T2), Tetrium (T3), Magnatite (T4) makes one (D377)");
            return;
        }
        h.succeed();
    }

    private static boolean recipe(GameTestHelper h, String name, Item middle, Item a, int na, Item b, int nb) {
        ResourceLocation id = new ResourceLocation(BSPMobile.MODID, name);
        var recipe = h.getLevel().getRecipeManager().byKey(id);
        if (recipe.isEmpty()) {
            return false;
        }
        ItemStack out = recipe.get().getResultItem(h.getLevel().registryAccess());
        List<Ingredient> ings = recipe.get().getIngredients();
        return out.getCount() == 1 && id.equals(ForgeRegistries.ITEMS.getKey(out.getItem()))
                && ings.stream().filter(i -> i.test(new ItemStack(middle))).count() == 1
                && ings.stream().filter(i -> i.test(new ItemStack(a))).count() == na
                && (nb == 0 || ings.stream().filter(i -> i.test(new ItemStack(b))).count() == nb);
    }
}
