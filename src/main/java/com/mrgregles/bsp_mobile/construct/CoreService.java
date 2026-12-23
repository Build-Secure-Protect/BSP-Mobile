package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.BspCore;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.Construct;
import com.mrgregles.bsp_mobile.network.CoreOutlinePacket;
import com.mrgregles.bsp_mobile.network.CoreViewPacket;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What the Mobile Core does, server side: the screen's data, assembling the gather into a construct, releasing it,
 * renaming, and buying a tier. Commands and screens go through here so they behave the same. Every action takes the
 * acting player, refused with {@code locked} when the core's lock does not admit them (D30); a null actor is the server
 * itself. Valkyrien Skies is reached only through the bridge; BSP-Core only through its adapter.
 */
public final class CoreService {
    /** How far a player may be from a core (in the world) to open or act on its screen. */
    private static final double REACH = 8.0;
    private static final int FIND_CORE_TICKS = 100;
    /** Constructs just assembled whose core has not been found in the shipyard yet (the engine may finish a tick later). */
    private static final List<Pending> PENDING = new ArrayList<>();

    private record Pending(ServerLevel level, long shipId, int ticksLeft) {}

    /** What an action did; {@code corePos} is where the core sits afterwards when it moved (the shipyard, or the world again). */
    public record Outcome(boolean ok, String reason, long shipId, @Nullable BlockPos corePos) {
        static Outcome failed(String reason) {
            return new Outcome(false, reason, 0, null);
        }
    }

    private CoreService() {}

    public static Optional<MobileCoreBlockEntity> core(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MobileCoreBlockEntity be ? Optional.of(be) : Optional.empty();
    }

    // ------------------------------------------------------------------ the screen

    /** Sends a player the core's screen (opening it) with the outline. */
    public static void open(ServerPlayer player, ServerLevel level, BlockPos pos) {
        send(player, level, pos, true, "");
    }

    /** Sends a fresh view to a player whose screen is open. */
    public static void refresh(ServerPlayer player, ServerLevel level, BlockPos pos, String note) {
        send(player, level, pos, false, note);
    }

