package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.BalloonBlock;
import com.mrgregles.bsp_mobile.construct.BalloonBlockEntity;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import com.mrgregles.bsp_mobile.registry.Renames;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-17c: the grown balloon. Balloons join into one envelope that shares one dye channel (a dye on any tile sets it for
 * all, and the drive maths reads it from the tiles); breaking a tile leaves the rest on it; a holed tile goes slack; a
 * balloon under its old id becomes the T1 balloon with its channel, set down or found in a loaded chunk.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class BalloonGameTests {
    private static final int ORANGE = DyeColor.ORANGE.getId();

    private static int channelAt(GameTestHelper h, BlockPos rel) {
        return h.getLevel().getBlockEntity(h.absolutePos(rel)) instanceof BalloonBlockEntity b ? b.channel() : -99;
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void balloons_join_into_one_envelope_on_one_channel(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 3; x <= 4; x++) {
            for (int y = 2; y <= 3; y++) {
                for (int z = 2; z <= 3; z++) {
                    h.setBlock(new BlockPos(x, y, z), ModBlocks.MOBILE_BALLOON.get());
                }
            }
        }
        BlockPos tile = h.absolutePos(new BlockPos(4, 3, 3));
        if (Grown.box(level, tile).size() != 8) {
            h.fail("eight balloons make one envelope: " + Grown.box(level, tile).size());
            return;
        }
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        Channels.dye(level, tile, level.getBlockState(tile), player, new ItemStack(Items.ORANGE_DYE));
        for (int x = 3; x <= 4; x++) {
            for (int y = 2; y <= 3; y++) {
                for (int z = 2; z <= 3; z++) {
                    if (channelAt(h, new BlockPos(x, y, z)) != ORANGE) {
                        h.fail("a dye on one tile puts the whole envelope on orange: " + x + " " + y + " " + z + " " + channelAt(h, new BlockPos(x, y, z)));
                        return;
                    }
                }
            }
        }
        long orange = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts().thrusters().stream()
                .filter(p -> p.kind() == Drive.Kind.BALLOON && p.channel() == ORANGE).count();
        if (orange != 8) {
            h.fail("the drive maths reads the channel from the tiles: " + orange + " of 8 on orange");
            return;
        }
        level.destroyBlock(h.absolutePos(new BlockPos(4, 3, 3)), false);
        if (channelAt(h, new BlockPos(3, 2, 2)) != ORANGE || channelAt(h, new BlockPos(4, 3, 2)) != ORANGE || Grown.box(level, h.absolutePos(new BlockPos(3, 2, 2))).size() != 4) {
            h.fail("a tile broken: the rest re-form and stay on orange");
            return;
        }
        BalloonBlock.health(level, h.absolutePos(new BlockPos(3, 2, 2)), 0.4);
        boolean slack = h.getBlockState(new BlockPos(3, 2, 2)).getValue(BalloonBlock.SLACK);
        BalloonBlock.health(level, h.absolutePos(new BlockPos(3, 2, 2)), 0.9);
        if (!slack || h.getBlockState(new BlockPos(3, 2, 2)).getValue(BalloonBlock.SLACK)) {
            h.fail("below half its health a tile goes slack, mended it fills again");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void a_balloon_under_its_old_id_becomes_the_t1_balloon_with_its_channel(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        CompoundTag stack = new CompoundTag();
        stack.putString("id", BSPMobile.MODID + ":mobile_balloon");
        stack.putByte("Count", (byte) 2);
        if (!ItemStack.of(stack).is(ModBlocks.MOBILE_BALLOON.get().asItem())) {
            h.fail("an old stack loads as the T1 balloon");
            return;
        }
        // set down (as a structure or schematic places it): renewed on its next tick, joining the balloon beside it
        h.setBlock(new BlockPos(4, 2, 4), ModBlocks.MOBILE_BALLOON.get());
        h.setBlock(new BlockPos(4, 2, 5), ModBlocks.RENAMED_BALLOON.get().defaultBlockState().setValue(Channels.PART_CHANNEL, ORANGE));
        // found in a loaded chunk (as a world or ship loads it): renewed by the chunk's scan
        BlockPos loaded = h.absolutePos(new BlockPos(12, 2, 12));
        level.setBlock(loaded, ModBlocks.RENAMED_BALLOON.get().defaultBlockState().setValue(Channels.PART_CHANNEL, DyeColor.LIME.getId()), 3);
        int renewed = Renames.renew(level, level.getChunkAt(loaded));
        if (renewed < 1 || !level.getBlockState(loaded).is(ModBlocks.MOBILE_BALLOON.get()) || channelAt(h, new BlockPos(12, 2, 12)) != DyeColor.LIME.getId()) {
            h.fail("the chunk's scan renews it at once, lime kept: " + renewed + " " + level.getBlockState(loaded));
            return;
        }
        // its scheduled tick runs once the area's block ticks run, which on a fresh world can be late (B240, B284): wait for it
        Waits.pollThen(h, 600, () -> h.getBlockState(new BlockPos(4, 2, 5)).is(ModBlocks.MOBILE_BALLOON.get()) && channelAt(h, new BlockPos(4, 2, 5)) == ORANGE
                        && channelAt(h, new BlockPos(4, 2, 4)) == ORANGE && Grown.box(level, h.absolutePos(new BlockPos(4, 2, 4))).size() == 2,
                h::succeed,
                () -> h.fail("set down, it is the T1 balloon on orange on its first tick, and the envelope it joined takes orange: " + h.getBlockState(new BlockPos(4, 2, 5))
                        + " channels " + channelAt(h, new BlockPos(4, 2, 5)) + "/" + channelAt(h, new BlockPos(4, 2, 4))
                        + " envelope " + Grown.box(level, h.absolutePos(new BlockPos(4, 2, 4))).size()));
    }
}
