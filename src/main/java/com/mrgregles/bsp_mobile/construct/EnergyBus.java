package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The energy bus (MB-60b; D320 to D322, D327). Every construct's core holds a store of FE, sized by the core's tier
 * ({@code bus.capacity}: 200,000 FE at T1 to 600,000 at T5). There are no cables: any machine aboard feeds it (the
 * Firebox, the Combustors and the couplings, MB-60c onward, through {@link #offer}). A Mobile Engine draws
 * {@code bus.engineDraw} (40 FE a tick at full throttle, by its throttle) from the bus first and burns its tanks only
 * for what the bus cannot give, so it starves only when both are empty; a propulsor an engine turns draws for that
 * engine. Jets, Small Jets and Lift Fans burn tank fuel only. The charge is saved in the core and lost when the core
 * breaks (the core's item never carries it). Fuel's once-a-second bill draws from it ({@link #bill}). Server thread.
 */
public final class EnergyBus {
    /** A block that feeds the bus or trades with it; with one aboard, the HUD and the HELM tab show BUS and FE (D327). */
    public interface Machine {}

    /** Per construct: FE taken in since the last bill. */
    private static final Map<Long, long[]> IN = new ConcurrentHashMap<>();
    /** Per construct: FE a tick in and out over the last bill. */
    private static final Map<Long, double[]> FLOW = new ConcurrentHashMap<>();
    /** Each construct's game time at its last bill, so FE in is shared over the ticks it came in (B324). */
    private static final Map<Long, Long> BILLED = new ConcurrentHashMap<>();
    /** Each construct's Firebox and Combustor controllers, by the blocks array they were found in (MB-60j). */
    private static final Map<Long, Object[]> BURNERS = new ConcurrentHashMap<>();
    /** Per construct: the gathered blocks the machines were counted from, and the count (counted once a gather). */
    private static final Map<Long, Object[]> MACHINES = new ConcurrentHashMap<>();

    private EnergyBus() {}

    /** The bus's size for a core of {@code tier}, FE (the list's last number serves any tier past it). */
    public static long capacity(int tier) {
        List<? extends Integer> l = MobileConfig.busCapacity();
        if (l.isEmpty()) {
            return 0;
        }
        return Math.max(0, l.get(Math.max(0, Math.min(l.size(), tier) - 1)));
    }

    public static long capacity(MobileCoreBlockEntity core) {
        return capacity(core.tier());
    }

    /** The charge, FE, never above the tier's size. */
    public static long charge(MobileCoreBlockEntity core) {
        return Math.min(core.busCharge(), capacity(core));
    }

    /** The charge against the size, 0 to 1. */
    public static double fill(MobileCoreBlockEntity core) {
        long cap = capacity(core);
        return cap <= 0 ? 0 : (double) charge(core) / cap;
    }

    /** Sets the charge (the tests and the admin tools), within the tier's size. */
    public static void set(MobileCoreBlockEntity core, long fe) {
        core.setBusCharge(Math.max(0, Math.min(capacity(core), fe)));
    }

    /** Puts up to {@code fe} into the bus; returns what it took (nothing past its size). */
    public static long offer(MobileCoreBlockEntity core, long fe, boolean simulate) {
        if (fe <= 0) {
            return 0;
        }
        long have = charge(core);
        long took = Math.min(Math.max(0, capacity(core) - have), fe);
        if (!simulate && took > 0) {
            core.setBusCharge(have + took);
            IN.computeIfAbsent(core.shipId(), k -> new long[1])[0] += took;
        }
        return took;
    }

    /** Takes up to {@code fe} from the bus; returns what it gave. */
    public static long take(MobileCoreBlockEntity core, long fe, boolean simulate) {
        if (fe <= 0) {
            return 0;
        }
        long have = charge(core);
        long gave = Math.min(have, fe);
        if (!simulate && gave > 0) {
            core.setBusCharge(have - gave);
        }
        return gave;
    }

    /**
     * How many Mobile Engines' worth of draw a part takes: an engine 1, a propulsor what its engines' rates add up to,
     * 0 for the parts that burn tank fuel only (jets, Lift Fans) and for parts that burn nothing.
     */
    public static double engines(Drive.Part p, double rate) {
        if (rate <= 0) {
            return 0;
        }
        return switch (p.kind()) {
            case ENGINE, ROTOR, PROPELLER, MARINE, PADDLEWHEEL -> rate / Math.max(1e-9, MobileConfig.fuelEngineRate());
            default -> 0;
        };
    }

    /**
     * A second's draw: the engines ask {@code need} FE in all; the bus gives what it holds. Returns the share it gave,
     * 0 to 1 (1 when nothing was asked), and keeps the second's FE a tick in and out for the HUD.
     */
    public static double bill(long id, MobileCoreBlockEntity core, double need, int ticks) {
        long ask = need <= 0 ? 0 : (long) Math.ceil(need);
        long gave = take(core, ask, false);
        long[] in = IN.remove(id);
        int t = Math.max(1, ticks);
        // FE in came since the last bill, however long ago (B324: shared over one second, a minute's Firebox output
        // read as 60 times its rate after the bills paused); the bill's FE out is this second's
        long now = core.getLevel() == null ? -1 : core.getLevel().getGameTime();
        Long last = now < 0 ? null : BILLED.put(id, now);
        long since = last == null || now - last <= 0 ? t : now - last;
        FLOW.put(id, new double[]{in == null ? 0 : (double) in[0] / since, (double) gave / t});
        return ask <= 0 ? 1 : (double) gave / ask;
    }

    /** FE a tick in and out over the last bill. */
    public static double[] flow(long id) {
        return FLOW.getOrDefault(id, new double[2]);
    }

    /** The machines aboard (blocks that are {@link Machine}s), counted once for each gather. */
    /**
     * The controllers of the Fireboxes and Combustors aboard (MB-60j, for their sounds), cached by the entry's blocks as
     * {@link #machines} is.
     */
    public static long[] burners(Level level, ConstructCache.Entry e) {
        Object[] c = BURNERS.get(e.shipId());
        if (c != null && c[0] == e.blocks()) {
            return (long[]) c[1];
        }
        java.util.List<Long> out = new java.util.ArrayList<>();
        for (long b : e.blocks()) {
            BlockPos at = BlockPos.of(b);
            if (!level.isLoaded(at)) {
                continue;
            }
            net.minecraft.world.level.block.state.BlockState s = level.getBlockState(at);
            if ((s.getBlock() instanceof FireboxBlock && FireboxBlock.controller(s)) || (s.getBlock() instanceof CombustorBlock && CombustorBlock.controller(s))) {
                out.add(b);
            }
        }
        long[] found = out.stream().mapToLong(Long::longValue).toArray();
        BURNERS.put(e.shipId(), new Object[]{e.blocks(), found});
        return found;
    }

    public static int machines(Level level, ConstructCache.Entry e) {
        Object[] c = MACHINES.get(e.shipId());
        if (c != null && c[0] == e.blocks()) {
            return (Integer) c[1];
        }
        int n = 0;
        for (long b : e.blocks()) {
            BlockPos at = BlockPos.of(b);
            if (level.isLoaded(at) && level.getBlockState(at).getBlock() instanceof Machine) {
                n++;
            }
        }
        MACHINES.put(e.shipId(), new Object[]{e.blocks(), n});
        return n;
    }

    /** True when the HUD and the HELM tab show BUS and FE: a machine aboard, or charge left in the bus (D327). */
    public static boolean shown(Level level, ConstructCache.Entry e, MobileCoreBlockEntity core) {
        return charge(core) > 0 || machines(level, e) > 0;
    }

    /** Minutes the charge lasts at the last bill's draw; -1 while nothing draws. */
    public static double minutes(long id, MobileCoreBlockEntity core) {
        double out = flow(id)[1];
        return out <= 0 ? -1 : charge(core) / out / 20 / 60;
    }

    public static void forget(long id) {
        IN.remove(id);
        FLOW.remove(id);
        BILLED.remove(id);
        BURNERS.remove(id);
        MACHINES.remove(id);
    }
}
