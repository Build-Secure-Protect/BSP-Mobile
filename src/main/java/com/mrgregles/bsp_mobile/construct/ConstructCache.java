package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a construct carries (its parts, the rules aboard, its helms), kept per construct and gathered again only when
 * it changes (MB-15a, D94): a part, helm or block placed or removed aboard marks it, and so does a change in the
 * engine's mass (which catches blocks other mods set); it is gathered at most once a second while marked, and once in
 * thirty seconds regardless. Server thread only; the dirty marks may come from any thread.
 */
public final class ConstructCache {
    /** Ticks between gathers while marked, and the longest an entry stands unchecked. */
    public static final int MIN_TICKS = 20, MAX_TICKS = 600;

    /** {@code strength}: the blocks' average strength, plating counted (MB-15g); {@code blocks}: every block, packed (the strain's leading face); {@code unloaded}: a part of it was not loaded, so all of this is only of the rest (D177). */
    public record Entry(long shipId, BlockPos corePos, CoreService.Aboard aboard, List<BlockPos> helmAt, double mass, long builtAt, boolean wingsSent,
                        double strength, long[] blocks, Fuel.Networks fuel, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, boolean unloaded) {
        public int helms() {
            return helmAt.size();
        }

        public Parts parts() {
            return aboard.parts();
        }

        public ConstructRules rules() {
            return aboard.rules();
        }
    }

    private static final Map<Long, Entry> ENTRIES = new ConcurrentHashMap<>();
    private static final Set<Long> DIRTY = ConcurrentHashMap.newKeySet();
    /** Per construct, the wings last sent to the engine and the way each lifts. */
    private static final Map<Long, Map<BlockPos, ValkyrienSkiesBridge.WingSpec>> WINGS = new ConcurrentHashMap<>();
    /** How many gathers the cache has made (admin tools and tests). */
    private static long gathers;

    private ConstructCache() {}

    public static void markDirty(long id) {
        DIRTY.add(id);
    }

    /** Marks the construct standing at {@code pos} (if any) to be gathered again: for changes no neighbour notice carries. */
    public static void markDirtyAt(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
        if (!level.isClientSide) {
            com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.constructAt(level, pos).ifPresent(c -> markDirty(c.id()));
        }
    }

    /** Drops other mods' ships whose "no core" mark has run out (MB-22d, audit E3): the map no longer grows for good. */
    public static void pruneNoCore(long now) {
        NO_CORE.values().removeIf(until -> until <= now || until - now > MAX_TICKS);
    }

    public static void forget(long id) {
        NO_CORE.remove(id);
        ENTRIES.remove(id);
        DIRTY.remove(id);
        WINGS.remove(id);
    }

    public static long gathers() {
        return gathers;
    }

    /** The constructs the cache knows. */
    public static java.util.Set<Long> known() {
        return java.util.Set.copyOf(ENTRIES.keySet());
    }

    public static boolean isDirty(long id) {
        return DIRTY.contains(id);
    }

    /** The entry for the construct whose core this is (assembled), gathered again when due. */
    public static Entry of(ServerLevel level, MobileCoreBlockEntity core) {
        return of(level, core, level.getGameTime());
    }

    /** As {@link #of(ServerLevel, MobileCoreBlockEntity)} at the game time {@code now} (the tests move the clock). */
    public static Entry of(ServerLevel level, MobileCoreBlockEntity core, long now) {
        long id = core.shipId();
        Entry e = ENTRIES.get(id);
        if (e != null && e.corePos().equals(core.getBlockPos())) {
            long age = now - e.builtAt();
            boolean due = age >= MAX_TICKS || age < 0;
            if (!due && age >= MIN_TICKS) {
                due = DIRTY.contains(id) || !e.wingsSent() || Math.abs(ValkyrienSkiesBridge.massOf(level.getServer(), id) - e.mass()) > 1e-6;
            }
            if (!due) {
                return e;
            }
        }
        DIRTY.remove(id);
        Gather.Result gather = Gather.gather(level, core.getBlockPos(), Tiers.allowance(core.tier()));
        gathers++;
        // only the whole construct is turned, and marked as turned (D177)
        if (!core.faced() && !gather.unloaded() && Refacing.apply(level, core, gather.blocks()).changed()) {
            // engines and jets built before the physics pass were turned (D113): a stood jet's cells moved
            DIRTY.remove(id);
            gather = Gather.gather(level, core.getBlockPos(), Tiers.allowance(core.tier()));
            gathers++;
        }
        if (gather.unloaded()) {
            DIRTY.add(id); // a part of it is not loaded yet: gathered again in a second, not in thirty (D177)
        }
        CoreService.Aboard aboard = CoreService.aboard(level, gather);
        List<BlockPos> helms = new ArrayList<>();
        long[] all = new long[gather.blocks().size()];
        double strength = 0;
        int k = 0;
        for (BlockPos p : gather.blocks()) {
            if (level.getBlockEntity(p) instanceof HelmBlockEntity) {
                helms.add(p.immutable());
            }
            all[k++] = p.asLong();
            strength += Stress.strength(level.getBlockState(p), level, p) * (core.plated().contains(core.key(p)) ? 3 : 1);
        }
        strength /= Math.max(1, all.length);
        // the wings go to the engine's own aerodynamics whenever they change (D52), each lifting its own way: a fin
        // across its plane (MB-17d); each with its tier's lift and drag (MB-40i)
        Map<BlockPos, ValkyrienSkiesBridge.WingSpec> was = e == null ? Map.of() : WINGS.getOrDefault(id, Map.of());
        Map<BlockPos, ValkyrienSkiesBridge.WingSpec> now2 = new java.util.HashMap<>();
        double camber = Math.toRadians(MobileConfig.partsWingCamber());
        for (BlockPos w : aboard.parts().wingPositions()) {
            now2.put(w, WingBlock.spec(level.getBlockState(w), camber));
        }
        was.forEach((w, spec) -> {
            if (Gather.notLoaded(level, w)) {
                now2.putIfAbsent(w, spec); // out of sight, not gone: the engine keeps it (D177)
            }
        });
        boolean sent = e != null && e.wingsSent() && was.equals(now2);
        if (!sent) {
            List<BlockPos> gone = new ArrayList<>(was.keySet());
            gone.removeAll(now2.keySet());
            sent = now2.isEmpty() && gone.isEmpty()
                    || ValkyrienSkiesBridge.setWings(level, id, now2, gone);
            if (sent) {
                WINGS.put(id, Map.copyOf(now2));
            }
        }
        Entry n = new Entry(id, core.getBlockPos().immutable(), aboard, List.copyOf(helms), ValkyrienSkiesBridge.massOf(level.getServer(), id), now, sent, strength, all,
                Fuel.networks(level, gather.blocks(), aboard.parts().thrusters()), level.dimension(), gather.unloaded());
        ENTRIES.put(id, n);
        return n;
    }

