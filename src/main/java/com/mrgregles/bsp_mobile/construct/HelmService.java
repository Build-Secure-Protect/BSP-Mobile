package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.Construct;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.Inputs;
import com.mrgregles.bsp_mobile.construct.CoreService.Outcome;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving (D37 to D42): taking a helm, the helm's tick (the driver's keys become the construct's command, the
 * construct unparks under a driver and parks itself when left standing), the anchor, and which helms a construct
 * carries. Valkyrien Skies only through the bridge.
 */
public final class HelmService {
    private static final int REFRESH_TICKS = 40;

    private HelmService() {}

    private static Optional<HelmBlockEntity> helm(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof HelmBlockEntity be ? Optional.of(be) : Optional.empty();
    }

    /** Right-click on the helm: the player takes it when the construct is assembled, has a core whose lock admits them, and the helm is free. */
    public static Outcome take(ServerLevel level, BlockPos pos, ServerPlayer player) {
        Optional<HelmBlockEntity> helm = helm(level, pos);
        if (helm.isEmpty()) {
            return Outcome.failed("no_helm");
        }
        HelmBlockEntity be = helm.get();
        Construct c = ValkyrienSkiesBridge.constructAt(level, pos).orElse(null);
        if (c == null) {
            return Outcome.failed("assemble_first");
        }
        Optional<MobileCoreBlockEntity> core = CoreService.coreOf(level, c.id());
        if (core.isEmpty()) {
            return Outcome.failed("no_core");
        }
        if (!Access.admitted(level, core.get(), player)) {
            return Outcome.failed("locked");
        }
        if (ValkyrienSkiesBridge.driverOf(level, be.seat()).isPresent()) {
            return Outcome.failed("taken");
        }
        Direction facing = be.facing();
        BlockPos standAt = pos.relative(facing.getOpposite());
        ConstructCache.Entry aboardNow = ConstructCache.of(level, core.get());
        Optional<UUID> seat = ValkyrienSkiesBridge.mount(level, c.id(), standAt, facing, player);
        if (seat.isEmpty()) {
            return Outcome.failed("engine");
        }
        be.setSeat(seat.get(), player.getUUID(), player.getGameProfile().getName());
        be.setShipId(c.id());
        be.setCore(core.get().getBlockPos(), aboardNow.rules());
        be.setParts(aboardNow.parts());
        ValkyrienSkiesBridge.setParked(level, c.id(), false);
        return new Outcome(true, "", c.id(), null);
    }

    /** True when the construct's core is locked against this driver (D160): its lock no longer admits them. */
    public static boolean lockedOut(ServerLevel level, long shipId, ServerPlayer driver) {
        return ConstructCache.coreFor(level, shipId).map(core -> !Access.admitted(level, core, driver)).orElse(false);
    }

    /** The helm is removed or its construct released: the driver steps off and the construct stops being driven from it. */
    public static void leave(ServerLevel level, HelmBlockEntity be) {
        if (be.shipId() != 0) {
            ValkyrienSkiesBridge.removeSeat(level, be.shipId(), be.seat());
            ValkyrienSkiesBridge.stopDriving(be.shipId());
        }
        be.clearSeat();
    }

