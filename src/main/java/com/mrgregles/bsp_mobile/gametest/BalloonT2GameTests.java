package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.BalloonBlock;
import com.mrgregles.bsp_mobile.construct.BalloonBlockEntity;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * MB-40f: the Balloon T2 (D360 to D363, by Stream L's tier rule D278 and D279). In the world: T2 tiles join into one
 * envelope up to four long, on one dye channel, never with a T1 tile; a holed T2 tile goes slack. In the maths and the
 * screens: 300 kN a tile beside the T1's 200, a quarter more health, its card at T2 and its recipe from a T1.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class BalloonT2GameTests {
    private static final int ORANGE = DyeColor.ORANGE.getId();

    private static int channelAt(GameTestHelper h, BlockPos rel) {
        return h.getLevel().getBlockEntity(h.absolutePos(rel)) instanceof BalloonBlockEntity b ? b.channel() : -99;
    }

    private static int box(GameTestHelper h, int x, int y, int z) {
        return Grown.box(h.getLevel(), h.absolutePos(new BlockPos(x, y, z))).size();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void balloon_t2_tiles_join_up_to_four_long_and_never_with_a_t1(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 3; x <= 7; x++) {
            h.setBlock(new BlockPos(x, 2, 10), ModBlocks.MOBILE_BALLOON_T2.get());
        }
        h.setBlock(new BlockPos(8, 2, 10), ModBlocks.MOBILE_BALLOON.get());
        if (box(h, 3, 2, 10) != BalloonBlock.CAP_T2 || box(h, 7, 2, 10) != 1 || box(h, 8, 2, 10) != 1) {
            h.fail("five T2 tiles in a row: four make one envelope, the fifth starts another; the T1 beside it stays alone: "
                    + box(h, 3, 2, 10) + " " + box(h, 7, 2, 10) + " " + box(h, 8, 2, 10));
            return;
        }
        for (int x = 3; x <= 6; x++) {
            for (int z = 2; z <= 5; z++) {
                h.setBlock(new BlockPos(x, 2, z), ModBlocks.MOBILE_BALLOON_T2.get());
            }
        }
        h.setBlock(new BlockPos(7, 2, 2), ModBlocks.MOBILE_BALLOON.get());
        if (box(h, 4, 2, 4) != 16) {
            h.fail("a 4 by 4 layer of T2 tiles is one envelope: " + box(h, 4, 2, 4));
            return;
        }
        BlockPos tile = h.absolutePos(new BlockPos(5, 2, 3));
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        Channels.dye(level, tile, level.getBlockState(tile), player, new ItemStack(Items.ORANGE_DYE));
        if (channelAt(h, new BlockPos(3, 2, 2)) != ORANGE || channelAt(h, new BlockPos(6, 2, 5)) != ORANGE || channelAt(h, new BlockPos(7, 2, 2)) == ORANGE) {
            h.fail("a dye on one T2 tile puts its whole envelope on orange, not the T1 beside it");
            return;
        }
        BalloonBlock.health(level, h.absolutePos(new BlockPos(3, 2, 2)), 0.4);
        boolean slack = h.getBlockState(new BlockPos(3, 2, 2)).getValue(BalloonBlock.SLACK);
        BalloonBlock.health(level, h.absolutePos(new BlockPos(3, 2, 2)), 0.9);
        if (!slack || h.getBlockState(new BlockPos(3, 2, 2)).getValue(BalloonBlock.SLACK)) {
            h.fail("below half its health a T2 tile goes slack, mended it fills again");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void balloon_t2_lifts_half_again_with_more_health_its_card_and_recipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(3, 2, 2), ModBlocks.MOBILE_BALLOON_T2.get());
        h.setBlock(new BlockPos(3, 3, 2), ModBlocks.MOBILE_BALLOON_T2.get());
        h.setBlock(new BlockPos(2, 3, 2), ModBlocks.MOBILE_BALLOON.get());
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        List<Drive.Part> lift = parts.thrusters().stream().filter(p -> p.kind() == Drive.Kind.BALLOON).toList();
        long t2 = lift.stream().filter(p -> p.force() == 1000 * MobileConfig.partsBalloonT2Lift()).count();
        long t1 = lift.stream().filter(p -> p.force() == 1000 * MobileConfig.partsBalloonLift()).count();
        if (MobileConfig.partsBalloonT2Lift() != 300 || t2 != 2 || t1 != 1 || parts.balloons() != 3 || !parts.hasLift()) {
            h.fail("each T2 tile lifts 300 kN, the T1 200 kN, all counted as balloons: " + lift);
            return;
        }
        if (!(level.getBlockEntity(h.absolutePos(new BlockPos(3, 2, 2))) instanceof BalloonBlockEntity)) {
            h.fail("a T2 tile keeps its channel in a balloon block entity");
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 2));
        float healthT2 = Health.max(ModBlocks.MOBILE_BALLOON_T2.get().defaultBlockState(), level, at);
        float healthT1 = Health.max(ModBlocks.MOBILE_BALLOON.get().defaultBlockState(), level, at);
        if (healthT2 != 35 || healthT1 != 28) {
            h.fail("a quarter more health than the T1: 35 against 28 (D360): " + healthT2 + " " + healthT1);
            return;
        }
        PartCards.Card card = PartCards.of(ModBlocks.MOBILE_BALLOON_T2.get().asItem());
        if (card == null || card.tier() != 2 || !card.rule().equals("card.rule.balloon") || card.stats().get(0).value() != 300
                || card.sizes().size() != BalloonBlock.CAP_T2 || card.sizes().get(BalloonBlock.CAP_T2 - 1).tiles() != 64) {
            h.fail("the card: T2, 300 kN a tile, up to 4 by 4 by 4: " + card);
            return;
        }
        ResourceLocation id = new ResourceLocation(BSPMobile.MODID, "mobile_balloon_t2");
        var recipe = level.getRecipeManager().byKey(id);
        ItemStack t1Balloon = new ItemStack(ModBlocks.MOBILE_BALLOON.get().asItem());
        if (recipe.isEmpty() || recipe.get().getResultItem(level.registryAccess()).getCount() != 1
                || !id.equals(ForgeRegistries.ITEMS.getKey(recipe.get().getResultItem(level.registryAccess()).getItem()))
                || recipe.get().getIngredients().stream().filter(i -> i.test(t1Balloon)).count() != 1
                || recipe.get().getIngredients().stream().filter(i -> i.test(new ItemStack(Items.IRON_INGOT))).count() != 4
                || recipe.get().getIngredients().stream().filter(i -> i.test(new ItemStack(Items.COPPER_INGOT))).count() != 4) {
            h.fail("a Balloon T1 ringed by four iron and four copper ingots makes one Balloon T2 (D362)");
            return;
        }
        h.succeed();
    }
}
