package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.List;

/**
 * STEER and REV (MB-20g, D143, DS52), two switches on a thrusting part, set with the Engineer's Wrench. REV makes the
 * part push against its facing (on a dye channel, one dye can drive two engines opposite ways and turn on the spot).
 * STEER adds the helm's A and D to the part's throttle by which way its push turns the construct ({@link Drive}), so
 * engines, jets, propellers and paddlewheels steer by thrust as well as the helm's turn.
 * <p>
 * A single block (a propeller, a small jet) keeps them in its blockstate. A grown part ({@link Switched}: the engine, the
 * Built Jet, the paddlewheel) keeps them in its tiles' block entities, the same on every tile, as its channel (D166):
 * as blockstate they multiplied the Built Jet's states by four.
 */
public final class Steering {
    public static final BooleanProperty STEER = BooleanProperty.create("steer"), REV = BooleanProperty.create("rev");

    /** A grown part whose switches live in its tiles' {@link PartChannelEntity}. */
    public interface Switched {}

    private Steering() {}

    /** True for a part that can carry the switches. */
    public static boolean has(BlockState state) {
        return state.getBlock() instanceof Switched || (state.hasProperty(STEER) && state.hasProperty(REV));
    }

    public static boolean steer(BlockGetter level, BlockPos pos, BlockState state) {
        return read(level, pos, state, STEER);
    }

    public static boolean rev(BlockGetter level, BlockPos pos, BlockState state) {
        return read(level, pos, state, REV);
    }

    private static boolean read(BlockGetter level, BlockPos pos, BlockState state, BooleanProperty which) {
        if (state.getBlock() instanceof Switched) {
            return level.getBlockEntity(pos) instanceof PartChannelEntity e && (which == STEER ? e.steer() : e.rev());
        }
        return state.hasProperty(which) && state.getValue(which);
    }

    /** Sets a switch on the part at {@code pos}: its whole box when it is grown. */
    public static void set(Level level, BlockPos pos, BooleanProperty which, boolean on) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof Switched) {
            for (BlockPos p : Grown.box(level, pos)) {
                if (level.getBlockEntity(p) instanceof PartChannelEntity e) {
                    e.setSwitch(which == STEER, on);
                }
            }
            ConstructCache.markDirtyAt(level, pos); // only block entities changed: no neighbour hears it
            return;
        }
        if (s.hasProperty(which) && s.getValue(which) != on) {
            level.setBlock(pos, s.setValue(which, on), Block.UPDATE_ALL);
        }
    }

    /** Gives a grown part's tiles the switches most of them had (ties: off). */
    public static void agree(Level level, List<BlockPos> cells) {
        for (boolean steer : new boolean[]{true, false}) {
            int on = 0, all = 0;
            for (BlockPos p : cells) {
                if (level.getBlockEntity(p) instanceof PartChannelEntity e) {
                    all++;
                    if (steer ? e.steer() : e.rev()) {
                        on++;
                    }
                }
            }
            boolean value = on * 2 > all;
            for (BlockPos p : cells) {
                if (level.getBlockEntity(p) instanceof PartChannelEntity e) {
                    e.setSwitch(steer, value);
                }
            }
        }
    }

    /** The part with its switches applied: pushing the other way under REV, steering under STEER. */
    public static Drive.Part apply(Drive.Part p, BlockGetter level, BlockPos pos, BlockState state) {
        Drive.Part out = rev(level, pos, state) ? p.reversed() : p;
        return steer(level, pos, state) ? out.withSteer(true) : out;
    }
}
