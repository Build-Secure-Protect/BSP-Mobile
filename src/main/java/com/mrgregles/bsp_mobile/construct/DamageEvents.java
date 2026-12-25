package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.api.MobilePositions;
import com.mrgregles.bsp_mobile.compat.BspCore;
import com.mrgregles.bsp_mobile.compat.RegionGuard;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.level.ExplosionEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Weapons on constructs (MB-15f, D92). A blast's blocks aboard a construct are taken out of its one tick and settle
 * under a dust cloud ({@link Wreckage}); every block of a construct within the blast's reach loses health by its
 * distance from the centre; a projectile hitting a block aboard takes health from it. The engine still pushes the
 * construct from the blast. A block standing, where it is drawn, in a region whose rules spare it from that weapon is not
 * hurt (MB-25b, D178): Region Guard itself only sees the block's shipyard position, far from any region. A block that
 * BSP-Core's Fortify saves from a blast neither comes down nor loses health, by one roll a block a blast (MR-B1, D186).
 */
public final class DamageEvents {
    private DamageEvents() {}

    /** A blast's harm to a construct's blocks by distance, done at the end of the tick (MB-16e). */
    private record Hurt(ServerLevel level, long id, Vec3 centre, double radius, Blast blast, RegionGuard.BlastRule rule) {}

    private static final List<Hurt> HURTS = new ArrayList<>();
    /**
     * This tick's blasts: the constructs each has been counted for and the blocks it settles. The engine runs the same
     * explosion again for every ship near it, and every run is announced as a blast of its own (B39, D183). BSP-Core
     * rolls Fortify for the blocks on a run's list, and that roll is the block's only one (D186): {@code judged} are
     * the blocks aboard that were on a list, {@code saved} those of them a protection then took off it, and the first
     * verdict stands for the whole blast. {@code listed} is the run under way, before any protection has seen it.
     */
    private record Blast(Set<Long> counted, Set<BlockPos> settling, Set<BlockPos> judged, Set<BlockPos> saved, Set<BlockPos> listed) {
        Blast() {
            this(new HashSet<>(), new HashSet<>(), new HashSet<>(), new HashSet<>(), new HashSet<>());
        }

        /** The run's list has been through every protection: what each block seen for the first time came to. */
        void judge(List<BlockPos> left) {
            Set<BlockPos> still = new HashSet<>(left);
            for (BlockPos p : listed) {
                if (judged.add(p) && !still.contains(p)) {
                    saved.add(p);
                }
            }
            listed.clear();
        }
    }

    private static final Map<Explosion, Blast> BLASTS = new IdentityHashMap<>();
    /** This tick's blasts that have had their one cloud of smoke. */
    private static final Set<Explosion> CLOUDED = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    /** The most positions the blasts' harm looks at in one tick (MB-22d, audit D4); at least one blast is always settled. */
    public static final int HURT_BUDGET = 100_000;

    /**
     * End of the tick: the blasts' harm by distance, oldest first, until {@link #HURT_BUDGET} positions are spent; the
     * rest wait for the next tick, so a volley of TNT on a big construct is spread out rather than done at once. The
     * harm itself is the same, only later.
     */
    public static void settleHurts() {
        BLASTS.clear(); // an explosion's runs all come within its own call
        CLOUDED.clear();
        if (HURTS.isEmpty()) {
            return;
        }
        List<Hurt> now = new ArrayList<>(HURTS);
        HURTS.clear();
        int done = settledNow(now.stream().mapToDouble(Hurt::radius).toArray());
        for (Hurt h : now.subList(0, done)) {
            hurtAround(h.level(), h.id(), h.centre(), h.radius(), h.blast(), h.rule());
        }
        HURTS.addAll(0, now.subList(done, now.size())); // still oldest first, before any added meanwhile
    }

    /** How many of the waiting blasts (by their radii, oldest first) are settled this tick: within the budget, at least one. */
    public static int settledNow(double[] radii) {
        long spent = 0;
        int done = 0;
        for (double r : radii) {
            long cost = cost(r);
            if (done > 0 && spent + cost > HURT_BUDGET) {
                break;
            }
            spent += cost;
            done++;
        }
        return done;
    }

    /** The positions a blast of {@code radius} looks at, at most. */
    static long cost(double radius) {
        long side = 2L * (long) Math.ceil(radius) + 1;
        return side * side * side;
    }

