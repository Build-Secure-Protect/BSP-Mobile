package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/**
 * The control surfaces (MB-40a, D240 to D244; the elevator MB-40b, D249 to D252): how far they swing, how they push, and how the swing reaches the
 * clients. The maths is client-free and engine-free so the GameTests can check it; {@link Drive#forces} calls
 * {@link #rudder} for every rudder aboard.
 *
 * <p>A surface pushes sideways at its own middle by its tiles, its swing, the air's density and the airspeed along the
 * helm's facing squared, always the way that turns the construct as A or D ask, whether it sits behind the centre of
 * mass or ahead (flying backward, the other way: D242). As the construct turns, the air meets the surface at a smaller
 * angle (the turn's speed at the surface against the airspeed), so its push fades and stops once the construct turns as
 * fast as the surface's angle and the speed allow; it never pushes against the turn (D240). The helm's own turn stays
 * as it is: the surfaces add to it (D241).
 */
public final class Surfaces {
    private Surfaces() {}

    /** The swing sent to the clients: on a change of this much, at most once every {@link #SYNC_TICKS} ticks (D244). */
    public static final float SYNC_STEP = 0.1F;
    public static final int SYNC_TICKS = 5;
    /** Below this airspeed (blocks a second) or fore-and-aft arm (blocks) a surface does nothing. */
    static final double STILL = 1e-3;

    /** No surface swung. */
    public static final Drive.Deflection CENTRE = new Drive.Deflection(0, 0, 0, 25, 30, Drive.NO_CHANNELS, 0.5);

    /** The rudders swung to {@code yaw}, with the config's full swing (D243). */
    public static Drive.Deflection yaw(double yaw) {
        return of(yaw, 0, 0);
    }

    /** The rudders swung to {@code yaw} and the elevators to {@code pitch}, with the config's full swing (D243, D254). */
    public static Drive.Deflection of(double yaw, double pitch) {
        return of(yaw, pitch, 0);
    }

    /** As above, the ailerons swung to {@code roll} (MB-40c, positive banking left). */
    public static Drive.Deflection of(double yaw, double pitch, double roll) {
        return of(yaw, pitch, roll, Drive.NO_CHANNELS);
    }

    /** As above, each channel's flaps lowered so far (MB-40d), with the config's drag share. */
    public static Drive.Deflection of(double yaw, double pitch, double roll, float[] flaps) {
        double lift = MobileConfig.partsFlapLift();
        return new Drive.Deflection(yaw, pitch, roll, MobileConfig.surfaceDeflection(), MobileConfig.aileronBank(), flaps,
                lift > 0 ? MobileConfig.partsFlapDrag() / lift : 0);
    }

    /** Each construct's flaps, how far lowered per channel, and the tick they last moved (server thread). */
    private record Lowering(float[] lowered, long tick) {}

    /** The server stopped: no construct's flaps are kept for the next world (B16). */
    public static void clear() {
        LOWERED.clear();
    }

    private static final java.util.Map<Long, Lowering> LOWERED = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Each channel's flaps lowered a step toward the channel's value (D265, D266): from up to full in the surfaces'
     * swing time; one step a tick however often it is asked; constructs not asked for ten seconds are forgotten.
     */
    public static float[] lower(long shipId, float[] channels, long tick) {
        Lowering last = LOWERED.get(shipId);
        if (last != null && last.tick() == tick) {
            return last.lowered();
        }
        float[] now = new float[16];
        double seconds = MobileConfig.surfaceSwingSeconds() * 2; // the swing's step covers -1 to 1; a flap's range is 0 to 1
        for (int ch = 0; ch < 16; ch++) {
            double target = ch < channels.length ? Math.max(0, Math.min(1, channels[ch])) : 0;
            now[ch] = (float) swing(last == null ? 0 : last.lowered()[ch], target, seconds, 0.05);
        }
        LOWERED.put(shipId, new Lowering(now, tick));
        if (tick % 200 == 0) {
            LOWERED.entrySet().removeIf(e -> tick - e.getValue().tick() > 200);
        }
        return now;
    }

