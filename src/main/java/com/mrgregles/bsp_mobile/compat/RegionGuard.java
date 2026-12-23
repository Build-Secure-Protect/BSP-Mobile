package com.mrgregles.bsp_mobile.compat;

import com.mrgregles.bsp_mobile.BSPMobile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.level.Explosion;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * The one class that talks to BSP Region Guard, through its {@code api} package only, and only when it is loaded
 * (D48, D51): it registers the state flag {@code mobile-constructs} (allow by default) and asks whether a position
 * allows constructs, and whether its rules let a projectile or a blast hurt a block there (MB-25b, D178). Without Region
 * Guard every position allows all of it.
 */
public final class RegionGuard {
    public static final String MOD_ID = "bsp_region_guard";
    public static final String FLAG = "mobile-constructs";

    private RegionGuard() {}

    public static boolean isPresent() {
        return ModList.get().isLoaded(MOD_ID);
    }

    /** Registers the flag (common setup, before any server starts). */
    public static void registerFlag() {
        if (!isPresent()) {
            return;
        }
        try {
            Impl.register();
            BSPMobile.LOGGER.info("BSP-Mobile: Region Guard flag {} registered", FLAG);
        } catch (LinkageError | RuntimeException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: Region Guard refused the flag {}; regions will not close constructs out", FLAG, e);
        }
    }

    /** True when constructs may be assembled or driven at {@code pos}; {@code player} may be null (the construct itself). */
    public static boolean allowsConstructs(ServerLevel level, BlockPos pos, @Nullable Player player) {
        if (!isPresent()) {
            return true;
        }
        try {
            return Impl.allows(level, pos, player);
        } catch (LinkageError | RuntimeException e) {
            return true;
        }
    }

    /**
     * True when a projectile may hurt a block at {@code pos} (a world position). A player's needs the right to break blocks
     * there ({@code block-break}, which lets the region's owners and members through); so does an arrow nobody or a mob
     * shot, which in a protected region is nobody's right. A fireball also needs {@code ghast-fireball}, and without a
     * player behind it only that, as Region Guard judges fireballs itself.
     */
    public static boolean allowsProjectile(ServerLevel level, BlockPos pos, Projectile projectile) {
        if (!isPresent()) {
            return true;
        }
        try {
            return Impl.allowsProjectile(level, pos, projectile);
        } catch (LinkageError | RuntimeException e) {
            return true;
        }
    }

    /** Whether a blast may hurt a block at a world position; {@link #ANYWHERE} asks nothing. */
    @FunctionalInterface
    public interface BlastRule {
        boolean allows(ServerLevel level, BlockPos pos);
    }

    public static final BlastRule ANYWHERE = (level, pos) -> true;

    /** The rule for this blast, by the flag Region Guard judges it with: what set it off decides, not who. */
    public static BlastRule blastRule(Explosion explosion) {
        if (!isPresent()) {
            return ANYWHERE;
        }
        try {
            return Impl.blastRule(explosion);
        } catch (LinkageError | RuntimeException e) {
            return ANYWHERE;
        }
    }

    /** Holds every Region Guard type, so nothing of it loads when Region Guard is absent. */
    private static final class Impl {
        @Nullable
        private static com.mrgregles.bsp_region_guard.flag.StateFlag flag;

        static void register() {
            flag = com.mrgregles.bsp_region_guard.api.RegionGuardApi.get().regions().registerFlag(
                    new com.mrgregles.bsp_region_guard.flag.StateFlag(FLAG, com.mrgregles.bsp_region_guard.flag.State.ALLOW, false, null));
        }

        static boolean allows(ServerLevel level, BlockPos pos, @Nullable Player player) {
            if (flag == null) {
                return true;
            }
            return com.mrgregles.bsp_region_guard.api.RegionGuardApi.get().regions().allows(level, pos, flag, player);
        }

        static boolean allowsProjectile(ServerLevel level, BlockPos pos, Projectile projectile) {
            var regions = com.mrgregles.bsp_region_guard.api.RegionGuardApi.get().regions();
            Player shooter = projectile.getOwner() instanceof Player p ? p : null;
            if (projectile instanceof AbstractHurtingProjectile) {
                if (!regions.allows(level, pos, com.mrgregles.bsp_region_guard.flag.Flags.GHAST_FIREBALL, null)) {
                    return false;
                }
                if (shooter == null) {
                    return true;
                }
            }
            return regions.allows(level, pos, com.mrgregles.bsp_region_guard.flag.Flags.BLOCK_BREAK, shooter);
        }

        static BlastRule blastRule(Explosion explosion) {
            com.mrgregles.bsp_region_guard.flag.StateFlag f = blastFlag(explosion.getExploder());
            return (level, pos) -> {
                try {
                    return com.mrgregles.bsp_region_guard.api.RegionGuardApi.get().regions().allows(level, pos, f, null);
                } catch (LinkageError | RuntimeException e) {
                    return true;
                }
            };
        }

        /** As Region Guard's own {@code WorldProtection.explosionFlag} (0.11.2), which is not public: keep the two alike. */
        private static com.mrgregles.bsp_region_guard.flag.StateFlag blastFlag(@Nullable Entity source) {
            if (source instanceof Creeper) {
                return com.mrgregles.bsp_region_guard.flag.Flags.CREEPER_EXPLOSION;
            }
            if (source instanceof PrimedTnt || source instanceof MinecartTNT) {
                return com.mrgregles.bsp_region_guard.flag.Flags.TNT;
            }
            if (source instanceof WitherBoss) {
                return com.mrgregles.bsp_region_guard.flag.Flags.WITHER_DAMAGE;
            }
            if (source instanceof AbstractHurtingProjectile) { // wither skulls among them
                return com.mrgregles.bsp_region_guard.flag.Flags.GHAST_FIREBALL;
            }
            return com.mrgregles.bsp_region_guard.flag.Flags.OTHER_EXPLOSION;
        }
    }
}
