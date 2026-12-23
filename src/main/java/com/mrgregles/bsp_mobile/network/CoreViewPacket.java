package com.mrgregles.bsp_mobile.network;

import com.mrgregles.bsp_mobile.construct.HelmTable;
import com.mrgregles.bsp_mobile.construct.Preflight;
import com.mrgregles.bsp_mobile.construct.Prices;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server to client: everything the core's screen shows. {@code state} is {@code ConstructState.ordinal()}; a refusal's
 * {@code reason} is {@code Gather.Reason.ordinal()}; block ids are registry names the client turns into names.
 * {@code unloaded} says a part of the construct is not loaded, so {@code count} and every figure is only of the rest (D177).
 * {@code coins} says whether BSP-Core's coins can be used; {@code prices} is one entry per step up the ladder (Tier I
 * to II first); {@code worth} and {@code carried} are the viewer's coins, in copper units and as the fewest coins.
 * {@code locked} and {@code admitted} are the lock's state for the viewer (D30); while a steal runs {@code thiefName}
 * is set and {@code stealLeft} of {@code stealTotal} ticks remain, {@code stealOutside} while the thief is away.
 * The helm (MB-4): {@code driverName} (empty when nobody drives), {@code helms} aboard, the compass {@code heading}
 * (-1 without a construct), the {@code topSpeed} with the totem's cap, whether the construct is {@code anchored}, and
 * whether its core stands in a {@code closedRegion} (D50: it may only back out). The parts aboard (D52) by count,
 * the lift aboard and the construct's weight in tonnes ({@code liftCapacity}, {@code mass}: MB-15a), its {@code height} and its {@code ceiling} (-1 when uncapped);
 * {@code flight} the rest of the flight figures (MB-15 on); {@code table} the HELM tab's parts table (MB-19c, {@link HelmTable}); {@code checks} the pre-flight check (MB-19d, {@link Preflight}; empty unassembled).
 * The flight plan (D63): the waypoints as packed positions, the cruise height, the next waypoint, whether it runs, and
 * the distance to the next waypoint (-1 without one).
 */
