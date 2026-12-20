package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;

/**
 * The fillers of a multiblock centred on its controller (the Ducted Marine Propeller's ring, the Ducted Fan's square:
 * B206). Each filler keeps its {@code slice}, an offset along the controller's two edges. A mirror turns the shape's
 * handedness but not the edges (they follow facing and roll), so a mirrored filler must take the slice of its mirrored
 * offset, or it no longer finds its controller.
 */
final class CentredFillers {
    private CentredFillers() {}

    /**
     * The slice (1-based, into {@code offsets}) a filler takes after {@code mirror}: its offset along {@code oldEdges},
     * mirrored, read along {@code newEdges}; the old slice if the mirrored offset is not one of the shape's.
     */
    static int mirrored(int[][] offsets, int slice, Direction[] oldEdges, Direction[] newEdges, Mirror mirror) {
        int[] o = offsets[slice - 1];
        Direction a = mirror.mirror(oldEdges[0]), b = mirror.mirror(oldEdges[1]);
        int x = o[0] * a.getStepX() + o[1] * b.getStepX();
        int y = o[0] * a.getStepY() + o[1] * b.getStepY();
        int z = o[0] * a.getStepZ() + o[1] * b.getStepZ();
        int i = x * newEdges[0].getStepX() + y * newEdges[0].getStepY() + z * newEdges[0].getStepZ();
        int j = x * newEdges[1].getStepX() + y * newEdges[1].getStepY() + z * newEdges[1].getStepZ();
        for (int k = 0; k < offsets.length; k++) {
            if (offsets[k][0] == i && offsets[k][1] == j) {
                return k + 1;
            }
        }
        return slice;
    }
}