    private static void send(ServerPlayer player, ServerLevel level, BlockPos pos, boolean open, String note) {
        Optional<MobileCoreBlockEntity> core = core(level, pos);
        if (core.isEmpty()) {
            return;
        }
        MobileCoreBlockEntity be = core.get();
        Gather.Result gather = Gather.gather(level, pos, Tiers.allowance(be.tier()));
        Construct c = be.isAssembled() ? ValkyrienSkiesBridge.construct(level.getServer(), be.shipId()).orElse(null) : null;
        if (be.isAssembled() && c == null) {
            be.setShipId(0); // the construct is gone (an admin removed it, or the world lost it)
        }
        ConstructState state = ConstructState.of(c != null, c != null && c.parked(), c == null ? 0 : c.speed(), MobileConfig.movingSpeed());
        Aboard aboard = aboard(level, gather);
        List<CoreViewPacket.Refused> refused = new ArrayList<>();
        java.util.Map<String, int[]> byKind = new java.util.LinkedHashMap<>();
        for (Gather.Refusal r : gather.refused()) {
            byKind.computeIfAbsent(r.block() + "|" + r.reason().ordinal(), k -> new int[]{0})[0]++;
        }
        for (var e : byKind.entrySet()) {
            String[] parts = e.getKey().split("\\|");
            refused.add(new CoreViewPacket.Refused(parts[0], Integer.parseInt(parts[1]), e.getValue()[0]));
        }
        List<CoreViewPacket.Kind> kinds = new ArrayList<>();
        gather.kinds().forEach((id, n) -> kinds.add(new CoreViewPacket.Kind(id.toString(), n)));
        int tier = be.tier();
        int nextAllowance = tier < Tiers.count() ? Tiers.allowance(tier + 1) : 0;
        boolean owner = be.owner() != null && be.owner().equals(player.getUUID());
        boolean coins = BspCore.coinsAvailable();
        int worth = coins ? BspCore.coinWorth(player) : 0;
        boolean admitted = Access.admitted(level, be, player);
        // the helms aboard (MB-4): the driver, the heading along the first helm's facing, the top speed with the totem's cap
        int helms = 0;
        String driverName = "";
        net.minecraft.core.Direction helmFacing = null;
        for (BlockPos p : gather.blocks()) {
            if (level.getBlockEntity(p) instanceof HelmBlockEntity h) {
                helms++;
                if (helmFacing == null) {
                    helmFacing = h.facing();
                }
                if (driverName.isEmpty() && h.hasDriver()) {
                    driverName = h.driverName();
                }
            }
        }
        int heading = c == null ? -1 : HelmService.heading(level, be.shipId(), helmFacing);
        boolean anchored = c != null && c.parked();
        boolean closedRegion = Where.closedRegion(level, pos);
        Parts parts = aboard.parts();
        // the flight figures (MB-15a): the engine's mass in tonnes, the lift and thrust aboard, the top speed they reach, the balance
        ValkyrienSkiesBridge.Air air = ValkyrienSkiesBridge.air(level);
        double rho = Drive.airDensity(c == null ? pos.getY() : c.positionInWorld().y, air.seaLevel(), air.maxY());
        double kg = c == null ? 0 : c.mass();
        double mass = kg / 1000;
        double liftTonnes = air.gravity() <= 0 ? 0 : parts.lift(rho) / air.gravity() / 1000;
        net.minecraft.core.Direction forward = helmFacing == null ? net.minecraft.core.Direction.NORTH : helmFacing;
        double thrust = parts.thrust(forward);
        double topSpeed = Drive.topSpeed(thrust, kg, parts.blocks(), MobileConfig.driveTuning(), rho, aboard.rules().maxSpeed());
        double balance = -1;
        double[] liftAt = parts.liftCentre(rho);
        if (c != null && c.massCentre() != null && !Double.isNaN(liftAt[0])) {
            balance = Math.hypot(liftAt[0] - c.massCentre().x, liftAt[1] - c.massCentre().z);
        }
        ValkyrienSkiesBridge.DriveStats stats = c == null || c.parked() ? ValkyrienSkiesBridge.DriveStats.NONE : ValkyrienSkiesBridge.driveStats(be.shipId());
        double liftUse = stats.liftAvailable() > 0 ? stats.liftNeeded() / stats.liftAvailable() : -1;
        double above = -1;
        if (c != null) {
            Ground.Reading g = Ground.of(level, be.shipId());
            above = Double.isNaN(g.below()) ? -1 : Math.max(0, c.positionInWorld().y - g.below());
        }
        double strain = 0, safe = 0;
        if (c != null) {
            Optional<ConstructCache.Entry> entry = ConstructCache.forShip(level, be.shipId());
            if (entry.isPresent()) {
                strain = Stress.strainOf(be.shipId());
                safe = Stress.safeSpeed(entry.get().strength(), entry.get().parts().blocks(), rho);
            }
        }
        double fuelAboard = -1, fuelBurn = 0, fuelFill = -1;
        double busFill = -1, busMinutes = -1, feIn = 0, feOut = 0;
        int starved = 0;
        if (c != null && MobileConfig.fuelRequired()) {
            Optional<ConstructCache.Entry> entry = ConstructCache.forShip(level, be.shipId());
            List<Drive.Part> burners = entry.map(e -> e.parts().thrusters()).orElse(List.of());
            boolean any = false;
            for (int i = 0; i < burners.size(); i++) {
                if (Fuel.rate(burners.get(i), level) > 0) {
                    any = true;
                    if (Fuel.dry(be.shipId(), i)) {
                        starved++;
                    }
                }
            }
            if (any) {
                double[] f = Fuel.state(be.shipId());
                fuelAboard = f[0];
                fuelBurn = f[1];
                fuelFill = entry.map(e -> HelmTable.fill(level, e.fuel())).orElse(-1.0);
                // the energy bus, where a machine is aboard or charge is left (MB-60b, D327)
                if (entry.isPresent() && EnergyBus.shown(level, entry.get(), be)) {
                    double[] flow = EnergyBus.flow(be.shipId());
                    busFill = EnergyBus.fill(be);
                    busMinutes = EnergyBus.minutes(be.shipId(), be);
                    feIn = flow[0];
                    feOut = flow[1];
                }
            }
        }
        CoreViewPacket.Flight flight = new CoreViewPacket.Flight(thrust / 1000, balance, liftUse, above, Turbulence.level(), strain, safe, fuelAboard, fuelBurn, starved, fuelFill,
                MobileConfig.driveTurbulenceSpeed(), busFill, busMinutes, feIn, feOut);
        // the HELM tab's parts table (MB-19c): outputs from the physics hook's throttles while live
        double speedShare = topSpeed > 0 && c != null ? c.speed() / topSpeed : 0;
        List<CoreViewPacket.Row> table = new ArrayList<>();
        for (HelmTable.Row r : HelmTable.rows(level, be, parts, c != null && !c.parked(), stats.throttles(), speedShare)) {
            table.add(new CoreViewPacket.Row(r.kind(), r.number(), r.channel(), r.output(), r.health()));
        }
        // the pre-flight check (MB-19d): for an assembled construct, the fuel networks from the cache when it has them
        List<CoreViewPacket.Check> checks = new ArrayList<>();
        if (c != null) {
            Fuel.Networks nets = ConstructCache.forShip(level, be.shipId()).map(ConstructCache.Entry::fuel)
                    .orElseGet(() -> Fuel.networks(level, gather.blocks(), parts.thrusters()));
            long busCharge = EnergyBus.charge(be);
            boolean busShown = ConstructCache.forShip(level, be.shipId()).map(e -> EnergyBus.shown(level, e, be)).orElse(busCharge > 0);
            for (Preflight.Result r : Preflight.run(level, parts, nets, liftTonnes, mass, busCharge, busShown)) {
                checks.add(new CoreViewPacket.Check(r.check().ordinal(), r.ok(), r.a(), r.b()));
            }
        }
        int height = c == null ? 0 : (int) Math.floor(c.positionInWorld().y);
        int ceiling = c == null || !aboard.rules().capped() ? -1 : HelmService.ceiling(level, c, aboard.rules());
        long[] plan = be.waypoints().stream().mapToLong(BlockPos::asLong).toArray();
        int keys = 0;
        if (c != null && !driverName.isEmpty()) {
            ValkyrienSkiesBridge.Inputs in = ValkyrienSkiesBridge.inputs(level.getServer(), be.shipId());
            keys = (in.forward() > 0 ? CoreViewPacket.KEY_W : 0) | (in.forward() < 0 ? CoreViewPacket.KEY_S : 0) | (in.left() > 0 ? CoreViewPacket.KEY_A : 0)
                    | (in.left() < 0 ? CoreViewPacket.KEY_D : 0) | (in.up() > 0 ? CoreViewPacket.KEY_SPACE : 0) | (in.sprint() ? CoreViewPacket.KEY_SPRINT : 0)
                    | (in.up() < 0 ? CoreViewPacket.KEY_DOWN : 0);
        }
        CoreViewPacket view = new CoreViewPacket(pos, open, be.name(), tier, gather.allowance(), gather.count(), gather.tooMany(), gather.unloaded(),
                state.ordinal(), c == null ? 0 : c.speed(), refused, kinds, aboard.totems, aboard.chests, aboard.machines,
                be.ownerName(), owner, nextAllowance, Tiers.count(), coins, Prices.ladder(), worth, coins ? Prices.breakdown(worth) : List.of(),
                be.locked(), admitted, be.stealRunning() ? be.thiefName() : "", be.stealLeft(), be.stealTotal(), be.stealOutside(),
                driverName, helms, heading, topSpeed, anchored, closedRegion,
                parts.engines(), parts.floaters(), parts.balloons(), parts.wings(), parts.jetsAll(), liftTonnes, mass, height, ceiling,
                plan, be.cruise(), be.planNext(), be.planRunning(), PlanService.distanceToNext(level, be), keys, flight, table, checks, note);
        MobileNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view);
        long[] taken = gather.blocks().stream().mapToLong(BlockPos::asLong).toArray();
        long[] left = gather.refused().stream().mapToLong(r -> r.pos().asLong()).toArray();
        MobileNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CoreOutlinePacket(pos, taken, left));
    }

    /** What the gather carries that the rules care about: placed totems (D2, D34), containers, and other block entities. */
    public record Aboard(int totems, int chests, int machines, Parts parts) {
        public ConstructRules rules() {
            return ConstructRules.of(totems);
        }
    }

    public static Aboard aboard(ServerLevel level, Gather.Result gather) {
        int totems = 0, chests = 0, machines = 0;
        for (BlockPos p : gather.blocks()) {
            BlockState state = level.getBlockState(p);
            if (BspCore.isTotem(state)) {
                totems++;
                continue;
            }
            BlockEntity be = level.getBlockEntity(p);
            if (be == null || be instanceof MobileCoreBlockEntity) {
                continue;
            }
            if (be instanceof Container) {
                chests++;
            } else {
                machines++;
            }
        }
        return new Aboard(totems, chests, machines, Parts.count(level, gather.blocks()));
    }

    // ------------------------------------------------------------------ actions

    /** True when the player may act on the core at {@code pos}: it exists and is within reach where it is drawn. */
    public static boolean canReach(ServerPlayer player, ServerLevel level, BlockPos pos) {
        // the distance and the chunk first, the block entity last: a lookup at a far or unloaded position would load the
        // chunk, or generate it, for whoever sent the position (MB-22a)
        Vec3 where = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(pos));
        if (player.position().distanceTo(where) > REACH + 1.0 || !level.isLoaded(pos)) {
            // or at the Bridge Console the screen was opened from, aboard the same construct (MB-50f, D302)
            if (!BridgeConsolePartBlock.reachesCore(player, level, pos)) {
                return false;
            }
        }
        return core(level, pos).isPresent();
    }

    /** Assembles the core's gather into a construct, parked where it stood. */
    public static Outcome assemble(ServerLevel level, BlockPos pos) {
        return assemble(level, pos, null);
    }

    public static Outcome assemble(ServerLevel level, BlockPos pos, @Nullable ServerPlayer actor) {
        Optional<MobileCoreBlockEntity> core = core(level, pos);
        if (core.isEmpty()) {
            return Outcome.failed("no_core");
        }
        MobileCoreBlockEntity be = core.get();
        if (!Access.admitted(level, be, actor)) {
            return Outcome.failed("locked");
        }
        if (be.isAssembled()) {
            return Outcome.failed("assembled");
        }
        String where = Where.assemblyRefused(level, pos, actor);
        if (!where.isEmpty()) {
            return Outcome.failed(where);
        }
        String cap = Constructs.capRefused(level.getServer(), be.owner());
        if (!cap.isEmpty()) {
            return Outcome.failed(cap);
        }
        if (!ValkyrienSkiesBridge.isPresent()) {
            return Outcome.failed("engine");
        }
        Gather.Result gather = Gather.gather(level, pos, Tiers.allowance(be.tier()));
        if (gather.tooMany()) {
            return Outcome.failed("too_many");
        }
        if (gather.unloaded()) {
            return Outcome.failed("not_loaded"); // a part of it is out of sight: taking the rest would cut it in two (D177)
        }
        if (gather.blocks().size() < 2) {
            return Outcome.failed("alone");
        }
        Optional<Long> id = ValkyrienSkiesBridge.assemble(level, gather.blocks());
        if (id.isEmpty()) {
            return Outcome.failed("engine");
        }
        ValkyrienSkiesBridge.setParked(level, id.get(), true);
        Optional<MobileCoreBlockEntity> moved = coreOf(level, id.get());
        if (moved.isPresent()) {
            moved.get().setShipId(id.get());
        } else {
            PENDING.add(new Pending(level, id.get(), FIND_CORE_TICKS));
        }
        return new Outcome(true, "", id.get(), moved.map(MobileCoreBlockEntity::getBlockPos).orElse(null));
    }

    /** Finds the construct's core in the shipyard and gives it the ship id. */
    private static boolean markCore(ServerLevel level, long shipId) {
        Optional<MobileCoreBlockEntity> core = coreOf(level, shipId);
        core.ifPresent(be -> be.setShipId(shipId));
        return core.isPresent();
    }

    /** The core block entity of a construct, found in its shipyard box. */
    public static Optional<MobileCoreBlockEntity> coreOf(ServerLevel level, long shipId) {
        Construct c = ValkyrienSkiesBridge.construct(level.getServer(), shipId).orElse(null);
        if (c == null || c.shipyardMin() == null || c.shipyardMax() == null) {
            return Optional.empty();
        }
        for (int x = c.shipyardMin().getX(); x < c.shipyardMax().getX(); x++) {
            for (int y = c.shipyardMin().getY(); y < c.shipyardMax().getY(); y++) {
                for (int z = c.shipyardMin().getZ(); z < c.shipyardMax().getZ(); z++) {
                    if (level.getBlockEntity(new BlockPos(x, y, z)) instanceof MobileCoreBlockEntity be) {
                        return Optional.of(be);
                    }
                }
            }
        }
        return Optional.empty();
    }

    /** Puts the construct's blocks back into the world (D19: only while parked). */
    public static Outcome release(ServerLevel level, BlockPos pos) {
        return release(level, pos, null);
    }

    public static Outcome release(ServerLevel level, BlockPos pos, @Nullable ServerPlayer actor) {
        Optional<MobileCoreBlockEntity> core = core(level, pos);
        if (core.isEmpty()) {
            return Outcome.failed("no_core");
        }
        MobileCoreBlockEntity be = core.get();
        if (!Access.admitted(level, be, actor)) {
            return Outcome.failed("locked");
        }
        if (!be.isAssembled()) {
            return Outcome.failed("not_assembled");
        }
        long shipId = be.shipId();
        Construct c = ValkyrienSkiesBridge.construct(level.getServer(), shipId).orElse(null);
        if (c == null) {
            be.setShipId(0);
            return Outcome.failed("gone");
        }
        if (c.speed() > MobileConfig.movingSpeed()) {
            return Outcome.failed("moving");
        }
        return setDown(level, shipId, pos);
    }

    /**
     * Sets a construct's blocks down in the world and forgets it: the core unmarked, the blocks' health and plating moved
     * with them (MB-16b). The release key and {@code /mobile remove} both come here (MB-22b, audit C2).
     */
    public static Outcome setDown(ServerLevel level, long shipId, BlockPos corePosAboard) {
        ValkyrienSkiesBridge.Release done = ValkyrienSkiesBridge.release(level, shipId);
        if (!done.ok()) {
            return Outcome.failed(done.reason());
        }
        Constructs.forgetAll(shipId);
        BlockPos corePos = done.moved().get(corePosAboard);
        if (corePos != null && level.getBlockEntity(corePos) instanceof MobileCoreBlockEntity moved) {
            moved.setShipId(0);
            moved.remap(done.moved(), corePosAboard); // the blocks' health and plating go with them (MB-16b)
        }
        return new Outcome(true, "", shipId, corePos);
    }

    /**
     * Buys the next tier for the core (D20, D23: whoever stands at the core pays, in BSP-Core's Shatter Coins, with
     * change). Refused at the top tier, without BSP-Core's coins, without a price for the step, or when the buyer is short.
     */
    public static Outcome upgrade(ServerLevel level, BlockPos pos, ServerPlayer buyer) {
        Optional<MobileCoreBlockEntity> core = core(level, pos);
        if (core.isEmpty()) {
            return Outcome.failed("no_core");
        }
        MobileCoreBlockEntity be = core.get();
        if (!Access.admitted(level, be, buyer)) {
            return Outcome.failed("locked");
        }
        int tier = be.tier();
        if (tier >= Tiers.count()) {
            return Outcome.failed("top");
        }
        if (!BspCore.coinsAvailable()) {
            return Outcome.failed("no_coins");
        }
        Prices.Coins price = Prices.of(tier + 1);
        if (price.isNone()) {
            return Outcome.failed("price");
        }
        if (BspCore.coinWorth(buyer) < price.value() || !BspCore.pay(buyer, price.value())) {
            return Outcome.failed("short");
        }
        be.setTier(tier + 1);
        return new Outcome(true, "", be.shipId(), null);
    }

    public static Outcome rename(ServerLevel level, BlockPos pos, String name) {
        return rename(level, pos, name, null);
    }

    public static Outcome rename(ServerLevel level, BlockPos pos, String name, @Nullable ServerPlayer actor) {
        Optional<MobileCoreBlockEntity> core = core(level, pos);
        if (core.isEmpty()) {
            return Outcome.failed("no_core");
        }
        if (!Access.admitted(level, core.get(), actor)) {
            return Outcome.failed("locked");
        }
        String clean = name.strip().replaceAll("[\\p{Cntrl}§]", "");
        if (clean.isEmpty()) {
            return Outcome.failed("name");
        }
        core.get().setName(clean);
        return new Outcome(true, "", core.get().shipId(), null);
    }

    // ------------------------------------------------------------------ the tick: cores not yet found

    /** Constructs whose core was destroyed while assembled (D45), broken up on the next tick. */
    private static final List<BreakUp> BREAK_UPS = new ArrayList<>();

    /** The server stopped: no assembly waiting for its core and no break-up is carried into the next world (MB-22d). */
    public static void clearQueues() {
        PENDING.clear();
        BREAK_UPS.clear();
    }

    private record BreakUp(ServerLevel level, long shipId, String name, @Nullable java.util.UUID owner) {}

    /** The core was destroyed while assembled: the construct breaks up on the next tick (not while the destroyer is still at work). */
    public static void coreDestroyed(ServerLevel level, MobileCoreBlockEntity be) {
        if (be.isAssembled() && !ValkyrienSkiesBridge.isBusy(be.shipId())) {
            BREAK_UPS.add(new BreakUp(level, be.shipId(), be.name(), be.owner()));
        }
    }

    private static void breakUp(BreakUp b) {
        ValkyrienSkiesBridge.Release done = ValkyrienSkiesBridge.release(b.level(), b.shipId());
        Constructs.forgetAll(b.shipId()); // released or derelict, nothing drives it any more (MB-16c)
        String key = done.ok() ? "message.bsp_mobile.core.broken" : "message.bsp_mobile.core.derelict";
        if (!done.ok()) {
            BSPMobile.LOGGER.info("BSP-Mobile: construct {} ({}) lost its core and could not be set down ({}); it lies where it is", b.shipId(), b.name(), done.reason());
        }
        if (b.owner() != null) {
            ServerPlayer p = b.level().getServer().getPlayerList().getPlayer(b.owner());
            if (p != null) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable(key, b.name()).withStyle(net.minecraft.ChatFormatting.RED), false);
            }
        }
    }

    /** An impact the engine reported: each construct in it that is ours loses blocks at the contact (D44). */
    private static void impact(net.minecraft.server.MinecraftServer server, ValkyrienSkiesBridge.Impact i) {
        int n = Damage.blocksToKnock(i.speed());
        if (n <= 0) {
            return;
        }
        for (long id : new long[]{i.shipA(), i.shipB()}) {
            if (id == 0) {
                continue;
            }
            for (ServerLevel level : server.getAllLevels()) {
                if (!ValkyrienSkiesBridge.isInLevel(level, id)) {
                    continue; // only the construct's own world (MB-16e)
                }
                Optional<MobileCoreBlockEntity> core = ConstructCache.coreFor(level, id);
                if (core.isPresent()) {
                    if (Damage.impactAllowed(id, server.getTickCount())) {
                        Damage.knock(level, id, i.contactWorld(), n);
                        Damage.dent(level, id, i.contactWorld(), i.speed());
                    }
                    break;
                }
            }
        }
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!BREAK_UPS.isEmpty()) {
            List<BreakUp> now = new ArrayList<>(BREAK_UPS);
            BREAK_UPS.clear();
            now.forEach(CoreService::breakUp);
        }
        ValkyrienSkiesBridge.serverTick(event.getServer().getTickCount());
        Constructs.sweep(event.getServer());
        for (ValkyrienSkiesBridge.Impact i : ValkyrienSkiesBridge.drainImpacts()) {
            impact(event.getServer(), i);
        }
        if (PENDING.isEmpty()) {
            return;
        }
        List<Pending> again = new ArrayList<>();
        for (Pending p : PENDING) {
            if (markCore(p.level(), p.shipId())) {
                continue;
            }
            if (p.ticksLeft() > 1) {
                again.add(new Pending(p.level(), p.shipId(), p.ticksLeft() - 1));
            } else {
                BSPMobile.LOGGER.warn("BSP-Mobile: no Mobile Core found in construct {} after assembly", p.shipId());
            }
        }
        PENDING.clear();
        PENDING.addAll(again);
    }

    @Nullable
    public static Construct construct(ServerLevel level, MobileCoreBlockEntity be) {
        return be.isAssembled() ? ValkyrienSkiesBridge.construct(level.getServer(), be.shipId()).orElse(null) : null;
    }
}
