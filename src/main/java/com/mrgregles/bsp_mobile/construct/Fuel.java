package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fuel (MB-15h, D92). Tanks and lines that touch make a network; an engine or jet touching one draws from its tanks,
 * once a second, by its throttle (an engine 10 a second at full, a jet 20, a Medium 120, a Large 400, in the fuel's
 * worth: a millibucket of lava is 1, of diesel 4). A network run dry, or a part touching none, starves: its push is
 * nothing. A tank below half its health leaks a hundredth of its capacity a second; one broken with fuel in it bursts.
 * Balloons and floaters burn nothing. An engine (and a propulsor an engine turns) draws from the energy bus first and
 * burns its tanks only for what the bus cannot give (MB-60b, {@link EnergyBus}). Server thread.
 */
public final class Fuel {
    /** The parts without fuel, per construct, by their index in its parts' list. */
    private static final Map<Long, boolean[]> DRY = new ConcurrentHashMap<>();
    /** Per construct: each part's share of the power it asked for at the last bill, 0 to 1 (D174). */
    private static final Map<Long, double[]> SUPPLY = new ConcurrentHashMap<>();
    /** Per construct, per part: what it burns a second at full throttle, as worked out at the last bill. */
    private static final Map<Long, double[]> RATES = new ConcurrentHashMap<>();
    /** Per construct: the fuel aboard (worth), and what it burns a second now (worth). */
    private static final Map<Long, double[]> STATE = new ConcurrentHashMap<>();
    /** Per construct, per network: the worth a second drawn at the last bill, and at full throttle (MB-20a, the gauge). */
    private static final Map<Long, double[][]> FLOW = new ConcurrentHashMap<>();

    /**
     * The flow through a network: worth a second {@code now} and at full throttle ({@code full}), and the same now in
     * millibuckets a second of the network's fuel.
     */
    public record Flow(double now, double full, double millibuckets) {
        public static final Flow NONE = new Flow(0, 0, 0);
    }

    /** The flow through the network that holds the line or tank at {@code pos}, from the last bill. */
    public static Flow flowAt(ServerLevel level, long id, BlockPos pos) {
        Optional<ConstructCache.Entry> e = ConstructCache.peek(id);
        double[][] f = FLOW.get(id);
        if (e.isEmpty() || f == null) {
            return Flow.NONE;
        }
        Networks n = e.get().fuel();
        long at = pos.asLong();
        for (int k = 0; k < n.tanks().size() && k < f[0].length; k++) {
            boolean here = java.util.Arrays.stream(n.tanks().get(k)).anyMatch(t -> t == at)
                    || (k < n.lines().size() && java.util.Arrays.stream(n.lines().get(k)).anyMatch(l -> l == at));
            if (!here) {
                continue;
            }
            double worth = 0;
            for (long t : n.tanks().get(k)) {
                if (level.getBlockEntity(BlockPos.of(t)) instanceof FuelTankBlockEntity tank && !tank.tank().getFluid().isEmpty()) {
                    worth = worth(tank.tank().getFluid().getFluid());
                    break;
                }
            }
            return new Flow(f[0][k], f[1][k], worth > 0 ? f[0][k] / worth : 0);
        }
        return Flow.NONE;
    }

    /** A network's flow against its full throttle, 0 to 1, from the last bill (the state sync: a gauge's needle). */
    public static double share(long id, int k) {
        double[][] f = FLOW.get(id);
        return f == null || k >= f[0].length || f[1][k] <= 0 ? 0 : Math.min(1, f[0][k] / f[1][k]);
    }

    /** Sets a construct's flows by hand (the tests). */
    public static void setFlow(long id, double[] now, double[] full) {
        FLOW.put(id, new double[][]{now, full});
    }
    private static Map<ResourceLocation, Double> worths;
    private static List<? extends String> worthsFrom;

    private Fuel() {}

