package com.mrgregles.bsp_mobile.construct;

/** What a core's construct is doing: nothing yet, parked (the physics hold it), live and standing, or under way. */
public enum ConstructState {
    NOT_ASSEMBLED, PARKED, LIVE, MOVING;

    public static ConstructState of(boolean assembled, boolean parked, double speed, double movingSpeed) {
        return !assembled ? NOT_ASSEMBLED : speed > movingSpeed ? MOVING : parked ? PARKED : LIVE;
    }
}
