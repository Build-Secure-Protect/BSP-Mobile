package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

/**
 * One construct's block centres turned into the world's with one matrix (MB-22e, audit D2): the effects and sounds
 * passes look the construct up once a pass instead of once a block. Falls back to a lookup a block when the construct
 * has no matrix on this client yet.
 */
final class ShipSpace {
    private ShipSpace() {}

    /** The world position of a block's centre, for blocks of the construct that holds {@code any}. */
    static Function<BlockPos, Vec3> of(Level level, BlockPos any) {
        org.joml.Matrix4d m = ValkyrienSkiesBridge.renderMatrix(level, any).orElse(null);
        if (m == null) {
            return p -> ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(p));
        }
        org.joml.Vector3d v = new org.joml.Vector3d();
        return p -> {
            m.transformPosition(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, v);
            return new Vec3(v.x, v.y, v.z);
        };
    }
}
