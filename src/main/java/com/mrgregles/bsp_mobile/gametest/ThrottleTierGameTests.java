package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import com.mrgregles.bsp_mobile.construct.ThrottleBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/**
 * MB-50c (D289 to D293): the T2 to T4 throttles. Each tier is the T1's lever (the same channel, HOLD and screen), its
 * banks reach 5, 7 and 9 levers (a lever more starts a bank of its own), tiers never join each other, each is tougher by
 * D292's figures, carries the throttle's block entity, and is crafted from the tier below (D291).
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class ThrottleTierGameTests {
    private static final List<java.util.function.Supplier<? extends Block>> TIERS = List.of(ModBlocks.MOBILE_THROTTLE, ModBlocks.MOBILE_THROTTLE_T2,
            ModBlocks.MOBILE_THROTTLE_T3, ModBlocks.MOBILE_THROTTLE_T4);

    private static Grown.Place across(GameTestHelper h, BlockPos rel) {
        return h.getLevel().getBlockState(h.absolutePos(rel)).getValue(Grown.ACROSS);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_tier_banks_up_to_its_cap(GameTestHelper h) {
        for (int t = 2; t <= 4; t++) {
            Block block = TIERS.get(t - 1).get();
            int cap = ThrottleBlock.cap(t), z = 2 + (t - 2) * 4;
            if (cap != 1 + 2 * t || ((ThrottleBlock) block).tier() != t) {
                h.fail("a T" + t + " bank holds " + (1 + 2 * t) + " levers (D290): " + cap);
                return;
            }
            for (int x = 0; x <= cap; x++) {
                h.setBlock(new BlockPos(2 + x, 2, z), block.defaultBlockState().setValue(ThrottleBlock.FACING, Direction.NORTH));
            }
            for (int x = 0; x < cap; x++) {
                Grown.Place want = x == 0 ? Grown.Place.FIRST : x == cap - 1 ? Grown.Place.LAST : Grown.Place.MIDDLE;
                if (across(h, new BlockPos(2 + x, 2, z)) != want) {
                    h.fail("T" + t + " lever " + x + " of a full bank is " + want + ": " + across(h, new BlockPos(2 + x, 2, z)));
                    return;
                }
            }
            if (across(h, new BlockPos(2 + cap, 2, z)) != Grown.Place.SINGLE || ThrottleBlock.bank(h.getLevel(), h.absolutePos(new BlockPos(3, 2, z))).size() != cap) {
                h.fail("a T" + t + " lever past the cap stands alone, and the bank lists " + cap);
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void tiers_never_join_and_each_works_as_the_t1(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int t = 1; t <= 4; t++) {
            h.setBlock(new BlockPos(3 + t, 2, 4), TIERS.get(t - 1).get().defaultBlockState().setValue(ThrottleBlock.FACING, Direction.NORTH)
                    .setValue(Channels.CONTROL_CHANNEL, t).setValue(ThrottleBlock.LEVEL, 2 * t));
        }
        for (int t = 1; t <= 4; t++) {
            if (across(h, new BlockPos(3 + t, 2, 4)) != Grown.Place.SINGLE) {
                h.fail("a T" + t + " lever beside other tiers stays alone (D123)");
                return;
            }
        }
        BlockPos t3 = h.absolutePos(new BlockPos(6, 2, 4));
        ThrottleBlock.act(level, t3, ThrottleBlock.Action.HOLD, 1);
        if (!(level.getBlockEntity(t3) instanceof ThrottleBlockEntity be) || be.holdY() != t3.getY()) {
            h.fail("a T3 lever has the throttle's block entity and holds its height");
            return;
        }
        Channels.Bus bus = Channels.read(level, List.of(h.absolutePos(new BlockPos(4, 2, 4)), h.absolutePos(new BlockPos(5, 2, 4)), t3, h.absolutePos(new BlockPos(7, 2, 4))));
        if (bus.values()[1] != 0.2f || bus.values()[2] != 0.4f || bus.holdMask() != 1 << 3 || bus.values()[4] != 0.8f) {
            h.fail("every tier drives its channel as the T1 does: " + bus.values()[1] + " " + bus.values()[2] + " " + bus.holdMask() + " " + bus.values()[4]);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_tier_is_tougher_and_crafted_from_the_one_below(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        float[] hard = {2.0f, 2.5f, 3.0f, 3.5f}, blast = {6f, 7.5f, 9f, 10.5f}, health = {40f, 45f, 50f, 55f};
        for (int t = 1; t <= 4; t++) {
            Block b = TIERS.get(t - 1).get();
            BlockPos p = h.absolutePos(new BlockPos(3 + t, 2, 8));
            level.setBlock(p, b.defaultBlockState(), 3);
            if (b.defaultDestroyTime() != hard[t - 1] || b.getExplosionResistance() != blast[t - 1] || Health.max(level.getBlockState(p), level, p) != health[t - 1]) {
                h.fail("T" + t + " has hardness " + hard[t - 1] + ", blast resistance " + blast[t - 1] + " and health " + health[t - 1] + " (D292): "
                        + b.defaultDestroyTime() + " " + b.getExplosionResistance() + " " + Health.max(level.getBlockState(p), level, p));
                return;
            }
            if (t == 1) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(BSPMobile.MODID + ":mobile_throttle_t" + t);
            Optional<? extends Recipe<?>> r = level.getRecipeManager().byKey(id);
            Item below = TIERS.get(t - 2).get().asItem();
            if (r.isEmpty() || r.get().getResultItem(level.registryAccess()).getItem() != b.asItem() || r.get().getResultItem(level.registryAccess()).getCount() != 1
                    || r.get().getIngredients().stream().filter(i -> !i.isEmpty()).count() != 5
                    || r.get().getIngredients().stream().noneMatch(i -> i.test(new net.minecraft.world.item.ItemStack(below)))) {
                h.fail("a T" + t + " throttle is crafted from one T" + (t - 1) + " and four ingots, making one (D291): " + r);
                return;
            }
        }
        h.succeed();
    }
}
