package com.mrgregles.bsp_mobile.construct;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * How often one player may ask for something costly (MB-22b, audit B1 and B5): at most {@code burst} asks in any
 * {@code window} game ticks. Keyed by the player, forgotten a minute after their last ask, and cleared when the server
 * stops ({@link #clearAll}). Each ask is counted against the level's game time; a clock that went back starts afresh.
 */
public final class RateLimit {
    private static final java.util.List<RateLimit> ALL = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** A core action that changes something (it gathers the construct again to answer): one every 4 ticks. */
    public static final RateLimit CORE_ACTION = new RateLimit(4, 1);
    /** A core screen opened or refreshed (a full gather): one every 10 ticks. */
    public static final RateLimit CORE_VIEW = new RateLimit(10, 1);
    /** The Damage Control console, opened or asked: one every 30 ticks (MB-16b). */
    public static final RateLimit CONSOLE = new RateLimit(30, 1);
    /** The throttle screen: up to 6 asks a tick (a drag of the bar sends one a frame). */
    public static final RateLimit THROTTLE = new RateLimit(1, 6);
    /** The Engineer's Wrench pop-up: one action every 2 ticks (B14). */
    public static final RateLimit WRENCH = new RateLimit(2, 1);
    /** The Fuel Tank's screen: one ask every 5 ticks (it asks every 10; B14). */
    public static final RateLimit TANK = new RateLimit(5, 1);

    private final int window, burst;
    private final Map<UUID, long[]> seen = new ConcurrentHashMap<>();

    public RateLimit(int window, int burst) {
        this.window = window;
        this.burst = burst;
        ALL.add(this);
    }

    /** True when the player may ask now (and the ask is counted); false when they asked too often. */
    public boolean allow(ServerPlayer player, long now) {
        return allow(player.getUUID(), now);
    }

    public boolean allow(UUID who, long now) {
        if (seen.size() > 256) {
            seen.values().removeIf(w -> now - w[0] > 1200 || w[0] > now);
        }
        long[] w = seen.computeIfAbsent(who, k -> new long[]{Long.MIN_VALUE, 0});
        if (w[0] == Long.MIN_VALUE || now - w[0] >= window || now < w[0]) {
            w[0] = now; // a new window starts at this ask
            w[1] = 1;
            return true;
        }
        if (w[1] < burst) {
            w[1]++;
            return true;
        }
        return false;
    }

    /** Forgets one player (for tests). */
    public void forget(UUID who) {
        seen.remove(who);
    }

    /** Forgets everyone, in every limit (the server stopped). */
    public static void clearAll() {
        for (RateLimit r : ALL) {
            r.seen.clear();
        }
    }
}
