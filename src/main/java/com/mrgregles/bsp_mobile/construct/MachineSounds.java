package com.mrgregles.bsp_mobile.construct;

/**
 * The machines' sounds (MB-60j, D341, D440 to D442): a Firebox's and a Combustor's controller each join the state sync
 * ({@link PartStates}) as a part of the {@code combustor} family, so the client plays the family's loop, its start, stop
 * and sputter as it plays every part's ({@code client/PartSounds}: range 24, quieter idling, the four loudest a
 * construct). The Firebox has the Combustor's sounds (the design's table: "Combustor, Firebox (crackling instead)").
 * <ul>
 *   <li>{@link PartStates#RUNNING}: it burnt within the last {@link #WARM} ticks (so a fire that holds now and then for
 *   a full bus does not stop and start each second); its throttle is how hard it burns.</li>
 *   <li>{@link PartStates#IDLE}: banked, with fuel and nothing to burn it into (a full bus): the loop, quieter.</li>
 *   <li>{@link PartStates#STARVING}: out of fuel and burnt within the last {@link #DYING} ticks: it sputters as it dies.</li>
 *   <li>{@link PartStates#OFF}: cold.</li>
 * </ul>
 * Heard on a parked construct too (D440): its machines go on feeding the bus while it stands.
 */
public final class MachineSounds {
    public static final int WARM = 60, DYING = 160;
    /** "Never burnt", for the ticks since. */
    public static final long NEVER = Long.MAX_VALUE / 4;

    private MachineSounds() {}

    /** A machine's state from the ticks since it last burnt and whether it is banked (fuel, no room). */
    public static byte state(long sinceBurnt, boolean banked) {
        if (sinceBurnt <= WARM) {
            return PartStates.RUNNING;
        }
        if (banked) {
            return PartStates.IDLE;
        }
        return sinceBurnt <= DYING ? PartStates.STARVING : PartStates.OFF;
    }

    /** Ticks since {@code lastBurnt} (game time), {@link #NEVER} when it never burnt. */
    public static long since(long now, long lastBurnt) {
        return lastBurnt < 0 || now < lastBurnt ? NEVER : now - lastBurnt;
    }
}
