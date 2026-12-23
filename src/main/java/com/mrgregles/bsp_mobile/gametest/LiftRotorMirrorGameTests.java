package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.LiftRotorBlock;
import com.mrgregles.bsp_mobile.construct.LiftRotorPartBlock;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * MB-30k (B206's last gap): a Lift Rotor's or a Coaxial's base, built from a corner, saved as a structure and pasted
 * mirrored, turned, or both, in five facings, stays whole: every filler finds the controller, the controller's base is the
 * blocks that were pasted, the rotor lifts from their middle, and taking the controller away takes every filler with it.
 * A placed rotor (and an old save, which has no {@code flip}) is unflipped, and two mirrors undo each other.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class LiftRotorMirrorGameTests {
    private static final Object[][] PASTES = {
            {Mirror.LEFT_RIGHT, Rotation.NONE}, {Mirror.FRONT_BACK, Rotation.NONE}, {Mirror.NONE, Rotation.CLOCKWISE_90},
            {Mirror.LEFT_RIGHT, Rotation.CLOCKWISE_180}, {Mirror.FRONT_BACK, Rotation.COUNTERCLOCKWISE_90}};
    private static final Direction[][] FACINGS = {
            {Direction.UP, Direction.NORTH}, {Direction.UP, Direction.EAST}, {Direction.DOWN, Direction.WEST}, {Direction.NORTH, Direction.NORTH}, {Direction.EAST, Direction.NORTH}};

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_pasted_lift_rotor_keeps_its_base_whole_mirrored_or_turned(GameTestHelper h) {
        String fault = pasteAll(h, ModBlocks.MOBILE_LIFT_ROTOR.get(), ModBlocks.MOBILE_LIFT_ROTOR_PART.get());
        if (fault != null) {
            h.fail(fault);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_pasted_coaxial_lift_rotor_keeps_its_base_whole_mirrored_or_turned(GameTestHelper h) {
        String fault = pasteAll(h, ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL.get(), ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL_PART.get());
        if (fault != null) {
            h.fail(fault);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_placed_rotor_is_unflipped_and_two_mirrors_undo_each_other(GameTestHelper h) {
        BlockState placed = ModBlocks.MOBILE_LIFT_ROTOR.get().defaultBlockState();
        BlockState part = ModBlocks.MOBILE_LIFT_ROTOR_PART.get().state(Direction.UP, Direction.NORTH, 2);
        if (LiftRotorBlock.flipped(placed) || LiftRotorBlock.flipped(part)) {
            h.fail("a placed rotor and its fillers are unflipped, as an old save loads");
            return;
        }
        for (Mirror m : new Mirror[]{Mirror.LEFT_RIGHT, Mirror.FRONT_BACK}) {
            if (!LiftRotorBlock.flipped(placed.mirror(m)) || !placed.mirror(m).mirror(m).equals(placed) || !part.mirror(m).mirror(m).equals(part)) {
                h.fail("a mirror flips the base; a second mirror undoes it: " + m);
                return;
            }
        }
        if (LiftRotorBlock.flipped(placed.rotate(Rotation.CLOCKWISE_90)) || placed.mirror(Mirror.NONE) != placed) {
            h.fail("a turn, or no mirror, leaves the base as it was");
            return;
        }
        h.succeed();
    }

    /** Every facing through every paste; the first fault, or null. */
    private static String pasteAll(GameTestHelper h, LiftRotorBlock block, LiftRotorPartBlock part) {
        ServerLevel level = h.getLevel();
        BlockPos src = h.absolutePos(new BlockPos(4, 4, 4)), corner = src.offset(-2, -2, -2), dest = h.absolutePos(new BlockPos(14, 2, 14));
        for (Direction[] fr : FACINGS) {
            for (Object[] paste : PASTES) {
                if (!block.set(level, src, fr[0], fr[1])) {
                    return "it fits at the source: " + fr[0] + " " + fr[1];
                }
                StructureTemplate t = new StructureTemplate();
                t.fillFromWorld(level, corner, new Vec3i(5, 5, 5), false, Blocks.STRUCTURE_VOID);
                level.setBlock(src, Blocks.AIR.defaultBlockState(), 3);
                StructurePlaceSettings settings = new StructurePlaceSettings().setMirror((Mirror) paste[0]).setRotation((Rotation) paste[1]);
                t.placeInWorld(level, dest, dest, settings, level.getRandom(), 2);
                BlockPos ctrl = StructureTemplate.calculateRelativePosition(settings, src.subtract(corner)).offset(dest);
                String where = fr[0] + " roll " + fr[1] + ", pasted " + paste[0] + " " + paste[1] + ": ";
                BlockState s = level.getBlockState(ctrl);
                if (!s.is(block)) {
                    return where + "the controller lands where expected: " + s;
                }
                // the blocks pasted, found in the world
                Set<BlockPos> pasted = new HashSet<>();
                for (BlockPos p : BlockPos.betweenClosed(dest.offset(-5, -1, -5), dest.offset(5, 6, 5))) {
                    if (level.getBlockState(p).is(block) || level.getBlockState(p).is(part)) {
                        pasted.add(p.immutable());
                    }
                }
                List<BlockPos> cells = block.cells(ctrl, s);
                if (!LiftRotorBlock.whole(level, ctrl, s) || !pasted.equals(new HashSet<>(cells))) {
                    return where + "its base is the pasted blocks and whole: " + cells + " vs " + pasted;
                }
                for (int i = 1; i < cells.size(); i++) {
                    BlockState ps = level.getBlockState(cells.get(i));
                    if (!LiftRotorPartBlock.controllerPos(cells.get(i), ps).equals(ctrl)) {
                        return where + "every filler finds the controller: slice " + ps.getValue(LiftRotorPartBlock.SLICE);
                    }
                }
                List<Drive.Part> lift = Parts.count(level, pasted).thrusters();
                double mx = 0, my = 0, mz = 0;
                for (BlockPos c : pasted) {
                    mx += c.getX() + 0.5;
                    my += c.getY() + 0.5;
                    mz += c.getZ() + 0.5;
                }
                if (lift.size() != 1 || Math.abs(lift.get(0).x() - mx / 4) > 1e-9 || Math.abs(lift.get(0).y() - my / 4) > 1e-9 || Math.abs(lift.get(0).z() - mz / 4) > 1e-9) {
                    return where + "it lifts from the middle of the pasted base: " + lift;
                }
                level.setBlock(ctrl, Blocks.AIR.defaultBlockState(), 3);
                List<BlockPos> left = new ArrayList<>();
                for (BlockPos c : pasted) {
                    if (!level.getBlockState(c).isAir()) {
                        left.add(c);
                    }
                }
                if (!left.isEmpty()) {
                    return where + "taking the controller away takes every filler: " + left;
                }
            }
        }
        return null;
    }
}