    /** Blasts whose harm is still to come. */
    public static int hurtsPending() {
        return HURTS.size();
    }

    /** The server stopped: nothing waits for the next world (MB-22d). */
    public static void clearHurts() {
        HURTS.clear();
        BLASTS.clear();
        CLOUDED.clear();
    }

    /** Before any protection: which blocks aboard this run of the blast would break. */
    public static void onDetonateFirst(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.getExplosion().interactsWithBlocks()) {
            return;
        }
        Set<BlockPos> listed = null;
        for (BlockPos p : event.getAffectedBlocks()) {
            if (ValkyrienSkiesBridge.isInShipyard(level, p)) {
                if (listed == null) {
                    listed = BLASTS.computeIfAbsent(event.getExplosion(), e -> new Blast()).listed();
                }
                listed.add(p.immutable());
            }
        }
    }

    /** After every protection: the blocks aboard that are left settle, and the harm by distance is put down. */
    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.getExplosion().interactsWithBlocks()) {
            return; // a blast that breaks no blocks (mobGriefing off, a wind charge) leaves the hull alone (MB-16b)
        }
        Vec3 centre = event.getExplosion().getPosition();
        RegionGuard.BlastRule rule = RegionGuard.blastRule(event.getExplosion());
        Blast blast = BLASTS.computeIfAbsent(event.getExplosion(), e -> new Blast());
        boolean first = CLOUDED.add(event.getExplosion());
        blast.judge(event.getAffectedBlocks());
        // the blast's reach: as far as it breaks blocks in the world, at least 3
        double radius = 3;
        Map<Long, List<BlockPos>> aboard = new HashMap<>();
        // whether each ship reached is a construct, its core looked for when nothing has gathered it yet: one without a helm (B38)
        Map<Long, Boolean> ours = new HashMap<>();
        for (Iterator<BlockPos> it = event.getAffectedBlocks().iterator(); it.hasNext(); ) {
            BlockPos p = it.next();
            if (level.getBlockState(p).getBlock() instanceof MobileCoreBlock && level.getBlockEntity(p) instanceof MobileCoreBlockEntity locked && locked.locked()) {
                it.remove(); // a locked core is never broken by a blast, aboard or not (D161); only a steal takes it
                continue;
            }
            if (ValkyrienSkiesBridge.isInShipyard(level, p)) {
                var c = ValkyrienSkiesBridge.constructAt(level, p);
                if (c.isPresent() && ours.computeIfAbsent(c.get().id(), id -> ConstructCache.coreFor(level, id).isPresent())) {
                    it.remove();
                    if (blast.saved().contains(p)) {
                        continue; // Fortify saved it in an earlier run of this blast
                    }
                    if (!(level.getBlockEntity(p) instanceof MobileCoreBlockEntity) && !spares(rule, level, p)) {
                        // the core is hurt by distance below, never broken by a blast; a helm comes down like any block
                        aboard.computeIfAbsent(c.get().id(), k -> new ArrayList<>()).add(p.immutable());
                    }
                }
            } else {
                radius = Math.max(radius, Vec3.atCenterOf(p).distanceTo(centre) + 1);
            }
        }
        radius = Math.min(Math.max(radius, radiusOf(event.getExplosion())), 16);
        Set<BlockPos> settling = new HashSet<>();
        aboard.values().forEach(settling::addAll);
        settling.removeAll(blast.settling()); // each block comes down once
        blast.settling().addAll(settling); // the harm, done at the end of the tick, leaves out every run's
        Wreckage.queue(level, settling);
        // every block of a construct within reach loses health by its distance
        for (long id : ValkyrienSkiesBridge.constructsNear(level, centre, radius)) {
            if (blast.counted().contains(id) || ConstructCache.coreFor(level, id).isEmpty()) {
                continue;
            }
            Vec3 local = ValkyrienSkiesBridge.toShip(level.getServer(), id, centre).orElse(null);
            if (local == null) {
                continue;
            }
            blast.counted().add(id);
            HURTS.add(new Hurt(level, id, local, radius, blast, rule));
        }
        if (!first) {
            return; // one cloud a blast
        }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, centre.x, centre.y, centre.z, 12, radius / 3, radius / 3, radius / 3, 0.01);
    }

    /** The blast's own radius (the game's private field, by its SRG name), or 0 when it cannot be read. */
    static float radiusOf(net.minecraft.world.level.Explosion explosion) {
        try {
            Float r = net.minecraftforge.fml.util.ObfuscationReflectionHelper.getPrivateValue(net.minecraft.world.level.Explosion.class, explosion, "f_46017_");
            return r == null ? 0 : r;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /**
     * Health off every block of the construct within {@code radius} of {@code centre} (shipyard), by distance, but those
     * already settling and those Fortify saves; only within the construct's own box, and without chips (the blast's
     * smoke stands for them: MB-16d).
     */
    private static void hurtAround(ServerLevel level, long id, Vec3 centre, double radius, Blast blast, RegionGuard.BlastRule rule) {
        var c = ValkyrienSkiesBridge.construct(level.getServer(), id).orElse(null);
        if (c == null || c.shipyardMin() == null || c.shipyardMax() == null) {
            return;
        }
        int r = (int) Math.ceil(radius);
        BlockPos mid = BlockPos.containing(centre);
        BlockPos lo = new BlockPos(Math.max(mid.getX() - r, c.shipyardMin().getX()), Math.max(mid.getY() - r, c.shipyardMin().getY()), Math.max(mid.getZ() - r, c.shipyardMin().getZ()));
        BlockPos hi = new BlockPos(Math.min(mid.getX() + r, c.shipyardMax().getX() - 1), Math.min(mid.getY() + r, c.shipyardMax().getY() - 1), Math.min(mid.getZ() + r, c.shipyardMax().getZ() - 1));
        if (lo.getX() > hi.getX() || lo.getY() > hi.getY() || lo.getZ() > hi.getZ()) {
            return;
        }
        for (BlockPos p : BlockPos.betweenClosed(lo, hi)) {
            double d = Vec3.atCenterOf(p).distanceTo(centre);
            if (d >= radius || blast.settling().contains(p) || level.getBlockState(p).isAir() || spares(rule, level, p) || fortified(blast, level, p)) {
                continue;
            }
            Health.damage(level, id, p.immutable(), Health.blast(d, radius), false);
        }
    }

    /** True when Fortify keeps this blast off a block aboard: as its list was judged, else by a roll of its own (D186). */
    private static boolean fortified(Blast blast, ServerLevel level, BlockPos aboard) {
        if (blast.judged().contains(aboard)) {
            return blast.saved().contains(aboard);
        }
        double chance = BspCore.blastProtection(level, aboard);
        return chance > 0 && level.random.nextDouble() < chance;
    }

    /** True when the region a block aboard is drawn in keeps this blast off it. */
    private static boolean spares(RegionGuard.BlastRule rule, ServerLevel level, BlockPos aboard) {
        return rule != RegionGuard.ANYWHERE && !rule.allows(level, MobilePositions.toWorld(level, aboard));
    }

    /**
     * What a projectile deals to a block aboard (MB-16b): arrows and tridents by their own damage and speed, as against
     * a mob, fireballs the config's figure; snowballs, eggs, pearls and potions nothing.
     */
    public static float projectileDamage(net.minecraft.world.entity.projectile.Projectile p) {
        if (p instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
            return (float) Math.max(1, arrow.getBaseDamage() * arrow.getDeltaMovement().length() * MobileConfig.damageProjectile() / 6.0);
        }
        if (p instanceof net.minecraft.world.entity.projectile.AbstractHurtingProjectile) {
            return (float) MobileConfig.damageProjectile() * 2;
        }
        return 0;
    }

    public static void onProjectile(ProjectileImpactEvent event) {
        HitResult hit = event.getRayTraceResult();
        if (!(event.getEntity().level() instanceof ServerLevel level) || !(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos p = block.getBlockPos();
        float dealt = projectileDamage(event.getProjectile());
        if (dealt <= 0 || !ValkyrienSkiesBridge.isInShipyard(level, p)) {
            return;
        }
        if (event.getImpactResult() == ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE
                || !RegionGuard.allowsProjectile(level, MobilePositions.toWorld(level, p), event.getProjectile())) {
            return; // another mod called the hit harmless, or the region spares the block (MB-25b)
        }
        ValkyrienSkiesBridge.constructAt(level, p).ifPresent(c -> Health.damage(level, c.id(), p, dealt));
    }
}
