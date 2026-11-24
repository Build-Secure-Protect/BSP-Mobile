package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.JetPartBlock;
import com.mrgregles.bsp_mobile.construct.JetSize;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** MB-14a: the jet engine family (D75 to D78): the multiblocks' footprints, placing, breaking as one, and counting by size. */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class JetGameTests {
    private static final BlockPos AT = new BlockPos(8, 2, 8);

    /** How many jet blocks of any size, controller or filler, stand in the box. */
    private static int jetBlocks(ServerLevel level, BlockPos min, BlockPos max) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            var block = level.getBlockState(p).getBlock();
            if (block instanceof JetBlock || block instanceof JetPartBlock) {
                n++;
            }
        }
        return n;
    }

    private static int dropped(ServerLevel level, AABB box, JetSize size) {
        int n = 0;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, box)) {
            if (e.getItem().getItem() == ModBlocks.jetItem(size)) {
                n += e.getItem().getCount();
            }
        }
        return n;
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_multiblock_jet_fills_its_footprint_away_from_its_placer_and_refuses_a_blocked_one(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos ctrl = h.absolutePos(AT);
        // facing east: the exhaust east, the engine extends east of the block placed; the Medium's columns go south of it
        if (!JetBlock.place(level, ctrl, Direction.EAST, JetSize.MEDIUM)) {
            h.fail("a free footprint must take the Medium");
            return;
        }
        List<BlockPos> cells = JetSize.MEDIUM.offsets();
        for (int i = 0; i < cells.size(); i++) {
            BlockPos p = JetSize.MEDIUM.cell(ctrl, i, Direction.EAST);
            BlockState s = level.getBlockState(p);
            if (i == 0) {
                if (!(s.getBlock() instanceof JetBlock jet) || jet.size() != JetSize.MEDIUM || s.getValue(JetBlock.FACING) != Direction.EAST) {
                    h.fail("the controller must stand where the item was placed, facing east: " + s);
                    return;
                }
            } else {
                if (!(s.getBlock() instanceof JetPartBlock part) || part.size() != JetSize.MEDIUM || s.getValue(part.slice()) != i
                        || !part.controllerPos(p, s).equals(ctrl)) {
                    h.fail("cell " + i + " at " + p.subtract(ctrl) + " must be the Medium's filler " + i + " pointing at its controller: " + s);
                    return;
                }
            }
        }
        // the local frame turned east: local (1, 0, 0) is south, local (0, 0, -1) is east
        if (!JetSize.MEDIUM.cell(ctrl, 1, Direction.EAST).equals(ctrl.south()) || !JetSize.MEDIUM.cell(ctrl, 4, Direction.EAST).equals(ctrl.east())) {
            h.fail("the engine must extend away from the placer: " + JetSize.MEDIUM.cell(ctrl, 4, Direction.EAST).subtract(ctrl));
            return;
        }
        if (jetBlocks(level, ctrl.offset(-1, -1, -1), ctrl.offset(3, 2, 2)) != 12) {
            h.fail("the Medium is twelve blocks");
            return;
        }
        // a second Medium over the first, and a Large whose footprint crosses it, are refused; one beside it fits
        if (JetBlock.place(level, ctrl.above(), Direction.EAST, JetSize.MEDIUM) || JetBlock.place(level, ctrl.offset(-2, 0, 0), Direction.EAST, JetSize.LARGE)) {
            h.fail("a footprint that is not free must be refused");
            return;
        }
        if (!ModBlocks.jet(JetSize.LARGE).fits(level, ctrl.offset(0, 0, -4), Direction.EAST, Direction.NORTH)) {
            h.fail("a free footprint beside it must fit");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void breaking_any_block_of_a_multiblock_jet_drops_its_item_once_and_removes_the_whole(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos ctrl = h.absolutePos(AT);
        AABB box = new AABB(ctrl).inflate(8);
        JetBlock.place(level, ctrl, Direction.NORTH, JetSize.MEDIUM);
        // a filler at the far end is mined (or knocked off): the whole engine goes and one item drops
        level.destroyBlock(JetSize.MEDIUM.cell(ctrl, 11, Direction.NORTH), true);
        Waits.afterTicking(h, 5, () -> {
            if (jetBlocks(level, ctrl.offset(-6, -1, -6), ctrl.offset(6, 4, 6)) != 0) {
                h.fail("every block of the engine must go with the filler");
                return;
            }
            if (dropped(level, box, JetSize.MEDIUM) != 1) {
                h.fail("exactly one Medium must drop, dropped " + dropped(level, box, JetSize.MEDIUM));
                return;
            }
            level.getEntitiesOfClass(ItemEntity.class, box).forEach(ItemEntity::discard);
            // the controller of a Large mined: the fillers go, one item drops
            JetBlock.place(level, ctrl, Direction.WEST, JetSize.LARGE);
            if (jetBlocks(level, ctrl.offset(-6, -1, -6), ctrl.offset(6, 4, 6)) != 45) {
                h.fail("the Large is forty-five blocks");
                return;
            }
            level.destroyBlock(ctrl, true);
            h.runAfterDelay(5, () -> {
                if (jetBlocks(level, ctrl.offset(-6, -1, -6), ctrl.offset(6, 4, 6)) != 0) {
                    h.fail("every filler must go with the controller");
                    return;
                }
                if (dropped(level, box, JetSize.LARGE) != 1) {
                    h.fail("exactly one Large must drop, dropped " + dropped(level, box, JetSize.LARGE));
                    return;
                }
                h.succeed();
            });
        });
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void jets_are_counted_by_size_at_their_controllers_and_add_their_own_power(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = h.absolutePos(AT);
        level.setBlock(core, ModBlocks.MOBILE_CORE.get().defaultBlockState(), 3);
        level.setBlock(core.west(), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        JetBlock.place(level, core.east(), Direction.NORTH, JetSize.MEDIUM);        // touches the core
        JetBlock.place(level, core.west(2), Direction.NORTH, JetSize.SMALL);
        Gather.Result g = Gather.gather(level, core, 200);
        Parts p = CoreService.aboard(level, g).parts();
        if (p.jets() != 1 || p.jetsMedium() != 1 || p.jetsLarge() != 0 || p.jetsAll() != 2 || p.blocks() != 1 + 1 + 12 + 1) {
            h.fail("one Small and one Medium, fourteen blocks with the core and the plank: " + p);
            return;
        }
        double thrust = 1000 * (MobileConfig.partsJetThrust() + MobileConfig.partsJetMediumThrust());
        double sum = p.thrusters().stream().mapToDouble(com.mrgregles.bsp_mobile.construct.Drive.Part::force).sum();
        if (Math.abs(sum - thrust) > 1e-6 || p.thrust(Direction.SOUTH) != thrust) {
            h.fail("each size pushes with its own thrust, toward its intake (south for jets facing north): " + sum + " / " + p.thrust(Direction.SOUTH));
            return;
        }
        if (JetSize.MEDIUM.blocks() != 12 || JetSize.LARGE.blocks() != 45 || JetSize.SMALL.blocks() != 1 || JetSize.LARGE.offsets().get(0) != BlockPos.ZERO) {
            h.fail("the sizes' cells");
            return;
        }
        h.succeed();
    }

    /**
     * MB-15a (D97): a jet placed looking down hangs below its controller and pushes up; one placed looking up stands
     * above it. Every filler finds its controller through the facing and the roll, and still does after the whole engine
     * is turned a quarter (as a release sets a construct down turned), so the cells and the blockstates agree.
     */
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_jet_placed_vertically_hangs_below_lifts_and_turns_with_its_roll(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos ctrl = h.absolutePos(new BlockPos(10, 8, 10));
        if (!JetBlock.place(level, ctrl, Direction.DOWN, Direction.EAST, JetSize.LARGE)) {
            h.fail("a Large facing down must fit in the air");
            return;
        }
        for (int i = 1; i < JetSize.LARGE.blocks(); i++) {
            BlockPos p = JetSize.LARGE.cell(ctrl, i, Direction.DOWN, Direction.EAST);
            if (p.getY() > ctrl.getY() || p.getY() < ctrl.getY() - 4) {
                h.fail("a jet facing down extends downward: cell " + i + " at " + p.subtract(ctrl));
                return;
            }
            BlockState st = level.getBlockState(p);
            if (!(st.getBlock() instanceof JetPartBlock part) || !part.controllerPos(p, st).equals(ctrl)) {
                h.fail("cell " + i + " must be a filler that finds its controller: " + st);
                return;
            }
        }
        Gather.Result g = Gather.gather(level, ctrl, 200);
        Parts parts = CoreService.aboard(level, g).parts();
        com.mrgregles.bsp_mobile.construct.Drive.Part push = parts.thrusters().isEmpty() ? null : parts.thrusters().get(0);
        if (push == null || push.dy() != 1 || Math.abs(push.y() - (ctrl.getY() - 1.5)) > 1e-9 || !parts.hasLift()) {
            h.fail("a jet facing down pushes up from its middle, two blocks below the controller's centre: " + push);
            return;
        }
        // turned a quarter about the controller, as a release does: the cells follow the roll
        for (int i = 1; i < JetSize.LARGE.blocks(); i++) {
            BlockPos local = JetSize.rotate(JetSize.LARGE.offsets().get(i), Direction.DOWN, Direction.EAST);
            BlockPos turned = local.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
            BlockState st = level.getBlockState(ctrl.offset(local)).rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
            if (!((JetPartBlock) st.getBlock()).controllerPos(ctrl.offset(turned), st).equals(ctrl)) {
                h.fail("after a quarter turn cell " + i + " must still find its controller");
                return;
            }
        }
        level.destroyBlock(ctrl, false);
        // facing up: above the controller
        BlockPos up = h.absolutePos(new BlockPos(4, 2, 4));
        if (!JetBlock.place(level, up, Direction.UP, Direction.SOUTH, JetSize.MEDIUM)) {
            h.fail("a Medium facing up must fit");
            return;
        }
        for (int i = 1; i < JetSize.MEDIUM.blocks(); i++) {
            BlockPos p = JetSize.MEDIUM.cell(up, i, Direction.UP, Direction.SOUTH);
            if (p.getY() < up.getY() || !(level.getBlockState(p).getBlock() instanceof JetPartBlock)) {
                h.fail("a jet facing up extends upward: cell " + i + " at " + p.subtract(up));
                return;
            }
        }
        level.destroyBlock(up, false);
        h.succeed();
    }
}
