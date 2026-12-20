package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.HelmTable;
import com.mrgregles.bsp_mobile.construct.Losses;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.RigidCellBlock;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * MB-40g: the Rigid Cell T2 and T3 (D364 to D368). In the world: tiles join up to four (T2) and five (T3) long, never
 * with the other tier or a balloon, on one dye channel; a holed cell pops (the balloon's pop for its players) and its
 * frame stays, mended it fills. In the maths: full lift until holed, then nothing, where a balloon's falls with its
 * health; 300 and 450 kN a tile; an iron frame's health. The screens: its own table row, a card per tier, its recipes.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class RigidCellGameTests {
    private static final int ORANGE = DyeColor.ORANGE.getId();

    private static int box(GameTestHelper h, int x, int y, int z) {
        return Grown.box(h.getLevel(), h.absolutePos(new BlockPos(x, y, z))).size();
    }

    private static int channelAt(GameTestHelper h, BlockPos rel) {
        return h.getLevel().getBlockEntity(h.absolutePos(rel)) instanceof RigidCellBlock.Entity e ? e.channel() : -99;
    }

    private static boolean popped(GameTestHelper h, BlockPos rel) {
        return h.getBlockState(rel).getValue(RigidCellBlock.POPPED);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void rigid_cells_join_by_tier_share_a_channel_and_pop_keeping_their_frame(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 2; x <= 6; x++) {
            h.setBlock(new BlockPos(x, 2, 2), ModBlocks.MOBILE_RIGID_CELL_T2.get());
        }
        for (int x = 2; x <= 7; x++) {
            h.setBlock(new BlockPos(x, 2, 4), ModBlocks.MOBILE_RIGID_CELL_T3.get());
        }
        if (box(h, 2, 2, 2) != RigidCellBlock.CAP_T2 || box(h, 6, 2, 2) != 1 || box(h, 2, 2, 4) != RigidCellBlock.CAP_T3 || box(h, 7, 2, 4) != 1) {
            h.fail("a T2 envelope stops at four long, a T3 at five: " + box(h, 2, 2, 2) + " " + box(h, 2, 2, 4));
            return;
        }
        h.setBlock(new BlockPos(2, 2, 3), ModBlocks.MOBILE_BALLOON_T2.get());
        h.setBlock(new BlockPos(2, 3, 2), ModBlocks.MOBILE_RIGID_CELL_T3.get());
        if (box(h, 2, 2, 3) != 1 || box(h, 2, 3, 2) != 1 || box(h, 2, 2, 2) != RigidCellBlock.CAP_T2 || box(h, 2, 2, 4) != RigidCellBlock.CAP_T3) {
            h.fail("a T2 cell never joins a T3 cell or a balloon");
            return;
        }
        BlockPos tile = h.absolutePos(new BlockPos(3, 2, 2));
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        Channels.dye(level, tile, level.getBlockState(tile), player, new ItemStack(Items.ORANGE_DYE));
        if (channelAt(h, new BlockPos(2, 2, 2)) != ORANGE || channelAt(h, new BlockPos(5, 2, 2)) != ORANGE || channelAt(h, new BlockPos(6, 2, 2)) == ORANGE
                || channelAt(h, new BlockPos(2, 3, 2)) == ORANGE) {
            h.fail("a dye on one cell puts its whole envelope on orange, and nothing else");
            return;
        }
        long ship = 7_040_000_007L;
        Losses.take(ship);
        BlockPos at = new BlockPos(4, 2, 2);
        RigidCellBlock.health(level, ship, h.absolutePos(at), 0.6);
        if (popped(h, at) || Losses.take(ship).isPresent()) {
            h.fail("scraped but above half its health, a cell stays whole");
            return;
        }
        RigidCellBlock.health(level, ship, h.absolutePos(at), 0.4);
        var pop = Losses.take(ship);
        if (!popped(h, at) || !h.getBlockState(at).is(ModBlocks.MOBILE_RIGID_CELL_T2.get()) || pop.isEmpty() || pop.get().size() != 1
                || pop.get().kinds()[0] != Losses.Kind.BALLOON.ordinal() || pop.get().at()[0] != h.absolutePos(at).asLong()) {
            h.fail("holed, it pops with the balloon's pop and shreds, and its frame stays");
            return;
        }
        RigidCellBlock.health(level, ship, h.absolutePos(at), 0.3);
        if (Losses.take(ship).isPresent()) {
            h.fail("it pops once, not again as it takes more damage");
            return;
        }
        RigidCellBlock.health(level, ship, h.absolutePos(at), 0.7);
        if (popped(h, at) || box(h, 2, 2, 2) != RigidCellBlock.CAP_T2) {
            h.fail("mended above half it fills again, still in its envelope");
            return;
        }
        if (h.getBlockState(at).getProperties().stream().anyMatch(p -> p.getName().equals("slack"))) {
            h.fail("a rigid cell never sags");
            return;
        }
        h.succeed();
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6;
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void rigid_cells_lift_fully_until_holed_with_their_figures_row_cards_and_recipes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(3, 2, 2), ModBlocks.MOBILE_RIGID_CELL_T2.get());
        h.setBlock(new BlockPos(2, 3, 2), ModBlocks.MOBILE_RIGID_CELL_T3.get());
        h.setBlock(new BlockPos(1, 2, 2), ModBlocks.MOBILE_BALLOON.get());
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        BlockPos t2 = h.absolutePos(new BlockPos(3, 2, 2)), t3 = h.absolutePos(new BlockPos(2, 3, 2)), t1 = h.absolutePos(new BlockPos(1, 2, 2));
        Drive.Part c2 = parts.thrusters().stream().filter(p -> p.block() == t2.asLong()).findFirst().orElse(null);
        Drive.Part c3 = parts.thrusters().stream().filter(p -> p.block() == t3.asLong()).findFirst().orElse(null);
        if (c2 == null || c3 == null || c2.kind() != Drive.Kind.BALLOON || c2.force() != 1000 * 300.0 || c3.force() != 1000 * 450.0
                || MobileConfig.partsRigidCellT2Lift() != 300 || parts.balloons() != 3 || !parts.hasLift()) {
            h.fail("a T2 cell lifts 300 kN, a T3 450 kN, counted with the balloons: " + c2 + " " + c3);
            return;
        }
        float m2 = Health.max(ModBlocks.MOBILE_RIGID_CELL_T2.get().defaultBlockState(), level, t2);
        float m3 = Health.max(ModBlocks.MOBILE_RIGID_CELL_T3.get().defaultBlockState(), level, t3);
        if (m2 != 50 || m3 != 62.5F) {
            h.fail("an iron frame's health: 50 at T2, a quarter more at T3: " + m2 + " " + m3);
            return;
        }
        be.healthLost().put(be.key(t2), 20F); // 60 % left: scraped
        be.healthLost().put(be.key(t3), 35F); // 44 % left: holed
        be.healthLost().put(be.key(t1), 14F); // a balloon at half
        List<Drive.Part> outs = Health.apply(level, be, parts.thrusters(), 0);
        double o2 = 0, o3 = 0, o1 = 0;
        for (Drive.Part p : outs) {
            if (p.block() == t2.asLong()) o2 = p.output();
            if (p.block() == t3.asLong()) o3 = p.output();
            if (p.block() == t1.asLong()) o1 = p.output();
        }
        if (!near(o2, 1) || !near(o3, 0) || !near(o1, 0.5)) {
            h.fail("full lift until holed, then none; a balloon's falls with its health: " + o2 + " " + o3 + " " + o1);
            return;
        }
        be.healthLost().clear();
        double[] throttles = new double[parts.thrusters().size()];
        List<HelmTable.Row> rows = HelmTable.rows(level, be, parts, true, throttles, 0);
        long cells = rows.stream().filter(r -> r.kind() == HelmTable.RIGID_CELL && r.output() == 100).count();
        long balloons = rows.stream().filter(r -> r.kind() == HelmTable.BALLOON).count();
        if (cells != 2 || balloons != 1) {
            h.fail("each envelope of cells has its own Rigid cell row, apart from the balloons: " + rows);
            return;
        }
        PartCards.Card k2 = PartCards.of(ModBlocks.MOBILE_RIGID_CELL_T2.get().asItem()), k3 = PartCards.of(ModBlocks.MOBILE_RIGID_CELL_T3.get().asItem());
        if (k2 == null || k3 == null || k2.tier() != 2 || k3.tier() != 3 || !k2.rule().equals("card.rule.rigid_cell")
                || k2.stats().get(0).value() != 300 || k3.stats().get(0).value() != 450 || k2.sizes().size() != 4 || k3.sizes().size() != 5) {
            h.fail("a card per tier: T2 300 kN up to 4, T3 450 kN up to 5: " + k2 + " " + k3);
            return;
        }
        if (!recipe(h, "mobile_rigid_cell_t2", ModBlocks.MOBILE_BALLOON_T2.get().asItem(), Items.IRON_BARS, 4, Items.IRON_INGOT, 4)) {
            h.fail("a Balloon T2, iron bars on the sides and iron ingots on the corners make one Rigid Cell (D366)");
            return;
        }
        Item tetrium = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "tetrium_ingot"));
        if (tetrium == null || tetrium == Items.AIR || !recipe(h, "mobile_rigid_cell_t3", ModBlocks.MOBILE_RIGID_CELL_T2.get().asItem(), tetrium, 8, Items.AIR, 0)) {
            h.fail("a Rigid Cell ringed by eight Tetrium ingots makes one Rigid Cell T3 (D366, D279)");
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
