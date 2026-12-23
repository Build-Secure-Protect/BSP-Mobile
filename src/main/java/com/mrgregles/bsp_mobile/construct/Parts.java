package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The parts aboard a construct (D52), counted from the gather's blocks, with every part that pushes listed where it
 * stands and the way it pushes (MB-15a): engines and jets push toward their intake (D97), balloons along the world's
 * up. {@code blocks} is the gather's whole count (the air's drag takes the frontal area from it). The weights are the
 * engine's own, per block (BSP-Mobile ships its parts' figures in {@code data/bsp_mobile/vs_mass}).
 */
public record Parts(int engines, int floaters, int balloons, int wings, int jets, int jetsMedium, int jetsLarge,
                    List<BlockPos> wingPositions, int blocks, List<Drive.Part> thrusters, List<BlockPos> controls) {
    public static final Parts NONE = new Parts(0, 0, 0, 0, 0, 0, 0, List.of(), 0, List.of(), List.of());

    public static Parts count(ServerLevel level, Collection<BlockPos> blocks) {
        int e = 0, f = 0, b = 0, w = 0, j = 0, jm = 0, jl = 0;
        List<BlockPos> wingsAt = new ArrayList<>();
        List<Drive.Part> push = new ArrayList<>();
        List<BlockPos> controls = new ArrayList<>();
        // the propulsors first (MB-20b, D110), lowest packed position first: each engine turns one of them, whole (D162),
        // and then pushes nothing itself; a propulsor whose engine another took gets none and pushes nothing
        java.util.Set<BlockPos> turning = new java.util.HashSet<>();
        List<BlockPos> propulsors = new ArrayList<>();
        for (BlockPos p : blocks) {
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof AirPropellerBlock || state.getBlock() instanceof LiftRotorBlock || state.getBlock() instanceof PaddlewheelBlock) {
                propulsors.add(p);
            } else if (state.getBlock() instanceof GyroBlock gyro) {
                // a gyro (MB-20f): no push, its steadying carried as the part's force, less under a signal
                double[] mid = gyro.middle(p, state);
                push.add(new Drive.Part(Drive.Kind.GYRO, mid[0], mid[1], mid[2], 0, 0, 0, gyro.steadying() * GyroBlock.share(state.getValue(GyroBlock.POWER)),
                        -1, false, false, p.asLong()));
            }
        }
        // D147: a propeller with an engine right behind it claims that engine before any propeller that only touches it from
        // the side (B22); otherwise in packed-position order, as before
        propulsors.sort(java.util.Comparator.<BlockPos>comparingInt(p -> behindEngine(level, p) ? 0 : 1).thenComparingLong(BlockPos::asLong));
        java.util.Map<BlockPos, Boolean> wheels = new java.util.HashMap<>(); // a paddlewheel (its least cell) to whether it has its engine
        for (BlockPos p : propulsors) {
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof AirPropellerBlock prop) {
                Direction facing = state.getValue(AirPropellerBlock.FACING);
                boolean own = claim(AirPropellerBlock.engine(level, p, state), turning);
                push.add(Steering.apply(new Drive.Part(prop.kind(), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, facing.getStepX(), facing.getStepY(), facing.getStepZ(),
                        own ? prop.thrust() * prop.share(level, p, state) : 0, Channels.of(state), true, false, p.asLong()), level, p, state)
                        .withVector(prop instanceof AzimuthPodBlock)); // an Azimuth Pod's push swings with A and D (MB-30i, D407)
            } else if (state.getBlock() instanceof LiftRotorBlock rotor) {
                // a lift rotor (MB-20e) or a Coaxial (MB-30g): it lifts from the middle of its base along its facing
                Direction facing = state.getValue(LiftRotorBlock.FACING);
                boolean own = claim(LiftRotorBlock.engine(level, p, state), turning);
                double[] mid = rotor.centre(p, state); // the Ducted Fan's hub (MB-30j); a mirrored base (MB-30k)
                push.add(new Drive.Part(Drive.Kind.ROTOR, mid[0], mid[1], mid[2], facing.getStepX(), facing.getStepY(), facing.getStepZ(),
                        own ? rotor.lift() * LiftRotorBlock.share(level, p, state) : 0, Channels.of(state), false, false, p.asLong()));
            } else if (state.getBlock() instanceof PaddlewheelBlock wheel) {
                // a paddlewheel tile (MB-20c): it pushes at the bottom of its disc, where the paddles bite; the wheel claims its engine once
                Direction facing = state.getValue(Grown.FACING);
                BlockPos key = Grown.box(level, p).stream().min(java.util.Comparator.comparingLong(BlockPos::asLong)).orElse(p);
                boolean own = wheels.computeIfAbsent(key, k -> claim(PaddlewheelBlock.engine(level, p), turning));
                push.add(Steering.apply(new Drive.Part(Drive.Kind.PADDLEWHEEL, p.getX() + 0.5, p.getY() + 0.5 - wheel.radius(), p.getZ() + 0.5, facing.getStepX(), 0, facing.getStepZ(),
                        own ? wheel.thrust() * wheel.share(level, p, state) : 0, Channels.of(level, p, state), true, false, p.asLong()), level, p, state));
            }
        }
        java.util.Map<BlockPos, Boolean> vectored = new java.util.HashMap<>(); // a Built Jet's box (its least cell) to whether its nozzles vector it
        java.util.Set<BlockPos> surfaced = new java.util.HashSet<>(); // the control surfaces' tiles already in a box's part (MB-40a)
        for (BlockPos p : blocks) {
            BlockState state = level.getBlockState(p);
            var block = state.getBlock();
            if (block instanceof JetBlock jet) {
                switch (jet.size()) {
                    case SMALL -> j++;
                    case MEDIUM -> jm++;
                    case LARGE -> jl++;
                }
                Direction facing = state.getValue(JetBlock.FACING), roll = state.getValue(JetBlock.ROLL);
                double[] mid = jet.size().middle(p, facing, roll);
                push.add(Steering.apply(new Drive.Part(Drive.Kind.JET, mid[0], mid[1], mid[2], -facing.getStepX(), -facing.getStepY(), -facing.getStepZ(),
                        jet.thrust(), Channels.of(state), false, false, p.asLong()), level, p, state)); // its tier's thrust (MB-30c)
            } else if (block instanceof BuiltJetBlock built) {
                // a Built Jet tile (MB-20h): it pushes against its exhaust while its jet works; one jet counted at its corner
                Direction facing = state.getValue(JetBlock.FACING);
                if (state.getValue(Grown.ALONG).ordinal() <= 1 && state.getValue(Grown.ACROSS).ordinal() <= 1 && state.getValue(Grown.UP).ordinal() <= 1) {
                    j++;
                }
                List<BlockPos> box = Grown.box(level, p);
                BlockPos key = box.stream().min(java.util.Comparator.comparingLong(BlockPos::asLong)).orElse(p);
                boolean vector = vectored.computeIfAbsent(key, k -> VectoringNozzleBlock.vectored(level, p, state));
                push.add(Steering.apply(new Drive.Part(Drive.Kind.JET, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, -facing.getStepX(), -facing.getStepY(), -facing.getStepZ(),
                        BuiltJetBlock.works(level, p, state) ? built.tileThrust() : 0, Channels.of(level, p, state), false, false, p.asLong()), level, p, state).withVector(vector)); // its tier's (MB-30d)
            } else if (block instanceof LiftFanBlock) {
                // a Lift Fan tile (MB-20j): a fan tile on the blowing layer pushes against its facing; a panel counts as one
                // jet at its corner, as a Built Jet does, so the core's screen lists it (MB-22e)
                if (state.getValue(Grown.ALONG).ordinal() <= 1 && state.getValue(Grown.ACROSS).ordinal() <= 1 && state.getValue(Grown.UP).ordinal() <= 1) {
                    j++;
                }
                if (LiftFanBlock.pushes(state)) {
                    Direction facing = state.getValue(JetBlock.FACING);
                    push.add(new Drive.Part(Drive.Kind.JET, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, -facing.getStepX(), -facing.getStepY(), -facing.getStepZ(),
                            LiftFanBlock.thrust(state), Channels.of(level, p, state), false, false, p.asLong()));
                }
            } else if (block instanceof WheelBlock wheel) {
                Direction facing = state.getValue(WheelBlock.FACING);
                push.add(new Drive.Part(wheel.track() ? Drive.Kind.TRACK : Drive.Kind.WHEEL, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                        facing.getStepX(), 0, facing.getStepZ(), 1000 * (wheel.track() ? MobileConfig.partsTrackDrive() : MobileConfig.partsWheelDrive()),
                        -1, true, false, p.asLong()));
            } else if (block instanceof ThrottleBlock || block instanceof ChannelBlock || block instanceof DualThrottleBlock) {
                controls.add(p.immutable());
            } else if (block instanceof PartBlock part) {
                switch (part.kind()) {
                    case ENGINE -> {
                        e++;
                        if (turning.contains(p)) {
                            break; // it turns a propeller (MB-20b)
                        }
                        Direction facing = state.hasProperty(EngineBlock.FACING) ? state.getValue(EngineBlock.FACING) : Direction.NORTH;
                        push.add(Steering.apply(new Drive.Part(Drive.Kind.ENGINE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, -facing.getStepX(), -facing.getStepY(), -facing.getStepZ(),
                                1000 * MobileConfig.partsEngineThrust(), Channels.of(level, p, state), true, false, p.asLong()), level, p, state));
                    }
                    case FLOATER -> {
                        f++;
                        push.add(new Drive.Part(Drive.Kind.FLOATER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 0, 1, 0,
                                1000 * PontoonBlock.lift(state), -1, false, true, p.asLong()));
                    }
                    case BALLOON -> {
                        b++;
                        push.add(new Drive.Part(Drive.Kind.BALLOON, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 0, 1, 0,
                                1000 * BalloonBlock.lift(state), Channels.of(level, p, state), false, true, p.asLong()));
                    }
                    case WING -> {
                        w++;
                        wingsAt.add(p.immutable());
                    }
                    case SURFACE -> {
                        if (block instanceof ShipsRudderBlock) {
                            // a ship's rudder (MB-40e, D271): a part a tile, each pushing by how deep it lies in the water
                            push.add(new Drive.Part(Drive.Kind.SHIPS_RUDDER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 0, 0, 0,
                                    ShipsRudderBlock.forcePerTile(), -1, false, false, p.asLong()));
                            break;
                        }
                        // a control surface (MB-40a): one part for its whole box, at the box's middle, its full-swing force
                        // a (block a second) squared for all its tiles, its health and swing held by the controller
                        if (surfaced.contains(p) || !(block instanceof SurfaceBlock surface)) {
                            break;
                        }
                        List<BlockPos> cells = Grown.box(level, p);
                        surfaced.addAll(cells);
                        double mx = 0, my = 0, mz = 0;
                        for (BlockPos q : cells) {
                            mx += q.getX() + 0.5;
                            my += q.getY() + 0.5;
                            mz += q.getZ() + 0.5;
                        }
                        BlockPos controller = SurfaceBlock.controller(level, cells);
                        int k = cells.size();
                        // a flap answers its box's dye channel (MB-40d, D265); the others the helm
                        int channel = surface.job() == SurfaceBlock.Job.FLAP ? Channels.of(level, controller, level.getBlockState(controller)) : -1;
                        push.add(new Drive.Part(surface.job().kind, mx / k, my / k, mz / k, 0, 0, 0, surface.forcePerTile() * k, channel, false, false,
                                controller.asLong()));
                    }
                }
            }
        }
        return new Parts(e, f, b, w, j, jm, jl, List.copyOf(wingsAt), blocks.size(), List.copyOf(push), List.copyOf(controls));
    }

    /** True when anything aboard pushes, lifts or floats: Lift Fans, propellers and gyros count too (MB-22c). */
    public boolean any() {
        return engines + floaters + balloons + wings + jetsAll() > 0 || !thrusters.isEmpty();
    }

    /** Takes an engine for a propulsor (D162): true when it has one and no propulsor took any of its tiles first. */
    /**
     * The engine tiles that turn the propulsor whose part stands at {@code at} (its hub or controller), or none for any
     * other part (D175): an Air or Marine Propeller, Contra, Ducted Marine or Azimuth Pod; a Lift Rotor, Coaxial or Ducted
     * Fan; a Paddlewheel tile.
     */
    public static List<BlockPos> engineTiles(net.minecraft.world.level.Level level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (s.getBlock() instanceof AirPropellerBlock) {
            return AirPropellerBlock.engine(level, at, s);
        }
        if (s.getBlock() instanceof LiftRotorBlock) {
            return LiftRotorBlock.engine(level, at, s);
        }
        if (s.getBlock() instanceof PaddlewheelBlock) {
            return PaddlewheelBlock.engine(level, at);
        }
        return List.of();
    }

    /**
     * As {@link #engineTiles(net.minecraft.world.level.Level, BlockPos)}, remembering the answer in {@code memo} for one
     * pass (B37): a Paddlewheel is a part per tile, all turned by one engine, so its engine is looked up once a wheel.
     */
    public static List<BlockPos> engineTiles(net.minecraft.world.level.Level level, BlockPos at, java.util.Map<BlockPos, List<BlockPos>> memo) {
        List<BlockPos> known = memo.get(at);
        if (known != null) {
            return known;
        }
        if (level.getBlockState(at).getBlock() instanceof PaddlewheelBlock) {
            List<BlockPos> engine = PaddlewheelBlock.engine(level, at);
            for (BlockPos t : Grown.box(level, at)) {
                memo.put(t.immutable(), engine);
            }
            memo.put(at.immutable(), engine);
            return engine;
        }
        List<BlockPos> engine = engineTiles(level, at);
        memo.put(at.immutable(), engine);
        return engine;
    }

    /** True when the block is an Air Propeller (not a ducted screw or a pod) with a Mobile Engine directly behind it. */
    private static boolean behindEngine(net.minecraft.world.level.Level level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (!(s.getBlock() instanceof AirPropellerBlock) || s.getBlock() instanceof DuctedMarinePropellerBlock || s.getBlock() instanceof AzimuthPodBlock) {
            return false;
        }
        return level.getBlockState(p.relative(s.getValue(AirPropellerBlock.FACING).getOpposite())).getBlock() instanceof EngineBlock;
    }

    private static boolean claim(List<BlockPos> engine, java.util.Set<BlockPos> turning) {
        if (engine.isEmpty()) {
            return false;
        }
        for (BlockPos t : engine) {
            if (turning.contains(t)) {
                return false;
            }
        }
        turning.addAll(engine);
        return true;
    }

    /** The same parts with these pushing parts (the same order and count). */
    public Parts withThrusters(List<Drive.Part> push) {
        return new Parts(engines, floaters, balloons, wings, jets, jetsMedium, jetsLarge, wingPositions, blocks, push, controls);
    }

    /** Every jet engine aboard, whatever its size. */
    public int jetsAll() {
        return jets + jetsMedium + jetsLarge;
    }

    public double buoyancy() {
        return MobileConfig.driveBuoyancy();
    }

    /** True when something aboard lifts: a balloon, or an engine or jet that pushes up. */
    public boolean hasLift() {
        for (Drive.Part p : thrusters) {
            if (p.kind() != Drive.Kind.FLOATER && (p.worldUp() || p.dy() > 0.7)) {
                return true;
            }
        }
        return false;
    }

    /** The full lift aboard, newtons, at this air density (the construct level). */
    public double lift(double airDensity) {
        double sum = 0;
        for (Drive.Part p : thrusters) {
            if (p.kind() != Drive.Kind.FLOATER && (p.worldUp() || p.dy() > 0.7)) {
                sum += Drive.strength(p, airDensity) * (p.worldUp() ? 1 : p.dy());
            }
        }
        return sum;
    }

    /** The full thrust along the helm's facing, newtons. */
    public double thrust(Direction facing) {
        double sum = 0;
        for (Drive.Part p : thrusters) {
            if (p.role(facing.getStepX(), facing.getStepZ()) == Drive.Role.FORWARD) {
                sum += Drive.strength(p, 1) * (p.dx() * facing.getStepX() + p.dz() * facing.getStepZ());
            }
        }
        return sum;
    }

    /** Where the lift pushes from on average, shipyard x and z (NaN without lift): set against the centre of mass, the balance. */
    public double[] liftCentre(double airDensity) {
        double sum = 0, x = 0, z = 0;
        for (Drive.Part p : thrusters) {
            if (p.kind() != Drive.Kind.FLOATER && (p.worldUp() || p.dy() > 0.7)) {
                double f = Drive.strength(p, airDensity);
                sum += f;
                x += f * p.x();
                z += f * p.z();
            }
        }
        return sum <= 0 ? new double[]{Double.NaN, Double.NaN} : new double[]{x / sum, z / sum};
    }
}
