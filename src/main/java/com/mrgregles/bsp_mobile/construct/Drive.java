package com.mrgregles.bsp_mobile.construct;

import java.util.List;

/**
 * The flight and driving maths (MB-15a, D84, D88, D96 to D99), client-free and engine-free so the GameTests can check
 * it. Every part that pushes ({@link Part}) applies its own force at its own place; the sum becomes one force at the
 * centre of mass and one torque about it, both in the construct's own frame (the shipyard's axes). The engine's gravity
 * does the falling: a construct gets exactly the lift its parts make, so one short of lift falls at the rate the
 * shortfall leaves and one lifted off its centre tips (D84).
 *
 * <p>The helm's parts (channel -1) are run by a flight computer: the ones pointing along the helm's facing answer W
 * (cruise) and sprint (full), engines run backward at half on S; the ones pointing up (and every balloon) share the
 * lift the construct needs to hold its height, climb on space or descend, with their throttles shifted between them so
 * their lift balances about the centre of mass where it can. Parts on a dye channel (MB-15b) run at that channel's
 * value whatever the helm does, and the flight computer makes up the rest.
 */
public final class Drive {
    private Drive() {}

    public enum Kind { ENGINE, JET, BALLOON, FLOATER, WHEEL, TRACK, PROPELLER, PADDLEWHEEL, MARINE, ROTOR, GYRO, RUDDER, ELEVATOR, AILERON, FLAP, SHIPS_RUDDER }

    /** What a part does for the helm, from which way it pushes against the helm's facing. */
    public enum Role { FORWARD, BACK, LIFT, DOWN, SIDE }

    /**
     * A part that pushes. {@code x, y, z} is where it pushes from (its middle, shipyard coordinates); {@code dx, dy, dz}
     * the way it pushes (a unit vector in the construct's frame); {@code force} its full force in newtons (the engine's
     * units: a block of oak planks is 500 kg); {@code channel} -1 for the helm's, else the dye channel (0 to 15);
     * {@code reversible} parts run backward at half; a {@code worldUp} part (a balloon) pushes along the world's up
     * whatever the tilt, with a force that thins with the air. {@code output} is how well it works (1 whole, 0 dead:
     * its health and fuel, MB-15f and MB-15h).
     */
    public record Part(Kind kind, double x, double y, double z, double dx, double dy, double dz, double force, int channel,
                       boolean reversible, boolean worldUp, double output, long block, boolean steer, boolean vector) {
        public Part(Kind kind, double x, double y, double z, double dx, double dy, double dz, double force, int channel, boolean reversible, boolean worldUp,
                    double output, long block) {
            this(kind, x, y, z, dx, dy, dz, force, channel, reversible, worldUp, output, block, false, false);
        }

        public Part(Kind kind, double x, double y, double z, double dx, double dy, double dz, double force, int channel, boolean reversible, boolean worldUp,
                    double output, long block, boolean steer) {
            this(kind, x, y, z, dx, dy, dz, force, channel, reversible, worldUp, output, block, steer, false);
        }

        public Part(Kind kind, double x, double y, double z, double dx, double dy, double dz, double force, int channel, boolean reversible, boolean worldUp) {
            this(kind, x, y, z, dx, dy, dz, force, channel, reversible, worldUp, 1.0, 0L);
        }

        /** {@code block}: the packed shipyard position of the block that holds its health (a jet's controller; MB-15f). */
        public Part(Kind kind, double x, double y, double z, double dx, double dy, double dz, double force, int channel, boolean reversible, boolean worldUp, long block) {
            this(kind, x, y, z, dx, dy, dz, force, channel, reversible, worldUp, 1.0, block);
        }

        /** Its role for a helm facing ({@code fx}, {@code fz}) in the construct's frame. */
        public Role role(double fx, double fz) {
            if (kind == Kind.FLOATER || kind == Kind.WHEEL || kind == Kind.TRACK) {
                return Role.SIDE; // the water lifts a floater (MB-15c); a wheel has its own rules (MB-15j)
            }
            if (worldUp || dy > 0.7) {
                return Role.LIFT;
            }
            if (dy < -0.7) {
                return Role.DOWN;
            }
            double along = dx * fx + dz * fz;
            return along > 0.7 ? Role.FORWARD : along < -0.7 ? Role.BACK : Role.SIDE;
        }

        public Part withChannel(int ch) {
            return new Part(kind, x, y, z, dx, dy, dz, force, ch, reversible, worldUp, output, block, steer, vector);
        }

        public Part withOutput(double out) {
            return new Part(kind, x, y, z, dx, dy, dz, force, channel, reversible, worldUp, out, block, steer, vector);
        }

        /** The part pushing the other way (REV, MB-20g). */
        public Part reversed() {
            return new Part(kind, x, y, z, -dx, -dy, -dz, force, channel, reversible, worldUp, output, block, steer, vector);
        }

        /** The part steering by thrust, or not (STEER, MB-20g). */
        public Part withSteer(boolean on) {
            return new Part(kind, x, y, z, dx, dy, dz, force, channel, reversible, worldUp, output, block, on, vector);
        }

        /** The part's push swinging with A and D: a Built Jet with Vectoring Nozzles (MB-20i). */
        public Part withVector(boolean on) {
            return new Part(kind, x, y, z, dx, dy, dz, force, channel, reversible, worldUp, output, block, steer, on);
        }
    }

