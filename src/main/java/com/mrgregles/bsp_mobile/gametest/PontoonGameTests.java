package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.PontoonBlock;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-17e: the grown pontoon. Pontoons join into one hull that floats tile by tile as floaters did; the hull shares one
 * look, the one most of its tiles had; a floater under its old id becomes the T1 pontoon.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class PontoonGameTests {
    private static PontoonBlock.Style style(GameTestHelper h, int x, int z) {
        return h.getBlockState(new BlockPos(x, 2, z)).getValue(PontoonBlock.STYLE);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void pontoons_join_into_one_hull_floating_tile_by_tile_with_one_look(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        var sponson = ModBlocks.MOBILE_FLOATER.get().defaultBlockState().setValue(PontoonBlock.STYLE, PontoonBlock.Style.SPONSON);
        h.setBlock(new BlockPos(3, 2, 2), sponson);
        h.setBlock(new BlockPos(3, 2, 3), sponson);
        h.setBlock(new BlockPos(4, 2, 2), sponson);
        h.setBlock(new BlockPos(4, 2, 3), ModBlocks.MOBILE_FLOATER.get()); // a cask pontoon joins three sponsons
        if (Grown.box(level, h.absolutePos(new BlockPos(4, 2, 3))).size() != 4) {
            h.fail("four pontoons make one hull: " + Grown.box(level, h.absolutePos(new BlockPos(4, 2, 3))).size());
            return;
        }
        for (int x = 3; x <= 4; x++) {
            for (int z = 2; z <= 3; z++) {
                if (style(h, x, z) != PontoonBlock.Style.SPONSON) {
                    h.fail("the hull takes the look most of its tiles had (sponson, three to one): " + x + " " + z + " " + style(h, x, z));
                    return;
                }
            }
        }
        long floaters = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts().thrusters().stream()
                .filter(p -> p.kind() == Drive.Kind.FLOATER).count();
        if (floaters != 4) {
            h.fail("each tile floats where it stands: " + floaters + " of 4");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void a_floater_under_its_old_id_becomes_the_t1_pontoon(GameTestHelper h) {
        CompoundTag stack = new CompoundTag();
        stack.putString("id", BSPMobile.MODID + ":mobile_floater");
        stack.putByte("Count", (byte) 4);
        if (!ItemStack.of(stack).is(ModBlocks.MOBILE_FLOATER.get().asItem())) {
            h.fail("an old floater stack loads as the T1 pontoon");
            return;
        }
        h.setBlock(new BlockPos(4, 2, 4), ModBlocks.MOBILE_FLOATER.get());
        h.setBlock(new BlockPos(4, 2, 5), ModBlocks.RENAMED_FLOATER.get());
        // its scheduled tick runs once the area's block ticks run, which on a fresh world can be late (B240): wait for it
        Waits.pollThen(h, 600, () -> h.getBlockState(new BlockPos(4, 2, 5)).is(ModBlocks.MOBILE_FLOATER.get())
                        && Grown.box(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 4))).size() == 2, h::succeed,
                () -> h.fail("on its first tick it is the T1 pontoon, joined with the one beside it: " + h.getBlockState(new BlockPos(4, 2, 5))));
    }
}
