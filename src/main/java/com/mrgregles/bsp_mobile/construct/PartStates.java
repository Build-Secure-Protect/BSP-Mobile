package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import com.mrgregles.bsp_mobile.network.PartStatePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The state sync (MB-17a, DR12 and DR14): what each construct's moving parts and machines are doing, sent to the
 * players near it four times a second when anything changed and every five seconds regardless (for players who came
 * near since). Read from what the server already knows (the physics hook's throttles, the fuel bill, the cache), never
 * gathered for it. Each entry is a state and four values, in hundredths:
 * <ul>
 *   <li>a part (engine, jet, wheel, track, balloon, floater): the state ({@link #OFF} on a parked or unassembled
 *   construct, {@link #IDLE}, {@link #RUNNING}, {@link #STARVING} with no fuel); its throttle (-50 to 100); its channel's
 *   value (0 to 100; -1 on the helm's keys); its deflection (-100 to 100, none yet); how fast it turns (0 to 100);</li>
 *   <li>a fuel tank: {@link #OFF} empty, {@link #IDLE} holding fuel, {@link #LEAKING}; its level (0 to 100); its fuel
 *   (an index into the packet's fuels, -1 none);</li>
 *   <li>a fuel line (a valve, a gauge): {@link #RUNNING} while fuel flows through it to a running part, else {@link #OFF};
 *   the flow against full throttle (0 to 100; MB-20a); its fuel as a tank's;</li>
 *   <li>a Firebox's or Combustor's controller (MB-60j): its sound's state ({@link MachineSounds}), its throttle and how
 *   fast it turns both how hard it burns while running; written whether the construct is live or parked.</li>
 * </ul>
 * The damage bands come by their own packet (MB-15f). Server thread.
 */
public final class PartStates {
    public static final byte OFF = 0, IDLE = 1, RUNNING = 2, STARVING = 3, LEAKING = 4;
    /** Ticks between readings, and the longest a construct goes without a packet. */
    public static final int EVERY = 5, RESEND = 100;

    private static final Map<Long, PartStatePacket> LAST = new ConcurrentHashMap<>();
    private static final Map<Long, Long> SENT = new ConcurrentHashMap<>();

    private PartStates() {}

    /** A part's state from whether its construct is live, whether it burns fuel and has none, and its throttle. */
    public static byte state(boolean live, boolean starved, double throttle) {
        if (!live) {
            return OFF;
        }
        if (starved) {
            return STARVING;
        }
        return Math.abs(throttle) > 0.01 ? RUNNING : IDLE;
    }

    private static byte hundredths(double v) {
        return (byte) Math.max(-100, Math.min(100, Math.round(v * 100)));
    }

    /**
     * The packet for a construct: its parts by {@code throttles} (the physics hook's, by part index) and the
     * {@code channels}' values, its tanks and lines from the entry's fuel networks.
     */
    public static PartStatePacket snapshot(ServerLevel level, ConstructCache.Entry e, MobileCoreBlockEntity core, boolean live, double[] throttles, float[] channels) {
        List<String> fluids = new ArrayList<>();
        List<Long> at = new ArrayList<>();
        java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
        Set<Long> seen = new HashSet<>();
        List<Drive.Part> parts = e.parts().thrusters();
        Fuel.Networks nets = e.fuel();
        boolean[] flowing = new boolean[nets.tanks().size()];
        for (int i = 0; i < parts.size(); i++) {
            Drive.Part p = parts.get(i);
            double t = p.force() > 0 && i < throttles.length ? throttles[i] * Math.max(0, Math.min(1, Fuel.supply(e.shipId(), i))) : 0; // a part that pushes nothing idles (MB-22c); a part given part of its power runs at that part (D174)
            boolean burns = Fuel.rateOf(e.shipId(), i, p, level) > 0;
            byte s = state(live, burns && Fuel.dry(e.shipId(), i), t);
            if (s == RUNNING && burns && i < nets.partNet().length && nets.partNet()[i] >= 0) {
                flowing[nets.partNet()[i]] = true;
            }
            if (p.block() == 0 || !seen.add(p.block())) {
                continue;
            }
            int ch = p.channel();
            at.add(p.block());
            data.write(s);
            data.write(hundredths(s == OFF ? 0 : t));
            data.write(ch >= 0 && ch < 16 && ch < channels.length ? hundredths(channels[ch]) : -1);
            data.write(0);
            data.write(hundredths(s == RUNNING ? Math.abs(t) : 0));
        }
        for (int k = 0; k < nets.tanks().size(); k++) {
            int fuel = -1;
            for (long t : nets.tanks().get(k)) {
                BlockPos where = BlockPos.of(t);
                if (!(level.getBlockEntity(where) instanceof FuelTankBlockEntity tank) || !seen.add(t)) {
                    continue;
                }
                FluidStack f = tank.tank().getFluid();
                int index = f.isEmpty() ? -1 : fluidIndex(fluids, f);
                if (fuel < 0) {
                    fuel = index;
                }
                at.add(t);
                data.write(f.isEmpty() ? OFF : Health.fraction(level, core, where) < 0.5 ? LEAKING : IDLE);
                data.write(hundredths((double) tank.tank().getFluidAmount() / Math.max(1, tank.tank().getCapacity())));
                data.write(index);
                data.write(0);
                data.write(0);
            }
            if (k < nets.lines().size()) {
                for (long l : nets.lines().get(k)) {
                    if (!seen.add(l)) {
                        continue;
                    }
                    at.add(l);
                    data.write(flowing[k] ? RUNNING : OFF);
                    data.write(hundredths(Fuel.share(e.shipId(), k))); // the flow against full throttle: a gauge's needle (MB-20a)
                    data.write(fuel);
                    data.write(0);
                    data.write(0);
                }
            }
        }
        // the Fireboxes and Combustors, for their sounds (MB-60j): heard whether the construct is live or parked (D440)
        long now = level.getGameTime();
        for (long m : EnergyBus.burners(level, e)) {
            if (!seen.add(m)) {
                continue;
            }
            net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(BlockPos.of(m));
            byte s;
            double how;
            if (be instanceof FireboxBlockEntity f) {
                s = MachineSounds.state(MachineSounds.since(now, f.lastBurnt()), f.status() == FireboxBlockEntity.Status.HOLDING);
                how = f.getBlockState().hasProperty(FireboxBlock.HEAT) ? Math.max(2, f.getBlockState().getValue(FireboxBlock.HEAT)) / 3.0 : 0.66;
            } else if (be instanceof CombustorBlockEntity c) {
                s = MachineSounds.state(MachineSounds.since(now, c.lastBurnt()), c.status() == CombustorBlockEntity.Status.PILOT);
                how = c.most() <= 0 ? 0.5 : Math.max(0.5, c.burnt() / c.most());
            } else {
                continue;
            }
            at.add(m);
            data.write(s);
            data.write(hundredths(s == RUNNING ? how : 0));
            data.write(-1);
            data.write(0);
            data.write(hundredths(s == RUNNING ? how : 0));
        }
        int n = Math.min(PartStatePacket.MAX, at.size());
        long[] where = new long[n];
        for (int i = 0; i < n; i++) {
            where[i] = at.get(i);
        }
        return new PartStatePacket(e.shipId(), live, fluids.toArray(new String[0]), where, java.util.Arrays.copyOf(data.toByteArray(), n * PartStatePacket.WIDTH));
    }

    private static int fluidIndex(List<String> fluids, FluidStack f) {
        var key = ForgeRegistries.FLUIDS.getKey(f.getFluid());
        String id = key == null ? "minecraft:empty" : key.toString();
        int i = fluids.indexOf(id);
        if (i < 0 && fluids.size() < PartStatePacket.MAX_FLUIDS) {
            fluids.add(id);
            i = fluids.size() - 1;
        }
        return i;
    }

    /** The packet for a construct the server knows now, or empty (not gathered yet, core not loaded, ship gone). */
    public static Optional<PartStatePacket> current(ServerLevel level, long id) {
        Optional<ConstructCache.Entry> e = ConstructCache.peek(id);
        Optional<MobileCoreBlockEntity> core = ConstructCache.knownCore(level, id);
        Optional<ValkyrienSkiesBridge.Construct> c = ValkyrienSkiesBridge.construct(level.getServer(), id);
        if (e.isEmpty() || core.isEmpty() || c.isEmpty()) {
            return Optional.empty();
        }
        boolean live = !c.get().parked();
        float[] channels = ValkyrienSkiesBridge.commandOf(id).map(Drive.Command::channels).orElse(Drive.NO_CHANNELS);
        double[] throttles = live ? ValkyrienSkiesBridge.driveStats(id).throttles() : new double[0];
        return Optional.of(snapshot(level, e.get(), core.get(), live, throttles, channels));
    }

    /** True when the packet should go out: it differs from the last one sent, or that one is {@link #RESEND} ticks old. */
    public static boolean due(PartStatePacket last, long lastAt, PartStatePacket now, long tick) {
        return !now.same(last) || tick - lastAt >= RESEND || tick < lastAt;
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        long tick = event.getServer().getTickCount();
        if (tick % EVERY != 0) {
            return;
        }
        Set<Long> known = ConstructCache.known();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (long id : known) {
                ConstructCache.Entry e = ConstructCache.peek(id).orElse(null);
                if (e == null || e.dim() != level.dimension()) {
                    continue;
                }
                current(level, id).ifPresent(p -> {
                    if (due(LAST.get(id), SENT.getOrDefault(id, Long.MIN_VALUE / 2), p, tick)) {
                        LAST.put(id, p);
                        SENT.put(id, tick);
                        MobileNetwork.CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> level.getChunkAt(e.corePos())), p);
                    }
                });
            }
        }
        if (tick % RESEND == 0) {
            LAST.keySet().removeIf(id -> !known.contains(id));
            SENT.keySet().removeIf(id -> !known.contains(id));
        }
    }

    public static void forget(long id) {
        LAST.remove(id);
        SENT.remove(id);
    }
}