    /**
     * A flap's push (D264): lift along the construct's up and drag against the facing, each by how far it is lowered,
     * its force (its lift a (block a second) squared for all its tiles), its health, the air's density and the airspeed
     * along the facing squared, at its own middle; {@code dragShare} the drag against the lift. Nothing at standstill or
     * flying backward. {fx, fy, fz, tx, ty, tz} in the construct's frame.
     */
    public static double[] flap(Drive.Part p, Drive.Body b, double facingX, double facingZ, double rho, double lowered, double dragShare) {
        double[] out = new double[6];
        double u = b.vx() * facingX + b.vz() * facingZ;
        if (lowered <= 0 || u < STILL) {
            return out;
        }
        double lift = p.force() * Math.max(0, p.output()) * rho * u * u * Math.min(1, lowered), drag = lift * Math.max(0, dragShare);
        double fx = -facingX * drag, fy = lift, fz = -facingZ * drag;
        double rx = p.x() - b.comX(), ry = p.y() - b.comY(), rz = p.z() - b.comZ();
        out[0] = fx;
        out[1] = fy;
        out[2] = fz;
        out[3] = ry * fz - rz * fy;
        out[4] = rz * fx - rx * fz;
        out[5] = rx * fy - ry * fx;
        return out;
    }

    /**
     * One step of a surface's swing toward {@code target} (-1 to 1, A and D): from one side to the other in
     * {@code swingSeconds}, {@code dt} seconds a step; at once when {@code swingSeconds} is 0 (D243).
     */
    public static double swing(double now, double target, double swingSeconds, double dt) {
        double t = Math.max(-1, Math.min(1, target));
        if (swingSeconds <= 0) {
            return t;
        }
        double step = 2 * dt / swingSeconds;
        return now + Math.max(-step, Math.min(step, t - now));
    }

    /** The swing toward the helm's A and D after one server tick, with the config's time. */
    public static double swingTick(double now, double left) {
        return swing(now, left, MobileConfig.surfaceSwingSeconds(), 0.05);
    }

    /**
     * Whether a surface's swing goes to the clients (D244): at least {@link #SYNC_TICKS} ticks since it last went, and it
     * moved a tenth since then, or it came to rest at the centre or a side where it was not.
     */
    public static boolean syncDue(float sent, float now, long sentAt, long tick) {
        if (tick - sentAt < SYNC_TICKS) {
            return false;
        }
        if (Math.abs(now - sent) >= SYNC_STEP - 1e-6F) {
            return true;
        }
        return now != sent && (now == 0 || Math.abs(now) == 1);
    }

    /**
     * A rudder's push (D240, D242): force and torque in the construct's frame, {fx, fy, fz, tx, ty, tz}. {@code p} is the
     * rudder box (its middle, its full-swing force a (block a second) squared in {@code force}, its output its health),
     * {@code b} the body, ({@code facingX}, {@code facingZ}) the helm's facing, {@code rho} the air's density,
     * {@code swing} the swing (-1 to 1, positive with A), {@code degrees} the full swing's angle.
     */
    public static double[] rudder(Drive.Part p, Drive.Body b, double facingX, double facingZ, double rho, double swing, double degrees) {
        return push(p, b, facingX, facingZ, rho, swing, degrees, Axis.YAW);
    }

    /**
     * An elevator's push (D249): as {@link #rudder}, about the pitch axis (the facing crossed with up), {@code swing}
     * positive raising the nose as space does (MB-15c's sense).
     */
    public static double[] elevator(Drive.Part p, Drive.Body b, double facingX, double facingZ, double rho, double swing, double degrees) {
        return push(p, b, facingX, facingZ, rho, swing, degrees, Axis.PITCH);
    }

    /**
     * An aileron's push (D257, D258): up or down, about the roll axis, {@code swing} positive banking left (the left side
     * dips) as A asks. Its arm is its distance left or right of the centre of mass, so ailerons on the two sides push
     * opposite ways by themselves; one on the centre line does nothing.
     */
    public static double[] aileron(Drive.Part p, Drive.Body b, double facingX, double facingZ, double rho, double swing, double degrees) {
        return push(p, b, facingX, facingZ, rho, swing, degrees, Axis.ROLL);
    }

