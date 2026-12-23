package com.mrgregles.bsp_mobile.construct;

import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * The rules the parts' sounds follow (MB-21a, DR7, the design's section 3), in common code so the tests read them: which
 * family a part's block sounds as, its loop's id and how far it is heard, the loop's pitch from the throttle (0.6 idle
 * to 1.4 full), and the four loudest loops a construct may play at once.
 */
public final class SoundRules {
    public static final int LOOPS_PER_CONSTRUCT = 4;
    public static final float IDLE_PITCH = 0.6f, FULL_PITCH = 1.4f;

    private SoundRules() {}

    /** The family a part's block sounds as, or null for a block with no sound of its own. */
    @Nullable
    public static String family(BlockState s) {
        var b = s.getBlock();
        if (b instanceof EngineBlock) {
            return "engine";
        }
        if (b instanceof JetBlock || b instanceof BuiltJetBlock) {
            return "jet";
        }
        if (b instanceof LiftFanBlock) {
            return "liftfan";
        }
        if (b instanceof LiftRotorBlock) {
            return "rotor";
        }
        if (b instanceof MarinePropellerBlock) {
            return "screw";
        }
        if (b instanceof AirPropellerBlock) {
            return "prop";
        }
        if (b instanceof PaddlewheelBlock) {
            return "paddle";
        }
        if (b instanceof GyroBlock) {
            return "gyro";
        }
        if (b instanceof FireboxBlock || b instanceof CombustorBlock) {
            return "combustor"; // the machines (MB-60j): the Firebox has the Combustor's sounds, crackling instead
        }
        return null;
    }

    /** A family's loop id. */
    public static String loop(String family) {
        return family.equals("engine") ? "engine.steam_loop" : family + ".loop";
    }

    /** How far a family's loop is heard, blocks (section 3.1; the screw's in air). */
    public static int range(String family) {
        return switch (family) {
            case "jet", "rotor" -> 64;
            case "liftfan" -> 48;
            case "prop" -> 40;
            case "engine", "fire" -> 32;
            case "paddle", "screw", "combustor" -> 24;
            case "gyro" -> 12;
            default -> 32;
        };
    }

    /** As {@link #range(String)}, the screw heard farther by a listener under water (40 blocks, MB-21b). */
    public static int range(String family, boolean underWater) {
        return underWater && family.equals("screw") ? 40 : range(family);
    }

    /** How much louder a loop plays for its family's members on one construct: two play as one, slightly louder (at most half again). */
    public static float together(int members) {
        return members <= 1 ? 1f : (float) Math.min(1.5, 1 + 0.15 * Math.log(members) / Math.log(2));
    }

    /** A damaged block's sound now and then at its band (MB-21b): a rattle at 1, a strain at 2, none else (band 3 burns: {@code fire.loop}). */
    @Nullable
    public static String damageShot(int band) {
        return band == 1 ? "damage.rattle" : band == 2 ? "damage.strain" : null;
    }

    /** The sound of a block lost to damage: a part breaks, a balloon pops, a tank bursts; a plain block makes its own. */
    @Nullable
    public static String lossSound(Losses.Kind kind) {
        return switch (kind) {
            case PART -> "damage.break";
            case BALLOON -> "balloon.pop";
            case TANK -> "tank.burst";
            case BLOCK -> null;
        };
    }

    /** The loop's pitch for a throttle (its size; 0 idle to 1 full). */
    public static float pitch(double throttle) {
        return IDLE_PITCH + (FULL_PITCH - IDLE_PITCH) * (float) Math.max(0, Math.min(1, Math.abs(throttle)));
    }

    /**
     * The volume a loop starts at (MB-22e, audit C8): the game fixes a sound's reach when it starts, at its volume (at
     * least 1) times 16 blocks, so a family heard to 64 blocks must start at 4. Its volume after that is
     * {@link #loopVolume} (the game holds every volume to 0..1 once playing).
     */
    public static float startVolume(String family, boolean underWater) {
        return Math.max(1f, range(family, underWater) / 16f);
    }

    /** A loop's volume while playing, 0 to 1: idling half of running, a little louder for more members. */
    public static float loopVolume(boolean running, int members) {
        return Math.min(1f, (running ? 0.85f : 0.45f) * together(members));
    }

    /** How loud a loop is at the listener: 1 beside it, 0 at its range or beyond. */
    public static double loudness(String family, double distance) {
        return Math.max(0, 1 - distance / range(family));
    }

    /** A loop that wants to play: its family, how loud it is at the listener. */
    public record Want(String family, double loudness) {}

    /** The loops a construct plays: the loudest {@link #LOOPS_PER_CONSTRUCT}, the silent ones never. */
    public static List<Want> loudest(List<Want> wants) {
        return wants.stream().filter(w -> w.loudness() > 0).sorted(Comparator.comparingDouble(Want::loudness).reversed()).limit(LOOPS_PER_CONSTRUCT).toList();
    }
}
