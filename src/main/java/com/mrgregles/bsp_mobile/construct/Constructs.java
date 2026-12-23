package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.Construct;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Every construct on this server with its core (D59, D61): the list the admin command shows and the caps assembly
 * checks. A construct is an engine ship whose shipyard box holds a Mobile Core.
 */
public final class Constructs {
    private Constructs() {}

    /** One construct as the admins see it. */
    public record Entry(long id, ServerLevel level, MobileCoreBlockEntity core, Construct construct) {
        /** How many blocks it has, "123+" while a part of it is not loaded (D177). */
        public String blocks() {
            return Gather.gather(level, core.getBlockPos(), Tiers.allowance(core.tier())).shownCount();
        }
    }

    /** Every construct with a core, in every dimension. */
    public static List<Entry> all(MinecraftServer server) {
        List<Entry> out = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (long id : ValkyrienSkiesBridge.constructIds(level)) {
                CoreService.coreOf(level, id).ifPresent(core -> ValkyrienSkiesBridge.construct(server, id)
                        .ifPresent(c -> out.add(new Entry(id, level, core, c))));
            }
        }
        return out;
    }

    @Nullable
    public static Entry byId(MinecraftServer server, long id) {
        for (Entry e : all(server)) {
            if (e.id() == id) {
                return e;
            }
        }
        return null;
    }

    /** Why one more construct for {@code owner} would break a cap, or an empty string (D61). */
    public static String capRefused(MinecraftServer server, @Nullable UUID owner) {
        int perServer = MobileConfig.limitPerServer(), perPlayer = MobileConfig.limitPerPlayer();
        if (perServer <= 0 && perPlayer <= 0) {
            return "";
        }
        List<Entry> all = all(server);
        if (perServer > 0 && all.size() >= perServer) {
            return "limit_server";
        }
        if (perPlayer > 0 && owner != null && all.stream().filter(e -> owner.equals(e.core().owner())).count() >= perPlayer) {
            return "limit_player";
        }
        return "";
    }

    /** The world block a construct's core is drawn at. */
    public static BlockPos whereInWorld(Entry e) {
        return BlockPos.containing(ValkyrienSkiesBridge.toWorld(e.level(), net.minecraft.world.phys.Vec3.atCenterOf(e.core().getBlockPos())));
    }

    /** Forgets everything kept about a construct, in every per-construct table (MB-16c). */
    public static void forgetAll(long id) {
        ConstructCache.forget(id);
        Ground.forget(id);
        Stress.forget(id);
        Fuel.forget(id);
        PartStates.forget(id);
        Damage.forget(id);
        ValkyrienSkiesBridge.stopDriving(id);
    }

    /** Every 30 seconds: forgets the constructs whose ship is gone (deleted by an admin, another mod or the engine). */
    public static void sweep(net.minecraft.server.MinecraftServer server) {
        if (server.getTickCount() % 600 != 0) {
            return;
        }
        for (long id : ConstructCache.known()) {
            if (ValkyrienSkiesBridge.construct(server, id).isEmpty()) {
                forgetAll(id);
            }
        }
        for (long id : ValkyrienSkiesBridge.drivenIds()) {
            if (ValkyrienSkiesBridge.construct(server, id).isEmpty()) {
                forgetAll(id);
            }
        }
        ConstructCache.pruneNoCore(server.overworld().getGameTime());
    }

    /** The server stopped: nothing of this world is kept for the next (a single-player world reopened, or another). */
    public static void onServerStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        for (long id : ConstructCache.known()) {
            forgetAll(id);
        }
        for (long id : ValkyrienSkiesBridge.drivenIds()) {
            forgetAll(id);
        }
        Wreckage.clear();
        Fuel.clearBursts();
        WholeBreak.clear(); // B326's drop notes
        CoreService.clearQueues(); // the queues that hold a level (MB-22d, audit E2)
        DamageEvents.clearHurts();
        Losses.clear();
        BuildOverlay.clear();
        RateLimit.clearAll();
        Surfaces.clear(); // B16
        BridgeConsolePartBlock.clear();
    }

    /** A player left: the Bridge Console's desk they had the core's screen open from is forgotten (B16). */
    public static void onLoggedOut(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) {
            BridgeConsolePartBlock.forget(sp);
        }
    }
}
