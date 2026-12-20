package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The dust cloud (MB-15f, the lag survey's L6): blocks a blast takes off a construct are not all broken in its one
 * tick but settle a few a tick under a cloud of dust and smoke, so the engine and the server take the loss spread out
 * and the players see the wreck come apart. Most of the wreckage drops nothing. Server thread.
 */
public final class Wreckage {
    private record Pending(ServerLevel level, ArrayDeque<BlockPos> blocks) {}

    private static final List<Pending> PENDING = new ArrayList<>();

    private Wreckage() {}

    /** Queues blocks of a level (shipyard or world) to break under dust. */
    public static void queue(ServerLevel level, Collection<BlockPos> blocks) {
        if (!blocks.isEmpty()) {
            PENDING.add(new Pending(level, new ArrayDeque<>(blocks)));
        }
    }

    public static void clear() {
        PENDING.clear();
    }

    public static int pending() {
        return PENDING.stream().mapToInt(p -> p.blocks().size()).sum();
    }

    /**
     * Breaks up to {@code damage.settlePerTick} blocks of each queue this tick. Works on a copy of the queues, so a
     * blast set off meanwhile (a tank's burst, MB-16a) only adds to the next tick's work.
     */
    public static void settle() {
        int per = MobileConfig.damageSettlePerTick();
        List<Pending> now = new ArrayList<>(PENDING);
        PENDING.clear();
        List<Pending> left = new ArrayList<>();
        for (Pending p : now) {
            for (int i = 0; i < per && !p.blocks().isEmpty(); i++) {
                BlockPos at = p.blocks().poll();
                if (p.level().getBlockState(at).isAir()) {
                    continue;
                }
                if (p.level().getBlockEntity(at) instanceof MobileCoreBlockEntity) {
                    continue; // the core is hurt by a blast, never broken in its wreckage (MB-16a)
                }
                Vec3 world = ValkyrienSkiesBridge.toWorld(p.level(), Vec3.atCenterOf(at));
                p.level().sendParticles(ParticleTypes.LARGE_SMOKE, world.x, world.y, world.z, 4, 0.5, 0.5, 0.5, 0.02);
                p.level().sendParticles(ParticleTypes.POOF, world.x, world.y, world.z, 3, 0.4, 0.4, 0.4, 0.02);
                Losses.note(p.level(), at, p.level().getBlockState(at));
                Fuel.Charge fuel = Fuel.chargeAt(p.level(), at); // a tank's, or a Pressure Sphere's through any block (MB-60i)
                boolean drop = p.level().random.nextDouble() < MobileConfig.damageDropChance();
                com.mrgregles.bsp_mobile.construct.WholeBreak.note(p.level(), at, drop); // a multiblock's filler: its whole drops by the same roll (B326)
                p.level().destroyBlock(at, drop);
                Fuel.burst(p.level(), at, fuel);
            }
            if (!p.blocks().isEmpty()) {
                left.add(p);
            }
        }
        PENDING.addAll(0, left);
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        DamageEvents.settleHurts();
        if (!PENDING.isEmpty()) {
            settle();
        }
        Fuel.fireBursts();
    }
}
