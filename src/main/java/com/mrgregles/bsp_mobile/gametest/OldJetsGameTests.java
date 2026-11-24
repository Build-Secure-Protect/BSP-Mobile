package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.BuiltJetBlock;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.JetSize;
import com.mrgregles.bsp_mobile.construct.RenamedJetBlock;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import com.mrgregles.bsp_mobile.registry.Renames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * MB-20k: the old jets onto their new ids (the id list's renames, D155). The old small-jet id is a stand-in that becomes
 * the {@code mobile_small_jet_t3} with its facing, roll and channel, and its item id follows to the new item; an old
 * Medium set down whole becomes one Built Jet of its box (2×2×3: twelve tiles, the same facing and channel); both are
 * found by the chunk scan's test.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class OldJetsGameTests {
    private static final int ORANGE = DyeColor.ORANGE.getId();

    @GameTest(template = SetupGameTests.EMPTY)
    public void old_jets_become_the_new_ones(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        BlockState old = ModBlocks.RENAMED_SMALL_JET.get().defaultBlockState().setValue(JetBlock.FACING, Direction.UP).setValue(JetBlock.ROLL, Direction.EAST)
                .setValue(Channels.PART_CHANNEL, ORANGE);
        if (!Renames.stale(old) || Renames.stale(ModBlocks.MOBILE_JET_ENGINE.get().defaultBlockState())) {
            h.fail("the chunk scan finds the stand-in, not the new jet");
            return;
        }
        level.setBlock(at, old, 2);
        ((RenamedJetBlock) old.getBlock()).renew(level, at, old);
        BlockState now = level.getBlockState(at);
        var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(BSPMobile.MODID, "mobile_jet_engine"));
        if (!now.is(ModBlocks.MOBILE_JET_ENGINE.get()) || now.getValue(JetBlock.FACING) != Direction.UP || now.getValue(JetBlock.ROLL) != Direction.EAST
                || now.getValue(Channels.PART_CHANNEL) != ORANGE || item != ModBlocks.MOBILE_JET_ENGINE.get().asItem()
                || !"mobile_small_jet_t3".equals(ForgeRegistries.BLOCKS.getKey(now.getBlock()).getPath())) {
            h.fail("the old small jet becomes mobile_small_jet_t3, facing, roll and channel kept, and its item follows: " + now);
            return;
        }
        BlockPos ctrl = h.absolutePos(new BlockPos(5, 2, 6));
        if (!JetBlock.place(level, ctrl, Direction.NORTH, JetSize.MEDIUM)) {
            h.fail("an old Medium still sets down whole");
            return;
        }
        level.setBlock(ctrl, level.getBlockState(ctrl).setValue(Channels.PART_CHANNEL, ORANGE), 2);
        BlockState medium = level.getBlockState(ctrl);
        if (!Renames.stale(medium) || !ModBlocks.MOBILE_JET_ENGINE_MEDIUM.get().toBuilt(level, ctrl, medium)) {
            h.fail("the chunk scan finds an old Medium, and it re-forms");
            return;
        }
        BlockState tile = level.getBlockState(ctrl);
        var box = Grown.box(level, ctrl);
        if (!(tile.getBlock() instanceof BuiltJetBlock) || box.size() != 12 || tile.getValue(JetBlock.FACING) != Direction.NORTH
                || Channels.of(level, ctrl, tile) != ORANGE || box.stream().anyMatch(p -> !(level.getBlockState(p).getBlock() instanceof BuiltJetBlock))) {
            h.fail("one Built Jet of twelve tiles in the Medium's box, facing north, on orange: " + box.size() + " " + tile);
            return;
        }
        h.succeed();
    }

    /** MB-22d (audit D6): an old Medium whose cells lie in a chunk not loaded is left as it is; nothing is read there, and the chunk stays unloaded. */
    @GameTest(template = SetupGameTests.EMPTY)
    public void an_old_jet_is_not_judged_across_an_unloaded_chunk(GameTestHelper h) {
        var level = h.getLevel();
        var medium = com.mrgregles.bsp_mobile.registry.ModBlocks.jet(JetSize.MEDIUM);
        var state = medium.defaultBlockState().setValue(JetBlock.FACING, Direction.NORTH);
        BlockPos far = h.absolutePos(new BlockPos(4, 2, 4)).offset(2_000_000, 0, 0);
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(far);
        if (level.hasChunk(chunk.x, chunk.z)) {
            h.fail("the far chunk is not loaded before the test");
            return;
        }
        if (medium.loaded(level, far, state) || medium.toBuilt(level, far, state) || level.hasChunk(chunk.x, chunk.z)) {
            h.fail("a jet whose cells are not loaded is not re-formed, and its chunk is not loaded to look");
            return;
        }
        h.succeed();
    }
}