    /** A fluid's worth a millibucket from {@code fuel.fluids} ("modid:fluid=worth"); 0 for anything else. */
    public static double worth(Fluid fluid) {
        List<? extends String> list = MobileConfig.fuelFluids();
        if (worths == null || list != worthsFrom) {
            Map<ResourceLocation, Double> m = new HashMap<>();
            for (String s : list) {
                int eq = s.indexOf('=');
                ResourceLocation id = eq > 0 ? ResourceLocation.tryParse(s.substring(0, eq).trim()) : null;
                if (id != null) {
                    try {
                        m.put(id, Double.parseDouble(s.substring(eq + 1).trim()));
                    } catch (NumberFormatException ignored) {
                        // a bad line is skipped
                    }
                }
            }
            worths = m;
            worthsFrom = list;
        }
        ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid);
        return id == null ? 0 : worths.getOrDefault(id, 0.0);
    }

    /** What a part burns a second at full throttle (worth); 0 for parts that burn nothing. */
    public static double rate(Drive.Part p, Level level) {
        if (p.force() <= 0) {
            return 0; // a part that pushes nothing burns nothing (MB-22c): a jet too short to work, a blocked or unturned propulsor
        }
        return switch (p.kind()) {
            case ENGINE -> MobileConfig.fuelEngineRate();
            // a propeller burns for the engine that turns it, a tile's worth for each of its tiles (MB-20b)
            case ROTOR -> {
                BlockState s = p.block() == 0 ? null : level.getBlockState(BlockPos.of(p.block()));
                yield s != null && s.getBlock() instanceof LiftRotorBlock ? MobileConfig.fuelEngineRate() * LiftRotorBlock.engine(level, BlockPos.of(p.block()), s).size() : 0;
            }
            case PROPELLER, MARINE -> {
                BlockState s = p.block() == 0 ? null : level.getBlockState(BlockPos.of(p.block()));
                // a T2 propeller's engine burns more a tile, as it pushes more (MB-30a, D200)
                yield s != null && s.getBlock() instanceof AirPropellerBlock prop
                        ? MobileConfig.fuelEngineRate() * AirPropellerBlock.engine(level, BlockPos.of(p.block()), s).size() * prop.burn() : 0;
            }
            // a paddlewheel tile burns its share of the engine that turns its wheel (MB-20c)
            case PADDLEWHEEL -> {
                if (p.block() == 0) {
                    yield 0;
                }
                BlockPos at = BlockPos.of(p.block());
                int tiles = Grown.box(level, at).size();
                yield MobileConfig.fuelEngineRate() * PaddlewheelBlock.engine(level, at).size() / Math.max(1, tiles);
            }
            case JET -> {
                BlockState s = p.block() == 0 ? null : level.getBlockState(BlockPos.of(p.block()));
                if (s != null && s.getBlock() instanceof BuiltJetBlock built) {
                    yield built.rate(); // a tile of a Built Jet (MB-20h), at its tier (MB-30d)
                }
                if (s != null && s.getBlock() instanceof LiftFanBlock fan) {
                    yield fan.rate() * (s.getValue(Grown.UP) == Grown.Place.FIRST ? LiftFanBlock.DEEP : 1); // a fan column (MB-20j), at its tier (MB-30f)
                }
                yield s != null && s.getBlock() instanceof JetBlock jet ? jet.rate() : MobileConfig.fuelJetRate(); // by size and tier (MB-30c)
            }
            default -> 0;
        };
    }

    /** The networks of a construct: which network each part joins (-1 none), and each network's tanks. */
    /** Per network (by index): its tanks and its lines (packed positions); per part, its network or -1. */
    public record Networks(int[] partNet, List<long[]> tanks, List<long[]> lines) {
        public static final Networks NONE = new Networks(new int[0], List.of(), List.of());
    }

    /** Works out the networks from the gathered blocks and the parts (at the gather). */
    public static Networks networks(Level level, Set<BlockPos> blocks, List<Drive.Part> parts) {
        Map<BlockPos, Integer> net = new HashMap<>();
        List<long[]> tanks = new ArrayList<>(), lines = new ArrayList<>();
        for (BlockPos start : blocks) {
            if (net.containsKey(start) || !isNode(level.getBlockState(start))) {
                continue;
            }
            int id = tanks.size();
            List<Long> found = new ArrayList<>(), piped = new ArrayList<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            queue.add(start);
            net.put(start, id);
            while (!queue.isEmpty()) {
                BlockPos p = queue.poll();
                if (level.getBlockState(p).getBlock() instanceof FuelStore) { // a tank or the Pressure Sphere's controller (MB-60i)
                    found.add(p.asLong());
                } else {
                    piped.add(p.asLong());
                }
                for (Direction d : Direction.values()) {
                    BlockPos q = p.relative(d);
                    if (!net.containsKey(q) && blocks.contains(q) && isNode(level.getBlockState(q))) {
                        net.put(q, id);
                        queue.add(q);
                    }
                }
            }
            tanks.add(found.stream().mapToLong(Long::longValue).toArray());
            lines.add(piped.stream().mapToLong(Long::longValue).toArray());
        }
        int[] partNet = new int[parts.size()];
        Arrays.fill(partNet, -1);
        for (int i = 0; i < parts.size(); i++) {
            Drive.Part p = parts.get(i);
            if (p.block() == 0 || (p.kind() != Drive.Kind.ENGINE && p.kind() != Drive.Kind.JET && p.kind() != Drive.Kind.PROPELLER && p.kind() != Drive.Kind.PADDLEWHEEL
                    && p.kind() != Drive.Kind.MARINE && p.kind() != Drive.Kind.ROTOR)) {
                continue;
            }
            for (BlockPos cell : cells(level, BlockPos.of(p.block()))) {
                for (Direction d : Direction.values()) {
                    Integer n = net.get(cell.relative(d));
                    if (n != null) {
                        partNet[i] = n;
                        break;
                    }
                }
                if (partNet[i] >= 0) {
                    break;
                }
            }
        }
        return new Networks(partNet, tanks, lines);
    }

    private static boolean isNode(BlockState s) {
        if (s.getBlock() instanceof FuelValveBlock) {
            return FuelValveBlock.passes(s); // a shut valve splits the line (MB-20a)
        }
        return s.getBlock() instanceof FuelLineBlock || s.getBlock() instanceof FuelStore || s.getBlock() instanceof PressureSpherePartBlock;
    }

    /** Every cell of the part at {@code at}: a jet's whole footprint, a grown part's box, else the block. */
    private static List<BlockPos> cells(Level level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (s.getBlock() instanceof JetBlock jet) {
            List<BlockPos> out = new ArrayList<>();
            for (int i = 0; i < jet.size().blocks(); i++) {
                out.add(jet.size().cell(at, i, s.getValue(JetBlock.FACING), s.getValue(JetBlock.ROLL)));
            }
            return out;
        }
        if (s.getBlock() instanceof LiftRotorBlock) {
            List<BlockPos> out = new ArrayList<>(LiftRotorBlock.engine(level, at, s));
            out.addAll(((LiftRotorBlock) s.getBlock()).cells(at, s)); // the Ducted Fan's 5×5 (MB-30j)
            return out;
        }
        if (s.getBlock() instanceof PaddlewheelBlock) {
            List<BlockPos> out = new ArrayList<>(PaddlewheelBlock.engine(level, at));
            out.add(at);
            return out;
        }
        if (s.getBlock() instanceof AirPropellerBlock) {
            // a propeller draws through the engine that turns it, or through a line on its own hub
            List<BlockPos> out = new ArrayList<>(AirPropellerBlock.engine(level, at, s));
            out.add(at);
            return out;
        }
        if (s.getBlock() instanceof BuiltJetBlock || s.getBlock() instanceof LiftFanBlock || s.getBlock() instanceof EngineBlock) {
            // a grown jet, lift fan or engine is one machine: a line or tank touching any tile feeds every tile (B19), as a
            // Medium jet's whole footprint was fed before it became a Built Jet
            return Grown.box(level, at);
        }
        return List.of(at);
    }

    /** True when the part at {@code index} has no fuel (always false when the server does not ask for fuel). */
    /** What part {@code index} burns at full throttle, from the last bill when there was one (so no engine search each tick). */
    public static double rateOf(long id, int index, Drive.Part part, Level level) {
        double[] r = RATES.get(id);
        return r != null && index < r.length ? r[index] : rate(part, level);
    }

    public static boolean dry(long id, int index) {
        if (!MobileConfig.fuelRequired()) {
            return false;
        }
        boolean[] d = DRY.get(id);
        return d != null && index < d.length && d[index]; // unknown until the first bill: not shown as starved (MB-16e)
    }

    /**
     * The share of the power part {@code index} asked for that it got at the last bill, 0 to 1 (D174): an engine the bus
     * covers in part, with dry tanks, gets that part and pushes in proportion. 1 when fuel is not required, before the
     * first bill, and for parts that burn nothing.
     */
    public static double supply(long id, int index) {
        if (!MobileConfig.fuelRequired()) {
            return 1;
        }
        double[] s = SUPPLY.get(id);
        return s != null && index < s.length ? s[index] : 1;
    }

    /** The fuel aboard and what it burns a second now (worth), or zeros. */
    public static double[] state(long id) {
        return STATE.getOrDefault(id, new double[2]);
    }

    /** Once a second: each network burns what its parts ask by their throttles; dry ones starve; damaged tanks leak. */
    /** Per construct: each part's throttle added up every tick since the last bill, and how many ticks (MB-16b). */
    private static final Map<Long, double[]> SUMS = new ConcurrentHashMap<>();
    /** Per construct: the parts list the sums and the last bill were made for (B23). */
    private static final Map<Long, List<Drive.Part>> BILLED_FOR = new ConcurrentHashMap<>();

    public static void tick(ServerLevel level, long id, ConstructCache.Entry e, MobileCoreBlockEntity core, double[] throttles) {
        int n = e.parts().thrusters().size();
        double[] sum = SUMS.get(id);
        if (BILLED_FOR.put(id, e.parts().thrusters()) != e.parts().thrusters()) {
            // gathered again: the parts may stand in another order, so the old indices mean other parts now; bill afresh
            sum = null;
            DRY.remove(id);
            RATES.remove(id);
            SUPPLY.remove(id);
        }
        if (sum == null || sum.length != n + 1) {
            sum = new double[n + 1];
            SUMS.put(id, sum);
        }
        for (int i = 0; i < Math.min(n, throttles.length); i++) {
            sum[i] += Math.abs(throttles[i]);
        }
        sum[n]++;
        if (level.getGameTime() % 20 != 0 && DRY.containsKey(id)) {
            return;
        }
        // the bill is the average throttle over the ticks since the last one, so a clock cannot dodge it
        double[] average = new double[n];
        for (int i = 0; i < n; i++) {
            average[i] = sum[n] > 0 ? sum[i] / sum[n] : 0;
        }
        java.util.Arrays.fill(sum, 0);
        burn(level, id, e, core, average);
    }

    /** One second's burning, now (the tick calls it once a second; the tests call it directly). */
    public static void burn(ServerLevel level, long id, ConstructCache.Entry e, MobileCoreBlockEntity core, double[] throttles) {
        List<Drive.Part> parts = e.parts().thrusters();
        Networks n = e.fuel();
        boolean[] dry = new boolean[parts.size()];
        double[] supply = new double[parts.size()];
        java.util.Arrays.fill(supply, 1);
        double[] rates = new double[parts.size()]; // once a bill, kept for the ticks between (MB-22d, audit D7)
        for (int i = 0; i < rates.length; i++) {
            rates[i] = rate(parts.get(i), level);
        }
        // the energy bus first (MB-60b, D322): engines and the propulsors they turn draw from it, their tanks give
        // what it cannot; jets and lift fans burn their tanks only
        double[] share = new double[parts.size()];
        double need = 0;
        boolean free = !MobileConfig.fuelRequired(); // B20: parts run for nothing, so nothing is billed
        for (int i = 0; i < parts.size(); i++) {
            share[i] = EnergyBus.engines(parts.get(i), rates[i]);
            if (i < throttles.length && !free) {
                need += Math.abs(throttles[i]) * share[i] * MobileConfig.busEngineDraw() * 20;
            }
        }
        double fromBus = EnergyBus.bill(id, core, need, 20);
        double aboard = 0, burning = 0;
        double[] flowNow = new double[n.tanks().size()], flowFull = new double[n.tanks().size()];
        for (int k = 0; k < n.tanks().size(); k++) {
            double demand = 0;
            for (int i = 0; i < parts.size(); i++) {
                if (n.partNet().length > i && n.partNet()[i] == k) {
                    flowFull[k] += rates[i];
                    if (i < throttles.length && !free) {
                        demand += Math.abs(throttles[i]) * rates[i] * (share[i] > 0 ? 1 - fromBus : 1);
                    }
                }
            }
            flowNow[k] = demand;
            double have = 0;
            for (long t : n.tanks().get(k)) {
                if (level.getBlockEntity(BlockPos.of(t)) instanceof FuelTankBlockEntity tank) {
                    if (healthOf(level, core, BlockPos.of(t)) < 0.5 && tank.tank().getFluidAmount() > 0) {
                        tank.tank().drain(Math.max(1, tank.tank().getCapacity() / 100), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                        Vec3 at = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(BlockPos.of(t)));
                        level.sendParticles(ParticleTypes.DRIPPING_LAVA, at.x, at.y - 0.5, at.z, 3, 0.3, 0.1, 0.3, 0);
                    }
                    double left = demand;
                    if (left > 0) {
                        left -= tank.burn(left);
                        demand = left;
                    }
                    have += tank.energy();
                }
            }
            aboard += have;
            // the share of what this network's parts asked of its tanks that the tanks gave (all of it while fuel is left)
            double tanksGave = flowNow[k] > 1e-9 ? Math.max(0, Math.min(1, (flowNow[k] - demand) / flowNow[k])) : have > 0 ? 1 : 0;
            for (int i = 0; i < parts.size(); i++) {
                if (n.partNet().length > i && n.partNet()[i] == k) {
                    // an engine gets the bus's share and its tanks the rest while they have fuel (D174); a jet its tanks only
                    supply[i] = free ? 1 : share[i] > 0 ? fromBus + (1 - fromBus) * Math.max(have > 0 ? 1 : 0, tanksGave) : have > 0 ? 1 : 0;
                    dry[i] = supply[i] <= 1e-9; // starved only when it gets nothing from either (B320: a bus met exactly at 0 is a full share)
                    if (i < throttles.length && !free) {
                        burning += Math.abs(throttles[i]) * rates[i] * (share[i] > 0 ? 1 - fromBus : 1);
                    }
                }
            }
        }
        for (int i = 0; i < parts.size(); i++) {
            if (n.partNet().length <= i || n.partNet()[i] < 0) {
                // joined to no tank: an engine runs on the bus's share alone (D174), anything else that burns starves
                supply[i] = free || rates[i] <= 0 ? 1 : share[i] > 0 ? fromBus : 0;
                dry[i] = supply[i] <= 1e-9;
            }
        }
        DRY.put(id, dry);
        SUPPLY.put(id, supply);
        RATES.put(id, rates);
        STATE.put(id, new double[]{aboard, burning});
        // a network with no fuel left flows nothing, whatever its engines ask
        for (int k = 0; k < flowNow.length; k++) {
            boolean any = false;
            for (int i = 0; i < parts.size(); i++) {
                if (n.partNet().length > i && n.partNet()[i] == k && !dry[i]) {
                    any = true;
                    break;
                }
            }
            if (!any) {
                flowNow[k] = 0;
            }
        }
        FLOW.put(id, new double[][]{flowNow, flowFull});
        // the gauges on each network tell their comparators
        for (int k = 0; k < n.lines().size(); k++) {
            for (long l : n.lines().get(k)) {
                BlockPos at = BlockPos.of(l);
                BlockState s = level.getBlockState(at);
                if (s.getBlock() instanceof FlowGaugeBlock) {
                    level.updateNeighbourForOutputSignal(at, s.getBlock());
                }
            }
        }
    }

    private record Burst(ServerLevel level, Vec3 at, float power) {}

    private static final java.util.concurrent.ConcurrentLinkedQueue<Burst> BURSTS = new java.util.concurrent.ConcurrentLinkedQueue<>();

    /**
     * A tank broken with fuel in it bursts: a blast by its worth (at most 4) that sets fire, on the next tick, so a row
     * of tanks goes up one after another rather than in one call (MB-16a).
     */
    public static void burst(ServerLevel level, BlockPos at, double energy) {
        if (energy <= 0) {
            return;
        }
        BURSTS.add(new Burst(level, ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(at)), (float) Math.min(4, 1 + energy / 8000)));
    }

    /**
     * What a block would burst with if broken now (MB-60i): the fuel's worth of the store it belongs to (a tank, or a
     * Pressure Sphere through any of its blocks) and its blast's greatest strength (4 for a tank, 6 for the sphere, D358).
     */
    public record Charge(double energy, float most, @org.jetbrains.annotations.Nullable FuelTankBlockEntity source) {
        public static final Charge NONE = new Charge(0, 4, null);
    }

    public static Charge chargeAt(Level level, BlockPos p) {
        BlockPos at = PressureSphere.root(level, p);
        if (!(level.getBlockEntity(at) instanceof FuelTankBlockEntity tank)) {
            return Charge.NONE;
        }
        return new Charge(tank.energy(), level.getBlockState(at).getBlock() instanceof PressureSphereBlock ? PressureSphere.BLAST : 4, tank);
    }

    /** A charge's blast: 1 and one more for every 8,000 worth, at most its store's greatest. */
    public static float burstPower(Charge c) {
        return (float) Math.min(c.most(), 1 + c.energy() / 8000);
    }

    /**
     * A store broken with fuel in it bursts (as {@link #burst(ServerLevel, BlockPos, double)}), its fuel gone with it: a
     * Pressure Sphere bursts once however many of its blocks break together.
     */
    public static void burst(ServerLevel level, BlockPos at, Charge c) {
        if (c.energy() <= 0) {
            return;
        }
        if (c.source() != null) {
            c.source().tank().setFluid(net.minecraftforge.fluids.FluidStack.EMPTY);
        }
        BURSTS.add(new Burst(level, ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(at)), burstPower(c)));
    }

    /** A store's health aboard for leaking: a tank's own, a Pressure Sphere's most damaged block's (MB-60i). */
    public static double healthOf(ServerLevel level, MobileCoreBlockEntity core, BlockPos store) {
        return level.getBlockState(store).getBlock() instanceof PressureSphereBlock ? PressureSphere.fraction(level, core, store) : Health.fraction(level, core, store);
    }

    /** Sets off the bursts queued before this tick (those they set off wait for the next). */
    public static void fireBursts() {
        int n = BURSTS.size();
        for (int i = 0; i < n; i++) {
            Burst b = BURSTS.poll();
            if (b == null) {
                break;
            }
            b.level().explode(null, b.at().x, b.at().y, b.at().z, b.power(), true, Level.ExplosionInteraction.BLOCK);
        }
    }

    public static void clearBursts() {
        BURSTS.clear();
    }

    public static int burstsPending() {
        return BURSTS.size();
    }

    public static void forget(long id) {
        EnergyBus.forget(id);
        SUMS.remove(id);
        BILLED_FOR.remove(id);
        DRY.remove(id);
        SUPPLY.remove(id);
        RATES.remove(id);
        STATE.remove(id);
        FLOW.remove(id);
    }

    /** The set of parts that burn, for tests and the screen. */
    public static Set<Drive.Kind> burners() {
        return new HashSet<>(List.of(Drive.Kind.ENGINE, Drive.Kind.JET));
    }
}
