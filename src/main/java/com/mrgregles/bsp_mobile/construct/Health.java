package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The health of a construct's blocks (MB-15f, D91, D92). Every block has points from its hardness (20 plus 10 a point
 * of hardness: oak planks 40, stone 35, an iron block 70, a jet 50); a construct keeps only what its damaged blocks have
 * lost, on its core, saved with it. Damage comes from impacts, explosions, projectiles, stress and an engine's own
 * running; a block at none breaks (wreckage drops only sometimes), but the core and the helms never break this way. A
 * part's output follows its health and sputters below a quarter. Clients get each damaged block's band to smoke by.
 * Server thread.
 */
public final class Health {
    /** Constructs whose bands changed since they were last sent. */
    static final Set<Long> CHANGED = ConcurrentHashMap.newKeySet();

    private Health() {}

    /** A block's full health: 20 plus 10 a point of hardness, at most 1,000; unbreakable blocks have no end of it. */
    public static float max(BlockState state, BlockGetter level, BlockPos pos) {
        float hardness = state.getDestroySpeed(level, pos);
        return hardness < 0 ? Float.MAX_VALUE : Math.min(1000f, 20f + 10f * hardness);
    }

    /** A band for smoke: 0 sound (three quarters or more), 1 light (grey), 2 heavy, 3 failing (black, below a quarter). */
    public static int band(double fraction) {
        return fraction >= 0.75 ? 0 : fraction >= 0.5 ? 1 : fraction >= 0.25 ? 2 : 3;
    }

    /** What a part gives at this health: all of it, but below a quarter it sputters (out for a moment now and then). */
    public static double output(double fraction, double seconds, long seed) {
        if (fraction >= 0.25) {
            return fraction;
        }
        double wave = Math.sin(seconds * 7.0 + (seed % 1000) * 0.37) + Math.sin(seconds * 2.3 + (seed % 97));
        return wave > 0.4 ? fraction : 0;
    }

    /** A block's full health aboard: plated blocks have twice it (MB-15g). */
    public static float maxAt(ServerLevel level, MobileCoreBlockEntity core, BlockPos p) {
        float max = max(level.getBlockState(p), level, p);
        return core.plated().contains(core.key(p)) && max < Float.MAX_VALUE / 2 ? max * 2 : max;
    }

    /** The share of its health a block of this construct has left (1 when undamaged). */
    public static double fraction(ServerLevel level, MobileCoreBlockEntity core, BlockPos p) {
        float lost = core.healthLost().get(core.key(p));
        if (lost <= 0) {
            return 1;
        }
        float max = maxAt(level, core, p);
        return Math.max(0, 1 - lost / max);
    }

    /** The parts with their output set from their blocks' health (the list itself when nothing is damaged). */
    public static List<Drive.Part> apply(ServerLevel level, MobileCoreBlockEntity core, List<Drive.Part> parts, double seconds) {
        Long2FloatOpenHashMap lost = core.healthLost();
        if (lost.isEmpty()) {
            return parts;
        }
        List<Drive.Part> out = null;
        java.util.Map<BlockPos, List<BlockPos>> engines = new java.util.HashMap<>(); // a wheel's engine looked up once a call (B37)
        for (int i = 0; i < parts.size(); i++) {
            Drive.Part p = parts.get(i);
            if (p.block() == 0) {
                continue;
            }
            BlockPos at = BlockPos.of(p.block());
            boolean hurt = lost.containsKey(core.key(at));
            // a propulsor gives no more than its most damaged engine tile allows (D175): the lower of the two counts
            double engine = 1;
            if (p.kind() == Drive.Kind.PROPELLER || p.kind() == Drive.Kind.MARINE || p.kind() == Drive.Kind.ROTOR || p.kind() == Drive.Kind.PADDLEWHEEL) {
                for (BlockPos t : Parts.engineTiles(level, at, engines)) {
                    if (lost.containsKey(core.key(t))) {
                        engine = Math.min(engine, fraction(level, core, t));
                    }
                }
            }
            if (!hurt && engine >= 1) {
                continue;
            }
            if (out == null) {
                out = new ArrayList<>(parts);
            }
            double share = hurt ? fraction(level, core, at) : 1;
            // a rigid cell lifts fully until holed, then nothing (MB-40g, D364)
            double own = level.getBlockState(at).getBlock() instanceof RigidCellBlock ? RigidCellBlock.output(share) : output(share, seconds, p.block());
            out.set(i, p.withOutput(engine < 1 ? Math.min(own, output(engine, seconds, p.block())) : own));
        }
        return out == null ? parts : out;
    }

