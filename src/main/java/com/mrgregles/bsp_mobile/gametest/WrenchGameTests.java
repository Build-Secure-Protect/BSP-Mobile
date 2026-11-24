package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.EngineersWrenchItem;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.JetSize;
import com.mrgregles.bsp_mobile.construct.PontoonBlock;
import com.mrgregles.bsp_mobile.construct.Wrench;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-19a: the Engineer's Wrench. It puts a whole engine (or a jet through any block) on a channel and remembers it;
 * a passive part has no channel but a pontoon hull's look cycles; from T2 it points a whole engine; nothing happens out
 * of its reach or without a wrench in hand.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class WrenchGameTests {
    private static ItemStack wrench(int tier) {
        return new ItemStack(ModBlocks.ENGINEERS_WRENCHES.get(tier - 1).get());
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_wrench_sets_channels_looks_and_engines_within_its_reach_and_tier(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos stand = h.absolutePos(new BlockPos(6, 2, 6));
        player.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        h.setBlock(new BlockPos(4, 2, 4), ModBlocks.MOBILE_ENGINE.get());
        h.setBlock(new BlockPos(4, 2, 5), ModBlocks.MOBILE_ENGINE.get());
        BlockPos engine = h.absolutePos(new BlockPos(4, 2, 4)), other = h.absolutePos(new BlockPos(4, 2, 5));
        if (Wrench.apply(player, engine, Wrench.Action.CHANNEL, 5) == null) {
            h.fail("without a wrench in hand, nothing happens");
            return;
        }
        ItemStack t1 = wrench(1);
        player.setItemInHand(InteractionHand.MAIN_HAND, t1);
        if (Wrench.apply(player, engine, Wrench.Action.CHANNEL, 5) != null || Channels.of(level, other, level.getBlockState(other)) != 5
                || EngineersWrenchItem.lastChannel(t1) != 5) {
            h.fail("a T1 wrench puts the whole engine on channel 5 and remembers it: " + Channels.of(level, other, level.getBlockState(other)));
            return;
        }
        if (Wrench.apply(player, engine, Wrench.Action.FACE, Direction.UP.get3DDataValue()) == null || level.getBlockState(engine).getValue(EngineBlock.FACING) != Direction.NORTH) {
            h.fail("a T1 wrench cannot point an engine");
            return;
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench(2));
        if (Wrench.apply(player, engine, Wrench.Action.FACE, Direction.UP.get3DDataValue()) != null || level.getBlockState(other).getValue(EngineBlock.FACING) != Direction.UP
                || level.getBlockState(engine).getValue(EngineBlock.FACING) != Direction.UP
                // facing up, its top north: the two tiles lie along its top, one tile thick that way, so they part
                || Wrench.apply(player, engine, Wrench.Action.TURN, 0) != null || level.getBlockState(engine).getValue(EngineBlock.TURN) != 1
                || Channels.of(level, engine, level.getBlockState(engine)) != 5) {
            h.fail("a T2 wrench points the whole engine up, then turns a tile a quarter, keeping its channel: " + level.getBlockState(engine));
            return;
        }
        // a jet through its filler, on its controller
        BlockPos jet = h.absolutePos(new BlockPos(8, 2, 8));
        JetBlock.place(level, jet, Direction.NORTH, JetSize.MEDIUM);
        if (Wrench.apply(player, JetSize.MEDIUM.cell(jet, 5, Direction.NORTH), Wrench.Action.CHANNEL, 3) != null || level.getBlockState(jet).getValue(Channels.PART_CHANNEL) != 3) {
            h.fail("a jet's filler sets the controller's channel");
            return;
        }
        // a pontoon: no channel, but its hull's look
        h.setBlock(new BlockPos(4, 2, 8), ModBlocks.MOBILE_FLOATER.get());
        h.setBlock(new BlockPos(5, 2, 8), ModBlocks.MOBILE_FLOATER.get());
        BlockPos pontoon = h.absolutePos(new BlockPos(4, 2, 8));
        if (Wrench.apply(player, pontoon, Wrench.Action.CHANNEL, 1) == null || Wrench.apply(player, pontoon, Wrench.Action.LOOK, 0) != null
                || h.getBlockState(new BlockPos(5, 2, 8)).getValue(PontoonBlock.STYLE) != PontoonBlock.Style.SPONSON) {
            h.fail("a pontoon takes no channel, and its whole hull turns sponson");
            return;
        }
        // out of reach: a T2 reaches 6 blocks
        player.setPos(stand.getX() + 20, stand.getY(), stand.getZ());
        if (Wrench.apply(player, engine, Wrench.Action.CHANNEL, 7) == null || Channels.of(level, engine, level.getBlockState(engine)) != 5) {
            h.fail("twenty blocks off, nothing happens");
            return;
        }
        h.succeed();
    }

    /**
     * MB-22f (audit F2): the wrench's pop-up sits beside the crosshair and never over it, inside the window, at every
     * scaled size from the smallest (320 × 240) up, with and without the engine's extra row.
     */
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_wrench_popup_keeps_the_crosshair_clear(GameTestHelper h) {
        int[][] screens = {{320, 240}, {455, 256}, {480, 270}, {640, 360}, {960, 540}, {1920, 1080}};
        for (int[] sc : screens) {
            for (int ph : new int[]{74, 88}) {
                int[] at = com.mrgregles.bsp_mobile.client.PopupPlace.place(sc[0], sc[1], 184, ph);
                boolean inside = at[0] >= 4 && at[1] >= 4 && at[0] + 184 <= sc[0] - 4 && at[1] + ph <= sc[1] - 4;
                if (!inside || !com.mrgregles.bsp_mobile.client.PopupPlace.clearOfCentre(sc[0], sc[1], at[0], at[1], 184, ph)) {
                    h.fail("at " + sc[0] + "×" + sc[1] + " a 184×" + ph + " pop-up at " + at[0] + "," + at[1] + " must lie inside the window and off the crosshair");
                    return;
                }
            }
        }
        h.succeed();
    }
}
