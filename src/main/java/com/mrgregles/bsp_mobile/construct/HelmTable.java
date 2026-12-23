package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The HELM tab's parts table (MB-19c, C4, DS49 Look A; D132): one row per thrusting or lifting part aboard, a grown part
 * (a whole engine, a box of balloon tiles, a wing, a pontoon) counting once, a jet once by its controller. Each row:
 * its kind and number (counted by kind, in a fixed order), its channel (-1 for the helm's keys or a passive part), its
 * output now and its health, both in hundredths. Output: an engine's or a jet's throttle, a balloon's too while it is on
 * a channel, otherwise a balloon or pontoon is full while the construct is live; a wing's is the speed against the
 * top speed. Health: the least of its tiles'. Parked or unassembled, every output is nothing. Wheels and tracks get no
 * row. Server thread.
 */
public final class HelmTable {
    /** The kinds, in the order the table lists them. */
    public static final int ENGINE = 0, JET = 1, WING = 2, BALLOON = 3, PONTOON = 4, PROPELLER = 5, PADDLEWHEEL = 6, MARINE = 7, ROTOR = 8;
    /** The control surfaces (MB-40a, D248): a row per box, its swing as the output. */
    public static final int RUDDER = 9, ELEVATOR = 10, AILERON = 11, FLAP = 12, SHIPS_RUDDER = 13;
    /** The Rigid Cell (MB-40g, D368): a row per envelope, apart from the balloons. */
    public static final int RIGID_CELL = 14;
    /** How many kinds there are. */
    static final int KINDS = 15;
    /** The most rows sent. */
    public static final int MAX = 64;

    public record Row(int kind, int number, int channel, int output, int health) {}

    private HelmTable() {}

    private static final class Group {
        final int kind;
        final long key;
        int channel = -2;
        double output;
        double health = 1;

        Group(int kind, long key) {
            this.kind = kind;
            this.key = key;
        }
    }

    /**
     * The rows for a construct's {@code parts}: {@code live} when it is assembled and not parked, {@code throttles} the
     * physics hook's by thruster index, {@code speedShare} its speed against its top speed (0 to 1).
     */
    public static List<Row> rows(ServerLevel level, MobileCoreBlockEntity core, Parts parts, boolean live, double[] throttles, double speedShare) {
        Map<Long, Group> groups = new LinkedHashMap<>();
        List<Drive.Part> thrusters = parts.thrusters();
        for (int i = 0; i < thrusters.size(); i++) {
            Drive.Part p = thrusters.get(i);
            int base = switch (p.kind()) {
                case ENGINE -> ENGINE;
                case JET -> JET;
                case PROPELLER -> PROPELLER;
                case PADDLEWHEEL -> PADDLEWHEEL;
                case MARINE -> MARINE;
                case ROTOR -> ROTOR;
                case BALLOON -> BALLOON;
                case FLOATER -> PONTOON;
                case RUDDER -> RUDDER;
                case ELEVATOR -> ELEVATOR;
                case AILERON -> AILERON;
                case FLAP -> FLAP;
                case SHIPS_RUDDER -> SHIPS_RUDDER;
                default -> -1;
            };
            if (base < 0 || p.block() == 0) {
                continue;
            }
            BlockPos at = BlockPos.of(p.block());
            int kind = base == BALLOON && level.getBlockState(at).getBlock() instanceof RigidCellBlock ? RIGID_CELL : base;
            boolean single = kind < RUDDER && ((kind == JET && !(level.getBlockState(at).getBlock() instanceof BuiltJetBlock) && !(level.getBlockState(at).getBlock() instanceof LiftFanBlock)) || kind == PROPELLER || kind == MARINE || kind == ROTOR);
            List<BlockPos> cells = single ? List.of(at) : Grown.box(level, at);
            Group g = groups.computeIfAbsent(key(cells), k -> new Group(kind, k));
            if (g.channel == -2) {
                g.channel = p.channel();
            }
            double t = live && i < throttles.length ? Math.abs(throttles[i]) * Math.max(0, Math.min(1, Fuel.supply(core.shipId(), i))) : 0; // D174
            boolean passive = ((kind == BALLOON || kind == RIGID_CELL) && p.channel() < 0) || kind == PONTOON;
            g.output = Math.max(g.output, passive ? (live ? 1 : 0) : t);
            g.health = Math.min(g.health, least(level, core, cells));
        }
        for (BlockPos w : parts.wingPositions()) {
            List<BlockPos> cells = Grown.box(level, w);
            Group g = groups.computeIfAbsent(key(cells), k -> new Group(WING, k));
            g.channel = -1;
            g.output = live ? Math.max(0, Math.min(1, speedShare)) : 0;
            g.health = Math.min(g.health, least(level, core, cells));
        }
        List<Group> sorted = new ArrayList<>(groups.values());
        sorted.sort(Comparator.<Group>comparingInt(g -> g.kind).thenComparingLong(g -> g.key));
        List<Row> rows = new ArrayList<>();
        int[] numbers = new int[KINDS];
        for (Group g : sorted) {
            if (rows.size() >= MAX) {
                break;
            }
            int ch = g.channel >= 0 && g.channel < 16 ? g.channel : -1;
            rows.add(new Row(g.kind, ++numbers[g.kind], ch, hundredths(g.output), hundredths(g.health)));
        }
        return rows;
    }

    /** The part's name for its cells: the least packed position among them. */
    private static long key(List<BlockPos> cells) {
        long k = Long.MAX_VALUE;
        for (BlockPos c : cells) {
            k = Math.min(k, c.asLong());
        }
        return k;
    }

    private static double least(ServerLevel level, MobileCoreBlockEntity core, List<BlockPos> cells) {
        double h = 1;
        for (BlockPos c : cells) {
            h = Math.min(h, Health.fraction(level, core, c));
        }
        return h;
    }

    private static int hundredths(double v) {
        return (int) Math.max(0, Math.min(100, Math.round(v * 100)));
    }

    /** How full the construct's fuel tanks are, 0 to 1, or -1 without a tank. */
    public static double fill(ServerLevel level, Fuel.Networks nets) {
        long amount = 0, capacity = 0;
        for (long[] net : nets.tanks()) {
            for (long t : net) {
                if (level.getBlockEntity(BlockPos.of(t)) instanceof FuelTankBlockEntity tank) {
                    amount += tank.tank().getFluidAmount();
                    capacity += tank.tank().getCapacity();
                }
            }
        }
        return capacity <= 0 ? -1 : (double) amount / capacity;
    }
}
