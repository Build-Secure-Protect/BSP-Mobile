package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.client.FaderLayout;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import com.mrgregles.bsp_mobile.construct.ThrottleBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-50a (D280 to D286): the Throttle Bank on the T1 throttle. Levers side by side, facing the same way at the same
 * height, join into a row of up to three ({@code across} first, middle, last from the left looking along their facing);
 * a fourth starts a bank of its own; a lever facing another way or standing in front stays alone; breaking one re-forms
 * the rest; each lever keeps its own channel, level and HOLD; an old throttle (its save without {@code across}, or the
 * stand-in under its old id) loads as a lone lever and joins its neighbours when it renews.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class ThrottleBankGameTests {
    private static BlockState lever(Direction facing) {
        return ModBlocks.MOBILE_THROTTLE.get().defaultBlockState().setValue(ThrottleBlock.FACING, facing);
    }

    private static Grown.Place across(GameTestHelper h, BlockPos rel) {
        return h.getLevel().getBlockState(h.absolutePos(rel)).getValue(Grown.ACROSS);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void levers_side_by_side_form_a_bank_of_up_to_three(GameTestHelper h) {
        // facing north, the left is west: x 4 is first, x 6 last
        BlockPos a = new BlockPos(4, 2, 4), b = new BlockPos(5, 2, 4), c = new BlockPos(6, 2, 4), d = new BlockPos(7, 2, 4);
        h.setBlock(a, lever(Direction.NORTH));
        if (across(h, a) != Grown.Place.SINGLE) {
            h.fail("a lone lever is single: " + across(h, a));
            return;
        }
        h.setBlock(b, lever(Direction.NORTH));
        h.setBlock(c, lever(Direction.NORTH));
        if (across(h, a) != Grown.Place.FIRST || across(h, b) != Grown.Place.MIDDLE || across(h, c) != Grown.Place.LAST) {
            h.fail("three levers are first, middle, last from the left: " + across(h, a) + " " + across(h, b) + " " + across(h, c));
            return;
        }
        h.setBlock(d, lever(Direction.NORTH));
        if (across(h, a) != Grown.Place.FIRST || across(h, c) != Grown.Place.LAST || across(h, d) != Grown.Place.SINGLE) {
            h.fail("a fourth lever starts a bank of its own (D283): " + across(h, a) + " " + across(h, c) + " " + across(h, d));
            return;
        }
        // facing south the left is east, so the same row reads the other way
        BlockPos s1 = new BlockPos(4, 2, 10), s2 = new BlockPos(5, 2, 10);
        h.setBlock(s1, lever(Direction.SOUTH));
        h.setBlock(s2, lever(Direction.SOUTH));
        if (across(h, s1) != Grown.Place.LAST || across(h, s2) != Grown.Place.FIRST) {
            h.fail("facing south, the east lever is first: " + across(h, s1) + " " + across(h, s2));
            return;
        }
        BlockState first = h.getLevel().getBlockState(h.absolutePos(a));
        if (first.mirror(Mirror.FRONT_BACK).getValue(Grown.ACROSS) != Grown.Place.LAST) {
            h.fail("a mirrored bank reads from the other end");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void levers_facing_another_way_or_in_front_stay_their_own(GameTestHelper h) {
        BlockPos a = new BlockPos(4, 2, 4), turned = new BlockPos(5, 2, 4), front = new BlockPos(4, 2, 3), above = new BlockPos(4, 3, 4);
        h.setBlock(a, lever(Direction.NORTH));
        h.setBlock(turned, lever(Direction.EAST));
        h.setBlock(front, lever(Direction.NORTH));
        h.setBlock(above, lever(Direction.NORTH));
        for (BlockPos p : List.of(a, turned, front, above)) {
            if (across(h, p) != Grown.Place.SINGLE) {
                h.fail("a lever facing another way, in front or above joins nothing (D282): " + p + " " + across(h, p));
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void breaking_a_lever_reforms_the_rest(GameTestHelper h) {
        // facing west, the row runs north to south
        BlockPos a = new BlockPos(4, 2, 4), b = new BlockPos(4, 2, 5), c = new BlockPos(4, 2, 6);
        for (BlockPos p : List.of(a, b, c)) {
            h.setBlock(p, lever(Direction.WEST));
        }
        h.setBlock(b, Blocks.AIR);
        if (across(h, a) != Grown.Place.SINGLE || across(h, c) != Grown.Place.SINGLE) {
            h.fail("without the middle lever the two ends stand alone: " + across(h, a) + " " + across(h, c));
            return;
        }
        h.setBlock(c, Blocks.AIR);
        h.setBlock(b, lever(Direction.WEST));
        // facing west, the left is south: the higher z is first
        if (across(h, b) != Grown.Place.FIRST || across(h, a) != Grown.Place.LAST) {
            h.fail("a lever put back joins again: " + across(h, a) + " " + across(h, b));
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_lever_in_a_bank_keeps_its_own_channel_level_and_hold(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos a = new BlockPos(4, 2, 4), b = new BlockPos(5, 2, 4), c = new BlockPos(6, 2, 4);
        h.setBlock(a, lever(Direction.NORTH).setValue(Channels.CONTROL_CHANNEL, 1).setValue(ThrottleBlock.LEVEL, 3));
        h.setBlock(b, lever(Direction.NORTH).setValue(Channels.CONTROL_CHANNEL, 2).setValue(ThrottleBlock.LEVEL, 6));
        h.setBlock(c, lever(Direction.NORTH).setValue(Channels.CONTROL_CHANNEL, 3));
        BlockPos pa = h.absolutePos(a), pb = h.absolutePos(b), pc = h.absolutePos(c);
        ThrottleBlock.act(level, pb, ThrottleBlock.Action.LEVEL, 9);
        ThrottleBlock.act(level, pc, ThrottleBlock.Action.HOLD, 1);
        Channels.Bus bus = Channels.read(level, List.of(pa, pb, pc));
        if (bus.values()[1] != 0.3f || bus.values()[2] != 0.9f || bus.holdMask() != 1 << 3) {
            h.fail("each lever drives its own channel (D281): " + bus.values()[1] + " " + bus.values()[2] + " " + bus.holdMask());
            return;
        }
        if (level.getBlockState(pa).getValue(ThrottleBlock.LEVEL) != 3 || level.getBlockState(pc).getValue(ThrottleBlock.LEVEL) != 0
                || level.getBlockState(pa).getValue(ThrottleBlock.HOLD) || level.getBlockState(pb).getValue(ThrottleBlock.HOLD)) {
            h.fail("moving one lever leaves its neighbours where they were");
            return;
        }
        if (across(h, a) != Grown.Place.FIRST || across(h, b) != Grown.Place.MIDDLE || across(h, c) != Grown.Place.LAST) {
            h.fail("working the levers keeps the bank: " + across(h, a) + " " + across(h, b) + " " + across(h, c));
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void an_old_throttle_loads_alone_and_joins_its_neighbours_when_it_renews(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // an old save's state carries no across: it reads as a lone lever, the rest as it was
        CompoundTag saved = new CompoundTag();
        saved.putString("Name", BSPMobile.MODID + ":mobile_throttle_t1");
        CompoundTag props = new CompoundTag();
        props.putString("facing", "east");
        props.putString("level", "4");
        props.putString("channel", "6");
        saved.put("Properties", props);
        BlockState read = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), saved);
        if (!read.is(ModBlocks.MOBILE_THROTTLE.get()) || read.getValue(Grown.ACROSS) != Grown.Place.SINGLE || read.getValue(ThrottleBlock.FACING) != Direction.EAST
                || read.getValue(ThrottleBlock.LEVEL) != 4 || read.getValue(Channels.CONTROL_CHANNEL) != 6) {
            h.fail("an old save's throttle loads as a lone lever with what it had (D285): " + read);
            return;
        }
        BlockPos a = new BlockPos(4, 2, 4), b = new BlockPos(5, 2, 4), old = new BlockPos(6, 2, 4);
        h.setBlock(a, lever(Direction.NORTH));
        h.setBlock(b, lever(Direction.NORTH));
        BlockPos po = h.absolutePos(old);
        level.setBlock(po, ModBlocks.RENAMED_THROTTLE.get().defaultBlockState().setValue(ThrottleBlock.FACING, Direction.NORTH)
                .setValue(Channels.CONTROL_CHANNEL, 5).setValue(ThrottleBlock.HOLD, true), 3);
        ((ThrottleBlockEntity) level.getBlockEntity(po)).setHoldY(90);
        if (across(h, b) != Grown.Place.LAST) {
            h.fail("the stand-in does not join before it renews: " + across(h, b));
            return;
        }
        Waits.afterTicking(h, 1, () -> Waits.pollThen(h, 40, () -> level.getBlockState(po).is(ModBlocks.MOBILE_THROTTLE.get()), () -> {
            BlockState t = level.getBlockState(po);
            if (across(h, a) != Grown.Place.FIRST || across(h, b) != Grown.Place.MIDDLE || t.getValue(Grown.ACROSS) != Grown.Place.LAST) {
                h.fail("the renewed lever joins the bank: " + across(h, a) + " " + across(h, b) + " " + t.getValue(Grown.ACROSS));
                return;
            }
            if (t.getValue(Channels.CONTROL_CHANNEL) != 5 || !t.getValue(ThrottleBlock.HOLD)
                    || !(level.getBlockEntity(po) instanceof ThrottleBlockEntity be) || be.holdY() != 90) {
                h.fail("it keeps its channel, HOLD and hold height: " + t);
                return;
            }
            h.succeed();
        }, () -> h.fail("the stand-in becomes the T1 throttle: " + level.getBlockState(po))));
    }

    /** MB-50b: the bank screen's levers, left to right as they stand (looking along their facing). */
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_bank_lists_its_levers_left_to_right(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos a = new BlockPos(4, 2, 4), b = new BlockPos(5, 2, 4), c = new BlockPos(6, 2, 4), d = new BlockPos(7, 2, 4);
        for (BlockPos p : List.of(a, b, c, d)) {
            h.setBlock(p, lever(Direction.NORTH));
        }
        List<BlockPos> row = ThrottleBlock.bank(level, h.absolutePos(b));
        if (!row.equals(List.of(h.absolutePos(a), h.absolutePos(b), h.absolutePos(c)))) {
            h.fail("facing north, the bank reads west to east: " + row);
            return;
        }
        if (ThrottleBlock.bank(level, h.absolutePos(d)).size() != 1 || ThrottleBlock.bank(level, h.absolutePos(new BlockPos(4, 2, 8))).size() != 0) {
            h.fail("the fourth lever is a bank of one; a block that is not a throttle has none");
            return;
        }
        BlockPos s1 = new BlockPos(4, 2, 10), s2 = new BlockPos(5, 2, 10);
        h.setBlock(s1, lever(Direction.SOUTH));
        h.setBlock(s2, lever(Direction.SOUTH));
        if (!ThrottleBlock.bank(level, h.absolutePos(s1)).equals(List.of(h.absolutePos(s2), h.absolutePos(s1)))) {
            h.fail("facing south, the bank reads east to west: " + ThrottleBlock.bank(level, h.absolutePos(s1)));
            return;
        }
        h.succeed();
    }

    /** MB-50b (D287): the faders' layout fits a bank of 1 to 9 in the smallest window and finds what is clicked. */
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_fader_layout_fits_every_bank_and_finds_its_controls(GameTestHelper h) {
        for (int n = 1; n <= 9; n++) {
            int w = FaderLayout.width(n);
            if (w > 300 || FaderLayout.H > 230 || FaderLayout.columnX(n, 0) < 4 || FaderLayout.columnX(n, n - 1) + FaderLayout.COL > w - 4) {
                h.fail("a bank of " + n + " fits a 320 x 240 window with its columns inside the panel: " + w);
                return;
            }
            for (int i = 0; i < n; i++) {
                int mid = FaderLayout.middle(n, i);
                if (FaderLayout.columnAt(n, mid, FaderLayout.TRACK_TOP + 10) != i || FaderLayout.columnAt(n, mid, FaderLayout.KEYS_Y + 2) != -1) {
                    h.fail("lever " + i + " of " + n + " is found by its column, and the bottom line is no column");
                    return;
                }
            }
            int[] down = FaderLayout.targetDown(n), up = FaderLayout.targetUp(n), done = FaderLayout.done(n);
            if (down[0] + down[1] > up[0] || up[0] + up[1] > done[0] || done[0] + done[1] > w - 4 || down[0] < w / 2) {
                h.fail("the bottom keys of a bank of " + n + " stand apart, inside the panel, on its right half");
                return;
            }
        }
        if (FaderLayout.partAt(FaderLayout.CHIP_Y + 2) != FaderLayout.Part.CHIP || FaderLayout.partAt(FaderLayout.LAMP_Y + 1) != FaderLayout.Part.HOLD
                || FaderLayout.partAt(FaderLayout.TRACK_TOP + 20) != FaderLayout.Part.FADER || FaderLayout.partAt(FaderLayout.NUMBER_Y) != FaderLayout.Part.COLUMN) {
            h.fail("a click finds the chip, the lamp, the fader or just the column");
            return;
        }
        if (FaderLayout.levelAt(FaderLayout.TRACK_TOP - 5) != 10 || FaderLayout.levelAt(FaderLayout.TRACK_TOP + FaderLayout.TRACK_H + 5) != 0) {
            h.fail("past the head of the track is 10, past its foot 0");
            return;
        }
        for (int l = 0; l <= 10; l++) {
            if (FaderLayout.levelAt(FaderLayout.knobY(l) + 3) != l) {
                h.fail("a knob drawn at level " + l + " reads back as " + FaderLayout.levelAt(FaderLayout.knobY(l) + 3));
                return;
            }
        }
        if (FaderLayout.LAMP_Y + FaderLayout.LAMP_H >= FaderLayout.LINE_Y || FaderLayout.VALUE_Y + 8 > FaderLayout.CHIP_Y) {
            h.fail("the rows of a column do not run into each other or the bottom line");
            return;
        }
        h.succeed();
    }
}
