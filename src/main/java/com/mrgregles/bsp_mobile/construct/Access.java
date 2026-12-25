package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.BspCore;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Who a Mobile Core admits (D30, D33): everyone while it is not locked; once locked, its owner, their teammates, their
 * totem friends (on the access list of any totem the owner has placed, M-R2) and BSP-Core admins. A null actor is the
 * server itself (commands, tests) and is always admitted.
 */
public final class Access {
    private Access() {}

    public static boolean admitted(ServerLevel level, MobileCoreBlockEntity be, @Nullable ServerPlayer actor) {
        if (!be.locked() || actor == null) {
            return true;
        }
        if (be.owner() == null || be.owner().equals(actor.getUUID())) {
            return true;
        }
        if (BspCore.isAdmin(actor)) {
            return true;
        }
        return BspCore.sameTeam(level.getServer(), be.owner(), actor.getUUID()) || BspCore.isFriend(level.getServer(), be.owner(), actor.getUUID());
    }

    /**
     * Whether a player may work a part or control at {@code pos} (D159): move a throttle, use the Engineer's Wrench, dye
     * a part, turn a valve by hand. True unless it stands aboard a construct whose core is locked against them. Reading
     * (the tank's screen, a gauge, the core's screen) is never refused here.
     */
    public static boolean mayWork(ServerLevel level, BlockPos pos, @Nullable ServerPlayer actor) {
        if (actor == null) {
            return true;
        }
        var construct = ValkyrienSkiesBridge.constructAt(level, pos);
        if (construct.isEmpty()) {
            return true;
        }
        return ConstructCache.coreFor(level, construct.get().id()).map(core -> admitted(level, core, actor)).orElse(true);
    }
}
