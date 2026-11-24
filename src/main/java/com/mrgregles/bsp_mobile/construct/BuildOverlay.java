package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import com.mrgregles.bsp_mobile.network.OverlayPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The build overlay (MB-19f, C2, DS47 Look B Ghost; D136 to D138): for a player who switched it on, a construct's
 * centre of mass, centre of lift and centre of buoyancy, a vector out of every engine and jet by its force, the net
 * thrust from the centre of mass, and whether mass and lift have parted. Switched on and off with the Engineer's Wrench
 * used on nothing (the nearest construct within {@link #REACH} blocks) or the OVERLAY key on the core's HELM tab; the
 * figures go only to players who have it on, twice a second, and stop when they go more than {@link #KEEP} blocks away,
 * change world or the construct is gone. Live, a vector is the part's force at its throttle now; parked, at its full
 * force, with no net arrow. Server thread.
 */
public final class BuildOverlay {
    public static final double REACH = 24, KEEP = 96;
    public static final int EVERY = 10;
    /** Lift and mass this far apart across (blocks): unbalanced (as the HELM tab and the HUD). */
    public static final double UNBALANCED = HelmHud.UNBALANCED;

    private static final Map<UUID, Long> WATCHING = new ConcurrentHashMap<>();

    /** One part's vector: where it pushes from and which way (shipyard), and its share of the strongest part's force (0 to 1). */
    public record Vector(double x, double y, double z, double dx, double dy, double dz, double share) {}

    /**
     * What the overlay draws, in shipyard coordinates: the centres (NaN when there is none), the vectors, the net thrust
     * (its length a share of all the parts' full force together; null when parked), the distance across between mass and
     * lift, and whether that is unbalanced.
     */
    public record Data(Vec3 mass, Vec3 lift, Vec3 buoyancy, List<Vector> vectors, Vec3 net, double apart, boolean unbalanced) {}

    private BuildOverlay() {}

    /** Switches the overlay for a construct on or off for a player; true when it is now on. */
    public static boolean toggle(ServerPlayer player, long shipId) {
        UUID id = player.getUUID();
        Long now = WATCHING.get(id);
        if (now != null && now == shipId) {
            WATCHING.remove(id);
            return false;
        }
        WATCHING.put(id, shipId);
        return true;
    }

    /** The construct a player watches, if any. */
    public static Optional<Long> watching(ServerPlayer player) {
        return Optional.ofNullable(WATCHING.get(player.getUUID()));
    }

    /** The OVERLAY key on the core's HELM tab: switches the overlay for that core's construct (no note on the screen). */
    public static CoreService.Outcome toggleCore(ServerLevel level, net.minecraft.core.BlockPos pos, ServerPlayer player) {
        CoreService.core(level, pos).ifPresent(be -> {
            if (be.shipId() == 0) {
                return;
            }
            boolean on = toggle(player, be.shipId());
            player.displayClientMessage(Component.translatable(on ? "message.bsp_mobile.overlay.on" : "message.bsp_mobile.overlay.off"), true);
            if (!on) {
                MobileNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), OverlayPacket.off(be.shipId()));
            }
        });
        return null;
    }

    /** The wrench used on nothing: the nearest construct switches the overlay; a message says what happened. */
    public static void toggleNearest(ServerLevel level, ServerPlayer player) {
        Long best = null;
        double bestD = Double.MAX_VALUE;
        for (long id : ValkyrienSkiesBridge.constructsNear(level, player.position(), REACH)) {
            Optional<ValkyrienSkiesBridge.Construct> c = ValkyrienSkiesBridge.construct(level.getServer(), id);
            if (c.isEmpty() || ConstructCache.peek(id).isEmpty()) {
                continue; // another mod's ship, or none of ours gathered yet
            }
            double d = c.get().positionInWorld().distanceToSqr(player.position());
            if (d < bestD) {
                bestD = d;
                best = id;
            }
        }
        if (best == null) {
            player.displayClientMessage(Component.translatable("message.bsp_mobile.overlay.none", (int) REACH), true);
            return;
        }
        boolean on = toggle(player, best);
        player.displayClientMessage(Component.translatable(on ? "message.bsp_mobile.overlay.on" : "message.bsp_mobile.overlay.off"), true);
        if (!on) {
            MobileNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), OverlayPacket.off(best));
        }
    }

    /**
     * The overlay's figures for these {@code parts} about a centre of mass ({@code massCentre}, shipyard; null unknown),
     * {@code live} with the physics hook's {@code throttles}, at air density {@code rho}.
     */
    public static Data compute(Parts parts, Vec3 massCentre, boolean live, double[] throttles, double rho) {
        List<Drive.Part> push = parts.thrusters();
        double strongest = 0, total = 0;
        double lx = 0, ly = 0, lz = 0, lsum = 0, bx = 0, by = 0, bz = 0, bsum = 0;
        for (Drive.Part p : push) {
            double f = Drive.strength(p, rho);
            if (p.kind() == Drive.Kind.FLOATER) {
                bx += f * p.x();
                by += f * p.y();
                bz += f * p.z();
                bsum += f;
                continue;
            }
            if (p.worldUp() || p.dy() > 0.7) {
                lx += f * p.x();
                ly += f * p.y();
                lz += f * p.z();
                lsum += f;
            }
            if (p.kind() == Drive.Kind.ENGINE || p.kind() == Drive.Kind.JET || p.kind() == Drive.Kind.PROPELLER || p.kind() == Drive.Kind.PADDLEWHEEL || p.kind() == Drive.Kind.MARINE || p.kind() == Drive.Kind.ROTOR) {
                strongest = Math.max(strongest, f);
                total += f;
            }
        }
        List<Vector> vectors = new java.util.ArrayList<>();
        double nx = 0, ny = 0, nz = 0;
        for (int i = 0; i < push.size(); i++) {
            Drive.Part p = push.get(i);
            if (p.kind() != Drive.Kind.ENGINE && p.kind() != Drive.Kind.JET && p.kind() != Drive.Kind.PROPELLER && p.kind() != Drive.Kind.PADDLEWHEEL && p.kind() != Drive.Kind.MARINE && p.kind() != Drive.Kind.ROTOR) {
                continue;
            }
            double f = Drive.strength(p, rho) * (live ? (i < throttles.length ? throttles[i] : 0) : 1);
            double share = strongest > 0 ? f / strongest : 0; // negative: running backward
            vectors.add(new Vector(p.x(), p.y(), p.z(), p.dx(), p.dy(), p.dz(), share));
            nx += f * p.dx();
            ny += f * p.dy();
            nz += f * p.dz();
        }
        Vec3 net = live && total > 0 ? new Vec3(nx / total, ny / total, nz / total) : null;
        Vec3 nan = new Vec3(Double.NaN, Double.NaN, Double.NaN);
        Vec3 lift = lsum > 0 ? new Vec3(lx / lsum, ly / lsum, lz / lsum) : nan;
        Vec3 buoyancy = bsum > 0 ? new Vec3(bx / bsum, by / bsum, bz / bsum) : nan;
        Vec3 mass = massCentre == null ? nan : massCentre;
        double apart = Double.isNaN(lift.x) || Double.isNaN(mass.x) ? 0 : Math.hypot(lift.x - mass.x, lift.z - mass.z);
        return new Data(mass, lift, buoyancy, vectors, net, apart, apart >= UNBALANCED);
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % EVERY != 0 || WATCHING.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Long> w : WATCHING.entrySet()) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(w.getKey());
            long id = w.getValue();
            Optional<ConstructCache.Entry> e = ConstructCache.peek(id);
            Optional<ValkyrienSkiesBridge.Construct> c = ValkyrienSkiesBridge.construct(event.getServer(), id);
            if (player == null || e.isEmpty() || c.isEmpty() || e.get().dim() != player.level().dimension()
                    || c.get().positionInWorld().distanceToSqr(player.position()) > KEEP * KEEP) {
                WATCHING.remove(w.getKey());
                if (player != null) {
                    MobileNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), OverlayPacket.off(id));
                }
                continue;
            }
            ServerLevel level = (ServerLevel) player.level();
            ValkyrienSkiesBridge.Air air = ValkyrienSkiesBridge.air(level);
            double rho = Drive.airDensity(c.get().positionInWorld().y, air.seaLevel(), air.maxY());
            boolean live = !c.get().parked();
            double[] throttles = live ? ValkyrienSkiesBridge.driveStats(id).throttles() : new double[0];
            Data d = compute(e.get().parts(), c.get().massCentre(), live, throttles, rho);
            MobileNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), OverlayPacket.of(id, d));
        }
    }

    /** Forgets every watcher (the server stopping; the tests). */
    public static void clear() {
        WATCHING.clear();
    }
}