    /**
     * The config's figures. {@code turnRate} degrees a second; {@code hullDrag} the fraction of the sideways and
     * forward speed lost each second (low speeds come to a halt); {@code airDrag} and {@code fallDrag} the air's drag
     * across and up and down (newtons per square block of frontal area at a block a second, rising with the square of the
     * speed and the air's density); {@code speedCap} the server's hard cap (D88); {@code climbSpeed} blocks a second;
     * {@code cruise} the throttle on W without sprint; {@code levelling} and {@code spinDamping} the core's gyroscope (D73).
     */
    public record Tuning(double turnRate, double hullDrag, double airDrag, double fallDrag, double speedCap, double climbSpeed,
                         double cruise, double levelling, double spinDamping) {
        public static final Tuning DEFAULT = new Tuning(30, 0.15, 70, 12, 50, 6, 0.6, 4.0, 2.0);
    }

    /** STEER (MB-20g): what a full A or D adds to a steering part's throttle, and the least arm (blocks) for it to steer. */
    public static final double STEER_GAIN = 0.5, STEER_ARM = 0.25;
    /** The most a Vectoring Nozzle swings a jet's push, degrees (MB-20i, D153). */
    public static final double VECTOR_DEGREES = 20;
    /** The most an Azimuth Pod swings its push, degrees (MB-30i, D407): a vectored marine part. */
    public static final double POD_DEGREES = 45;

    /** Seconds: a gyro's damping against the spin, for each newton-metre a radian of its steadying (MB-20f). */
    public static final double GYRO_DAMPING = 0.5;

    /** No channel set: every dye channel at 0. */
    public static final float[] NO_CHANNELS = new float[16];
    /** No floater in water. */
    public static final float[] NO_WATER = new float[0];

    /**
     * The control surfaces' swing this tick (MB-40a, D243), each -1 to 1: {@code yaw} the rudders' (positive with A),
     * {@code pitch} the elevators' (positive with space, MB-40b), {@code roll} the ailerons' (positive with A, banking
     * left, MB-40c); {@code degrees} a full swing's angle (D243) and {@code bank} the most the gyroscope lets the
     * ailerons bank the construct (D259), both from the config; {@code flaps} how far each dye channel's flaps are
     * lowered, 0 to 1 (MB-40d), and {@code flapDrag} a flap's drag as a share of its lift (D268). The server swings
     * them toward the keys and channels ({@link Surfaces#swing}, {@link Surfaces#lower}); the maths reads them as they are.
     */
    public record Deflection(double yaw, double pitch, double roll, double degrees, double bank, float[] flaps, double flapDrag) {
        /** With the default bank limit, 30 degrees, and every flap up. */
        public Deflection(double yaw, double pitch, double roll, double degrees) {
            this(yaw, pitch, roll, degrees, 30);
        }

        /** With every flap up. */
        public Deflection(double yaw, double pitch, double roll, double degrees, double bank) {
            this(yaw, pitch, roll, degrees, bank, NO_CHANNELS, 0.5);
        }

        /** How far a flap on {@code channel} is lowered: nothing on the helm's (D265). */
        public double flap(int channel) {
            return channel >= 0 && channel < flaps.length ? Math.max(0, Math.min(1, flaps[channel])) : 0;
        }
    }

    /** How much of a floater (a block with its middle at {@code y}) lies under a surface at {@code surface}: 0 to 1. */
    public static double submerged(double y, double surface) {
        return Double.isNaN(surface) ? 0 : Math.max(0, Math.min(1, surface - (y - 0.5)));
    }