    /** The axis a surface turns the construct about: up (a rudder), the pitch axis (an elevator) or the facing (an aileron, the left side dipping positive). */
    private enum Axis { YAW, PITCH, ROLL }

    /**
     * A surface's distance from the centre of mass that its push turns the construct by, signed: fore and aft for a
     * rudder or elevator (ahead positive), across for an aileron ((rz fx - rx fz): the left side negative).
     */
    static double arm(double rx, double rz, double facingX, double facingZ, boolean roll) {
        return roll ? rz * facingX - rx * facingZ : rx * facingX + rz * facingZ;
    }

    /**
     * A surface's push: across the facing for a rudder (a turn about up), up and down for an elevator (a turn about the
     * pitch axis) or an aileron (a turn about the facing). Its size: the force times its health, the air's density, the airspeed along the facing squared and the
     * angle the air meets it at against the full swing. That angle is the swing's, less what the construct's own turn
     * that way already takes off it at the surface (its turn rate times the arm, over the airspeed); never more than the
     * swing's, and at none the surface pushes nothing (D240).
     */
    private static double[] push(Drive.Part p, Drive.Body b, double facingX, double facingZ, double rho, double swing, double degrees, Axis axis) {
        double[] out = new double[6];
        double u = b.vx() * facingX + b.vz() * facingZ; // the airspeed along the facing
        double rx = p.x() - b.comX(), ry = p.y() - b.comY(), rz = p.z() - b.comZ();
        double arm = arm(rx, rz, facingX, facingZ, axis == Axis.ROLL);
        if (swing == 0 || Math.abs(u) < STILL || Math.abs(arm) < STILL || degrees <= 0) {
            return out;
        }
        double way = Math.signum(swing) * Math.signum(u); // the turn it makes, in the helm's sense; backward the other way
        double full = Math.toRadians(degrees), angle = Math.abs(swing) * full;
        double rate = switch (axis) {
            case YAW -> b.wy(); // about up
            case PITCH -> b.wx() * -facingZ + b.wz() * facingX; // about the pitch axis (-fz, 0, fx)
            case ROLL -> -(b.wx() * facingX + b.wz() * facingZ); // about the facing, reversed: the left side dipping positive
        };
        double turning = rate * way; // how fast the construct already turns its way, radians a second
        double meets = Math.min(angle, angle - turning * Math.abs(arm) / Math.abs(u)); // the angle the air meets it at
        if (meets <= 0) {
            return out; // turning as fast as it can make it: it pushes no more, and never against the turn
        }
        double force = p.force() * Math.max(0, p.output()) * rho * u * u * meets / full; // its health, and the air thinning (D246)
        double fx, fy = 0, fz;
        if (axis != Axis.YAW) {
            // up or down: a push fy at this arm turns about the pitch axis (or the reversed facing) by fy * arm
            fx = 0;
            fz = 0;
            fy = way * Math.signum(arm) * force;
        } else {
            // across the facing: (-fz, 0, fx); pushed the way that gives a turn of sign {@code way} about up at this arm
            double side = -way * Math.signum(arm) * force;
            fx = -facingZ * side;
            fz = facingX * side;
        }
        out[0] = fx;
        out[1] = fy;
        out[2] = fz;
        out[3] = ry * fz - rz * fy;
        out[4] = rz * fx - rx * fz;
        out[5] = rx * fy - ry * fx;
        return out;
    }

    /**
     * Where the elevators swing for these keys (D250): space nose-up and V (or sprint and space) nose-down, as the helm's
     * own pitch does (MB-15c), but only on a construct with wings and no lifter for the helm; otherwise space and V
     * climb and descend on the lifters and the elevators stay at the centre.
     */
    public static double pitchTarget(Drive.Command c) {
        if (!c.wings() || c.up() == 0) {
            return 0;
        }
        for (Drive.Part p : c.parts()) {
            if (c.computed(p) && p.role(c.facingX(), c.facingZ()) == Drive.Role.LIFT && p.force() > 0 && p.output() > 0) {
                return 0;
            }
        }
        return c.up() > 0 && !c.sprint() ? 1 : -1;
    }

