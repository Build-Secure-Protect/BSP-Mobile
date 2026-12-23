package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Engines and jets built before the physics pass (D113, the audit's C3). Back then a Mobile Engine had no facing and
 * every jet lifted whichever way it lay, so on loading they all face north, or lie level, and push the wrong way. Once
 * per construct whose core carries no mark ({@link MobileCoreBlockEntity#faced()}), at its first gather: when every
 * engine aboard faces north and every jet lies level, as only an old construct's can, its engines are turned to push
 * along its helm's heading and its jets to blow downward, as old jets lifted. A Medium or Large jet is formed again
 * standing on its nozzle (its top the way its exhaust pointed) where its cells fit; one that does not fit is left lying.
 * A construct with any engine or jet facing another way was built after the pass and is only marked. Server thread.
 */
public final class Refacing {
    /** What the pass did: engines turned, jets turned, jets left lying because they did not fit. */
    public record Result(int engines, int jets, int unfitted) {
        public static final Result NONE = new Result(0, 0, 0);

        public boolean changed() {
            return engines + jets > 0;
        }
    }

    private Refacing() {}

    /** True when a construct with these blocks looks built before the pass: some engine or jet, every engine facing north, every jet level. */
    public static boolean old(ServerLevel level, Collection<BlockPos> blocks) {
        boolean any = false;
        for (BlockPos p : blocks) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof EngineBlock) {
                if (s.getValue(EngineBlock.FACING) != Direction.NORTH) {
                    return false;
                }
                any = true;
            } else if (s.getBlock() instanceof JetBlock) {
                if (s.getValue(JetBlock.FACING).getAxis().isVertical()) {
                    return false;
                }
                any = true;
            }
        }
        return any;
    }

    /** Looks at the construct whose blocks these are, turns what was built before the pass, and marks the core. */
    public static Result apply(ServerLevel level, MobileCoreBlockEntity core, Collection<BlockPos> blocks) {
        Result r = Result.NONE;
        if (old(level, blocks)) {
            r = turn(level, blocks);
            BSPMobile.LOGGER.info("Construct '{}' was built before engines had facings: {} engines and {} jets turned, {} jets left lying (no room to stand)",
                    core.name(), r.engines(), r.jets(), r.unfitted());
        }
        core.markFaced();
        return r;
    }

    /** Turns the engines to the heading of the first helm (by position) and the jets downward. */
    static Result turn(ServerLevel level, Collection<BlockPos> blocks) {
        List<BlockPos> sorted = new ArrayList<>(blocks);
        sorted.sort(Comparator.comparingLong(BlockPos::asLong));
        Direction heading = null;
        for (BlockPos p : sorted) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof HelmBlock) {
                heading = s.getValue(HelmBlock.FACING);
                break;
            }
        }
        int engines = 0, jets = 0, unfitted = 0;
        for (BlockPos p : sorted) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof EngineBlock && heading != null && s.getValue(EngineBlock.FACING) != heading.getOpposite()) {
                // an engine pushes toward the end that leads, so it blows the other way
                EngineBlock.point(level, p, heading.getOpposite(), 0); // and it joins the engines beside it that now match
                engines++;
            } else if (s.getBlock() instanceof JetBlock jet && !s.getValue(JetBlock.FACING).getAxis().isVertical()) {
                if (stand(level, p, s, jet)) {
                    jets++;
                } else {
                    unfitted++;
                }
            }
        }
        return new Result(engines, jets, unfitted);
    }

    /** Stands a level jet on its nozzle, its top the way its exhaust pointed; false when its cells do not fit. */
    static boolean stand(ServerLevel level, BlockPos controller, BlockState state, JetBlock jet) {
        JetSize size = jet.size();
        Direction was = state.getValue(JetBlock.FACING), wasRoll = state.getValue(JetBlock.ROLL);
        Set<BlockPos> old = new HashSet<>();
        for (int i = 1; i < size.blocks(); i++) {
            old.add(size.cell(controller, i, was, wasRoll));
        }
        List<BlockPos> cells = new ArrayList<>();
        for (int i = 1; i < size.blocks(); i++) {
            BlockPos c = size.cell(controller, i, Direction.DOWN, was);
            // blocks only, not people (B207): this converts an old save once, and nobody is placing a block; a mob standing
            // here at that moment must not leave the jet lying for good, since the core is marked whatever happens
            if (!old.contains(c) && (level.isOutsideBuildHeight(c) || !level.getBlockState(c).canBeReplaced())) {
                return false;
            }
            cells.add(c);
        }
        // the controller keeps its block (so its fillers are not taken), then the old cells go and the new ones come
        level.setBlock(controller, state.setValue(JetBlock.FACING, Direction.DOWN).setValue(JetBlock.ROLL, was), Block.UPDATE_ALL);
        JetPartBlock filler = ModBlocks.jetPart(size);
        if (filler != null) {
            old.removeAll(cells);
            for (BlockPos c : old) {
                if (level.getBlockState(c).is(filler)) {
                    level.setBlock(c, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            for (int i = 1; i < size.blocks(); i++) {
                level.setBlock(cells.get(i - 1), filler.state(Direction.DOWN, was, i), Block.UPDATE_ALL);
            }
        }
        return true;
    }
}