    /**
     * What the helm (or the core's ticker) asks for this tick. {@code forward}, {@code left}, {@code up} and
     * {@code sprint} are the driver's keys; the facing is the helm's in the construct's frame; {@code gravity} the
     * world's (D84); {@code airDensity} relative to sea level; {@code y} the construct's height and {@code ceilingY} its
     * cap (D55); {@code maxSpeed} the totem's cap (D34); {@code buoyancy} the engine's factor (until MB-15c);
     * {@code channels} the dye channels' values, 0 to 1 (MB-15b); {@code holdMask} the channels a HOLD throttle has
     * handed to the flight computer (their lifters join the helm's) and {@code holdY} the height to hold with no key
     * pressed (NaN: hold still where it is), from a HOLD throttle (D86) or the autopilot (D87).
     */
    public record Command(List<Part> parts, int blocks, double forward, double left, double up, boolean sprint,
                          double facingX, double facingZ, double gravity, double airDensity, double y, double ceilingY,
                          double maxSpeed, double buoyancy, Tuning tuning, float[] channels, int holdMask, double holdY,
                          float[] waterY, boolean wings, double turbulence, double gust, double roughSpeed, float[] groundY, Deflection surfaces) {
        /** {@code surfaces}: the control surfaces' swing (MB-40a); the other constructors leave them at the centre. */
        public Command(List<Part> parts, int blocks, double forward, double left, double up, boolean sprint,
                       double facingX, double facingZ, double gravity, double airDensity, double y, double ceilingY,
                       double maxSpeed, double buoyancy, Tuning tuning, float[] channels, int holdMask, double holdY,
                       float[] waterY, boolean wings, double turbulence, double gust, double roughSpeed, float[] groundY) {
            this(parts, blocks, forward, left, up, sprint, facingX, facingZ, gravity, airDensity, y, ceilingY, maxSpeed, buoyancy, tuning, channels, holdMask, holdY,
                    waterY, wings, turbulence, gust, roughSpeed, groundY, Surfaces.CENTRE);
        }

        /** The same command with the control surfaces swung so (MB-40a). */
        public Command withSurfaces(Deflection d) {
            return new Command(parts, blocks, forward, left, up, sprint, facingX, facingZ, gravity, airDensity, y, ceilingY, maxSpeed, buoyancy, tuning, channels,
                    holdMask, holdY, waterY, wings, turbulence, gust, roughSpeed, groundY, d == null ? Surfaces.CENTRE : d);
        }

        /** {@code groundY}: per part, the ground's height under a wheel or track (NaN, or none, when there is none within reach: MB-15j). */
        public Command(List<Part> parts, int blocks, double forward, double left, double up, boolean sprint,
                       double facingX, double facingZ, double gravity, double airDensity, double y, double ceilingY,
                       double maxSpeed, double buoyancy, Tuning tuning, float[] channels, int holdMask, double holdY,
                       float[] waterY, boolean wings, double turbulence, double gust, double roughSpeed) {
            this(parts, blocks, forward, left, up, sprint, facingX, facingZ, gravity, airDensity, y, ceilingY, maxSpeed, buoyancy, tuning, channels, holdMask, holdY,
                    waterY, wings, turbulence, gust, roughSpeed, NO_WATER);
        }

        /** {@code turbulence} the air's roughness, 0 to 1, {@code gust} the gusts' clock (seconds), {@code roughSpeed} the speed above which it bites (MB-15e). */
        public Command(List<Part> parts, int blocks, double forward, double left, double up, boolean sprint,
                       double facingX, double facingZ, double gravity, double airDensity, double y, double ceilingY,
                       double maxSpeed, double buoyancy, Tuning tuning, float[] channels, int holdMask, double holdY,
                       float[] waterY, boolean wings) {
            this(parts, blocks, forward, left, up, sprint, facingX, facingZ, gravity, airDensity, y, ceilingY, maxSpeed, buoyancy, tuning, channels, holdMask, holdY,
                    waterY, wings, 0, 0, 20);
        }

        /** {@code waterY}: per part, the water's surface over a floater (world height; NaN, or none, when dry: MB-15c); {@code wings}: wings aboard (the elevator). */
        public Command(List<Part> parts, int blocks, double forward, double left, double up, boolean sprint,
                       double facingX, double facingZ, double gravity, double airDensity, double y, double ceilingY,
                       double maxSpeed, double buoyancy, Tuning tuning, float[] channels, int holdMask, double holdY) {
            this(parts, blocks, forward, left, up, sprint, facingX, facingZ, gravity, airDensity, y, ceilingY, maxSpeed, buoyancy, tuning, channels, holdMask, holdY,
                    NO_WATER, false);
        }

        public Command(List<Part> parts, int blocks, double forward, double left, double up, boolean sprint,
                       double facingX, double facingZ, double gravity, double airDensity, double y, double ceilingY,
                       double maxSpeed, double buoyancy, Tuning tuning, float[] channels) {
            this(parts, blocks, forward, left, up, sprint, facingX, facingZ, gravity, airDensity, y, ceilingY, maxSpeed, buoyancy, tuning, channels, 0, Double.NaN);
        }

        /** True when the flight computer runs this part's lift: the helm's, or on a channel a HOLD throttle has handed over. */
        public boolean computed(Part p) {
            return p.channel() < 0 || (p.channel() < 16 && (holdMask & (1 << p.channel())) != 0);
        }

        public boolean driving() {
            return forward != 0 || left != 0 || up != 0;
        }

        /** A command with these parts and keys, sea-level air, no caps, the default figures (the tests). */
        public static Command of(List<Part> parts, int blocks, double forward, double left, double up, boolean sprint, double facingX, double facingZ) {
            return new Command(parts, blocks, forward, left, up, sprint, facingX, facingZ, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, Tuning.DEFAULT, NO_CHANNELS);
        }
    }

    /**
     * The construct's state this physics tick, in its own frame: mass and the moments of inertia about its axes,
     * velocity and angular velocity, the world's up ((0, 1, 0) when level) and the centre of mass (shipyard coordinates).
     */
    public record Body(double mass, double ixx, double iyy, double izz, double vx, double vy, double vz, double wx, double wy, double wz,
                       double upX, double upY, double upZ, double comX, double comY, double comZ, double worldY) {
        /** {@code worldY}: the centre of mass's height in the world (the floaters, MB-15c). */
        public Body(double mass, double ixx, double iyy, double izz, double vx, double vy, double vz, double wx, double wy, double wz,
                    double upX, double upY, double upZ, double comX, double comY, double comZ) {
            this(mass, ixx, iyy, izz, vx, vy, vz, wx, wy, wz, upX, upY, upZ, comX, comY, comZ, 0);
        }

        /** A level, still body with its centre of mass at the origin. */
        public static Body still(double mass, double inertia) {
            return new Body(mass, inertia, inertia, inertia, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0);
        }

        public Body moving(double vx, double vy, double vz) {
            return new Body(mass, ixx, iyy, izz, vx, vy, vz, wx, wy, wz, upX, upY, upZ, comX, comY, comZ, worldY);
        }

        public Body spinning(double wx, double wy, double wz) {
            return new Body(mass, ixx, iyy, izz, vx, vy, vz, wx, wy, wz, upX, upY, upZ, comX, comY, comZ, worldY);
        }

        public Body tilted(double upX, double upY, double upZ) {
            return new Body(mass, ixx, iyy, izz, vx, vy, vz, wx, wy, wz, upX, upY, upZ, comX, comY, comZ, worldY);
        }

        public Body centredAt(double x, double y, double z) {
            return new Body(mass, ixx, iyy, izz, vx, vy, vz, wx, wy, wz, upX, upY, upZ, x, y, z, worldY);
        }

        public Body atHeight(double y) {
            return new Body(mass, ixx, iyy, izz, vx, vy, vz, wx, wy, wz, upX, upY, upZ, comX, comY, comZ, y);
        }
    }

