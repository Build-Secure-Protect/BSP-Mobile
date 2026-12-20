package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelLineBlock;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * MB-60h: the Fuel Line T2 to T4 (D357, D359). A tier only raises a line's health (35, 45, 55, 70); lines of every tier
 * join one another, the Valve and the Flow Gauge, and carry one network between tanks; eight lines of the tier below
 * round an ingot make eight of the next.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class LineTierGameTests {
    private static List<Block> tiers() {
        return List.of(ModBlocks.MOBILE_FUEL_LINE.get(), ModBlocks.MOBILE_FUEL_LINE_T2.get(), ModBlocks.MOBILE_FUEL_LINE_T3.get(), ModBlocks.MOBILE_FUEL_LINE_T4.get());
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_tier_is_tougher_and_made_from_the_tier_below(GameTestHelper h) {
        int[] health = {35, 45, 55, 70};
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        var recipes = h.getLevel().getRecipeManager();
        for (int i = 0; i < 4; i++) {
            Block b = tiers().get(i);
            int tier = i + 1;
            float most = Health.max(b.defaultBlockState(), h.getLevel(), at);
            if (!(b instanceof FuelLineBlock line) || line.tier() != tier || most != health[i]) {
                h.fail("T" + tier + " is a Fuel Line of its tier with " + health[i] + " health: " + most);
                return;
            }
            if (tier > 1) {
                var below = tiers().get(i - 1).asItem().getDefaultInstance();
                var recipe = recipes.byKey(new ResourceLocation(BSPMobile.MODID, "mobile_fuel_line_t" + tier));
                if (recipe.isEmpty() || !recipe.get().getResultItem(h.getLevel().registryAccess()).is(b.asItem())
                        || recipe.get().getResultItem(h.getLevel().registryAccess()).getCount() != 8
                        || recipe.get().getIngredients().stream().filter(g -> g.test(below)).count() != 8) {
                    h.fail("eight T" + (tier - 1) + " lines round an ingot make eight T" + tier);
                    return;
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void lines_of_every_tier_join_and_carry_one_network(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // a tank, T1, T2, the Valve, T3, the Gauge, T4, a tank, along x
        h.setBlock(new BlockPos(1, 2, 2), ModBlocks.MOBILE_FUEL_TANK.get());
        h.setBlock(new BlockPos(2, 2, 2), ModBlocks.MOBILE_FUEL_LINE.get());
        h.setBlock(new BlockPos(3, 2, 2), ModBlocks.MOBILE_FUEL_LINE_T2.get());
        h.setBlock(new BlockPos(4, 2, 2), ModBlocks.MOBILE_FUEL_VALVE.get());
        h.setBlock(new BlockPos(5, 2, 2), ModBlocks.MOBILE_FUEL_LINE_T3.get());
        h.setBlock(new BlockPos(6, 2, 2), ModBlocks.MOBILE_FLOW_GAUGE.get());
        h.setBlock(new BlockPos(7, 2, 2), ModBlocks.MOBILE_FUEL_LINE_T4.get());
        h.setBlock(new BlockPos(8, 2, 2), ModBlocks.MOBILE_FUEL_TANK_T3.get());
        for (int x = 2; x <= 7; x++) { // set by default states: each takes its shape from its neighbours, as one placed by hand
            BlockPos p = h.absolutePos(new BlockPos(x, 2, 2));
            level.setBlock(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), 3);
        }
        for (int x = 2; x <= 7; x++) {
            var s = h.getBlockState(new BlockPos(x, 2, 2));
            if (!s.getValue(PipeBlock.EAST) || !s.getValue(PipeBlock.WEST)) {
                h.fail("each line joins both neighbours, whatever their tier: x " + x + " " + s);
                return;
            }
        }
        Set<BlockPos> blocks = new HashSet<>();
        for (int x = 1; x <= 8; x++) {
            blocks.add(h.absolutePos(new BlockPos(x, 2, 2)));
        }
        Fuel.Networks n = Fuel.networks(level, blocks, List.of());
        if (n.tanks().size() != 1 || n.tanks().get(0).length != 2) {
            h.fail("one network of the two tanks through every tier: " + n.tanks().size());
            return;
        }
        h.succeed();
    }
}
