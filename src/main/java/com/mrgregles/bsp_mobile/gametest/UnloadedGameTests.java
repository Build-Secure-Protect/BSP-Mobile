package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.JetSize;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * D177 (B29): a construct reaching an area the server has not loaded is not assembled, and nothing of it is touched. The
 * tests stand far from every other, where only the chunks they force are loaded: a forced chunk keeps the two on either
 * side of it loaded too, and the third is not.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class UnloadedGameTests {
    private static final int TIMEOUT = 600, FAR = 4096, Y = 150;

    private static void force(ServerLevel level, int cx, int cz, boolean on) {
        level.setChunkForced(cx, cz, on);
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 3600)
    public void a_construct_reaching_an_unloaded_area_is_refused_whole_until_the_area_is_loaded(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        int cx = (o.getX() + FAR) >> 4, cz = o.getZ() >> 4;
        force(level, cx, cz, true);
        force(level, cx + 4, cz, true);
        // the first block of the chunk that will be unloaded, and the edge's middle row
        BlockPos edge = new BlockPos((cx + 3) << 4, Y, (cz << 4) + 8);
        BlockPos core = edge.west(6), far = edge.east(5);
        Runnable clean = () -> {
            force(level, cx, cz, false);
            force(level, cx + 4, cz, false);
        };
        Waits.pollThen(h, TIMEOUT, () -> level.isLoaded(core) && level.isLoaded(far), () -> {
            // the core on a deck that crosses the edge, and a Medium jet standing across it on the deck
            level.setBlockAndUpdate(core, ModBlocks.MOBILE_CORE.get().defaultBlockState());
            for (BlockPos p = core.below(); p.getX() <= far.getX(); p = p.east()) {
                level.setBlockAndUpdate(p, Blocks.STONE_BRICKS.defaultBlockState());
            }
            if (!JetBlock.place(level, edge.west(2), Direction.EAST, JetSize.MEDIUM)) {
                clean.run();
                h.fail("the Medium jet must fit across the edge");
                return;
            }
            Map<BlockPos, BlockState> built = new LinkedHashMap<>();
            for (BlockPos p : BlockPos.betweenClosed(core.offset(-3, -3, -5), far.offset(3, 5, 5))) {
                if (!level.getBlockState(p).isAir()) {
                    built.put(p.immutable(), level.getBlockState(p));
                }
            }
            boolean before = false, past = false;
            for (int i = 0; i < JetSize.MEDIUM.blocks(); i++) {
                int x = JetSize.MEDIUM.cell(edge.west(2), i, Direction.EAST).getX();
                before |= x < edge.getX();
                past |= x >= edge.getX();
            }
            Gather.Result whole = Gather.gather(level, core, 200);
            if (!before || !past || whole.unloaded() || !whole.ok() || whole.count() != built.size()) {
                clean.run();
                h.fail("loaded, the gather must take the whole, a jet across the edge aboard: " + whole.count() + " of " + built.size() + ", unloaded " + whole.unloaded());
                return;
            }
            force(level, cx + 4, cz, false);
            Waits.pollThen(h, TIMEOUT, () -> !level.isLoaded(edge), () -> {
                Gather.Result part = Gather.gather(level, core, 200);
                CoreService.Outcome out = CoreService.assemble(level, core);
                String wrong = "";
                if (!level.isLoaded(core) || level.isLoaded(edge)) {
                    wrong = "looking must not load the area, and the core's side stays loaded";
                } else if (!part.unloaded() || part.ok() || part.count() >= built.size() || !part.shownCount().equals(part.count() + "+")) {
                    wrong = "the gather must say that a part is not loaded: " + part.count() + ", unloaded " + part.unloaded();
                } else if (out.ok() || !out.reason().equals("not_loaded")) {
                    wrong = "the assembly must be refused as not loaded: " + out;
                }
                for (Map.Entry<BlockPos, BlockState> e : built.entrySet()) {
                    if (wrong.isEmpty() && level.isLoaded(e.getKey()) && level.getBlockState(e.getKey()) != e.getValue()) {
                        wrong = "a refused assembly must touch nothing: " + e.getKey();
                    }
                }
                if (!wrong.isEmpty()) {
                    clean.run();
                    h.fail(wrong);
                    return;
                }
                force(level, cx + 4, cz, true);
                Waits.pollThen(h, TIMEOUT, () -> level.isLoaded(far), () -> assembleWhole(h, level, core, built, clean), () -> {
                    clean.run();
                    h.fail("the area never loaded again");
                });
            }, () -> {
                clean.run();
                h.fail("the area never unloaded");
            });
        }, () -> {
            clean.run();
            h.fail("the far chunks never loaded");
        });
    }

    /** The area loaded again: every block is where it was, the jet whole, and the same construct assembles with all of them. */
    private static void assembleWhole(GameTestHelper h, ServerLevel level, BlockPos core, Map<BlockPos, BlockState> built, Runnable clean) {
        for (Map.Entry<BlockPos, BlockState> e : built.entrySet()) {
            if (level.getBlockState(e.getKey()) != e.getValue()) {
                clean.run();
                h.fail("every block must still stand after the refusal: " + e.getKey() + " is " + level.getBlockState(e.getKey()));
                return;
            }
        }
        CoreService.Outcome out = CoreService.assemble(level, core);
        if (!out.ok()) {
            clean.run();
            h.fail("loaded, the same construct must assemble: " + out.reason());
            return;
        }
        long id = out.shipId();
        Waits.pollThen(h, TIMEOUT, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false), () -> {
            // aboard, the empty chunks around the ship are not a missing part of it
            Gather.Result aboard = Gather.gather(level, CoreService.coreOf(level, id).orElseThrow().getBlockPos(), 200);
            ValkyrienSkiesBridge.remove(level, id, true);
            clean.run();
            if (aboard.count() != built.size() || aboard.unloaded()) {
                h.fail("the construct must hold every block and miss none: " + aboard.count() + " of " + built.size() + ", unloaded " + aboard.unloaded());
                return;
            }
            h.succeed();
        }, () -> {
            ValkyrienSkiesBridge.remove(level, id, true);
            clean.run();
            h.fail("the construct never formed");
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void the_world_s_height_and_border_are_not_an_unloaded_area(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        int cx = (o.getX() - FAR) >> 4, cz = o.getZ() >> 4;
        force(level, cx, cz, true);
        BlockPos edge = new BlockPos((cx + 3) << 4, Y, (cz << 4) + 8);
        BlockPos top = edge.offset(-24, level.getMaxBuildHeight() - 1 - Y, 0), bottom = top.atY(level.getMinBuildHeight());
        Waits.pollThen(h, TIMEOUT, () -> level.isLoaded(edge.west()) && level.isLoaded(top), () -> {
            BlockState core = ModBlocks.MOBILE_CORE.get().defaultBlockState();
            String wrong = "";
            for (BlockPos p : new BlockPos[]{top, bottom}) {
                level.setBlockAndUpdate(p, core);
                if (Gather.gather(level, p, 20000).unloaded()) {
                    wrong = "past the world's height is not an unloaded area: " + p;
                }
                level.removeBlock(p, false);
            }
            // set without telling its neighbours, which would load the chunk beside it
            level.setBlock(edge.west(), core, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (level.isLoaded(edge) || !Gather.gather(level, edge.west(), 200).unloaded()) {
                wrong = "a core against an unloaded chunk must say so";
            }
            // the border drawn along that chunk's edge: past it nothing can be waiting
            WorldBorder border = level.getWorldBorder();
            double x = border.getCenterX(), z = border.getCenterZ(), size = border.getSize();
            try {
                border.setCenter(edge.getX() - 1000, edge.getZ());
                border.setSize(2000);
                if (Gather.gather(level, edge.west(), 200).unloaded()) {
                    wrong = "past the world border is not an unloaded area";
                }
            } finally {
                border.setCenter(x, z);
                border.setSize(size);
            }
            level.removeBlock(edge.west(), false);
            force(level, cx, cz, false);
            if (wrong.isEmpty()) {
                h.succeed();
            } else {
                h.fail(wrong);
            }
        }, () -> {
            force(level, cx, cz, false);
            h.fail("the far chunks never loaded");
        });
    }
}