    /**
     * The result, in the construct's frame: the force at the centre of mass, the torque about it, each part's throttle
     * (-0.5 to 1; negative runs backward), and the world-up force the flight computer wanted from the helm's lifters
     * against what they could give at full throttle (the lift is short when the first is larger).
     */
    public record Forces(double fx, double fy, double fz, double tx, double ty, double tz, double[] throttles, double liftNeeded, double liftAvailable,
                         float[] channelUse) {
        public static final Forces NONE = new Forces(0, 0, 0, 0, 0, 0, new double[0], 0, 0, new float[16]);

        public boolean liftShort() {
            return liftNeeded > liftAvailable * (1 + 1e-9) + 1e-9;
        }
    }

    /** The air's density at height {@code y} against sea level: 1 at sea level, thinning toward the top of the air (D89). */
    public static double airDensity(double y, double seaLevel, double maxY) {
        double scale = Math.max(50, (maxY - seaLevel) / 4);
        return Math.max(0.05, Math.min(1.5, Math.exp(-(y - seaLevel) / scale)));
    }

    /** The frontal area the air drags on, in square blocks: the block count to the two-thirds. */
    public static double area(int blocks) {
        return Math.pow(Math.max(1, blocks), 2.0 / 3.0);
    }

    /** The speed (blocks a second) at which this thrust is spent on drag, never above the cap: the top speed (D88). */
    public static double topSpeed(double thrust, double mass, int blocks, Tuning k, double airDensity, double cap) {
        if (thrust <= 0 || mass <= 0) {
            return 0;
        }
        double a = k.airDrag() * airDensity * area(blocks), b = k.hullDrag() * mass;
        double v = a <= 0 ? (b <= 0 ? cap : thrust / b) : (-b + Math.sqrt(b * b + 4 * a * thrust)) / (2 * a);
        return Math.min(v, Math.min(cap, k.speedCap()));
    }