public record CoreViewPacket(BlockPos pos, boolean open, String name, int tier, int allowance, int count, boolean tooMany, boolean unloaded,
                             int state, double speed, List<Refused> refused, List<Kind> kinds, int totems, int chests, int machines,
                             String ownerName, boolean owner, int nextAllowance, int tiers, boolean coins, List<Prices.Coins> prices,
                             int worth, List<Prices.Coins> carried, boolean locked, boolean admitted, String thiefName, int stealLeft,
                             int stealTotal, boolean stealOutside, String driverName, int helms, int heading, double topSpeed, boolean anchored,
                             boolean closedRegion, int engines, int floaters, int balloons, int wings, int jets, double liftCapacity,
                             double mass, int height, int ceiling, long[] plan, int cruise, int planNext, boolean planRunning, int planDistance,
                             int keys, Flight flight, List<Row> table, List<Check> checks, String note) {
    /** Bits of {@code keys}: the driver's keys as the server receives them from the engine (B10). */
    public static final int KEY_W = 1, KEY_S = 2, KEY_A = 4, KEY_D = 8, KEY_SPACE = 16, KEY_SPRINT = 32, KEY_DOWN = 64;
    public static final int MAX_KINDS = 512;
    private static final int MAX_COINS = 16;

    public record Refused(String block, int reason, int count) {}

    public record Kind(String block, int count) {}

    /** A row of the parts table: {@link HelmTable}'s kind, its number, channel (-1 none), output and health in hundredths. */
    public record Row(int kind, int number, int channel, int output, int health) {}

    /** A pre-flight check: {@link Preflight.Check}'s ordinal, whether it passes, and its hint's figures. */
    public record Check(int check, boolean ok, int a, int b) {}

    /**
     * The flight figures (MB-15a): the full thrust along the helm's facing (kilonewtons), how far the lift's centre
     * stands from the centre of mass across (blocks; -1 without lift or unassembled), and the share of the helm's lift
     * the flight computer is using now (-1 when not live), and the height above the ground beneath (MB-15d; -1 unknown), the air's roughness (MB-15e, 0 to 1), the strain (MB-15g; past 1 the hull is hurt) and the speed it can take here, and the fuel aboard and
 * burnt a second (worth; fuel -1 when none is needed) with the engines left without (MB-15h), and how full the tanks are (MB-19c; 0 to 1, -1 without a tank) and the speed past which rough air bites (blocks a second).
     */
    public record Flight(double thrust, double balance, double liftUse, double aboveGround, double rough, double strain, double safeSpeed,
                         double fuel, double burn, int starved, double fill, double roughSpeed,
                         double busFill, double busMinutes, double feIn, double feOut) {
        // busFill -1: the energy bus is not shown (no machine aboard and no charge: MB-60b, D327)
        public static final Flight NONE = new Flight(0, -1, -1, -1, 0, 0, 0, -1, 0, 0, -1, 0, -1, -1, 0, 0);

        void encode(FriendlyByteBuf buf) {
            buf.writeDouble(thrust);
            buf.writeDouble(balance);
            buf.writeDouble(liftUse);
            buf.writeDouble(aboveGround);
            buf.writeDouble(rough);
            buf.writeDouble(strain);
            buf.writeDouble(safeSpeed);
            buf.writeDouble(fuel);
            buf.writeDouble(burn);
            buf.writeVarInt(starved);
            buf.writeDouble(fill);
            buf.writeDouble(roughSpeed);
            buf.writeDouble(busFill);
            buf.writeDouble(busMinutes);
            buf.writeDouble(feIn);
            buf.writeDouble(feOut);
        }

        static Flight decode(FriendlyByteBuf buf) {
            return new Flight(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readDouble(), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble());
        }
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(open);
        buf.writeUtf(name, 64);
        buf.writeVarInt(tier);
        buf.writeVarInt(allowance);
        buf.writeVarInt(count);
        buf.writeBoolean(tooMany);
        buf.writeBoolean(unloaded);
        buf.writeVarInt(state);
        buf.writeDouble(speed);
        buf.writeVarInt(Math.min(refused.size(), MAX_KINDS));
        for (int i = 0; i < Math.min(refused.size(), MAX_KINDS); i++) {
            Refused r = refused.get(i);
            buf.writeUtf(r.block(), 256);
            buf.writeVarInt(r.reason());
            buf.writeVarInt(r.count());
        }
        buf.writeVarInt(Math.min(kinds.size(), MAX_KINDS));
        for (int i = 0; i < Math.min(kinds.size(), MAX_KINDS); i++) {
            buf.writeUtf(kinds.get(i).block(), 256);
            buf.writeVarInt(kinds.get(i).count());
        }
        buf.writeVarInt(totems);
        buf.writeVarInt(chests);
        buf.writeVarInt(machines);
        buf.writeUtf(ownerName, 64);
        buf.writeBoolean(owner);
        buf.writeVarInt(nextAllowance);
        buf.writeVarInt(tiers);
        buf.writeBoolean(coins);
        writeCoins(buf, prices);
        buf.writeVarInt(worth);
        writeCoins(buf, carried);
        buf.writeBoolean(locked);
        buf.writeBoolean(admitted);
        buf.writeUtf(thiefName, 64);
        buf.writeVarInt(stealLeft);
        buf.writeVarInt(stealTotal);
        buf.writeBoolean(stealOutside);
        buf.writeUtf(driverName, 64);
        buf.writeVarInt(helms);
        buf.writeVarInt(heading + 1);
        buf.writeDouble(topSpeed);
        buf.writeBoolean(anchored);
        buf.writeBoolean(closedRegion);
        buf.writeVarInt(engines);
        buf.writeVarInt(floaters);
        buf.writeVarInt(balloons);
        buf.writeVarInt(wings);
        buf.writeVarInt(jets);
        buf.writeDouble(liftCapacity);
        buf.writeDouble(mass);
        buf.writeVarInt(height);
        buf.writeVarInt(ceiling + 1);
        buf.writeLongArray(plan);
        buf.writeVarInt(cruise);
        buf.writeVarInt(planNext);
        buf.writeBoolean(planRunning);
        buf.writeVarInt(planDistance + 1);
        buf.writeVarInt(keys);
        flight.encode(buf);
        int rows = Math.min(table.size(), HelmTable.MAX);
        buf.writeVarInt(rows);
        for (int i = 0; i < rows; i++) {
            Row r = table.get(i);
            buf.writeByte(r.kind());
            buf.writeVarInt(r.number());
            buf.writeByte(r.channel());
            buf.writeByte(r.output());
            buf.writeByte(r.health());
        }
        int n = Math.min(checks.size(), Preflight.Check.values().length);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            Check c = checks.get(i);
            buf.writeVarInt(c.check());
            buf.writeBoolean(c.ok());
            buf.writeVarInt(c.a());
            buf.writeVarInt(c.b());
        }
        buf.writeUtf(note, 256);
    }

    private static void writeCoins(FriendlyByteBuf buf, List<Prices.Coins> list) {
        int n = Math.min(list.size(), MAX_COINS);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeUtf(list.get(i).tier(), 32);
            buf.writeVarInt(list.get(i).count());
            buf.writeVarInt(list.get(i).value());
        }
    }

    private static List<Prices.Coins> readCoins(FriendlyByteBuf buf) {
        int n = Math.max(0, Math.min(buf.readVarInt(), MAX_COINS));
        List<Prices.Coins> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            out.add(new Prices.Coins(buf.readUtf(32), buf.readVarInt(), buf.readVarInt()));
        }
        return out;
    }

    public static CoreViewPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean();
        String name = buf.readUtf(64);
        int tier = buf.readVarInt(), allowance = buf.readVarInt(), count = buf.readVarInt();
        boolean tooMany = buf.readBoolean(), unloaded = buf.readBoolean();
        int state = buf.readVarInt();
        double speed = buf.readDouble();
        int n = Math.max(0, Math.min(buf.readVarInt(), MAX_KINDS));
        List<Refused> refused = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            refused.add(new Refused(buf.readUtf(256), buf.readVarInt(), buf.readVarInt()));
        }
        int k = Math.max(0, Math.min(buf.readVarInt(), MAX_KINDS));
        List<Kind> kinds = new ArrayList<>(k);
        for (int i = 0; i < k; i++) {
            kinds.add(new Kind(buf.readUtf(256), buf.readVarInt()));
        }
        int totems = buf.readVarInt(), chests = buf.readVarInt(), machines = buf.readVarInt();
        String ownerName = buf.readUtf(64);
        boolean owner = buf.readBoolean();
        int nextAllowance = buf.readVarInt(), tiers = buf.readVarInt();
        boolean coins = buf.readBoolean();
        List<Prices.Coins> prices = readCoins(buf);
        int worth = buf.readVarInt();
        List<Prices.Coins> carried = readCoins(buf);
        boolean locked = buf.readBoolean(), admitted = buf.readBoolean();
        String thiefName = buf.readUtf(64);
        int stealLeft = buf.readVarInt(), stealTotal = buf.readVarInt();
        boolean stealOutside = buf.readBoolean();
        String driverName = buf.readUtf(64);
        int helms = buf.readVarInt(), heading = buf.readVarInt() - 1;
        double topSpeed = buf.readDouble();
        boolean anchored = buf.readBoolean();
        boolean closedRegion = buf.readBoolean();
        int engines = buf.readVarInt(), floaters = buf.readVarInt(), balloons = buf.readVarInt(), wings = buf.readVarInt(), jets = buf.readVarInt();
        double liftCapacity = buf.readDouble(), mass = buf.readDouble();
        int height = buf.readVarInt(), ceiling = buf.readVarInt() - 1;
        long[] plan = buf.readLongArray();
        int cruise = buf.readVarInt(), planNext = buf.readVarInt();
        boolean planRunning = buf.readBoolean();
        int planDistance = buf.readVarInt() - 1;
        int keys = buf.readVarInt();
        Flight flight = Flight.decode(buf);
        int rows = Math.max(0, Math.min(buf.readVarInt(), HelmTable.MAX));
        List<Row> table = new ArrayList<>(rows);
        for (int i = 0; i < rows; i++) {
            table.add(new Row(buf.readByte(), buf.readVarInt(), buf.readByte(), buf.readByte(), buf.readByte()));
        }
        int checkCount = Math.max(0, Math.min(buf.readVarInt(), Preflight.Check.values().length));
        List<Check> checks = new ArrayList<>(checkCount);
        for (int i = 0; i < checkCount; i++) {
            checks.add(new Check(buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt()));
        }
        String note = buf.readUtf(256);
        return new CoreViewPacket(pos, open, name, tier, allowance, count, tooMany, unloaded, state, speed, refused, kinds, totems, chests, machines,
                ownerName, owner, nextAllowance, tiers, coins, prices, worth, carried, locked, admitted, thiefName, stealLeft, stealTotal, stealOutside,
                driverName, helms, heading, topSpeed, anchored, closedRegion, engines, floaters, balloons, wings, jets, liftCapacity, mass, height, ceiling,
                plan, cruise, planNext, planRunning, planDistance, keys, flight, table, checks, note);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mrgregles.bsp_mobile.client.ClientCore.view(this));
        ctx.get().setPacketHandled(true);
    }
}