    /**
     * Once a second (spread by position), the helm's {@code live} follows its construct: assembled and not parked
     * (MB-50e, D300). Set as a redraw only (flag 2), so the construct does not gather again.
     */
    static void showLive(ServerLevel level, BlockPos pos, boolean live) {
        if ((level.getGameTime() + (pos.asLong() & 15)) % 20 != 0) {
            return;
        }
        net.minecraft.world.level.block.state.BlockState s = level.getBlockState(pos);
        if (s.hasProperty(HelmBlock.LIVE) && s.getValue(HelmBlock.LIVE) != live) {
            level.setBlock(pos, s.setValue(HelmBlock.LIVE, live), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            if (s.getBlock() instanceof BridgeConsoleBlock console) {
                console.desksLive(level, pos, s, live); // the desks light with it (MB-50f, D305)
            }
        }
    }

    /** The helm's ticker. */
    public static void tick(ServerLevel level, HelmBlockEntity be) {
        Construct c = ValkyrienSkiesBridge.constructAt(level, be.getBlockPos()).orElse(null);
        showLive(level, be.getBlockPos(), c != null && !c.parked());
        if (c == null) {
            if (be.shipId() != 0) {
                leave(level, be);
                be.setShipId(0);
            }
            return;
        }
        be.setShipId(c.id());
        // what is aboard comes from the cache, gathered again only when the construct changes (MB-15a)
        Optional<ConstructCache.Entry> entry = ConstructCache.forShip(level, c.id());
        boolean refresh = false;
        if (entry.isPresent()) {
            ConstructCache.Entry k = entry.get();
            be.setCore(k.corePos(), k.rules());
            be.setParts(k.parts());
            if (be.refreshDue(REFRESH_TICKS)) {
                refresh = true;
                be.setClosedRegion(Where.closedRegion(level, k.corePos()));
                be.setCeiling(k.rules().capped() ? ceiling(level, c, k.rules()) : Integer.MAX_VALUE);
            }
        } else {
            be.setCore(null, ConstructRules.FREE);
            be.setClosedRegion(false);
            be.setParts(Parts.NONE);
            be.setCeiling(Integer.MAX_VALUE);
        }
        // the driver, if still seated
        Optional<ServerPlayer> driver = ValkyrienSkiesBridge.driverOf(level, be.seat());
        if (be.hasDriver() && driver.isEmpty()) {
            ValkyrienSkiesBridge.removeSeat(level, c.id(), be.seat());
            be.clearSeat();
        }
        // every two seconds: a driver the lock no longer admits (locked after they sat, or stolen from under them) steps away (D160)
        if (refresh && driver.isPresent() && lockedOut(level, c.id(), driver.get())) {
            driver.get().displayClientMessage(net.minecraft.network.chat.Component.translatable("message.bsp_mobile.helm.locked_out"), true);
            ValkyrienSkiesBridge.removeSeat(level, c.id(), be.seat());
            be.clearSeat();
            driver = Optional.empty();
        }
        Inputs in = driver.isPresent() || be.autopilot() ? ValkyrienSkiesBridge.inputs(level.getServer(), c.id()) : Inputs.NONE;
        if (driver.isPresent() && MobileConfig.driveKeyReadout() && level.getGameTime() % 5 == 0) {
            driver.get().displayClientMessage(net.minecraft.network.chat.Component.translatable("message.bsp_mobile.helm.keys", keysOf(in)), true);
        }
        // one helm commands the construct: the driven one, else the first (MB-16c); the others only keep their seats
        if (entry.isPresent() && !leader(level, entry.get()).equals(be.getBlockPos())) {
            be.setStillTicks(0);
            return;
        }
        Channels.Bus bus = Channels.read(level, be.parts().controls());
        if (be.autopilot() && !Double.isNaN(be.autoHoldY())) {
            bus = new Channels.Bus(bus.values(), bus.holdMask(), be.autoHoldY()); // the autopilot's height wins (D87)
        }
        Parts parts = withHealth(level, entry, be.parts());
        Drive.Command cmd = command(in, be.facing(), parts, be.rules(), be.closedRegion(), c.positionInWorld().y, be.ceiling(), ValkyrienSkiesBridge.air(level), bus,
                Water.sample(level, parts.thrusters()), Ground.sample(level, parts.thrusters()));
        // the control surfaces swing toward their keys (MB-40a, D243; MB-40b, D250) and their swing goes to the players near them (D244)
        be.setYawSwing(Surfaces.swingTick(be.yawSwing(), in.left()));
        be.setPitchSwing(Surfaces.swingTick(be.pitchSwing(), Surfaces.pitchTarget(cmd)));
        be.setRollSwing(Surfaces.swingTick(be.rollSwing(), in.left())); // the ailerons bank with A and D (MB-40c, D258)
        // the flaps lower with their channels (MB-40d, D265)
        Drive.Deflection swung = Surfaces.of(be.yawSwing(), be.pitchSwing(), be.rollSwing(), Surfaces.lower(c.id(), bus.values(), level.getGameTime()));
        cmd = cmd.withSurfaces(swung);
        Surfaces.sync(level, parts.thrusters(), swung, be.facing().getStepX(), be.facing().getStepZ(), be.getBlockPos().getX() + 0.5, be.getBlockPos().getZ() + 0.5);
        if (entry.isPresent() && driver.isPresent()) {
            HelmHud.send(level, driver.get(), c, entry.get(), be.facing()); // the Helm HUD (MB-19e)
        }
        if (entry.isPresent()) {
            wear(level, c.id(), parts); // once per construct: the commanding helm's ticker
            ConstructCache.knownCore(level, c.id()).ifPresent(core -> {
                Stress.check(level, c.id(), entry.get(), core);
                Fuel.tick(level, c.id(), entry.get(), core, ValkyrienSkiesBridge.driveStats(c.id()).throttles());
            });
        }
        ValkyrienSkiesBridge.drive(level, c.id(), cmd);
        // a channel at work (a throttle open or holding, a receiver powered) drives the construct as a driver would (D101)
        boolean channels = active(bus);
        if (driver.isPresent() || be.autopilot() || channels) {
            if ((cmd.driving() || channels) && c.parked()) {
                ValkyrienSkiesBridge.setParked(level, c.id(), false);
            }
            be.setStillTicks(0);
            return;
        }
        // nobody driving: park once it has stood still long enough (D40)
        if (!c.parked()) {
            if (c.speed() < MobileConfig.movingSpeed()) {
                be.setStillTicks(be.stillTicks() + 1);
                if (be.stillTicks() >= MobileConfig.driveParkTicks()) {
                    ValkyrienSkiesBridge.setParked(level, c.id(), true);
                    be.setStillTicks(0);
                }
            } else {
                be.setStillTicks(0);
            }
        }
    }

    /** The parts with their outputs from their health (MB-15f, D92). */
    static Parts withHealth(ServerLevel level, Optional<ConstructCache.Entry> entry, Parts parts) {
        if (entry.isEmpty()) {
            return parts;
        }
        Optional<MobileCoreBlockEntity> core = ConstructCache.knownCore(level, entry.get().shipId());
        if (core.isEmpty()) {
            return parts;
        }
        List<Drive.Part> outs = Health.apply(level, core.get(), parts.thrusters(), level.getGameTime() / 20.0);
        // a part without fuel pushes nothing (MB-15h); one given part of the power it asked for pushes that part (D174),
        // never more than its health allows: the lower of the two counts
        if (MobileConfig.fuelRequired()) {
            long id = entry.get().shipId();
            for (int i = 0; i < outs.size(); i++) {
                double got = Fuel.supply(id, i);
                if (got < 1 && Fuel.rateOf(id, i, outs.get(i), level) > 0) {
                    if (outs == parts.thrusters()) {
                        outs = new ArrayList<>(outs);
                    }
                    outs.set(i, outs.get(i).withOutput(Math.min(outs.get(i).output(), Math.max(0, got))));
                }
            }
        }
        return outs == parts.thrusters() ? parts : new Parts(parts.engines(), parts.floaters(), parts.balloons(), parts.wings(), parts.jets(), parts.jetsMedium(),
                parts.jetsLarge(), parts.wingPositions(), parts.blocks(), outs, parts.controls());
    }

    /**
     * Once a second, a running engine or jet wears by its throttle, down to a quarter of its health and no further (D91),
     * and so do the engine tiles that turn a propulsor (D175). The wear follows the share of power the part got (D174).
     * Each tile wears once a second at most, however many parts it turns (B37: a wheel is a part per tile).
     */
    static void wear(ServerLevel level, long id, Parts parts) {
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        double[] t = ValkyrienSkiesBridge.driveStats(id).throttles();
        Optional<MobileCoreBlockEntity> core = ConstructCache.knownCore(level, id);
        if (core.isEmpty()) {
            return;
        }
        double[] supplies = new double[parts.thrusters().size()];
        for (int i = 0; i < supplies.length; i++) {
            supplies[i] = Fuel.supply(id, i);
        }
        for (var w : wearing(level, parts.thrusters(), t, supplies).entrySet()) {
            if (Health.fraction(level, core.get(), w.getKey()) > 0.25) {
                Health.damage(level, id, w.getKey(), (float) (w.getValue() * MobileConfig.damageEngineWear()), false);
            }
        }
    }

    /**
     * How hard each tile wears this second (B37), 0 to 1 of a full second's wear: a running engine's or jet's own tile,
     * and the engine tiles turning a propulsor (D175), each by its part's throttle times the share of power the part got
     * (D174). A tile that several parts run (a wheel's engine, one part a tile) wears once, by the hardest of them.
     */
    public static java.util.Map<BlockPos, Double> wearing(net.minecraft.world.level.Level level, List<Drive.Part> parts, double[] throttles, double[] supplies) {
        java.util.Map<BlockPos, Double> out = new java.util.HashMap<>();
        java.util.Map<BlockPos, List<BlockPos>> engines = new java.util.HashMap<>();
        for (int i = 0; i < Math.min(throttles.length, parts.size()); i++) {
            Drive.Part p = parts.get(i);
            if (throttles[i] == 0 || p.block() == 0 || p.force() <= 0) {
                continue;
            }
            double hard = Math.abs(throttles[i]) * Math.max(0, Math.min(1, i < supplies.length ? supplies[i] : 1));
            if (hard <= 0) {
                continue;
            }
            BlockPos at = BlockPos.of(p.block());
            List<BlockPos> tiles = switch (p.kind()) {
                case ENGINE, JET -> List.of(at);
                case PROPELLER, MARINE, ROTOR, PADDLEWHEEL -> Parts.engineTiles(level, at, engines); // the engine turning it (D175)
                default -> List.of();
            };
            for (BlockPos tile : tiles) {
                out.merge(tile, hard, Math::max);
            }
        }
        return out;
    }

    /** The helm that commands a construct: the first with a driver, else the first aboard (MB-16c). */
    public static BlockPos leader(ServerLevel level, ConstructCache.Entry e) {
        for (BlockPos p : e.helmAt()) {
            if (level.getBlockEntity(p) instanceof HelmBlockEntity h && h.hasDriver()) {
                return p;
            }
        }
        for (BlockPos p : e.helmAt()) {
            if (level.getBlockEntity(p) instanceof HelmBlockEntity) {
                return p; // the first helm still standing (MB-16e)
            }
        }
        return BlockPos.ZERO;
    }

    /** True when any channel is open or held. */
    public static boolean active(Channels.Bus bus) {
        if (bus.holdMask() != 0) {
            return true;
        }
        for (float v : bus.values()) {
            if (v > 0) {
                return true;
            }
        }
        return false;
    }

    /** The keys an input carries, as "W · A" or "none" (the diagnostic readout, B10). */
    public static String keysOf(Inputs in) {
        StringBuilder sb = new StringBuilder();
        String[] names = {"W", "S", "A", "D", "space", "sprint", "down (V)"};
        boolean[] on = {in.forward() > 0, in.forward() < 0, in.left() > 0, in.left() < 0, in.up() > 0, in.sprint(), in.up() < 0};
        for (int i = 0; i < names.length; i++) {
            if (on[i]) {
                sb.append(sb.length() == 0 ? "" : " · ").append(names[i]);
            }
        }
        return sb.length() == 0 ? "none" : sb.toString();
    }

    /**
     * The helm's command from the driver's keys and what is aboard (D37, D52 to D55, MB-15a): the parts that push, the
     * world's gravity and the air's density at this height, the caps; client-free, for the tests.
     */
    public static Drive.Command command(Inputs in, Direction facing, Parts parts, ConstructRules rules, boolean closedRegion, double y, double ceilingY,
                                        ValkyrienSkiesBridge.Air air) {
        return command(in, facing, parts, rules, closedRegion, y, ceilingY, air, Channels.Bus.NONE, Drive.NO_WATER);
    }

    /** As above with the channels' state from the control blocks aboard (MB-15b). */
    public static Drive.Command command(Inputs in, Direction facing, Parts parts, ConstructRules rules, boolean closedRegion, double y, double ceilingY,
                                        ValkyrienSkiesBridge.Air air, Channels.Bus bus, float[] water) {
        return command(in, facing, parts, rules, closedRegion, y, ceilingY, air, bus, water, Drive.NO_WATER);
    }

    /** As above with the ground under each wheel (MB-15j). */
    public static Drive.Command command(Inputs in, Direction facing, Parts parts, ConstructRules rules, boolean closedRegion, double y, double ceilingY,
                                        ValkyrienSkiesBridge.Air air, Channels.Bus bus, float[] water, float[] ground) {
        List<Drive.Part> push = closedRegion ? Where.closedSteer(Where.closedChannels(parts.thrusters(), facing), facing) : parts.thrusters(); // D164, B12
        return new Drive.Command(push, parts.blocks(), Where.clampForward(in.forward(), closedRegion), in.left(), in.up(), in.sprint(),
                facing.getStepX(), facing.getStepZ(), air.gravity(), Drive.airDensity(y, air.seaLevel(), air.maxY()), y, ceilingY,
                rules.maxSpeed(), parts.buoyancy(), MobileConfig.driveTuning(), bus.values(), bus.holdMask(), bus.holdY(), water, parts.wings() > 0,
                Turbulence.level(), Turbulence.phase(), MobileConfig.driveTurbulenceSpeed(), ground);
    }

    /**
     * The core's ticker (D53 amended, B6): the standing lift and buoyancy of every live construct with parts, helm or
     * not, so a balloon raft or a construct hanging on jets holds its height with nobody aboard. While a helm stands
     * aboard its own ticker sends the command instead (the driver's keys on top of the same lift).
     */
    public static void tickCore(ServerLevel level, MobileCoreBlockEntity be) {
        if (!be.isAssembled()) {
            stopCoreDriving(be);
            return;
        }
        ConstructCache.Entry entry = ConstructCache.of(level, be);
        boolean closed = be.aboardRefreshDue(REFRESH_TICKS) || be.aboardParts() == null ? Where.closedRegion(level, be.getBlockPos()) : be.aboardClosed();
        be.setAboard(entry.parts(), entry.rules(), entry.helms(), closed);
        if (be.helmsAboard() > 0 || !be.aboardParts().any()) {
            stopCoreDriving(be);
            return;
        }
        Construct c = ValkyrienSkiesBridge.construct(level.getServer(), be.shipId()).orElse(null);
        if (c == null) {
            stopCoreDriving(be);
            return;
        }
        Channels.Bus bus = Channels.read(level, be.aboardParts().controls());
        Parts parts = withHealth(level, Optional.of(entry), be.aboardParts());
        if (be.aboardClosed()) {
            parts = parts.withThrusters(Where.closedChannels(parts.thrusters(), null)); // no helm: no channel pushes level (D164)
        }
        Drive.Command cmd = command(Inputs.NONE, Direction.NORTH, parts, be.aboardRules(), be.aboardClosed(), c.positionInWorld().y,
                be.aboardRules().capped() ? ceiling(level, c, be.aboardRules()) : Integer.MAX_VALUE, ValkyrienSkiesBridge.air(level), bus,
                Water.sample(level, parts.thrusters()), Ground.sample(level, parts.thrusters()));
        // no helm: the keyed surfaces stand at the centre (MB-40a); the flaps still lower with their channels (MB-40d),
        // taking the construct's north as its forward, as the rest of this command does
        Drive.Deflection swung = Surfaces.of(0, 0, 0, Surfaces.lower(be.shipId(), bus.values(), level.getGameTime()));
        cmd = cmd.withSurfaces(swung);
        Surfaces.sync(level, parts.thrusters(), swung);
        wear(level, be.shipId(), parts);
        Stress.check(level, be.shipId(), entry, be);
        Fuel.tick(level, be.shipId(), entry, be, ValkyrienSkiesBridge.driveStats(be.shipId()).throttles());
        if (c.parked() && active(bus)) {
            ValkyrienSkiesBridge.setParked(level, be.shipId(), false); // a channel at work frees it (D101)
        }
        be.setCoreDriving(ValkyrienSkiesBridge.drive(level, be.shipId(), cmd));
    }

    private static void stopCoreDriving(MobileCoreBlockEntity be) {
        if (be.coreDriving()) {
            ValkyrienSkiesBridge.stopDriving(be.shipId());
            be.setCoreDriving(false);
        }
    }

    /** The height a capped construct may not climb past: the ground beneath its position plus the cap (D55). */
    public static int ceiling(ServerLevel level, Construct c, ConstructRules rules) {
        if (!rules.capped()) {
            return Integer.MAX_VALUE;
        }
        int x = (int) Math.floor(c.positionInWorld().x), z = (int) Math.floor(c.positionInWorld().z);
        int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return ground + rules.maxHeight();
    }

    /** ANCHOR on the HELM tab: parks the construct, or frees it. */
    public static Outcome anchor(ServerLevel level, BlockPos corePos, ServerPlayer player, boolean down) {
        Optional<MobileCoreBlockEntity> core = CoreService.core(level, corePos);
        if (core.isEmpty()) {
            return Outcome.failed("no_core");
        }
        MobileCoreBlockEntity be = core.get();
        if (!Access.admitted(level, be, player)) {
            return Outcome.failed("locked");
        }
        if (!be.isAssembled()) {
            return Outcome.failed("not_assembled");
        }
        if (!ValkyrienSkiesBridge.setParked(level, be.shipId(), down)) {
            return Outcome.failed("gone");
        }
        for (HelmBlockEntity h : helmsOf(level, be.shipId())) {
            h.setStillTicks(0);
        }
        return new Outcome(true, "", be.shipId(), null);
    }

    /** The helms aboard a construct: from the cache (MB-15e), or a search of its shipyard box when it has no core. */
    public static List<HelmBlockEntity> helmsOf(ServerLevel level, long shipId) {
        Optional<ConstructCache.Entry> entry = ConstructCache.forShip(level, shipId);
        if (entry.isPresent()) {
            List<HelmBlockEntity> out = new ArrayList<>(entry.get().helms());
            for (BlockPos p : entry.get().helmAt()) {
                if (level.getBlockEntity(p) instanceof HelmBlockEntity h) {
                    out.add(h);
                }
            }
            return out;
        }
        return helmsInBox(level, shipId);
    }

    /** The helms in a construct's shipyard box, by search. */
    static List<HelmBlockEntity> helmsInBox(ServerLevel level, long shipId) {
        List<HelmBlockEntity> out = new ArrayList<>();
        Construct c = ValkyrienSkiesBridge.construct(level.getServer(), shipId).orElse(null);
        if (c == null || c.shipyardMin() == null || c.shipyardMax() == null) {
            return out;
        }
        for (int x = c.shipyardMin().getX(); x < c.shipyardMax().getX(); x++) {
            for (int y = c.shipyardMin().getY(); y < c.shipyardMax().getY(); y++) {
                for (int z = c.shipyardMin().getZ(); z < c.shipyardMax().getZ(); z++) {
                    if (level.getBlockEntity(new BlockPos(x, y, z)) instanceof HelmBlockEntity be) {
                        out.add(be);
                    }
                }
            }
        }
        return out;
    }

    /** The compass heading (0 north, 90 east) the helm's facing points to in the world, or -1 without a construct. */
    public static int heading(ServerLevel level, long shipId, @Nullable Direction facing) {
        Optional<net.minecraft.world.phys.Vec3> f = ValkyrienSkiesBridge.forwardInWorld(level.getServer(), shipId, facing == null ? Direction.NORTH : facing);
        if (f.isEmpty()) {
            return -1;
        }
        double yaw = Math.toDegrees(Math.atan2(-f.get().x, f.get().z)); // Minecraft's yaw: 0 south, 90 west
        int compass = (int) Math.round(yaw + 180) % 360;              // 0 north, clockwise
        return compass < 0 ? compass + 360 : compass;
    }
}