    public static Forces forces(Body b, Command c) {
        double m = b.mass();
        if (m <= 0) {
            return Forces.NONE;
        }
        Tuning k = c.tuning();
        // the world's up in the construct's frame
        double ul = Math.sqrt(b.upX() * b.upX() + b.upY() * b.upY() + b.upZ() * b.upZ());
        double ux = ul > 0 ? b.upX() / ul : 0, uy = ul > 0 ? b.upY() / ul : 1, uz = ul > 0 ? b.upZ() / ul : 0;
        double vv = b.vx() * ux + b.vy() * uy + b.vz() * uz; // climbing speed in the world
        double hx = b.vx() - vv * ux, hy = b.vy() - vv * uy, hz = b.vz() - vv * uz;
        double hs = Math.sqrt(hx * hx + hy * hy + hz * hz);
        double rho = c.airDensity(), area = area(c.blocks());
        // drag: the hull's (linear, across) and the air's (square of the speed, across and up and down)
        double across = k.hullDrag() * m + k.airDrag() * rho * area * hs;
        double fx = -across * hx, fy = -across * hy, fz = -across * hz;
        double fall = -k.fallDrag() * rho * area * Math.abs(vv) * vv;
        fx += fall * ux;
        fy += fall * uy;
        fz += fall * uz;
        // the hard cap (D88) and the totem's (D34): past it, a pull back proportional to the excess
        double speed = Math.sqrt(b.vx() * b.vx() + b.vy() * b.vy() + b.vz() * b.vz());
        double cap = Math.min(k.speedCap(), c.maxSpeed());
        if (speed > cap && speed > 1e-9) {
            double pull = -2 * m * (speed - cap) / speed;
            fx += pull * b.vx();
            fy += pull * b.vy();
            fz += pull * b.vz();
        }
        // rough air (MB-15e): past the rough speed a drag on the excess, the fastest slowed most, and gusts across
        if (c.turbulence() > 0 && hs > c.roughSpeed()) {
            double pull = -c.turbulence() * m * 0.5 * (hs - c.roughSpeed()) / hs;
            fx += pull * hx;
            fy += pull * hy;
            fz += pull * hz;
            double g = c.gust();
            double strength = c.turbulence() * m * 0.8 * (0.5 + 0.5 * Math.sin(g * 2.1));
            fx += strength * Math.cos(g * 0.7 + Math.sin(g * 1.3));
            fz += strength * Math.sin(g * 0.7 + Math.sin(g * 1.3));
        }
        double tx = 0, ty = 0, tz = 0;
        List<Part> parts = c.parts();
        int n = parts.size();
        double[] t = new double[n];
        Role[] roles = new Role[n];
        double level = c.sprint() ? 1.0 : k.cruise();
        double fwd = c.forward();
        // every part but the helm's lifters: its throttle from the keys or its channel
        for (int i = 0; i < n; i++) {
            Part p = parts.get(i);
            roles[i] = p.role(c.facingX(), c.facingZ());
            if (p.kind() == Kind.FLOATER) {
                // the water lifts a floater by how deep it lies: its height from the centre of mass along the world's up
                double y = b.worldY() + (p.x() - b.comX()) * ux + (p.y() - b.comY()) * uy + (p.z() - b.comZ()) * uz;
                t[i] = i < c.waterY().length ? submerged(y, c.waterY()[i]) : 0;
                continue;
            }
            if (p.channel() >= 0 && !(c.computed(p) && (roles[i] == Role.LIFT || roles[i] == Role.DOWN))) {
                float[] ch = c.channels();
                t[i] = p.channel() < ch.length ? Math.max(0, Math.min(1, ch[p.channel()])) : 0;
                continue;
            }
            t[i] = switch (roles[i]) {
                case FORWARD -> fwd > 0 ? fwd * level : (p.reversible() ? fwd * 0.5 : 0);
                case BACK -> fwd < 0 ? -fwd * level : (p.reversible() ? -fwd * 0.5 : 0);
                default -> 0;
            };
        }
        // STEER (MB-20g, D143): A and D add to a steering part's throttle by which way its push turns the construct
        if (c.left() != 0) {
            for (int i = 0; i < n; i++) {
                Part p = parts.get(i);
                if (!p.steer() || Math.abs(p.dy()) > 0.7) {
                    continue;
                }
                double arm = (p.z() - b.comZ()) * p.dx() - (p.x() - b.comX()) * p.dz(); // the turn (about up) a unit of its push gives
                if (Math.abs(arm) < STEER_ARM) {
                    continue;
                }
                t[i] = Math.max(p.reversible() ? -0.5 : 0, Math.min(1, t[i] + STEER_GAIN * c.left() * Math.signum(arm)));
            }
        }
        // a paddlewheel pushes by how deep its bottom paddles lie in the water (MB-20c): its part stands at the disc's bottom;
        // a marine propeller by how deep its hub lies (MB-20d)
        for (int i = 0; i < n; i++) {
            Part p = parts.get(i);
            if ((p.kind() == Kind.PADDLEWHEEL || p.kind() == Kind.MARINE) && t[i] != 0) {
                double y = b.worldY() + (p.x() - b.comX()) * ux + (p.y() - b.comY()) * uy + (p.z() - b.comZ()) * uz;
                t[i] *= i < c.waterY().length ? submerged(y, c.waterY()[i]) : 0;
            }
        }
        // a part that pushes nothing (a jet too short to work, a propulsor without its engine, a channel part refused in a
        // closed region) runs at nothing, so it shows idle and burns nothing (MB-22c)
        for (int i = 0; i < n; i++) {
            if (parts.get(i).force() <= 0 && parts.get(i).kind() != Kind.FLOATER) {
                t[i] = 0;
            }
        }
        // the forces of those parts, before the lift is shared out
        double ox = fx, oy = fy, oz = fz, otx = 0, otz = 0;
        for (int i = 0; i < n; i++) {
            Part p = parts.get(i);
            if (c.computed(p) && (roles[i] == Role.LIFT || roles[i] == Role.DOWN) || t[i] == 0) {
                continue;
            }
            double f = t[i] * strength(p, rho);
            double dx = p.worldUp() ? ux : p.dx(), dy = p.worldUp() ? uy : p.dy(), dz = p.worldUp() ? uz : p.dz();
            double rx = p.x() - b.comX(), ry = p.y() - b.comY(), rz = p.z() - b.comZ();
            if (p.vector() && c.left() != 0 && Math.abs(dy) < 0.7) {
                // a Vectoring Nozzle (MB-20i, D153): the push swings sideways, the way that turns the construct as A or D asks
                double sx = -dz, sz = dx, arm = rz * sx - rx * sz;
                if (Math.abs(arm) > 1e-6) {
                    // an Azimuth Pod swings further (D407); going astern its swing turns the other way, so the turn is still the one asked for
                    double angle = Math.toRadians(p.kind() == Kind.MARINE ? POD_DEGREES : VECTOR_DEGREES) * Math.min(1, Math.abs(c.left())),
                            way = Math.signum(arm) * Math.signum(c.left()) * (f < 0 ? -1 : 1);
                    double nx = Math.cos(angle) * dx + Math.sin(angle) * way * sx, nz = Math.cos(angle) * dz + Math.sin(angle) * way * sz;
                    dx = nx;
                    dz = nz;
                }
            }
            ox += f * dx;
            oy += f * dy;
            oz += f * dz;
            otx += ry * f * dz - rz * f * dy;
            otz += rx * f * dy - ry * f * dx;
            tx += ry * f * dz - rz * f * dy;
            ty += rz * f * dx - rx * f * dz;
            tz += rx * f * dy - ry * f * dx;
        }
        // the wheels and tracks (MB-15j): a spring and damper to the ground, drive along the heading, grip across;
        // the spring is set by each one's share of the weight (C7)
        int wheels = 0;
        for (int i = 0; i < n; i++) {
            if (parts.get(i).kind() == Kind.WHEEL || parts.get(i).kind() == Kind.TRACK) {
                wheels++;
            }
        }
        double spring = wheelSpring(b.mass(), c.gravity(), wheels), damping = wheelDamping(b.mass(), wheels, spring);
        for (int i = 0; i < n; i++) {
            Part p = parts.get(i);
            if ((p.kind() != Kind.WHEEL && p.kind() != Kind.TRACK) || i >= c.groundY().length || Float.isNaN(c.groundY()[i])) {
                continue;
            }
            double rx = p.x() - b.comX(), ry = p.y() - b.comY(), rz = p.z() - b.comZ();
            double[] w = wheel(p, rx, ry, rz, b, c, ux, uy, uz, c.groundY()[i], level, spring, damping);
            if (w == null) {
                continue;
            }
            t[i] = w[3];
            ox += w[0];
            oy += w[1];
            oz += w[2];
            tx += ry * w[2] - rz * w[1];
            ty += rz * w[0] - rx * w[2];
            tz += rx * w[1] - ry * w[0];
        }
        // the flight computer: the world-up force the helm's lifters must make to hold, climb or descend
        double g = Math.max(0, c.gravity());
        double target = 0;
        if (c.up() > 0 && !c.sprint()) {
            target = k.climbSpeed();
        } else if (c.up() > 0 || c.up() < 0) {
            target = -k.climbSpeed();
        }
        if (c.up() == 0 && !Double.isNaN(c.holdY())) {
            target = Math.max(-k.climbSpeed(), Math.min(k.climbSpeed(), 0.5 * (c.holdY() - c.y())));
        }
        if (c.y() >= c.ceilingY()) {
            target = Math.min(target, c.y() > c.ceilingY() + 0.5 ? -1 : 0);
        }
        double aWant = Math.max(-2 * k.climbSpeed(), Math.min(2 * k.climbSpeed(), 2 * (target - vv)));
        double needed = m * (g + aWant) - (ox * ux + oy * uy + oz * uz);
        // the lifters' capacities (world up per full throttle) and their torques about pitch (x) and roll (z)
        double[] cap1 = new double[n], tqx = new double[n], tqz = new double[n];
        double available = 0, down = 0;
        for (int i = 0; i < n; i++) {
            Part p = parts.get(i);
            if (!c.computed(p) || (roles[i] != Role.LIFT && roles[i] != Role.DOWN)) {
                continue;
            }
            double f = strength(p, rho);
            double dx = p.worldUp() ? ux : p.dx(), dy = p.worldUp() ? uy : p.dy(), dz = p.worldUp() ? uz : p.dz();
            double vertical = f * (dx * ux + dy * uy + dz * uz);
            double rx = p.x() - b.comX(), ry = p.y() - b.comY(), rz = p.z() - b.comZ();
            if (roles[i] == Role.LIFT && vertical > 0) {
                cap1[i] = vertical;
                tqx[i] = ry * f * dz - rz * f * dy;
                tqz[i] = rx * f * dy - ry * f * dx;
                available += vertical;
            } else if (roles[i] == Role.DOWN && vertical < 0) {
                cap1[i] = vertical;
                down -= vertical;
            }
        }
        if (needed > 0 && available > 0) {
            double t0 = Math.min(1, needed / available);
            for (int i = 0; i < n; i++) {
                if (cap1[i] > 0) {
                    t[i] = t0;
                }
            }
            balance(t, cap1, tqz, -otz, needed);
            balance(t, cap1, tqx, -otx, needed);
            balance(t, cap1, tqz, -otz, needed);
            balance(t, cap1, tqx, -otx, needed);
        } else if (needed < 0 && down > 0) {
            double t0 = Math.min(1, -needed / down);
            for (int i = 0; i < n; i++) {
                if (cap1[i] < 0) {
                    t[i] = t0;
                }
            }
        }
        // the lifters' forces and torques
        fx = ox;
        fy = oy;
        fz = oz;
        for (int i = 0; i < n; i++) {
            Part p = parts.get(i);
            if (cap1[i] == 0 || t[i] == 0) {
                continue;
            }
            double f = t[i] * strength(p, rho);
            double dx = p.worldUp() ? ux : p.dx(), dy = p.worldUp() ? uy : p.dy(), dz = p.worldUp() ? uz : p.dz();
            double rx = p.x() - b.comX(), ry = p.y() - b.comY(), rz = p.z() - b.comZ();
            fx += f * dx;
            fy += f * dy;
            fz += f * dz;
            tx += ry * f * dz - rz * f * dy;
            ty += rz * f * dx - rx * f * dz;
            tz += rx * f * dy - ry * f * dx;
        }
        // the rudders (MB-40a, D240 to D242): each pushes sideways by the air it meets, turning the construct as A or D
        // ask, on top of the helm's own turn (D241); the elevators (MB-40b, D249 to D251) up or down, pitching the nose
        // as space and V ask, on top of the helm's own pitch; the ailerons (MB-40c, D257, D258) up or down, banking the
        // construct as A or D ask, the two sides opposite; nothing at standstill or under water. A surface's throttle
        // shows its swing. The flaps (MB-40d, D264) add lift and drag by how far their channel lowers them; a flap's
        // throttle shows that.
        double yawSwing = c.surfaces().yaw(), pitchSwing = c.surfaces().pitch(), rollSwing = c.surfaces().roll(), surfaceDegrees = c.surfaces().degrees();
        boolean ailerons = false;
        for (int i = 0; i < n; i++) {
            Part p = parts.get(i);
            if (p.kind() == Kind.SHIPS_RUDDER) {
                // a ship's rudder tile (MB-40e, D271): the rudder's push in water, by how deep the tile lies
                t[i] = yawSwing;
                double[] r = Surfaces.shipsRudder(p, b, c.facingX(), c.facingZ(), yawSwing, surfaceDegrees, Surfaces.depth(p, b, ux, uy, uz, c.waterY(), i));
                fx += r[0];
                fy += r[1];
                fz += r[2];
                tx += r[3];
                ty += r[4];
                tz += r[5];
                continue;
            }
            if (p.kind() != Kind.RUDDER && p.kind() != Kind.ELEVATOR && p.kind() != Kind.AILERON && p.kind() != Kind.FLAP) {
                continue;
            }
            t[i] = switch (p.kind()) {
                case RUDDER -> yawSwing;
                case ELEVATOR -> pitchSwing;
                case FLAP -> c.surfaces().flap(p.channel());
                default -> rollSwing;
            };
            if (Surfaces.underWater(p, b, ux, uy, uz, c.waterY(), i)) {
                continue; // nor does an aileron under water let the gyroscope give way (B241)
            }
            ailerons |= p.kind() == Kind.AILERON && p.force() > 0 && p.output() > 0;
            double[] r = switch (p.kind()) {
                case RUDDER -> Surfaces.rudder(p, b, c.facingX(), c.facingZ(), rho, yawSwing, surfaceDegrees);
                case ELEVATOR -> Surfaces.elevator(p, b, c.facingX(), c.facingZ(), rho, pitchSwing, surfaceDegrees);
                case FLAP -> Surfaces.flap(p, b, c.facingX(), c.facingZ(), rho, t[i], c.surfaces().flapDrag());
                default -> Surfaces.aileron(p, b, c.facingX(), c.facingZ(), rho, rollSwing, surfaceDegrees);
            };
            fx += r[0];
            fy += r[1];
            fz += r[2];
            tx += r[3];
            ty += r[4];
            tz += r[5];
        }
        // the turn (A and D): a torque that seeks the turn rate and stops with the key
        double wanted = c.left() * Math.toRadians(k.turnRate());
        ty += b.iyy() * (wanted - b.wy()) * 2.0;
        // the core's gyroscope (D73): turns the construct's up toward the world's and damps pitch and roll
        double gx = b.ixx() * (k.levelling() * uz - k.spinDamping() * b.wx());
        double gz = b.izz() * (k.levelling() * -ux - k.spinDamping() * b.wz());
        // the gyros aboard (MB-20f, D151): their steadying, newton-metres a radian, does not grow with the construct
        double steady = 0;
        for (Part p : parts) {
            if (p.kind() == Kind.GYRO) {
                steady += strength(p, 1);
            }
        }
        gx += steady * (uz - GYRO_DAMPING * b.wx());
        gz += steady * (-ux - GYRO_DAMPING * b.wz());
        // the elevator (MB-15c): with wings and no lifter for the helm, space pitches the nose up and V down, the
        // gyroscope giving way about that axis; the wings' angle of attack does the climbing
        if (c.wings() && available <= 0 && c.up() != 0) {
            double ax = -c.facingZ(), az = c.facingX(); // the pitch axis: the facing crossed with up
            double along = gx * ax + gz * az;
            gx -= along * ax;
            gz -= along * az;
            double inertia = b.ixx() * ax * ax + b.izz() * az * az;
            double rate = b.wx() * ax + b.wz() * az;
            double wantedPitch = Math.signum(c.up()) * (c.sprint() && c.up() > 0 ? -1 : 1) * Math.toRadians(k.turnRate());
            double pitch = inertia * (wantedPitch - rate) * 2.0;
            gx += pitch * ax;
            gz += pitch * az;
        }
        // the ailerons (MB-40c, D259): while A or D is held on a construct with working ailerons, the gyroscope and the
        // gyros give way about the roll axis and let the ailerons bank it up to the limit the way asked; past it they
        // hold it back to the limit; released, they level it as before
        if (ailerons && c.left() != 0) {
            double ax = -c.facingX(), az = -c.facingZ(); // the roll axis reversed: the left side dipping positive
            double along = gx * ax + gz * az;
            gx -= along * ax;
            gz -= along * az;
            double bank = Math.asin(Math.max(-1, Math.min(1, ux * -c.facingZ() + uz * c.facingX()))); // banked left positive: the world's up leans to the right
            double way = Math.signum(c.left());
            double over = bank * way - Math.toRadians(c.surfaces().bank());
            if (over > 0) {
                double inertia = b.ixx() * ax * ax + b.izz() * az * az;
                double rate = b.wx() * ax + b.wz() * az;
                double hold = -way * (inertia * k.levelling() + steady) * Math.sin(over) - (inertia * k.spinDamping() + steady * GYRO_DAMPING) * rate;
                gx += hold * ax;
                gz += hold * az;
            }
        }
        tx += gx;
        tz += gz;
        float[] use = new float[16];
        for (int i = 0; i < n; i++) {
            int ch = parts.get(i).channel();
            if (ch >= 0 && ch < 16) {
                use[ch] = (float) Math.max(use[ch], Math.abs(t[i]));
            }
        }
        return new Forces(fx, fy, fz, tx, ty, tz, t, Math.max(0, needed), available, use);
    }

