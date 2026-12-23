package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Whether a multiblock may set a filler in a cell (MB-30l): inside the world, holding only what a placement replaces (air,
 * grass, water), and with no player or mob standing in it, as the game refuses a single block where someone stands. The
 * placed block itself is checked by the game; every family that sets fillers asks this for the rest. Aboard a construct
 * the cell is in the shipyard while the people stand in the world, so the cell is taken to the world first (its block
 * there, unturned: a close match on a level construct).
 */
public final class FillerCells {
    private FillerCells() {}

    /** True when a filler may go in {@code cell}. */
    public static boolean free(LevelReader level, BlockPos cell) {
        return !level.isOutsideBuildHeight(cell) && level.getBlockState(cell).canBeReplaced() && unobstructed(level, cell);
    }

    /** True when no player or mob (anything that stops a block being placed) stands in {@code cell}. */
    public static boolean unobstructed(LevelReader level, BlockPos cell) {
        if (!(level instanceof Level l)) {
            return level.isUnobstructed(null, Shapes.block().move(cell.getX(), cell.getY(), cell.getZ()));
        }
        AABB box = new AABB(cell);
        if (ValkyrienSkiesBridge.isInShipyard(l, cell)) {
            box = AABB.ofSize(ValkyrienSkiesBridge.toWorld(l, Vec3.atCenterOf(cell)), 1, 1, 1);
        }
        return l.getEntities((Entity) null, box, e -> !e.isRemoved() && e.blocksBuilding && !e.isSpectator()).isEmpty();
    }
}