    /** The construct's entry as last gathered, without gathering again (the state sync reads it). */
    public static Optional<Entry> peek(long id) {
        return Optional.ofNullable(ENTRIES.get(id));
    }

    /** The construct's core when the cache already knows where it stands in this level (no search). */
    public static Optional<MobileCoreBlockEntity> knownCore(ServerLevel level, long id) {
        Entry e = ENTRIES.get(id);
        // only in the construct's own world, and never loading a chunk to look (MB-16d)
        if (e == null || e.dim() != level.dimension() || !level.isLoaded(e.corePos())) {
            return Optional.empty();
        }
        return level.getBlockEntity(e.corePos()) instanceof MobileCoreBlockEntity be && be.shipId() == id ? Optional.of(be) : Optional.empty();
    }

    /** Ships searched for a core and found without one (another mod's ships): not searched again for 30 seconds. */
    private static final Map<Long, Long> NO_CORE = new ConcurrentHashMap<>();

    /** The construct's core: remembered, or searched for once, and remembered as missing for another mod's ship (MB-16d). */
    public static Optional<MobileCoreBlockEntity> coreFor(ServerLevel level, long id) {
        Optional<MobileCoreBlockEntity> known = knownCore(level, id);
        if (known.isPresent()) {
            return known;
        }
        Long until = NO_CORE.get(id);
        long now = level.getGameTime();
        if (until != null && now < until && until - now <= MAX_TICKS) {
            return Optional.empty();
        }
        Optional<MobileCoreBlockEntity> found = ValkyrienSkiesBridge.isInLevel(level, id) ? CoreService.coreOf(level, id) : Optional.empty();
        if (found.isEmpty()) {
            NO_CORE.put(id, now + MAX_TICKS);
        } else {
            NO_CORE.remove(id);
        }
        return found;
    }

    /** The entry for a construct by its id: its core remembered, or found once by a search of its box. */
    public static Optional<Entry> forShip(ServerLevel level, long id) {
        // the remembered core only in its own world and never loading its chunk to look (B32, as knownCore)
        MobileCoreBlockEntity core = knownCore(level, id).orElse(null);
        if (core == null) {
            core = coreFor(level, id).orElse(null); // remembered as missing on another mod's ship (MB-16e)
        }
        return core == null || core.shipId() != id ? Optional.empty() : Optional.of(of(level, core));
    }

    /**
     * A block changed: when it is in a construct's shipyard and is air (something removed) or one of this mod's blocks,
     * that construct is gathered again soon. Anything else that changes the mass is caught by the mass check.
     */
    public static void onNeighbourNotify(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockState state = event.getState();
        if (!(state.isAir() || state.getBlock() instanceof PartBlock || state.getBlock() instanceof JetBlock || state.getBlock() instanceof JetPartBlock
                || state.getBlock() instanceof HelmBlock || state.getBlock() instanceof FuelLineBlock || state.getBlock() instanceof FuelTankBlock
                || state.getBlock() instanceof ThrottleBlock || state.getBlock() instanceof ChannelBlock || state.getBlock() instanceof FrameBlock
                || state.getBlock() instanceof WheelBlock || state.getBlock() instanceof ConsoleBlock || state.getBlock() instanceof AirPropellerBlock
                || state.getBlock() instanceof PaddlewheelBlock || state.getBlock() instanceof LiftRotorBlock || state.getBlock() instanceof LiftRotorPartBlock
                || state.getBlock() instanceof DuctedMarinePropellerPartBlock || state.getBlock() instanceof AzimuthPodPartBlock
                || state.getBlock() instanceof DuctedFanPartBlock
                || state.getBlock() instanceof GyroBlock || state.getBlock() instanceof GyroPartBlock || state.getBlock() instanceof BuiltJetBlock
                || state.getBlock() instanceof VectoringNozzleBlock || state.getBlock() instanceof LiftFanBlock
                || state.getBlock() instanceof DualThrottleBlock)) {
            return;
        }
        if (!ValkyrienSkiesBridge.isInShipyard(level, event.getPos())) {
            return;
        }
        ValkyrienSkiesBridge.constructAt(level, event.getPos()).ifPresent(c -> {
            markDirty(c.id());
            if (state.isAir()) {
                // a block gone: its health and its plate go with it (MB-15f, MB-15g)
                knownCore(level, c.id()).ifPresent(core -> {
                    long key = core.key(event.getPos());
                    if (core.healthLost().remove(key) != core.healthLost().defaultReturnValue() | core.plated().remove(key)) {
                        core.setChanged();
                        Health.CHANGED.add(c.id());
                    }
                });
            }
        });
    }
}
