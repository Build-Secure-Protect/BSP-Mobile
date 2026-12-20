package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.WingBlock;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-17d: the grown wing. Wings join into one wing whose span runs left to right and whose chord runs back from the
 * nose; a fin (upright) joins only fins, its span from the bottom up, and lifts across its plane; a wing under its old
 * id becomes the T1 wing.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class WingGameTests {
    private static String places(BlockState s) {
        return s.getValue(Grown.ALONG).getSerializedName() + "/" + s.getValue(Grown.ACROSS).getSerializedName();
    }

    private static BlockState wing(boolean upright) {
        return ModBlocks.MOBILE_WING.get().defaultBlockState().setValue(WingBlock.UPRIGHT, upright);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void wings_join_span_by_chord_and_fins_join_only_fins(GameTestHelper h) {
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 3; z++) {
                h.setBlock(new BlockPos(x, 2, z), wing(false));
            }
        }
        h.setBlock(new BlockPos(5, 2, 2), wing(true));
        BlockState nose = h.getBlockState(new BlockPos(2, 2, 2)), tail = h.getBlockState(new BlockPos(4, 2, 3));
        int size = Grown.box(h.getLevel(), h.absolutePos(new BlockPos(3, 2, 3))).size();
        if (size != 6 || !places(nose).equals("first/first") || !places(tail).equals("last/last")) {
            h.fail("a 3-span, 2-chord wing facing north: the west tip of the nose first on both, the east tip of the tail last: " + size + " " + places(nose) + " " + places(tail));
            return;
        }
        if (Grown.box(h.getLevel(), h.absolutePos(new BlockPos(5, 2, 2))).size() != 1) {
            h.fail("a fin beside the wing stays its own");
            return;
        }
        if (WingBlock.normal(nose) != Direction.UP || WingBlock.normal(h.getBlockState(new BlockPos(5, 2, 2))) != Direction.EAST) {
            h.fail("a wing lifts up, a fin facing north across its plane (east)");
            return;
        }
        for (int y = 2; y <= 4; y++) {
            h.setBlock(new BlockPos(10, y, 10), wing(true));
        }
        BlockState foot = h.getBlockState(new BlockPos(10, 2, 10)), top = h.getBlockState(new BlockPos(10, 4, 10));
        if (Grown.box(h.getLevel(), h.absolutePos(new BlockPos(10, 3, 10))).size() != 3 || !places(foot).equals("first/single") || !places(top).equals("last/single")) {
            h.fail("three fins stacked make one fin, its span from the bottom up: " + places(foot) + " " + places(top));
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void a_wing_under_its_old_id_becomes_the_t1_wing(GameTestHelper h) {
        CompoundTag stack = new CompoundTag();
        stack.putString("id", BSPMobile.MODID + ":mobile_wing");
        stack.putByte("Count", (byte) 2);
        if (!ItemStack.of(stack).is(ModBlocks.MOBILE_WING.get().asItem())) {
            h.fail("an old stack loads as the T1 wing");
            return;
        }
        h.setBlock(new BlockPos(4, 2, 4), ModBlocks.MOBILE_WING.get());
        h.setBlock(new BlockPos(4, 2, 5), ModBlocks.RENAMED_WING.get());
        // its scheduled tick runs once the area's block ticks run, which on a fresh world can be late (B240): wait for it
        Waits.pollThen(h, 600, () -> h.getBlockState(new BlockPos(4, 2, 5)).is(ModBlocks.MOBILE_WING.get())
                        && Grown.box(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 4))).size() == 2, h::succeed,
                () -> h.fail("on its first tick it is the T1 wing, joined with the wing beside it: " + h.getBlockState(new BlockPos(4, 2, 5))));
    }

    /** MB-22c (audit C7): two fins side by side across their plane stay two fins facing as placed, never turned into one plate. */
    @GameTest(template = SetupGameTests.EMPTY)
    public void fins_side_by_side_keep_their_facing(GameTestHelper h) {
        var level = h.getLevel();
        BlockState fin = ModBlocks.MOBILE_WING.get().defaultBlockState().setValue(Grown.FACING, Direction.NORTH).setValue(WingBlock.UPRIGHT, true);
        BlockPos a = h.absolutePos(new BlockPos(18, 4, 18)), b = h.absolutePos(new BlockPos(19, 4, 18));
        level.setBlock(a, fin, 3);
        level.setBlock(b, fin, 3);
        for (BlockPos p : new BlockPos[]{a, b}) {
            if (level.getBlockState(p).getValue(Grown.FACING) != Direction.NORTH || Grown.box(level, p).size() != 1) {
                h.fail("each fin stays facing north and alone: " + level.getBlockState(p) + " box " + Grown.box(level, p).size());
                return;
            }
        }
        h.succeed();
    }
}
