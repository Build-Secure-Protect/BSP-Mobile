package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The water under a construct's floaters (MB-15c): each tick the server finds the water's surface over each floater
 * where it is drawn in the world, and the physics thread works out from the construct's own motion how deep each one
 * lies between ticks. Server thread.
 */
public final class Water {
    private Water() {}

    /**
     * The surface of the water at a world position, looked for two blocks above and below it (the top of the highest
     * water block there, by its fluid height), or NaN when there is none.
     */
    public static float surface(Level level, Vec3 at) {
        BlockPos base = BlockPos.containing(at);
        for (int dy = 2; dy >= -2; dy--) {
            BlockPos p = base.offset(0, dy, 0);
            if (!level.isLoaded(p)) {
                return Float.NaN;
            }
            FluidState f = level.getFluidState(p);
            if (f.is(FluidTags.WATER)) {
                return p.getY() + f.getHeight(level, p);
            }
        }
        return Float.NaN;
    }

    /** The surface over each floater among the parts (NaN for every other part and for dry floaters). */
    public static float[] sample(ServerLevel level, List<Drive.Part> parts) {
        float[] out = null;
        for (int i = 0; i < parts.size(); i++) {
            Drive.Part p = parts.get(i);
            if (p.kind() != Drive.Kind.FLOATER && p.kind() != Drive.Kind.PADDLEWHEEL && p.kind() != Drive.Kind.MARINE && p.kind() != Drive.Kind.RUDDER && p.kind() != Drive.Kind.ELEVATOR && p.kind() != Drive.Kind.AILERON && p.kind() != Drive.Kind.FLAP && p.kind() != Drive.Kind.SHIPS_RUDDER) {
                continue;
            }
            if (out == null) {
                out = new float[parts.size()];
                java.util.Arrays.fill(out, Float.NaN);
            }
            out[i] = surface(level, ValkyrienSkiesBridge.toWorld(level, new Vec3(p.x(), p.y(), p.z())));
        }
        return out == null ? Drive.NO_WATER : out;
    }
}
