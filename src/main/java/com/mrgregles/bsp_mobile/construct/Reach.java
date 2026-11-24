package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Whether a player may ask about or work a block from where they stand (MB-22g): the block's chunk loaded first (so the
 * ask never loads one), then its centre, seen where its construct carries it, within reach of the player's eye or feet.
 * The throttle, tank and console packets ask here.
 */
public final class Reach {
    /** From the eye: the throttle's screen and the tank's screen. From the feet: the Damage Control console. */
    public static final double THROTTLE = 8, TANK = 8, CONSOLE = 10;

    private Reach() {}

    public static boolean within(ServerPlayer player, BlockPos pos, double reach, boolean fromEye) {
        if (!player.level().isLoaded(pos)) {
            return false;
        }
        Vec3 where = ValkyrienSkiesBridge.toWorld(player.level(), Vec3.atCenterOf(pos));
        Vec3 from = fromEye ? player.position().add(0, player.getEyeHeight(), 0) : player.position();
        return from.distanceTo(where) <= reach;
    }
}