    /** Which way an aileron pushes for a bank to the left: -1 on the left side (down), 1 on the right, 1 with no helm to tell. */
    static double side(Drive.Part p, double facingX, double facingZ, double refX, double refZ) {
        if (Double.isNaN(refX)) {
            return 1;
        }
        double arm = arm(p.x() - refX, p.z() - refZ, facingX, facingZ, true);
        return arm < 0 ? -1 : 1;
    }

    /**
     * A ship's rudder tile's push (D271): the rudder's in water, by how deep the tile lies ({@code depth}, 0 to 1); the
     * water does not thin with height. {fx, fy, fz, tx, ty, tz}.
     */
    public static double[] shipsRudder(Drive.Part p, Drive.Body b, double facingX, double facingZ, double swing, double degrees, double depth) {
        double[] r = push(p, b, facingX, facingZ, 1, swing, degrees, Axis.YAW);
        if (depth < 1) {
            for (int k = 0; k < r.length; k++) {
                r[k] *= Math.max(0, depth);
            }
        }
        return r;
    }

    /** How much of a part lies under the water's surface over it, 0 to 1 ({@code waterY} from {@link Water#sample}). */
    static double depth(Drive.Part p, Drive.Body b, double ux, double uy, double uz, float[] waterY, int i) {
        if (i >= waterY.length || Float.isNaN(waterY[i])) {
            return 0;
        }
        double y = b.worldY() + (p.x() - b.comX()) * ux + (p.y() - b.comY()) * uy + (p.z() - b.comZ()) * uz;
        return Drive.submerged(y, waterY[i]);
    }

    /** Whether a part under water (its surface over it from {@code waterY}, the body's height) is wet past its middle. */
    static boolean underWater(Drive.Part p, Drive.Body b, double ux, double uy, double uz, float[] waterY, int i) {
        if (i >= waterY.length || Float.isNaN(waterY[i])) {
            return false;
        }
        double y = b.worldY() + (p.x() - b.comX()) * ux + (p.y() - b.comY()) * uy + (p.z() - b.comZ()) * uz;
        return Drive.submerged(y, waterY[i]) >= 0.5;
    }

    /** As below, with no helm to tell the sides apart: an aileron gets the roll as it is. */
    public static void sync(ServerLevel level, List<Drive.Part> parts, Drive.Deflection d) {
        sync(level, parts, d, 0, -1, Double.NaN, Double.NaN);
    }

    /**
     * Sends the surfaces' swing to the players near them (D244), each box by its controller: a rudder's the yaw, an
     * elevator's the pitch, an aileron's the roll signed for its own side (D263: positive while it pushes its side up),
     * the sides told by the helm at ({@code refX}, {@code refZ}) facing ({@code facingX}, {@code facingZ}), shipyard
     * coordinates; when {@link #syncDue} says so. Server thread.
     */
    public static void sync(ServerLevel level, List<Drive.Part> parts, Drive.Deflection d, double facingX, double facingZ, double refX, double refZ) {
        long tick = level.getGameTime();
        for (Drive.Part p : parts) {
            double swing = switch (p.kind()) {
                case RUDDER, SHIPS_RUDDER -> d.yaw();
                case ELEVATOR -> d.pitch();
                case AILERON -> d.roll() * side(p, facingX, facingZ, refX, refZ);
                case FLAP -> d.flap(p.channel());
                default -> Double.NaN;
            };
            if (Double.isNaN(swing) || p.block() == 0) {
                continue;
            }
            BlockPos at = BlockPos.of(p.block());
            if (!level.isLoaded(at)) {
                continue;
            }
            float now = (float) Math.round(swing * 100) / 100F;
            if (level.getBlockEntity(at) instanceof SurfaceEntity e && syncDue(e.deflection(), now, e.sentAt(), tick)) {
                e.send(level, now, tick);
            }
        }
    }
}
