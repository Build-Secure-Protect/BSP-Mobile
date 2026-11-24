package com.mrgregles.bsp_mobile.construct;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * The rules the particles follow (MB-21b, DR6, the design's section 1), in common code so the tests read them: how many
 * a second each effect spawns by throttle and band, what the player's particle setting leaves of it, how far it carries
 * (64 blocks running, 128 damage), and the budget of live particles per construct and in all, which drops exhaust before
 * damage smoke and far parts before near ones (the client spawns damage first, nearest first, until the budget is full).
 */
public final class EffectRules {
    /** Running effects stop beyond this (blocks), with the block-entity renderers. */
    public static final double RUNNING_REACH = 64;
    /** Damage smoke and fire carry this far: a burning ship is seen from afar. */
    public static final double DAMAGE_REACH = 128;
    /** The live particles a construct and all constructs may have (the client config's defaults). */
    public static final int PER_CONSTRUCT = 400, IN_ALL = 1500;
    /** The longest a particle is counted (ticks): no effect lives longer, a drip included. */
    public static final int LONGEST = 200;

    /** The damage effects: information, spawned before exhaust and carried to {@link #DAMAGE_REACH}. */
    private static final Set<String> DAMAGE = Set.of("spark", "damage_smoke", "fire_flicker", "debris", "ember", "fabric_shred");

    /** The player's particle setting, as the game's three. */
    public enum Setting { ALL, DECREASED, MINIMAL }

    private EffectRules() {}

    public static boolean damage(String particle) {
        return DAMAGE.contains(particle);
    }

    /** How far a particle carries from the camera. */
    public static double reach(String particle) {
        return damage(particle) ? DAMAGE_REACH : RUNNING_REACH;
    }

    /**
     * What the setting leaves of a particle's count: all of it; decreased half and no heat shimmer; minimal only the
     * damage smoke and debris, a quarter of them.
     */
    public static double share(Setting setting, String particle) {
        return switch (setting) {
            case ALL -> 1;
            case DECREASED -> particle.equals("heat_shimmer") ? 0 : 0.5;
            case MINIMAL -> particle.equals("damage_smoke") || particle.equals("debris") ? 0.25 : 0;
        };
    }

    /** A rate from its idle value to its full value along the throttle's size (0 to 1). */
    public static double byThrottle(double idle, double full, double throttle) {
        double t = Math.max(0, Math.min(1, Math.abs(throttle)));
        return idle + (full - idle) * t;
    }

    /** How many to spawn this tick for a rate a second: the whole part, and one more by chance for the rest ({@code roll} 0 to 1). */
    public static int count(double perSecond, double share, double roll) {
        double n = Math.max(0, perSecond * share) / 20.0;
        int whole = (int) Math.floor(n);
        return whole + (roll < n - whole ? 1 : 0);
    }

    /** One damaged block's effects a second at a band (section 2.2): grey smoke at 2, black at 3 with fire, debris and embers. */
    public record Band(double smoke, boolean black, double fire, double debris, double embers, double sparkBursts) {}

    public static Band band(int band) {
        return switch (band) {
            case 1 -> new Band(0, false, 0, 0, 0, 1 / 4.0);
            case 2 -> new Band(6, false, 0, 0, 0, 1 / 4.0);
            case 3 -> new Band(9, true, 14, 2.5, 3, 1 / 4.0);
            default -> new Band(0, false, 0, 0, 0, 0);
        };
    }

    /**
     * The live particles by construct, counted by when each dies (so particles the game drops early are forgotten on
     * time, never counted for ever). {@link #tick} once a tick; {@link #take} before each spawn.
     */
    public static final class Budget {
        private int perConstruct, inAll;
        private final Map<Long, int[]> rings = new HashMap<>();
        private final Map<Long, Integer> live = new HashMap<>();
        private int total;
        private long now;

        public Budget(int perConstruct, int inAll) {
            this.perConstruct = perConstruct;
            this.inAll = inAll;
        }

        /** The clock moves on: the particles that die now are no longer counted. */
        public void tick(long tick) {
            if (tick < now || tick - now > LONGEST) {
                clear(); // a jump (a new world, a long pause): everything counted has died
                now = tick;
                return;
            }
            while (now < tick) {
                now++;
                int slot = (int) (now % (LONGEST + 1));
                for (Map.Entry<Long, int[]> e : rings.entrySet()) {
                    int dying = e.getValue()[slot];
                    if (dying > 0) {
                        e.getValue()[slot] = 0;
                        live.merge(e.getKey(), -dying, Integer::sum);
                        total -= dying;
                    }
                }
            }
            live.entrySet().removeIf(e -> {
                if (e.getValue() <= 0) {
                    rings.remove(e.getKey());
                    return true;
                }
                return false;
            });
        }

        /** True when the construct may have one more particle living {@code life} ticks; counts it when it may. */
        public boolean take(long owner, int life) {
            if (total >= inAll || live.getOrDefault(owner, 0) >= perConstruct) {
                return false;
            }
            int l = Math.max(1, Math.min(LONGEST, life));
            rings.computeIfAbsent(owner, k -> new int[LONGEST + 1])[(int) ((now + l) % (LONGEST + 1))]++;
            live.merge(owner, 1, Integer::sum);
            total++;
            return true;
        }

        /** New limits (the client config may change while playing). */
        public void limits(int perConstruct, int inAll) {
            this.perConstruct = perConstruct;
            this.inAll = inAll;
        }

        public int live(long owner) {
            return live.getOrDefault(owner, 0);
        }

        public int total() {
            return total;
        }

        public void clear() {
            rings.clear();
            live.clear();
            total = 0;
        }
    }
}
