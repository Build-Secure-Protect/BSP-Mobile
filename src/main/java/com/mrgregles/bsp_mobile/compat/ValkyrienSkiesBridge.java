package com.mrgregles.bsp_mobile.compat;

import com.mrgregles.bsp_mobile.BSPMobile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.world.PhysLevel;
import org.valkyrienskies.mod.api.SeatedControllingPlayer;
import org.valkyrienskies.mod.common.ValkyrienSkiesMod;
import org.valkyrienskies.mod.common.entity.ShipMountingEntity;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.ships.properties.ShipTransform;
import org.valkyrienskies.core.api.world.ServerShipWorld;
import org.valkyrienskies.mod.api.ValkyrienSkies;
import org.valkyrienskies.mod.common.assembly.ShipAssembler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The one class that talks to Valkyrien Skies. Everything the rest of the mod needs from a ship comes back as a plain
 * value ({@link Construct}), so no other class sees a Valkyrien Skies type and the engine could be swapped behind this
 * class. Every call is guarded: a missing or older Valkyrien Skies costs the feature, never a crash.
 *
 * <p>Words: Valkyrien Skies calls a moving block set a <em>ship</em> and keeps its blocks in the <em>shipyard</em>, real
 * chunks far away in the same dimension that are drawn at the ship's position. This mod calls a ship a construct.
 */
public final class ValkyrienSkiesBridge {
    public static final String MOD_ID = "valkyrienskies";

    private ValkyrienSkiesBridge() {}

    /**
     * A construct as the rest of the mod sees it. {@code shipyardMin} and {@code shipyardMax} are the blocks' box in
     * shipyard coordinates (null when the construct has no blocks); the far corner is one past the last block, as
     * Valkyrien Skies reports it. {@code speed} is in blocks a second. {@code mass} (kilograms, the engine's) and
     * {@code massCentre} (shipyard coordinates) are known on the server only.
     */
    public record Construct(long id, Vec3 positionInWorld, @Nullable BlockPos shipyardMin, @Nullable BlockPos shipyardMax, double mass, double speed, boolean parked,
                            @Nullable Vec3 massCentre) {}

    // ------------------------------------------------------------------ the world's gravity and air (MB-15a, D84)

    /**
     * A world's gravity (blocks a second each second), sea level and the top of its air, as the engine has them in its
     * datapack folder {@code vs_dimension_parameters} (one file per world, the highest {@code priority} winning).
     */
    public record Air(double gravity, double seaLevel, double maxY) {
        public static final Air DEFAULT = new Air(10, 62, 2000);
    }

    private static volatile Map<String, Air> AIR = Map.of();

    /** The engine's figures for the world this level is, or the overworld's defaults. */
    public static Air air(Level level) {
        if (!isPresent()) {
            return Air.DEFAULT;
        }
        try {
            return AIR.getOrDefault(ValkyrienSkies.getDimensionId(level), Air.DEFAULT);
        } catch (LinkageError | RuntimeException e) {
            return Air.DEFAULT;
        }
    }

    /** Reads the engine's world parameters: each file's dimensionId, gravity (a vector), seaLevel and maxYPos; the highest priority wins. */
    public static Map<String, Air> parseAir(java.util.Collection<com.google.gson.JsonElement> files) {
        Map<String, Air> out = new HashMap<>();
        Map<String, Double> priority = new HashMap<>();
        for (com.google.gson.JsonElement e : files) {
            try {
                com.google.gson.JsonObject o = e.getAsJsonObject();
                String dim = o.get("dimensionId").getAsString();
                double prio = o.has("priority") ? o.get("priority").getAsDouble() : 0;
                if (priority.containsKey(dim) && priority.get(dim) > prio) {
                    continue;
                }
                double g = Air.DEFAULT.gravity();
                if (o.has("gravity")) {
                    com.google.gson.JsonArray v = o.getAsJsonArray("gravity");
                    double gx = v.get(0).getAsDouble(), gy = v.get(1).getAsDouble(), gz = v.get(2).getAsDouble();
                    g = Math.sqrt(gx * gx + gy * gy + gz * gz);
                }
                double sea = o.has("seaLevel") ? o.get("seaLevel").getAsDouble() : Air.DEFAULT.seaLevel();
                double top = o.has("maxYPos") ? o.get("maxYPos").getAsDouble() : Air.DEFAULT.maxY();
                out.put(dim, new Air(g, sea, top));
                priority.put(dim, prio);
            } catch (RuntimeException ignored) {
                // a malformed file: the engine reports it; the default stands
            }
        }
        return out;
    }

    /** Registers the reader of the engine's world parameters with the server's data reload. */
    public static void onAddReloadListeners(net.minecraftforge.event.AddReloadListenerEvent event) {
        event.addListener(new net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener(new com.google.gson.Gson(), "vs_dimension_parameters") {
            @Override
            protected void apply(Map<net.minecraft.resources.ResourceLocation, com.google.gson.JsonElement> files,
                                 net.minecraft.server.packs.resources.ResourceManager manager, net.minecraft.util.profiling.ProfilerFiller profiler) {
                AIR = Map.copyOf(parseAir(files.values()));
            }
        });
    }

    /** What a release did: the blocks' old shipyard position to their new world position, or why it did nothing. */
    public record Release(boolean ok, String reason, Map<BlockPos, BlockPos> moved) {
        static Release failed(String reason) {
            return new Release(false, reason, Map.of());
        }
    }

    public static boolean isPresent() {
        return ModList.get().isLoaded(MOD_ID);
    }

    // ------------------------------------------------------------------ driving (MB-4, D37 to D41)