    private static Optional<MobileCoreBlockEntity> core(ServerLevel level, long shipId) {
        return ConstructCache.coreFor(level, shipId);
    }

    /**
     * Takes {@code amount} of health from the block at {@code p} (shipyard) of construct {@code shipId}; at none it
     * breaks. Throws chips of the block off where it is drawn. Returns true when it broke.
     */
    public static boolean damage(ServerLevel level, long shipId, BlockPos p, float amount) {
        return damage(level, shipId, p, amount, true);
    }

    /** As above; {@code chips} false for wear, which throws nothing off. */
    public static boolean damage(ServerLevel level, long shipId, BlockPos p, float amount, boolean chips) {
        if (amount <= 0) {
            return false;
        }
        BlockState state = level.getBlockState(p);
        if (state.isAir()) {
            return false;
        }
        Optional<MobileCoreBlockEntity> found = core(level, shipId);
        if (found.isEmpty()) {
            return false;
        }
        MobileCoreBlockEntity core = found.get();
        boolean holds = level.getBlockEntity(p) instanceof MobileCoreBlockEntity; // only the core never breaks this way (MB-16b)
        long key = core.key(p);
        float max = maxAt(level, core, p);
        float lost = core.healthLost().get(key) + amount;
        if (chips) {
            Vec3 world = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(p)); // only for the chips (MB-22d)
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), world.x, world.y, world.z, 6, 0.3, 0.3, 0.3, 0.05);
        }
        if (lost >= max && !holds) {
            core.healthLost().remove(key);
            core.plated().remove(key);
            core.setChanged();
            CHANGED.add(shipId);
            Losses.note(level, shipId, p, state);
            Fuel.Charge fuel = Fuel.chargeAt(level, p); // a tank's, or a Pressure Sphere's through any block (MB-60i)
            boolean drop = level.random.nextDouble() < MobileConfig.damageDropChance();
            WholeBreak.note(level, p, drop); // a multiblock's filler: its whole drops by the same roll (B326)
            level.destroyBlock(p, drop);
            Fuel.burst(level, p, fuel);
            return true;
        }
        core.healthLost().put(key, holds ? Math.min(lost, max - 1) : lost);
        core.setChanged();
        CHANGED.add(shipId);
        BalloonBlock.health(level, p, fraction(level, core, p)); // holed: the envelope goes slack (MB-17c)
        RigidCellBlock.health(level, shipId, p, fraction(level, core, p)); // holed: a rigid cell pops, its frame stays (MB-40g)
        return false;
    }

    /** Gives {@code amount} of health back; returns what the block has left as a share of its full health. */
    public static double heal(ServerLevel level, MobileCoreBlockEntity core, BlockPos p, float amount) {
        long key = core.key(p);
        float lost = core.healthLost().get(key) - amount;
        if (lost <= 0) {
            core.healthLost().remove(key);
        } else {
            core.healthLost().put(key, lost);
        }
        core.setChanged();
        CHANGED.add(core.shipId());
        double left = fraction(level, core, p);
        BalloonBlock.health(level, p, left);
        RigidCellBlock.health(level, core.shipId(), p, left); // mended above half: it fills again (MB-40g)
        return left;
    }

    /** What a blast deals at {@code distance} from its centre, for a blast of {@code radius}: falls off to none at the edge. */
    public static float blast(double distance, double radius) {
        if (radius <= 0 || distance >= radius) {
            return 0;
        }
        return (float) (MobileConfig.damageBlastPerRadius() * radius * (1 - distance / radius));
    }
}
