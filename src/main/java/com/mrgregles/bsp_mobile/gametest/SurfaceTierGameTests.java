package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.HelmTable;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.SurfaceBlock;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * MB-40j: the control surfaces T2 to T4 (D379 to D382). In the world: hinge lines up to four, five and six, still two
 * deep, upright or flat as the T1 of the job; the tiers never join. In the maths and the screens: 60, 80 and 100 N a
 * tile per (block a second) squared, a flap's drag the T1's share of its lift, a quarter more health a tier, the T1's
 * row for each job, a card per tier and the recipes.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class SurfaceTierGameTests {
    private static final String[] JOBS = {"rudder", "elevator", "aileron", "flap"};

    private static int box(GameTestHelper h, int x, int y, int z) {
        return Grown.box(h.getLevel(), h.absolutePos(new BlockPos(x, y, z))).size();
    }

    private static Block block(String job, int tier) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(BSPMobile.MODID, "mobile_" + job + "_t" + tier));
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void surface_tiers_grow_a_longer_hinge_by_tier_and_never_join(GameTestHelper h) {
        // a Rudder T2 stands: five up is four and one
        for (int y = 2; y <= 6; y++) {
            h.setBlock(new BlockPos(2, y, 2), ModBlocks.MOBILE_RUDDER_T2.get());
        }
        int a = box(h, 2, 2, 2), b = box(h, 2, 6, 2);
        if (a + b != 5 || Math.max(a, b) != 4) {
            h.fail("a Rudder T2's hinge line is at most four: " + a + " " + b);
            return;
        }
        // flat ones, facing north: the hinge line along x
        int[][] rows = {{6, 3, 6}, {9, 4, 7}, {12, 2, 5}}; // z, tier, tiles
        Block[] blocks = {ModBlocks.MOBILE_ELEVATOR_T3.get(), ModBlocks.MOBILE_AILERON_T4.get(), ModBlocks.MOBILE_FLAP_T2.get()};
        for (int i = 0; i < rows.length; i++) {
            for (int x = 1; x <= rows[i][2]; x++) {
                h.setBlock(new BlockPos(x, 2, rows[i][0]), blocks[i]);
            }
            int c = box(h, 1, 2, rows[i][0]), d = box(h, rows[i][2], 2, rows[i][0]), cap = rows[i][1] + 2;
            if (c + d != rows[i][2] || Math.max(c, d) != cap) {
                h.fail(blocks[i] + "'s hinge line is at most " + cap + ": " + c + " " + d);
                return;
            }
        }
        // two deep at T4 as at T1; three deep is two and one
        for (int z = 16; z <= 18; z++) {
            h.setBlock(new BlockPos(16, 2, z), ModBlocks.MOBILE_AILERON_T4.get());
        }
        int e = box(h, 16, 2, 16), f = box(h, 16, 2, 18);
        if (e + f != 3 || Math.max(e, f) != SurfaceBlock.DEEP) {
            h.fail("a T4 surface is still at most two deep: " + e + " " + f);
            return;
        }
        // a T1 elevator behind the T3 row, and a T2 rudder beside the T1's: each stays alone
        h.setBlock(new BlockPos(1, 2, 7), ModBlocks.MOBILE_ELEVATOR.get());
        h.setBlock(new BlockPos(20, 2, 2), ModBlocks.MOBILE_RUDDER.get());
        h.setBlock(new BlockPos(20, 3, 2), ModBlocks.MOBILE_RUDDER_T3.get());
        if (box(h, 1, 2, 7) != 1 || box(h, 20, 2, 2) != 1 || box(h, 20, 3, 2) != 1) {
            h.fail("the tiers never join: " + box(h, 1, 2, 7) + " " + box(h, 20, 2, 2) + " " + box(h, 20, 3, 2));
            return;
        }
        // each tier keeps its job's stance
        for (String job : JOBS) {
            for (int t = 2; t <= 4; t++) {
                Block blk = block(job, t);
                if (!(blk instanceof SurfaceBlock s) || s.tier() != t || !s.job().name().toLowerCase(java.util.Locale.ROOT).equals(job)
                        || blk.defaultBlockState().getValue(SurfaceBlock.UPRIGHT) != job.equals("rudder")) {
                    h.fail("mobile_" + job + "_t" + t + " is a " + job + " of tier " + t + ", standing only if a rudder");
                    return;
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_surface_tier_pushes_by_its_figures_with_its_health_rows_cards_and_recipes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(3, 2, 2), ModBlocks.MOBILE_RUDDER_T2.get());
        h.setBlock(new BlockPos(1, 2, 2), ModBlocks.MOBILE_ELEVATOR_T3.get());
        h.setBlock(new BlockPos(2, 2, 3), ModBlocks.MOBILE_FLAP_T4.get());
        h.setBlock(new BlockPos(2, 2, 1), ModBlocks.MOBILE_AILERON_T2.get());
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        double r = force(parts, h, 3, 2, 2, Drive.Kind.RUDDER), el = force(parts, h, 1, 2, 2, Drive.Kind.ELEVATOR),
                fl = force(parts, h, 2, 2, 3, Drive.Kind.FLAP), ai = force(parts, h, 2, 2, 1, Drive.Kind.AILERON);
        if (r != 60 || el != 80 || fl != 100 || ai != 60) {
            h.fail("a tile's full-swing force by its tier: rudder T2 60, elevator T3 80, flap T4 100, aileron T2 60: " + r + " " + el + " " + fl + " " + ai);
            return;
        }
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        List<HelmTable.Row> rows = HelmTable.rows(level, be, parts, false, new double[parts.thrusters().size()], 0);
        int[] kinds = {HelmTable.RUDDER, HelmTable.ELEVATOR, HelmTable.FLAP, HelmTable.AILERON};
        for (int k : kinds) {
            if (rows.stream().filter(row -> row.kind() == k).count() != 1) {
                h.fail("each tier has its job's T1 row: " + rows);
                return;
            }
        }
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 2));
        float[] healths = {62.5F, 75, 87.5F};
        for (String job : JOBS) {
            for (int t = 2; t <= 4; t++) {
                float m = Health.max(block(job, t).defaultBlockState(), level, at);
                if (m != healths[t - 2]) {
                    h.fail("a quarter more health a tier: mobile_" + job + "_t" + t + " " + m);
                    return;
                }
            }
        }
        double share = MobileConfig.partsFlapDrag() / MobileConfig.partsFlapLift();
        for (String job : JOBS) {
            for (int t = 2; t <= 4; t++) {
                PartCards.Card c = PartCards.of(block(job, t).asItem());
                double kn = (40 + 20 * (t - 1)) * 400 / 1000.0;
                int hinge = SurfaceBlock.HINGE + t - 1;
                boolean flap = job.equals("flap");
                if (c == null || c.tier() != t || !c.rule().equals("card.rule." + job) || Math.abs(c.stats().get(0).value() - kn) > 1e-9
                        || (flap && Math.abs(c.stats().get(1).value() - kn * share) > 1e-9)
                        || c.sizes().size() != hinge || c.sizes().get(hinge - 1).tiles() != 2 * hinge) {
                    h.fail("the mobile_" + job + "_t" + t + " card: " + kn + " kN a tile at 20 blocks a second" + (flap ? ", drag " + kn * share : "")
                            + ", from one tile to " + hinge + " by two: " + c);
                    return;
                }
            }
        }
        Item tetrium = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "tetrium_ingot"));
        Item magnatite = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "magnatite_ingot"));
        if (tetrium == null || tetrium == Items.AIR || magnatite == null || magnatite == Items.AIR) {
            h.fail("Tetrium and Magnatite come from BSP-Core");
            return;
        }
        for (String job : JOBS) {
            if (!recipe(h, "mobile_" + job + "_t2", block(job, 1).asItem(), Items.IRON_INGOT, 4, Items.COPPER_INGOT, 4)
                    || !recipe(h, "mobile_" + job + "_t3", block(job, 2).asItem(), tetrium, 8, Items.AIR, 0)
                    || !recipe(h, "mobile_" + job + "_t4", block(job, 3).asItem(), magnatite, 8, Items.AIR, 0)) {
                h.fail("the " + job + " of the tier below ringed by iron and copper (T2), Tetrium (T3), Magnatite (T4) makes one (D380)");
                return;
            }
        }
        h.succeed();
    }

    private static double force(Parts parts, GameTestHelper h, int x, int y, int z, Drive.Kind kind) {
        long at = h.absolutePos(new BlockPos(x, y, z)).asLong();
        return parts.thrusters().stream().filter(p -> p.block() == at && p.kind() == kind).mapToDouble(Drive.Part::force).findFirst().orElse(-1);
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