    /** The driver's keys as the engine reports them for a construct's seat. */
    public record Inputs(float forward, float left, float up, boolean sprint) {
        public static final Inputs NONE = new Inputs(0, 0, 0, false);
    }

    /** The commands the helms set, read on the physics thread by {@link Control}; one per construct. */
    private record Stamped(com.mrgregles.bsp_mobile.construct.Drive.Command cmd, long tick) {}

    /**
     * A command more than this many server ticks old is stale and dropped by the physics hook (MB-16c): whoever sent it
     * stopped ticking. Counted in server ticks, so a stalled server (an autosave) never drops a hover (MB-16e).
     */
    public static final long STALE_TICKS = 40;
    private static volatile long serverTick;

    /** The server's tick count, published each tick for the physics thread. */
    public static void serverTick(long tick) {
        serverTick = tick;
    }

    public static boolean stale(long stamped, long now) {
        return now - stamped > STALE_TICKS;
    }
    private static final java.util.concurrent.ConcurrentHashMap<Long, Stamped> COMMANDS = new java.util.concurrent.ConcurrentHashMap<>();

    /** The constructs with a command or stats (the sweep). */
    public static java.util.Set<Long> drivenIds() {
        java.util.Set<Long> out = new java.util.HashSet<>(COMMANDS.keySet());
        out.addAll(STATS.keySet());
        return out;
    }
    /** What the hook last did per construct, for admin tools and tests. */
    private static final java.util.concurrent.ConcurrentHashMap<Long, DriveStats> STATS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The physics hook's last tick for a construct: how many ticks it has run, the force it applied, the speed it saw,
     * and the world-up force the flight computer wanted from the helm's lifters against what they could give (newtons).
     */
    public record DriveStats(long ticks, double force, double speed, boolean sleeping, boolean parked, double liftNeeded, double liftAvailable,
                             float[] channelUse, double[] throttles) {
        public static final DriveStats NONE = new DriveStats(0, 0, 0, false, false, 0, 0, new float[16], new double[0]);
    }

    public static DriveStats driveStats(long id) {
        return STATS.getOrDefault(id, DriveStats.NONE);
    }

    /**
     * The physics hook: on every physics tick of the engine (its global event, which needs no per-ship attachment) it
     * looks up each driven construct's physics body, reads the helm's latest command, applies the drive maths as a
     * force and a torque in the construct's own frame, and sets the buoyancy. Physics thread: it touches only the
     * concurrent maps.
     */
    /** How often the engine's physics tick has reached this mod, and how often a ship lookup threw (admin tools and tests). */
    private static final java.util.concurrent.atomic.AtomicLong PHYS_TICKS = new java.util.concurrent.atomic.AtomicLong(), LOOKUP_ERRORS = new java.util.concurrent.atomic.AtomicLong();

    public static long physTicksSeen() {
        return PHYS_TICKS.get();
    }

    public static long lookupErrors() {
        return LOOKUP_ERRORS.get();
    }

    private static void onPhysTick(PhysLevel level) {
        PHYS_TICKS.incrementAndGet();
        long now = serverTick;
        for (var e : COMMANDS.entrySet()) {
            if (stale(e.getValue().tick(), now)) {
                COMMANDS.remove(e.getKey(), e.getValue());
                STATS.remove(e.getKey());
                continue;
            }
            PhysShip ship;
            try {
                ship = level.getShipById(e.getKey());
            } catch (RuntimeException ex) {
                LOOKUP_ERRORS.incrementAndGet();
                continue; // another dimension's physics level
            }
            if (ship != null) {
                Control.physTick(ship, e.getValue().cmd());
                if (COMMANDS.get(e.getKey()) == null) {
                    // the server thread stopped the command while this tick ran: no stats put back for it (MB-22d, audit E1); a
                    // new command for the next tick (one comes every server tick) keeps them (B18)
                    STATS.remove(e.getKey());
                }
            }
        }
    }

    static final class Control {
        private Control() {}

        static void physTick(PhysShip ship, com.mrgregles.bsp_mobile.construct.Drive.Command cmd) {
            DriveStats last = STATS.getOrDefault(ship.getId(), DriveStats.NONE);
            ship.setBuoyantFactor(cmd.buoyancy());
            ship.setDoFluidDrag(true);
            if (ship.isStatic()) {
                STATS.put(ship.getId(), new DriveStats(last.ticks() + 1, 0, 0, ship.isSleeping(), true, 0, 0, DriveStats.NONE.channelUse(), DriveStats.NONE.throttles()));
                return;
            }
            // the body in its own frame: every part's force at its place is summed by the maths into one force at the
            // centre of mass and one torque about it (MB-15a); both go to the engine in the construct's frame
            ShipTransform t = ship.getTransform();
            Vector3d v = t.transformDirectionNoScalingFromWorldToShip(ship.getVelocity(), new Vector3d());
            Vector3d w = t.transformDirectionNoScalingFromWorldToShip(ship.getOmega(), new Vector3d());
            Vector3d up = t.transformDirectionNoScalingFromWorldToShip(new Vector3d(0, 1, 0), new Vector3d());
            Vector3dc centre = t.getPositionInShip();
            org.joml.Matrix3dc inertia = ship.getMomentOfInertia();
            com.mrgregles.bsp_mobile.construct.Drive.Body body = new com.mrgregles.bsp_mobile.construct.Drive.Body(ship.getMass(), inertia.m00(), inertia.m11(), inertia.m22(),
                    v.x, v.y, v.z, w.x, w.y, w.z, up.x, up.y, up.z, centre.x(), centre.y(), centre.z(), t.getPositionInWorld().y());
            com.mrgregles.bsp_mobile.construct.Drive.Forces f = com.mrgregles.bsp_mobile.construct.Drive.forces(body, cmd);
            if (f.fx() != 0 || f.fy() != 0 || f.fz() != 0) {
                ship.applyRotDependentForce(new Vector3d(f.fx(), f.fy(), f.fz()));
            }
            if (f.tx() != 0 || f.ty() != 0 || f.tz() != 0) {
                ship.applyRotDependentTorque(new Vector3d(f.tx(), f.ty(), f.tz()));
            }
            STATS.put(ship.getId(), new DriveStats(last.ticks() + 1, Math.sqrt(f.fx() * f.fx() + f.fy() * f.fy() + f.fz() * f.fz()), ship.getVelocity().length(),
                    ship.isSleeping(), false, f.liftNeeded(), f.liftAvailable(), f.channelUse(), f.throttles()));
        }
    }

