package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.DualThrottleBlock;
import com.mrgregles.bsp_mobile.construct.DualThrottleBlockEntity;
import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-50h (D306): a Dual Throttle pasted mirrored (a structure template, as a structure block, {@code /mobile paste}
 * and a Create schematic place one) shows each lever's level, HOLD, channel and target on the mirrored side; pasted
 * turned, each keeps its own side; two mirrors cancel; an old save's Dual Throttle reads unmirrored; a mirrored one is
 * worked by hand and by the screen on the lever where it stands.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class DualThrottleMirrorGameTests {
    /** The two levers' settings as seen on each side: level, HOLD, channel, target. */
    private record Sides(String left, String right) {
        static Sides of(DualThrottleBlockEntity be) {
            return new Sides(one(be, DualThrottleBlock.LEFT), one(be, DualThrottleBlock.RIGHT));
        }

        static String one(DualThrottleBlockEntity be, int lever) {
            return be.level(lever) + "/" + be.hold(lever) + "/" + be.channel(lever) + "/" + (int) be.holdY(lever);
        }
    }

    /** A Dual Throttle at {@code at} facing {@code facing}: the left lever at 7 on channel 3 holding 80, the right at 2 on channel 9. */
    private static DualThrottleBlockEntity setUp(ServerLevel level, BlockPos at, Direction facing) {
        level.setBlock(at, ModBlocks.DUAL_THROTTLES.get(1).get().defaultBlockState().setValue(DualThrottleBlock.FACING, facing), 3);
        DualThrottleBlockEntity be = (DualThrottleBlockEntity) level.getBlockEntity(at);
        be.setLevel(DualThrottleBlock.LEFT, 7);
        be.setChannel(DualThrottleBlock.LEFT, 3);
        be.setHold(DualThrottleBlock.LEFT, true, 80);
        be.setLevel(DualThrottleBlock.RIGHT, 2);
        be.setChannel(DualThrottleBlock.RIGHT, 9);
        return be;
    }

    /** Copies the block at {@code from} into a template and places it at {@code to} by {@code settings}, as a paste does. */
    private static DualThrottleBlockEntity paste(ServerLevel level, BlockPos from, BlockPos to, StructurePlaceSettings settings) {
        StructureTemplate t = new StructureTemplate();
        t.fillFromWorld(level, from, new Vec3i(1, 1, 1), false, null);
        t.placeInWorld(level, to, to, settings, level.getRandom(), 2);
        return level.getBlockEntity(to) instanceof DualThrottleBlockEntity be ? be : null;
    }

    /** True when a lever on the left of a block facing {@code facing} is, after {@code mirror}, on the left of the mirrored block. */
    private static boolean staysLeft(Direction facing, Mirror mirror) {
        return mirror.mirror(facing.getCounterClockWise()) == mirror.mirror(facing).getCounterClockWise();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_mirrored_paste_puts_each_levers_settings_on_the_mirrored_side(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos from = h.absolutePos(new BlockPos(1, 2, 1)), to = h.absolutePos(new BlockPos(6, 2, 6));
        for (Direction facing : List.of(Direction.NORTH, Direction.EAST)) {
            for (Mirror m : List.of(Mirror.FRONT_BACK, Mirror.LEFT_RIGHT)) {
                Sides before = Sides.of(setUp(level, from, facing));
                DualThrottleBlockEntity be = paste(level, from, to, new StructurePlaceSettings().setMirror(m));
                if (be == null) {
                    h.fail(facing + " " + m + ": the paste places a Dual Throttle");
                    return;
                }
                BlockState s = level.getBlockState(to);
                Sides after = Sides.of(be);
                boolean left = staysLeft(facing, m); // false for every mirror: a mirror swaps left and right
                Sides want = left ? before : new Sides(before.right(), before.left());
                if (left || s.getValue(DualThrottleBlock.FACING) != m.mirror(facing) || !s.getValue(DualThrottleBlock.MIRRORED) || !after.equals(want)) {
                    h.fail(facing + " " + m + ": the left lever's settings move to the right and back (" + before + " became " + after + ", " + s + ")");
                    return;
                }
                // worked where it stands: the left lever is the one on the left now
                DualThrottleBlock.act(level, to, DualThrottleBlock.LEFT, ThrottleBlock.Action.LEVEL, 5);
                if (be.level(DualThrottleBlock.LEFT) != 5 || be.level(DualThrottleBlock.RIGHT) != 7 || !be.hold(DualThrottleBlock.RIGHT)) {
                    h.fail(facing + " " + m + ": the screen's left lever moves the lever on the left: " + Sides.of(be));
                    return;
                }
                // saved and pasted again unmirrored: still on the same sides
                BlockPos again = to.above(2);
                DualThrottleBlockEntity copy = paste(level, to, again, new StructurePlaceSettings());
                if (copy == null || !Sides.of(copy).equals(Sides.of(be)) || !level.getBlockState(again).getValue(DualThrottleBlock.MIRRORED)) {
                    h.fail(facing + " " + m + ": a mirrored Dual Throttle copied as it is keeps its sides");
                    return;
                }
                for (BlockPos p : List.of(from, to, again)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_turned_paste_keeps_each_lever_on_its_side_and_two_mirrors_cancel(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos from = h.absolutePos(new BlockPos(1, 2, 1)), to = h.absolutePos(new BlockPos(6, 2, 6));
        for (Rotation r : List.of(Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90)) {
            Sides before = Sides.of(setUp(level, from, Direction.NORTH));
            DualThrottleBlockEntity be = paste(level, from, to, new StructurePlaceSettings().setRotation(r));
            if (be == null || level.getBlockState(to).getValue(DualThrottleBlock.MIRRORED) || !Sides.of(be).equals(before)
                    || level.getBlockState(to).getValue(DualThrottleBlock.FACING) != r.rotate(Direction.NORTH)) {
                h.fail(r + ": turned, each lever keeps its side: " + before + " became " + (be == null ? "nothing" : Sides.of(be)));
                return;
            }
            level.setBlock(from, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(to, Blocks.AIR.defaultBlockState(), 3);
        }
        BlockState s = ModBlocks.DUAL_THROTTLES.get(0).get().defaultBlockState();
        if (s.mirror(Mirror.FRONT_BACK).mirror(Mirror.LEFT_RIGHT).getValue(DualThrottleBlock.MIRRORED) || s.rotate(Rotation.CLOCKWISE_90).getValue(DualThrottleBlock.MIRRORED)
                || s.mirror(Mirror.NONE) != s) {
            h.fail("two mirrors cancel; a turn and no mirror change nothing");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void an_old_dual_throttle_reads_unmirrored(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        CompoundTag saved = new CompoundTag();
        saved.putString("Name", BSPMobile.MODID + ":mobile_dual_throttle_t1");
        CompoundTag props = new CompoundTag();
        props.putString("facing", "west");
        saved.put("Properties", props);
        BlockState read = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), saved);
        if (!read.is(ModBlocks.DUAL_THROTTLES.get(0).get()) || read.getValue(DualThrottleBlock.MIRRORED) || read.getValue(DualThrottleBlock.FACING) != Direction.WEST) {
            h.fail("an old save's Dual Throttle (no mirrored) reads facing west, unmirrored: " + read);
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(at, read, 3);
        DualThrottleBlockEntity be = (DualThrottleBlockEntity) level.getBlockEntity(at);
        CompoundTag data = new CompoundTag();
        data.putIntArray("Levels", new int[]{4, 8});
        data.putIntArray("Channels", new int[]{1, 2});
        be.load(data);
        if (be.level(DualThrottleBlock.LEFT) != 4 || be.channel(DualThrottleBlock.RIGHT) != 2) {
            h.fail("its saved levers stay on their sides: " + Sides.of(be));
            return;
        }
        h.succeed();
    }
}
