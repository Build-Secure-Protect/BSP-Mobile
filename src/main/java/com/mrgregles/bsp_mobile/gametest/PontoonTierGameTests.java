package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.HelmTable;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.PontoonBlock;
import com.mrgregles.bsp_mobile.construct.Wrench;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * MB-40h: the Pontoon T2 and T3 (D369 to D372). In the world: hulls up to four (T2) and five (T3) long, never joining
 * another tier; both styles, a hull taking its tiles' majority look and the wrench switching it. In the maths and the
 * screens: 90 and 120 kN a tile wholly under, the T1's 60 beside them, a quarter more health a tier, the Pontoon row,
 * a card per tier and the recipes.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class PontoonTierGameTests {
    private static int box(GameTestHelper h, int x, int y, int z) {
        return Grown.box(h.getLevel(), h.absolutePos(new BlockPos(x, y, z))).size();
    }

    private static PontoonBlock.Style style(GameTestHelper h, int x, int y, int z) {
        return h.getBlockState(new BlockPos(x, y, z)).getValue(PontoonBlock.STYLE);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void pontoon_tiers_join_by_tier_and_keep_both_styles(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 2; x <= 6; x++) {
            h.setBlock(new BlockPos(x, 2, 2), ModBlocks.MOBILE_PONTOON_T2.get());
        }
        for (int x = 2; x <= 7; x++) {
            h.setBlock(new BlockPos(x, 2, 4), ModBlocks.MOBILE_PONTOON_T3.get());
        }
        h.setBlock(new BlockPos(2, 2, 3), ModBlocks.MOBILE_FLOATER.get());
        if (box(h, 2, 2, 2) != 4 || box(h, 6, 2, 2) != 1 || box(h, 2, 2, 4) != 5 || box(h, 7, 2, 4) != 1 || box(h, 2, 2, 3) != 1) {
            h.fail("a T2 hull stops at four long, a T3 at five, and a T1 between them stays alone: "
                    + box(h, 2, 2, 2) + " " + box(h, 2, 2, 4) + " " + box(h, 2, 2, 3));
            return;
        }
        Block t2 = ModBlocks.MOBILE_PONTOON_T2.get();
        var sponson = t2.defaultBlockState().setValue(PontoonBlock.STYLE, PontoonBlock.Style.SPONSON);
        h.setBlock(new BlockPos(10, 2, 10), sponson);
        h.setBlock(new BlockPos(11, 2, 10), sponson);
        h.setBlock(new BlockPos(10, 2, 11), sponson);
        h.setBlock(new BlockPos(11, 2, 11), t2); // a cask joins three sponsons
        if (box(h, 10, 2, 10) != 4 || style(h, 11, 2, 11) != PontoonBlock.Style.SPONSON) {
            h.fail("a T2 hull takes the look most of its tiles had");
            return;
        }
        ServerPlayer player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos stand = h.absolutePos(new BlockPos(12, 2, 12));
        player.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ENGINEERS_WRENCHES.get(1).get()));
        if (Wrench.apply(player, h.absolutePos(new BlockPos(10, 2, 10)), Wrench.Action.LOOK, 0) != null
                || style(h, 10, 2, 10) != PontoonBlock.Style.CASK || style(h, 11, 2, 11) != PontoonBlock.Style.CASK) {
            h.fail("the wrench switches the whole T2 hull to cask");
            return;
        }
        if (level.getBlockState(h.absolutePos(new BlockPos(3, 2, 4))).getValue(PontoonBlock.STYLE) != PontoonBlock.Style.CASK) {
            h.fail("a pontoon of any tier is a cask when placed");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void pontoon_tiers_float_more_with_more_health_their_cards_and_recipes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(3, 2, 2), ModBlocks.MOBILE_PONTOON_T2.get());
        h.setBlock(new BlockPos(2, 2, 3), ModBlocks.MOBILE_PONTOON_T3.get());
        h.setBlock(new BlockPos(1, 2, 2), ModBlocks.MOBILE_FLOATER.get());
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        BlockPos a2 = h.absolutePos(new BlockPos(3, 2, 2)), a3 = h.absolutePos(new BlockPos(2, 2, 3)), a1 = h.absolutePos(new BlockPos(1, 2, 2));
        double f2 = force(parts, a2), f3 = force(parts, a3), f1 = force(parts, a1);
        if (f2 != 90_000 || f3 != 120_000 || f1 != 60_000 || parts.floaters() != 3) {
            h.fail("wholly under, a T2 tile floats 90 kN, a T3 120 kN, the T1 60 kN, all counted as pontoons: " + f2 + " " + f3 + " " + f1);
            return;
        }
        float m1 = Health.max(ModBlocks.MOBILE_FLOATER.get().defaultBlockState(), level, a1);
        float m2 = Health.max(ModBlocks.MOBILE_PONTOON_T2.get().defaultBlockState(), level, a2);
        float m3 = Health.max(ModBlocks.MOBILE_PONTOON_T3.get().defaultBlockState(), level, a3);
        if (m1 != 50 || m2 != 62.5F || m3 != 75) {
            h.fail("a quarter more health a tier: 50, 62.5, 75: " + m1 + " " + m2 + " " + m3);
            return;
        }
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        List<HelmTable.Row> rows = HelmTable.rows(level, be, parts, true, new double[parts.thrusters().size()], 0);
        if (rows.stream().filter(r -> r.kind() == HelmTable.PONTOON).count() != 3) {
            h.fail("each hull, of any tier, has a Pontoon row: " + rows);
            return;
        }
        PartCards.Card k2 = PartCards.of(ModBlocks.MOBILE_PONTOON_T2.get().asItem()), k3 = PartCards.of(ModBlocks.MOBILE_PONTOON_T3.get().asItem());
        if (k2 == null || k3 == null || k2.tier() != 2 || k3.tier() != 3 || !k2.rule().equals("card.rule.pontoon")
                || k2.stats().get(0).value() != 90 || k3.stats().get(0).value() != 120 || k2.sizes().size() != 4 || k3.sizes().size() != 5) {
            h.fail("a card per tier: T2 90 kN up to 4, T3 120 kN up to 5: " + k2 + " " + k3);
            return;
        }
        if (!recipe(h, "mobile_pontoon_t2", ModBlocks.MOBILE_FLOATER.get().asItem(), Items.IRON_INGOT, 4, Items.COPPER_INGOT, 4)) {
            h.fail("a Pontoon T1 ringed by four iron and four copper ingots makes one T2 (D371)");
            return;
        }
        Item tetrium = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "tetrium_ingot"));
        if (tetrium == null || tetrium == Items.AIR || !recipe(h, "mobile_pontoon_t3", ModBlocks.MOBILE_PONTOON_T2.get().asItem(), tetrium, 8, Items.AIR, 0)) {
            h.fail("a Pontoon T2 ringed by eight Tetrium ingots makes one T3 (D371)");
            return;
        }
        h.succeed();
    }

    private static double force(Parts parts, BlockPos at) {
        return parts.thrusters().stream().filter(p -> p.block() == at.asLong() && p.kind() == Drive.Kind.FLOATER).mapToDouble(Drive.Part::force).findFirst().orElse(-1);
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