    /**
     * A wheel's spring: how far above the ground its bottom may stand before it bears nothing (blocks); how much of that
     * its share of the weight presses it at rest; the damping against critical; the front wheels' turn (degrees); the
     * stiffest and softest a spring may be (N a block), so a feather-light or headless construct still stands (C7).
     */
    public static final double WHEEL_REACH = 0.33, WHEEL_SAG = 0.5, WHEEL_DAMPING_RATIO = 0.7, STEER = 25,
            WHEEL_SPRING_MIN = 20_000, WHEEL_SPRING_MAX = 20_000_000;

    /** The stiffness (N a block) that holds a construct of {@code mass} on {@code wheels} wheels pressed {@link #WHEEL_SAG} of their reach at rest. */
    public static double wheelSpring(double mass, double gravity, int wheels) {
        double share = Math.max(0, mass) * Math.max(1, gravity) / Math.max(1, wheels);
        return Math.max(WHEEL_SPRING_MIN, Math.min(WHEEL_SPRING_MAX, share / (WHEEL_REACH * WHEEL_SAG)));
    }

    /** The damping (N a block a second) for that spring under each wheel's share of the mass. */
    public static double wheelDamping(double mass, int wheels, double spring) {
        double share = Math.max(1, mass / Math.max(1, wheels));
        return 2 * WHEEL_DAMPING_RATIO * Math.sqrt(spring * share);
    }

