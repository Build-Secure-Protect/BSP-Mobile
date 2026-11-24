package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Speed and strain (MB-15g, D89, D90). A construct's strength is its blocks' average (a plank 1.5, stone 1.25, an iron
 * block 3, a Structural Frame 10; a plated block three times its own). It can take a speed of 30 blocks a second at 50
 * blocks of strength 1, times the root of its strength, less as it grows (the fifth root of its size), more in thin
 * air; and turns and stops of 3 g by the same rule. Its strain is the larger of the speed's (squared, as the air's
 * push) and the turning's; past 1 its leading face loses health each second, the weakest blocks first; from four
 * fifths it creaks, and groans near its limit (MB-21b). Worked out once a second from the construct's motion. Server thread.
 */
public final class Stress {
    public static final double SAFE_SPEED = 30, SAFE_G = 3, REFERENCE = 50, WARN = 0.8;
    private record Sample(Vec3 velocity, long at) {}

    private static final Map<Long, Sample> LAST = new ConcurrentHashMap<>();
    private static final Map<Long, Double> STRAIN = new ConcurrentHashMap<>();

    private Stress() {}

    /** One block's strength (unplated). */
    public static double strength(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getBlock() instanceof FrameBlock) {
            return 10;
        }
        float hardness = state.getDestroySpeed(level, pos);
        return hardness < 0 ? 3 : Math.min(3, 0.5 + hardness / 2);
    }

    public static double safeSpeed(double strength, int blocks, double airDensity) {
        return SAFE_SPEED * Math.sqrt(Math.max(0.01, strength)) * Math.pow(Math.max(1, blocks) / REFERENCE, -0.2) / Math.sqrt(Math.max(0.05, airDensity));
    }

    public static double safeAccel(double strength, int blocks, double gravity) {
        return SAFE_G * Math.max(1, gravity) * Math.sqrt(Math.max(0.01, strength)) * Math.pow(Math.max(1, blocks) / REFERENCE, -0.2);
    }

    public static double strain(double speed, double accel, double safeSpeed, double safeAccel) {
        double s = speed / safeSpeed;
        return Math.max(s * s, accel / safeAccel);
    }

    /** The blocks on the leading face along a direction (shipyard frame), the weakest first, at most {@code count}. */
    public static List<BlockPos> leading(long[] blocks, Vec3 dir, int count, java.util.function.ToDoubleFunction<BlockPos> weakness) {
        if (blocks.length == 0 || dir.lengthSqr() < 1e-9) {
            return List.of();
        }
        Vec3 d = dir.normalize();
        double front = Double.NEGATIVE_INFINITY;
        for (long b : blocks) {
            BlockPos p = BlockPos.of(b);
            front = Math.max(front, p.getX() * d.x + p.getY() * d.y + p.getZ() * d.z);
        }
        List<BlockPos> face = new ArrayList<>();
        for (long b : blocks) {
            BlockPos p = BlockPos.of(b);
            if (p.getX() * d.x + p.getY() * d.y + p.getZ() * d.z >= front - 1.0) {
                face.add(p);
            }
        }
        face.sort(Comparator.comparingDouble(weakness).reversed());
        return face.subList(0, Math.min(count, face.size()));
    }

    /** From this strain the hull groans instead of creaking: near its limit. */
    public static final double GROAN = 0.95;

    /** The hull's sound at a strain (MB-21b, the design's section 3.2): none below {@link #WARN}, a creak, then a groan near the limit. */
    @org.jetbrains.annotations.Nullable
    public static String hullSound(double strain) {
        return strain < WARN ? null : strain < GROAN ? "hull.creak" : "hull.groan";
    }

    /** The construct's last strain (0 when it has none or is unknown). */
    public static double strainOf(long id) {
        return STRAIN.getOrDefault(id, 0.0);
    }

    /** Once a second for a live construct: its strain from its speed and its change of velocity, and the damage past 1. */
    public static void check(ServerLevel level, long id, ConstructCache.Entry e, MobileCoreBlockEntity core) {
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        Vec3 v = ValkyrienSkiesBridge.velocity(level.getServer(), id);
        Sample before = LAST.put(id, new Sample(v, level.getGameTime()));
        // a change of velocity over the last second only: a construct unloaded fast and loaded again at rest is not strained (MB-16c)
        long gap = before == null ? Long.MAX_VALUE : level.getGameTime() - before.at();
        Vec3 was = gap > 0 && gap <= 40 ? before.velocity() : null;
        double accel = was == null ? 0 : v.subtract(was).length() * 20.0 / gap;
        var air = ValkyrienSkiesBridge.air(level);
        double y = ValkyrienSkiesBridge.construct(level.getServer(), id).map(c -> c.positionInWorld().y).orElse(64.0);
        double rho = Drive.airDensity(y, air.seaLevel(), air.maxY());
        double s = strain(v.length(), accel, safeSpeed(e.strength(), e.parts().blocks(), rho), safeAccel(e.strength(), e.parts().blocks(), air.gravity()));
        STRAIN.put(id, s);
        if (s < WARN) {
            return;
        }
        Vec3 at = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(core.getBlockPos()));
        net.minecraft.sounds.SoundEvent hull = com.mrgregles.bsp_mobile.registry.ModSounds.get(hullSound(s));
        if (hull != null) {
            level.playSound(null, at.x, at.y, at.z, hull, SoundSource.BLOCKS, 0.6f + (float) Math.min(1, s - WARN), 1f);
        }
        if (s <= 1) {
            return;
        }
        // past its limit: the leading face along the motion (or the change of it) takes the strain, the weakest first
        Vec3 push = accel > 0 && accel / safeAccel(e.strength(), e.parts().blocks(), air.gravity()) > (v.length() / safeSpeed(e.strength(), e.parts().blocks(), rho))
                * (v.length() / safeSpeed(e.strength(), e.parts().blocks(), rho)) && was != null ? v.subtract(was) : v;
        Vec3 dir = ValkyrienSkiesBridge.directionToShip(level.getServer(), id, push).orElse(Vec3.ZERO);
        int count = (int) Math.min(8, 1 + (s - 1) * 4);
        float damage = (float) ((s - 1) * 10 * Math.cbrt(Math.max(1, e.parts().blocks())));
        for (BlockPos p : leading(e.blocks(), dir, count, q -> 1 - Health.fraction(level, core, q) + 1 / Math.max(1, Health.maxAt(level, core, q)))) {
            Health.damage(level, id, p, damage);
        }
    }

    public static void forget(long id) {
        LAST.remove(id);
        STRAIN.remove(id);
    }
}