    // ------------------------------------------------------------------ impacts (MB-5, D44)

    /** A collision the engine reported: the two bodies (0 for the ground), the hardest contact's world position and relative speed. */
    public record Impact(long shipA, long shipB, Vec3 contactWorld, double speed) {}

    private static final java.util.concurrent.ConcurrentLinkedQueue<Impact> IMPACTS = new java.util.concurrent.ConcurrentLinkedQueue<>();
    /** Constructs this mod is taking apart right now (a release or a removal): their blocks vanishing is not damage. */
    private static final java.util.Set<Long> BUSY = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static boolean isBusy(long id) {
        return BUSY.contains(id);
    }

    /** How many assemblies, releases and removals by this mod are under way (nested); blocks vanishing meanwhile are moving, not breaking. */
    private static final java.util.concurrent.atomic.AtomicInteger MOVING = new java.util.concurrent.atomic.AtomicInteger();

    /** True while this mod is moving blocks into or out of a construct (MB-22b): a block's removal then is not a break. */
    public static boolean movingBlocks() {
        return MOVING.get() > 0;
    }

    /** The impacts since the last call (the server thread drains them every tick). */
    public static List<Impact> drainImpacts() {
        List<Impact> out = new ArrayList<>();
        Impact i;
        while ((i = IMPACTS.poll()) != null) {
            out.add(i);
        }
        return out;
    }

    private static void onCollision(org.valkyrienskies.core.api.events.CollisionEvent event) {
        org.valkyrienskies.core.api.physics.ContactPoint hardest = null;
        double speed = 0;
        for (org.valkyrienskies.core.api.physics.ContactPoint p : event.getContactPoints()) {
            double s = p.getVelocity().length();
            if (hardest == null || s > speed) {
                hardest = p;
                speed = s;
            }
        }
        if (hardest == null) {
            return;
        }
        Vector3dc at = hardest.getPosition();
        IMPACTS.add(new Impact(event.getShipIdA(), event.getShipIdB(), new Vec3(at.x(), at.y(), at.z()), speed));
    }