    /**
     * The heading across the ground: the helm's facing (ship frame, level) with its part along the world's up taken
     * out, so on a pitched and rolled construct it lies along the ground (C12); null when it stands straight up.
     */
    public static double[] heading(double facingX, double facingZ, double ux, double uy, double uz) {
        double d = facingX * ux + facingZ * uz;
        double fx = facingX - d * ux, fy = -d * uy, fz = facingZ - d * uz;
        double fl = Math.sqrt(fx * fx + fy * fy + fz * fz);
        return fl < 1e-9 ? null : new double[]{fx / fl, fy / fl, fz / fl};
    }

    /**
     * One wheel's force (ship frame) and its throttle: the spring and damper by how far its bottom stands over the
     * ground, the drive along the heading (front wheels turned by A and D), grip across, all within the load times
     * its grip (a track's half again, sliding while the helm turns it). Null when it bears nothing.
     */
    static double[] wheel(Part p, double rx, double ry, double rz, Body b, Command c, double ux, double uy, double uz, double ground, double level,
                          double spring, double damping) {
        double height = b.worldY() + rx * ux + ry * uy + rz * uz;
        double gap = height - 0.5 - ground;
        if (gap > WHEEL_REACH) {
            return null;
        }
        // the wheel's own velocity: the body's plus the turn's at its place
        double vx = b.vx() + b.wy() * rz - b.wz() * ry, vy = b.vy() + b.wz() * rx - b.wx() * rz, vz = b.vz() + b.wx() * ry - b.wy() * rx;
        double vUp = vx * ux + vy * uy + vz * uz;
        double load = Math.max(0, spring * (WHEEL_REACH - gap) - damping * vUp);
        if (load <= 0) {
            return null;
        }
        // the heading across the ground, turned for a front wheel
        double[] h = heading(c.facingX(), c.facingZ(), ux, uy, uz);
        if (h == null) {
            return null;
        }
        double fx = h[0], fy = h[1], fz = h[2];
        boolean track = p.kind() == Kind.TRACK;
        if (!track && c.left() != 0 && rx * c.facingX() + rz * c.facingZ() > 0.25) {
            double a = Math.toRadians(STEER) * c.left();
            double cos = Math.cos(a), sin = Math.sin(a);
            // turn about the world's up: f' = f cos + (u x f) sin
            double cx = uy * fz - uz * fy, cy = uz * fx - ux * fz, cz = ux * fy - uy * fx;
            fx = fx * cos + cx * sin;
            fy = fy * cos + cy * sin;
            fz = fz * cos + cz * sin;
        }
        double lx = uy * fz - uz * fy, ly = uz * fx - ux * fz, lz = ux * fy - uy * fx; // across: up x heading
        double vf = vx * fx + vy * fy + vz * fz, vl = vx * lx + vy * ly + vz * lz;
        double throttle = c.forward() > 0 ? c.forward() * level : c.forward() * 0.5;
        double drive = throttle * p.force() * Math.max(0, p.output()) - vf * load * 0.02; // a little rolling resistance
        double across = -vl * load * (track && c.left() != 0 ? 1.2 : 4.0);
        double grip = load * (track ? 1.5 : 1.0);
        double total = Math.hypot(drive, across);
        if (total > grip) {
            drive *= grip / total;
            across *= grip / total;
        }
        return new double[]{load * ux + drive * fx + across * lx, load * uy + drive * fy + across * ly, load * uz + drive * fz + across * lz, throttle};
    }

