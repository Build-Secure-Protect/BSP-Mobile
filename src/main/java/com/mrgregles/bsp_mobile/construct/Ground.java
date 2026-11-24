package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The ground under a construct (MB-15d, D87): the highest of the world's surface (the heightmap that counts water, so
 * the sea is ground; under an overhang, the first such block below the construct; a hill or cliff taller than the
 * construct, its top) and the tops of other constructs beneath, at the construct's place and ahead along its course by
 * up to three seconds of its speed, so an autopilot climbs before a hill rather than into it. Read every half second
 * per construct and kept. Server thread.
 */
public final class Ground {
    /** Ticks between readings; seconds of look-ahead. */
    public static final int EVERY = 10;
    public static final double AHEAD = 3.0;
    /** How far down to look under an overhang, blocks. */
    private static final int SCAN = 384;

    /** The ground right under the construct and the highest ground ahead of it (world heights), and when it was read. */
    public record Reading(double below, double ahead, long at) {
        public static final Reading NONE = new Reading(Double.NaN, Double.NaN, Long.MIN_VALUE);
    }

    private static final Map<Long, Reading> LAST = new ConcurrentHashMap<>();

    private Ground() {}

    /** The ground at a world column: the surface (water counts) or a construct's top beneath {@code fromY}, whichever is higher. */
    public static double at(ServerLevel level, double x, double z, double fromY, long self) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        double ground = level.getMinBuildHeight();
        if (level.hasChunk(bx >> 4, bz >> 4)) {
            ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
            net.minecraft.core.BlockPos.MutableBlockPos p = new net.minecraft.core.BlockPos.MutableBlockPos(bx, (int) Math.floor(fromY), bz);
            if (ground > fromY && Heightmap.Types.MOTION_BLOCKING.isOpaque().test(level.getBlockState(p))) {
                // solid at the construct's height: a hill or cliff taller than the construct, whose top is the ground
                // to clear (C4), climbed to from here (not the heightmap, which may be something hanging above it)
                int cap = (int) ground;
                while (p.getY() < cap && Heightmap.Types.MOTION_BLOCKING.isOpaque().test(level.getBlockState(p))) {
                    p.move(0, 1, 0);
                }
                ground = p.getY();
            } else if (ground > fromY) {
                // under an overhang or a bridge (open at the construct's height): the heightmap is its top, so look
                // down from the construct instead
                ground = level.getMinBuildHeight();
                int stop = Math.max(level.getMinBuildHeight(), p.getY() - SCAN);
                for (; p.getY() >= stop; p.move(0, -1, 0)) {
                    if (Heightmap.Types.MOTION_BLOCKING.isOpaque().test(level.getBlockState(p))) {
                        ground = p.getY() + 1;
                        break;
                    }
                }
            }
        }
        double top = ValkyrienSkiesBridge.constructTopBelow(level, x, z, fromY, self);
        return Math.max(ground, top);
    }

    /** The highest ground under {@code pos} and along its horizontal velocity for {@code seconds}, sampled every block of the way (at most 32). */
    public static double ahead(ServerLevel level, Vec3 pos, Vec3 velocity, double seconds, long self) {
        double best = at(level, pos.x, pos.z, pos.y, self);
        double way = Math.hypot(velocity.x, velocity.z) * seconds;
        int steps = Math.min(32, (int) Math.ceil(way));
        for (int i = 1; i <= steps; i++) {
            double t = seconds * i / steps;
            best = Math.max(best, at(level, pos.x + velocity.x * t, pos.z + velocity.z * t, pos.y, self));
        }
        return best;
    }

    /** The construct's reading, read again when half a second old. */
    public static Reading of(ServerLevel level, long id) {
        long now = level.getGameTime();
        Reading r = LAST.get(id);
        if (r != null && now - r.at() < EVERY && now >= r.at()) {
            return r;
        }
        Reading fresh = ValkyrienSkiesBridge.construct(level.getServer(), id).map(c -> {
            Vec3 v = ValkyrienSkiesBridge.velocity(level.getServer(), id);
            return new Reading(at(level, c.positionInWorld().x, c.positionInWorld().z, c.positionInWorld().y, id),
                    ahead(level, c.positionInWorld(), v, AHEAD, id), now);
        }).orElse(Reading.NONE);
        LAST.put(id, fresh);
        return fresh;
    }

    public static void forget(long id) {
        LAST.remove(id);
    }

    /**
     * The ground's height under a wheel at a world position (MB-15j): the top of the first block with a collision box
     * from just above it to two blocks below, or NaN.
     */
    public static float under(ServerLevel level, Vec3 at) {
        net.minecraft.core.BlockPos.MutableBlockPos p = new net.minecraft.core.BlockPos.MutableBlockPos();
        int x = (int) Math.floor(at.x), z = (int) Math.floor(at.z), top = (int) Math.floor(at.y);
        for (int y = top; y >= top - 2; y--) {
            p.set(x, y, z);
            if (!level.isLoaded(p)) {
                return Float.NaN;
            }
            var shape = level.getBlockState(p).getCollisionShape(level, p);
            if (!shape.isEmpty()) {
                double surface = y + shape.max(net.minecraft.core.Direction.Axis.Y);
                if (surface <= at.y + 0.5) {
                    return (float) surface;
                }
            }
        }
        return Float.NaN;
    }

    /** The ground under each wheel or track among the parts (NaN for everything else). */
    public static float[] sample(ServerLevel level, java.util.List<Drive.Part> parts) {
        float[] out = null;
        for (int i = 0; i < parts.size(); i++) {
            Drive.Part p = parts.get(i);
            if (p.kind() != Drive.Kind.WHEEL && p.kind() != Drive.Kind.TRACK) {
                continue;
            }
            if (out == null) {
                out = new float[parts.size()];
                java.util.Arrays.fill(out, Float.NaN);
            }
            out[i] = under(level, ValkyrienSkiesBridge.toWorld(level, new Vec3(p.x(), p.y(), p.z())));
        }
        return out == null ? Drive.NO_WATER : out;
    }
}