    /** A world position turned into the construct's own space; empty when the construct is gone. */
    public static Optional<Vec3> toShip(MinecraftServer server, long id, Vec3 world) {
        if (!isPresent()) {
            return Optional.empty();
        }
        try {
            ServerShip ship = serverShip(server, id);
            return ship == null ? Optional.empty() : Optional.of(ValkyrienSkies.positionToShip(ship, world));
        } catch (LinkageError | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Hooks the drive into the engine's physics tick and the impacts into its collision event (once, at common setup). */
    public static void registerPhysics() {
        if (!isPresent()) {
            return;
        }
        try {
            ValkyrienSkies.api().getPhysTickEvent().on(event -> onPhysTick(event.getWorld()));
            ValkyrienSkies.api().getCollisionStartEvent().on(ValkyrienSkiesBridge::onCollision);
            BSPMobile.LOGGER.info("BSP-Mobile: hooked into Valkyrien Skies' physics tick");
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies refused the physics hook; constructs will not drive", e);
        }
    }

    @Nullable
    private static LoadedServerShip loadedShip(MinecraftServer server, long id) {
        return ValkyrienSkies.getShipWorld(server).getLoadedShips().getById(id);
    }

    /** True once the engine has the construct loaded (its physics object exists); a fresh construct takes a few ticks. */
    public static boolean isLoaded(MinecraftServer server, long id) {
        if (!isPresent()) {
            return false;
        }
        try {
            return loadedShip(server, id) != null;
        } catch (LinkageError | RuntimeException e) {
            return false;
        }
    }

    /**
     * Puts the player at a helm: a seat entity in the shipyard at {@code standAt}, the player riding it as its
     * controller, and the construct's seat attachment set so the engine routes the player's movement keys to it.
     * Returns the seat entity's id.
     */
    public static Optional<UUID> mount(ServerLevel level, long id, BlockPos standAt, Direction facing, ServerPlayer player) {
        if (!isPresent()) {
            return Optional.empty();
        }
        try {
            LoadedServerShip ship = loadedShip(level.getServer(), id);
            if (ship == null) {
                BSPMobile.LOGGER.warn("BSP-Mobile: construct {} is not loaded; nobody can take its helm", id);
                return Optional.empty();
            }
            ShipMountingEntity seat = new ShipMountingEntity(ValkyrienSkiesMod.SHIP_MOUNTING_ENTITY_TYPE, level);
            Vec3 at = Vec3.atBottomCenterOf(standAt);
            seat.setPos(at.x, at.y, at.z);
            seat.setYRot(facing.toYRot());
            seat.setController(true);
            if (!level.addFreshEntity(seat)) {
                BSPMobile.LOGGER.warn("BSP-Mobile: the seat at {} on construct {} could not be added", standAt, id);
                return Optional.empty();
            }
            if (!player.startRiding(seat, true)) {
                BSPMobile.LOGGER.warn("BSP-Mobile: {} could not sit at the helm of construct {}", player.getGameProfile().getName(), id);
                seat.discard();
                return Optional.empty();
            }
            ship.setAttachment(SeatedControllingPlayer.class, new SeatedControllingPlayer(facing));
            // the seat's yaw is not the player's: turn the driver to face the way the helm faces (B7)
            player.connection.teleport(0, 0, 0, facing.toYRot(), 0, java.util.EnumSet.of(net.minecraft.world.entity.RelativeMovement.X,
                    net.minecraft.world.entity.RelativeMovement.Y, net.minecraft.world.entity.RelativeMovement.Z, net.minecraft.world.entity.RelativeMovement.X_ROT));
            return Optional.of(seat.getUUID());
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies could not seat a driver on construct {}", id, e);
            return Optional.empty();
        }
    }

    /** The player riding the seat entity, if the seat still exists and is ridden. */
    public static Optional<ServerPlayer> driverOf(ServerLevel level, @Nullable UUID seat) {
        if (seat == null) {
            return Optional.empty();
        }
        net.minecraft.world.entity.Entity e = level.getEntity(seat);
        return e != null && e.getFirstPassenger() instanceof ServerPlayer p ? Optional.of(p) : Optional.empty();
    }

    /** Removes a seat entity (its rider dismounts) and the construct's seat attachment. */
    public static void removeSeat(ServerLevel level, long id, @Nullable UUID seat) {
        if (!isPresent()) {
            return;
        }
        try {
            if (seat != null) {
                net.minecraft.world.entity.Entity e = level.getEntity(seat);
                if (e != null) {
                    e.ejectPassengers();
                    e.discard();
                }
            }
            LoadedServerShip ship = loadedShip(level.getServer(), id);
            if (ship != null) {
                ship.removeAttachment(SeatedControllingPlayer.class);
            }
        } catch (LinkageError | RuntimeException ignored) {
            // the construct is gone
        }
    }

    /** The driver's keys for the construct, as the engine has them. */
    public static Inputs inputs(MinecraftServer server, long id) {
        if (!isPresent()) {
            return Inputs.NONE;
        }
        try {
            LoadedServerShip ship = loadedShip(server, id);
            SeatedControllingPlayer s = ship == null ? null : ship.getAttachment(SeatedControllingPlayer.class);
            return s == null ? Inputs.NONE : new Inputs(key(s.getForwardImpulse()), key(s.getLeftImpulse()), key(s.getUpImpulse()), s.getSprintOn());
        } catch (LinkageError | RuntimeException e) {
            return Inputs.NONE;
        }
    }

    /** A key's value as the client sent it, made safe: within -1 to 1, and 0 when it is not a number (B11). */
    public static float key(float v) {
        return Float.isFinite(v) ? Math.max(-1f, Math.min(1f, v)) : 0f;
    }

    /** Sets the driver's keys on the construct's seat (an autopilot, admin tools and tests; a real driver's keys come from the engine). */
    public static boolean setInputs(MinecraftServer server, long id, @Nullable Direction facing, Inputs in) {
        if (!isPresent()) {
            return false;
        }
        try {
            LoadedServerShip ship = loadedShip(server, id);
            if (ship == null) {
                return false;
            }
            SeatedControllingPlayer s = ship.getAttachment(SeatedControllingPlayer.class);
            if (s == null) {
                if (facing == null) {
                    return true; // nothing to clear
                }
                s = new SeatedControllingPlayer(facing);
                ship.setAttachment(SeatedControllingPlayer.class, s);
            }
            s.setForwardImpulse(in.forward());
            s.setLeftImpulse(in.left());
            s.setUpImpulse(in.up());
            s.setSprintOn(in.sprint());
            return true;
        } catch (LinkageError | RuntimeException e) {
            return false;
        }
    }

    /** Gives the construct this tick's command (and the control hook, when it has none yet). */
    public static boolean drive(ServerLevel level, long id, com.mrgregles.bsp_mobile.construct.Drive.Command cmd) {
        if (!isPresent()) {
            return false;
        }
        try {
            LoadedServerShip ship = loadedShip(level.getServer(), id);
            if (ship == null) {
                COMMANDS.remove(id);
                return false;
            }
            COMMANDS.put(id, new Stamped(cmd, serverTick));
            return true;
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies refused the drive command for construct {}", id, e);
            return false;
        }
    }

    /** The command a construct is being driven with, if any (the tests). */
    public static Optional<com.mrgregles.bsp_mobile.construct.Drive.Command> commandOf(long id) {
        Stamped s = COMMANDS.get(id);
        return Optional.ofNullable(s == null ? null : s.cmd());
    }

    /** Stops driving the construct: no more forces from this mod (the engine's own physics go on). */
    public static void stopDriving(long id) {
        COMMANDS.remove(id);
        STATS.remove(id);
    }

    /**
     * Gives the construct its wings (D52): one wing per position, lift and drag power in the engine's units; positions
     * no longer in the list lose their wing. The engine's aerodynamics do the rest. Needs the construct loaded.
     */
    public static boolean setWings(ServerLevel level, long id, java.util.Collection<BlockPos> wings, java.util.Collection<BlockPos> gone, double lift, double drag) {
        return setWings(level, id, wings, gone, lift, drag, 0);
    }

    /**
     * As below, each wing lifting along its own direction in the construct's frame (MB-17d): up for a flat wing, across
     * for a fin, which has no camber (it lifts only when the air meets it at an angle).
     */
    public static boolean setWings(ServerLevel level, long id, java.util.Map<BlockPos, Direction> wings, java.util.Collection<BlockPos> gone, double lift, double drag,
                                   double camber) {
        if (!isPresent()) {
            return false;
        }
        try {
            LoadedServerShip ship = loadedShip(level.getServer(), id);
            if (ship == null) {
                return false;
            }
            org.valkyrienskies.core.api.ships.WingManager wm = ship.getWingManager();
            int group = wm.getFirstWingGroupId();
            if (group < 0) {
                group = wm.createWingGroup(true);
            }
            org.valkyrienskies.core.api.ships.Wing none = new org.valkyrienskies.core.api.ships.Wing(new Vector3d(0, 1, 0), 0.0, 0.0, null, 0.0);
            java.util.Map<Direction, org.valkyrienskies.core.api.ships.Wing> kinds = new java.util.EnumMap<>(Direction.class);
            for (BlockPos p : gone) {
                wm.setWing(group, p.getX(), p.getY(), p.getZ(), none);
            }
            for (var w : wings.entrySet()) {
                Direction d = w.getValue();
                org.valkyrienskies.core.api.ships.Wing wing = kinds.computeIfAbsent(d, k -> new org.valkyrienskies.core.api.ships.Wing(
                        new Vector3d(k.getStepX(), k.getStepY(), k.getStepZ()), lift, drag, null, k == Direction.UP ? camber : 0.0));
                wm.setWing(group, w.getKey().getX(), w.getKey().getY(), w.getKey().getZ(), wing);
            }
            return true;
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies refused the wings of construct {}", id, e);
            return false;
        }
    }

    /**
     * A wing tile as the engine is given it (MB-40i): the way it lifts in its construct's frame, its lift and drag powers
     * and its camber (radians). Plain values; the bridge makes the engine's own wing of it.
     */
    public record WingSpec(Direction normal, double lift, double drag, double camber) {}

    /** As above, each wing with its own figures (MB-40i: a tier's lift and drag). */
    public static boolean setWings(ServerLevel level, long id, java.util.Map<BlockPos, WingSpec> wings, java.util.Collection<BlockPos> gone) {
        if (!isPresent()) {
            return false;
        }
        try {
            LoadedServerShip ship = loadedShip(level.getServer(), id);
            if (ship == null) {
                return false;
            }
            org.valkyrienskies.core.api.ships.WingManager wm = ship.getWingManager();
            int group = wm.getFirstWingGroupId();
            if (group < 0) {
                group = wm.createWingGroup(true);
            }
            org.valkyrienskies.core.api.ships.Wing none = new org.valkyrienskies.core.api.ships.Wing(new Vector3d(0, 1, 0), 0.0, 0.0, null, 0.0);
            java.util.Map<WingSpec, org.valkyrienskies.core.api.ships.Wing> kinds = new java.util.HashMap<>();
            for (BlockPos p : gone) {
                wm.setWing(group, p.getX(), p.getY(), p.getZ(), none);
            }
            for (var w : wings.entrySet()) {
                org.valkyrienskies.core.api.ships.Wing wing = kinds.computeIfAbsent(w.getValue(), k -> new org.valkyrienskies.core.api.ships.Wing(
                        new Vector3d(k.normal().getStepX(), k.normal().getStepY(), k.normal().getStepZ()), k.lift(), k.drag(), null, k.camber()));
                wm.setWing(group, w.getKey().getX(), w.getKey().getY(), w.getKey().getZ(), wing);
            }
            return true;
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies refused the wings of construct {}", id, e);
            return false;
        }
    }

    /** As above with a camber (radians): the angle of attack at which a level wing lifts (MB-15c). */
    public static boolean setWings(ServerLevel level, long id, java.util.Collection<BlockPos> wings, java.util.Collection<BlockPos> gone, double lift, double drag,
                                   double camber) {
        if (!isPresent()) {
            return false;
        }
        try {
            LoadedServerShip ship = loadedShip(level.getServer(), id);
            if (ship == null) {
                return false;
            }
            org.valkyrienskies.core.api.ships.WingManager wm = ship.getWingManager();
            int group = wm.getFirstWingGroupId();
            if (group < 0) {
                group = wm.createWingGroup(true);
            }
            org.valkyrienskies.core.api.ships.Wing wing = new org.valkyrienskies.core.api.ships.Wing(new Vector3d(0, 1, 0), lift, drag, null, camber);
            org.valkyrienskies.core.api.ships.Wing none = new org.valkyrienskies.core.api.ships.Wing(new Vector3d(0, 1, 0), 0.0, 0.0, null, 0.0);
            for (BlockPos p : gone) {
                wm.setWing(group, p.getX(), p.getY(), p.getZ(), none);
            }
            for (BlockPos p : wings) {
                wm.setWing(group, p.getX(), p.getY(), p.getZ(), wing);
            }
            return true;
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies refused the wings of construct {}", id, e);
            return false;
        }
    }

    /** The helm's facing turned into the world, for the heading; empty when the construct is gone. */
    public static Optional<Vec3> forwardInWorld(MinecraftServer server, long id, Direction facing) {
        if (!isPresent()) {
            return Optional.empty();
        }
        try {
            ServerShip ship = serverShip(server, id);
            if (ship == null) {
                return Optional.empty();
            }
            Vector3d f = ship.getTransform().transformDirectionNoScalingFromShipToWorld(
                    new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ()), new Vector3d());
            return Optional.of(new Vec3(f.x, f.y, f.z));
        } catch (LinkageError | RuntimeException e) {
            return Optional.empty();
        }
    }

    public static String version() {
        return ModList.get().getModContainerById(MOD_ID)
                .map(c -> c.getModInfo().getVersion().toString()).orElse("not loaded");
    }

    /**
     * Turns the given world blocks into one new construct. The blocks move into the shipyard (the originals become
     * air) and the construct appears where they stood. Returns the construct's id, or empty when Valkyrien Skies is not
     * there or refused.
     */
    public static Optional<Long> assemble(ServerLevel level, Set<BlockPos> blocks) {
        if (!isPresent() || blocks.isEmpty()) {
            return Optional.empty();
        }
        MOVING.incrementAndGet();
        try {
            ServerShip ship = ShipAssembler.assembleToShip(level, blocks, 1.0);
            return Optional.of(ship.getId());
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies could not assemble {} blocks", blocks.size(), e);
            return Optional.empty();
        } finally {
            MOVING.decrementAndGet();
        }
    }

    /** The ids of every engine ship whose chunks lie in this level (constructs or not). */
    public static List<Long> constructIds(ServerLevel level) {
        List<Long> out = new ArrayList<>();
        if (!isPresent()) {
            return out;
        }
        try {
            String dim = ValkyrienSkies.getDimensionId(level);
            for (ServerShip ship : ValkyrienSkies.getShipWorld(level.getServer()).getAllShips()) {
                if (dim.equals(ship.getChunkClaimDimension())) {
                    out.add(ship.getId());
                }
            }
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies could not list its ships", e);
        }
        return out;
    }

    /** The construct's velocity in the world, blocks a second (zero when it is gone). */
    public static Vec3 velocity(MinecraftServer server, long id) {
        if (!isPresent()) {
            return Vec3.ZERO;
        }
        try {
            ServerShip ship = serverShip(server, id);
            if (ship == null) {
                return Vec3.ZERO;
            }
            Vector3dc v = ship.getVelocity();
            return new Vec3(v.x(), v.y(), v.z());
        } catch (LinkageError | RuntimeException e) {
            return Vec3.ZERO;
        }
    }

    /**
     * The highest top of any other construct in the world column at {@code x, z} below {@code fromY} (MB-15d), or the
     * bottom of the world when there is none.
     */
    public static double constructTopBelow(Level level, double x, double z, double fromY, long self) {
        double best = level.getMinBuildHeight();
        if (!isPresent()) {
            return best;
        }
        try {
            org.joml.primitives.AABBd column = new org.joml.primitives.AABBd(x - 0.5, level.getMinBuildHeight(), z - 0.5, x + 0.5, fromY, z + 0.5);
            for (Ship ship : ValkyrienSkies.getShipsIntersecting(level, column)) {
                if (ship.getId() == self) {
                    continue;
                }
                double top = ship.getWorldAABB().maxY();
                if (top <= fromY) {
                    best = Math.max(best, top);
                }
            }
        } catch (LinkageError | RuntimeException e) {
            // no constructs then
        }
        return best;
    }

    /** The constructs whose world boxes come within {@code radius} of a world position (MB-15f). */
    public static List<Long> constructsNear(Level level, Vec3 centre, double radius) {
        List<Long> out = new ArrayList<>();
        if (!isPresent()) {
            return out;
        }
        try {
            org.joml.primitives.AABBd box = new org.joml.primitives.AABBd(centre.x - radius, centre.y - radius, centre.z - radius,
                    centre.x + radius, centre.y + radius, centre.z + radius);
            for (Ship ship : ValkyrienSkies.getShipsIntersecting(level, box)) {
                out.add(ship.getId());
            }
        } catch (LinkageError | RuntimeException e) {
            // none then
        }
        return out;
    }

    /** A world direction turned into the construct's own frame (MB-15g). */
    public static Optional<Vec3> directionToShip(MinecraftServer server, long id, Vec3 dir) {
        if (!isPresent()) {
            return Optional.empty();
        }
        try {
            ServerShip ship = serverShip(server, id);
            if (ship == null) {
                return Optional.empty();
            }
            Vector3d d = ship.getTransform().transformDirectionNoScalingFromWorldToShip(new Vector3d(dir.x, dir.y, dir.z), new Vector3d());
            return Optional.of(new Vec3(d.x, d.y, d.z));
        } catch (LinkageError | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Client: the matrix that draws a construct's shipyard block where it is drawn in the world (MB-15g's plating), in doubles. */
    public static Optional<org.joml.Matrix4d> renderMatrix(Level level, BlockPos pos) {
        if (!isPresent()) {
            return Optional.empty();
        }
        try {
            if (ValkyrienSkies.getShipManagingBlock(level, pos) instanceof org.valkyrienskies.core.api.ships.ClientShip ship) {
                return Optional.of(new org.joml.Matrix4d(ship.getRenderTransform().getShipToWorld()));
            }
        } catch (LinkageError | RuntimeException e) {
            // not a construct
        }
        return Optional.empty();
    }

    /** The engine's mass of a construct (kilograms), 0 when it is gone; cheaper than {@link #construct}. */
    public static double massOf(MinecraftServer server, long id) {
        if (!isPresent() || id == 0) {
            return 0;
        }
        try {
            ServerShip ship = serverShip(server, id);
            return ship == null ? 0 : ship.getInertiaData().getMass();
        } catch (LinkageError | RuntimeException e) {
            return 0;
        }
    }

    /** True when the construct's chunks lie in this level's world (MB-16e: look for its core only there). */
    public static boolean isInLevel(ServerLevel level, long id) {
        if (!isPresent()) {
            return false;
        }
        try {
            ServerShip ship = serverShip(level.getServer(), id);
            return ship != null && ValkyrienSkies.getDimensionId(level).equals(ship.getChunkClaimDimension());
        } catch (LinkageError | RuntimeException e) {
            return false;
        }
    }

    /** The construct with this id, if it still exists. */
    public static Optional<Construct> construct(MinecraftServer server, long id) {
        if (!isPresent() || id == 0) {
            return Optional.empty();
        }
        try {
            ServerShip ship = serverShip(server, id);
            return ship == null ? Optional.empty() : Optional.of(describe(ship));
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies lookup of construct {} failed", id, e);
            return Optional.empty();
        }
    }

    /** The construct whose shipyard holds this block, if the block is part of one. Works on the client too. */
    public static Optional<Construct> constructAt(Level level, BlockPos pos) {
        if (!isPresent()) {
            return Optional.empty();
        }
        try {
            Ship ship = ValkyrienSkies.getShipManagingBlock(level, pos);
            return ship == null ? Optional.empty() : Optional.of(describe(ship));
        } catch (LinkageError | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** True when the block position lies in the shipyard (so it belongs to a construct, not to the world). */
    public static boolean isInShipyard(Level level, BlockPos pos) {
        if (!isPresent()) {
            return false;
        }
        try {
            return ValkyrienSkies.isBlockInShipyard(level, pos);
        } catch (LinkageError | RuntimeException e) {
            return false;
        }
    }

    /**
     * True when the ship whose shipyard holds this position could have a block there, its chunk loaded or not (D177): within
     * the ship's box, in a chunk the engine loads with the ship. The box alone is not enough and neither is the chunk: the
     * engine also counts the empty chunks around the ship as the ship's.
     */
    public static boolean shipReaches(Level level, BlockPos pos) {
        if (!isPresent()) {
            return false;
        }
        try {
            Ship ship = ValkyrienSkies.getShipManagingBlock(level, pos);
            AABBic box = ship == null ? null : ship.getShipAABB(); // its upper corner lies one past the last block
            return box != null && pos.getX() >= box.minX() && pos.getX() < box.maxX() && pos.getY() >= box.minY() && pos.getY() < box.maxY()
                    && pos.getZ() >= box.minZ() && pos.getZ() < box.maxZ() && ship.getActiveChunksSet().contains(pos.getX() >> 4, pos.getZ() >> 4);
        } catch (LinkageError | RuntimeException e) {
            return false;
        }
    }

    /**
     * Client or server: the world velocity (blocks a second) of the construct whose shipyard holds this block, from its
     * last two ticks' positions (MB-21b: particles leave a part moving with it); zero for a block of the world.
     */
    public static Vec3 velocityAt(Level level, BlockPos pos) {
        if (!isPresent()) {
            return Vec3.ZERO;
        }
        try {
            Ship ship = ValkyrienSkies.getShipManagingBlock(level, pos);
            if (ship == null) {
                return Vec3.ZERO;
            }
            Vector3dc now = ship.getTransform().getPositionInWorld(), before = ship.getPrevTickTransform().getPositionInWorld();
            return new Vec3((now.x() - before.x()) * 20, (now.y() - before.y()) * 20, (now.z() - before.z()) * 20);
        } catch (LinkageError | RuntimeException e) {
            return Vec3.ZERO;
        }
    }

    /** A position that may lie in a construct's shipyard, turned into the place it is drawn in the world. */
    public static Vec3 toWorld(Level level, Vec3 pos) {
        if (!isPresent()) {
            return pos;
        }
        try {
            return ValkyrienSkies.positionToWorld(level, pos);
        } catch (LinkageError | RuntimeException e) {
            return pos;
        }
    }

    /** Parks a construct (no physics: it stands where it is) or lets it go again. */
    public static boolean setParked(ServerLevel level, long id, boolean parked) {
        if (!isPresent()) {
            return false;
        }
        try {
            ServerShip ship = serverShip(level.getServer(), id);
            if (ship == null) {
                return false;
            }
            ship.setStatic(parked);
            return true;
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies could not park construct {}", id, e);
            return false;
        }
    }

    /**
     * Removes a construct. With {@code removeBlocks} its blocks in the shipyard are cleared too (nothing is dropped);
     * without it they stay in the shipyard as plain world blocks. Returns false when Valkyrien Skies refused.
     */
    public static boolean remove(ServerLevel level, long id, boolean removeBlocks) {
        BUSY.add(id);
        MOVING.incrementAndGet();
        try {
            return removeNow(level, id, removeBlocks);
        } finally {
            MOVING.decrementAndGet();
            BUSY.remove(id);
        }
    }

    private static boolean removeNow(ServerLevel level, long id, boolean removeBlocks) {
        if (!isPresent()) {
            return false;
        }
        try {
            ServerShip ship = serverShip(level.getServer(), id);
            if (ship == null) {
                return false;
            }
            ShipAssembler.INSTANCE.deleteShip(level, ship, removeBlocks, false);
            return true;
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies could not remove construct {}", id, e);
            return false;
        }
    }

    /**
     * Puts a construct's blocks back into the world where it stands, turned to the nearest 90 degrees (D19), block
     * entities and their contents with them, and removes the construct. Nothing moves when a target cell is not free.
     */
    public static Release release(ServerLevel level, long id) {
        BUSY.add(id);
        MOVING.incrementAndGet();
        try {
            return releaseNow(level, id);
        } finally {
            MOVING.decrementAndGet();
            BUSY.remove(id);
        }
    }

    private static Release releaseNow(ServerLevel level, long id) {
        if (!isPresent()) {
            return Release.failed("engine");
        }
        try {
            ServerShip ship = serverShip(level.getServer(), id);
            if (ship == null) {
                return Release.failed("gone");
            }
            AABBic box = ship.getShipAABB();
            if (box == null) {
                ShipAssembler.INSTANCE.deleteShip(level, ship, false, false);
                return new Release(true, "", Map.of());
            }
            ShipTransform t = ship.getTransform();
            Rotation rotation = snapped(t.getShipToWorldRotation());
            Matrix4d m = new Matrix4d().translate(t.getPositionInWorld()).rotate(quaternion(rotation)).translate(new Vector3d(t.getPositionInShip()).negate());
            // pass 1: every block of the construct and where it goes
            List<BlockPos> froms = new ArrayList<>();
            Map<BlockPos, BlockPos> moved = new HashMap<>();
            for (int x = box.minX(); x < box.maxX(); x++) {
                for (int y = box.minY(); y < box.maxY(); y++) {
                    for (int z = box.minZ(); z < box.maxZ(); z++) {
                        BlockPos from = new BlockPos(x, y, z);
                        if (level.getBlockState(from).isAir()) {
                            continue;
                        }
                        Vector3d w = m.transformPosition(new Vector3d(x + 0.5, y + 0.5, z + 0.5));
                        BlockPos to = BlockPos.containing(w.x, w.y, w.z);
                        if (to.getY() < level.getMinBuildHeight() || to.getY() >= level.getMaxBuildHeight()) {
                            return Release.failed("height");
                        }
                        froms.add(from);
                        moved.put(from, to);
                    }
                }
            }
            for (BlockPos to : moved.values()) {
                BlockState there = level.getBlockState(to);
                if (!there.isAir() && !there.canBeReplaced()) {
                    return Release.failed("blocked");
                }
            }
            // pass 2: lift every block out of the shipyard with its block entity's data
            List<BlockState> states = new ArrayList<>(froms.size());
            List<CompoundTag> tags = new ArrayList<>(froms.size());
            for (BlockPos from : froms) {
                states.add(level.getBlockState(from));
                BlockEntity be = level.getBlockEntity(from);
                tags.add(be == null ? null : be.saveWithoutMetadata());
            }
            for (BlockPos from : froms) {
                level.removeBlockEntity(from);
                level.setBlock(from, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            // pass 3: set them down in the world, turned, then let their neighbours know
            for (int i = 0; i < froms.size(); i++) {
                BlockPos to = moved.get(froms.get(i));
                BlockState state = states.get(i).rotate(level, to, rotation);
                level.setBlock(to, state, 2 | 16);
                CompoundTag tag = tags.get(i);
                if (tag != null) {
                    BlockEntity be = level.getBlockEntity(to);
                    if (be != null) {
                        be.load(tag);
                        be.setChanged();
                    }
                }
            }
            for (BlockPos to : moved.values()) {
                level.blockUpdated(to, level.getBlockState(to).getBlock());
            }
            ShipAssembler.INSTANCE.deleteShip(level, ship, false, false);
            return new Release(true, "", moved);
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Valkyrien Skies could not release construct {}", id, e);
            return Release.failed("engine");
        }
    }

    /** The world rotation nearest to the ship's: which way the ship's +x axis points now. */
    static Rotation snapped(Quaterniondc q) {
        Vector3d fwd = q.transform(new Vector3d(1, 0, 0));
        Rotation best = Rotation.NONE;
        double bestDot = -2;
        for (Rotation r : Rotation.values()) {
            Vector3d axis = quaternion(r).transform(new Vector3d(1, 0, 0));
            double dot = axis.dot(fwd);
            if (dot > bestDot) {
                bestDot = dot;
                best = r;
            }
        }
        return best;
    }

    /** Minecraft's rotation as a turn about +y: CLOCKWISE_90 takes +x to +z, as {@link Rotation#rotate} takes north to east. */
    static Quaterniond quaternion(Rotation r) {
        double angle = switch (r) {
            case NONE -> 0;
            case CLOCKWISE_90 -> -Math.PI / 2;
            case CLOCKWISE_180 -> Math.PI;
            case COUNTERCLOCKWISE_90 -> Math.PI / 2;
        };
        return new Quaterniond().rotateY(angle);
    }

    @Nullable
    private static ServerShip serverShip(MinecraftServer server, long id) {
        ServerShipWorld world = ValkyrienSkies.getShipWorld(server);
        return world == null ? null : world.getAllShips().getById(id);
    }

    private static Construct describe(Ship ship) {
        Vector3dc p = ship.getTransform().getPositionInWorld();
        @Nullable AABBic box = ship.getShipAABB();
        BlockPos min = box == null ? null : new BlockPos(box.minX(), box.minY(), box.minZ());
        BlockPos max = box == null ? null : new BlockPos(box.maxX(), box.maxY(), box.maxZ());
        double mass = ship instanceof ServerShip s ? s.getInertiaData().getMass() : 0;
        boolean parked = ship instanceof ServerShip s && s.isStatic();
        Vec3 centre = null;
        if (ship instanceof ServerShip s) {
            Vector3dc c = s.getInertiaData().getCenterOfMass();
            centre = new Vec3(c.x(), c.y(), c.z());
        }
        Vector3dc v = ship.getVelocity();
        return new Construct(ship.getId(), new Vec3(p.x(), p.y(), p.z()), min, max, mass, v.length(), parked, centre);
    }
}
