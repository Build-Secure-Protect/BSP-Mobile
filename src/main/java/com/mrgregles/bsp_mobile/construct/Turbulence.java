package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraftforge.event.TickEvent;

/**
 * Rough air (MB-15e, D94): when the server's ticks run long, the air turns rough for fast constructs, so the ones that
 * cost the most (loading the most chunks) slow down before the server falls behind. The level (0 calm to 1 roughest)
 * follows the server's average tick time over about ten seconds: calm below {@code drive.turbulenceStart}
 * milliseconds, roughest {@code drive.turbulenceSpan} beyond it. Players see weather, never a server warning.
 * Server thread writes, the physics thread reads.
 */
public final class Turbulence {
    private static volatile double level;
    private static volatile double phase;

    private Turbulence() {}

    /** Calm 0 to roughest 1. */
    public static double level() {
        double forced = MobileConfig.driveTurbulenceTest();
        return forced >= 0 ? forced : level;
    }

    /** The gusts' clock, seconds. */
    public static double phase() {
        return phase;
    }

    /** The roughness a tick time of {@code mspt} milliseconds asks for. */
    public static double target(double mspt, double start, double span) {
        return span <= 0 ? (mspt > start ? 1 : 0) : Math.max(0, Math.min(1, (mspt - start) / span));
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        double want = target(event.getServer().getAverageTickTime(), MobileConfig.driveTurbulenceStart(), MobileConfig.driveTurbulenceSpan());
        level += (want - level) / 200.0; // about ten seconds to follow
        phase = event.getServer().getTickCount() / 20.0;
    }
}