    /** A part's force at full throttle: its rating times how well it works, a balloon's thinned by the air. */
    public static double strength(Part p, double rho) {
        return p.force() * Math.max(0, p.output()) * (p.kind() == Kind.BALLOON || p.kind() == Kind.PROPELLER || p.kind() == Kind.ROTOR ? rho : 1); // air thins for balloons, propellers and rotors
    }

    /**
     * Shifts the lifters' throttles to bring their torque about one axis to {@code want}, keeping their total lift: each
     * moves in proportion to how far its lever lies from the lifters' mean lever, so the lift lost on one side is gained
     * on the other. Then clamps, and makes the total up again from those with room. A construct whose centre of mass
     * lies outside its lifters cannot be balanced and tips (D84).
     */
    private static void balance(double[] t, double[] cap, double[] torque, double want, double needed) {
        double sumC = 0, sumCL = 0, have = 0;
        for (int i = 0; i < t.length; i++) {
            if (cap[i] > 0) {
                sumC += cap[i];
                sumCL += torque[i];
                have += t[i] * torque[i];
            }
        }
        if (sumC <= 0) {
            return;
        }
        double mean = sumCL / sumC; // the mean lever (torque per unit of lift)
        double denom = 0;
        for (int i = 0; i < t.length; i++) {
            if (cap[i] > 0) {
                double lever = torque[i] / cap[i] - mean;
                denom += torque[i] * lever;
            }
        }
        if (Math.abs(denom) < 1e-9 * sumC) {
            return; // the lifters all stand in one line along this axis: nothing to shift
        }
        double lambda = (want - have) / denom;
        for (int i = 0; i < t.length; i++) {
            if (cap[i] > 0) {
                t[i] = Math.max(0, Math.min(1, t[i] + lambda * (torque[i] / cap[i] - mean)));
            }
        }
        // make the total lift up again from the lifters that have room
        for (int pass = 0; pass < 3; pass++) {
            double lift = 0, room = 0;
            for (int i = 0; i < t.length; i++) {
                if (cap[i] > 0) {
                    lift += t[i] * cap[i];
                }
            }
            double missing = Math.min(needed, sumC) - lift;
            if (Math.abs(missing) < 1e-9 * sumC) {
                return;
            }
            for (int i = 0; i < t.length; i++) {
                if (cap[i] > 0 && (missing > 0 ? t[i] < 1 : t[i] > 0)) {
                    room += cap[i];
                }
            }
            if (room <= 0) {
                return;
            }
            double step = missing / room;
            for (int i = 0; i < t.length; i++) {
                if (cap[i] > 0 && (missing > 0 ? t[i] < 1 : t[i] > 0)) {
                    t[i] = Math.max(0, Math.min(1, t[i] + step));
                }
            }
        }
    }
}
