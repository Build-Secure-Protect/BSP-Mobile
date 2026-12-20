package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.registry.ModBlocks;

/**
 * The Coaxial Lift Rotor (MB-30g, D231 to D237; DS33's Coaxial variant; a stand-in look until the hand-over: D142): the
 * Lift Rotor's 2×2 base with a taller mast and two heads turning opposite ways. It lifts {@code parts.liftRotorCoaxialThrust}
 * at full thrust, which takes an engine of {@link #NEEDS} tiles touching the base (the largest an engine grows), less in
 * proportion; each tile burns the plain rate, so its lift per fuel is the Lift Rotor's. Its mast and both discs, two and
 * three above the base, must be clear (DR9, D233). The counter-turning heads cancel no spin today (D232). T3.
 */
public class CoaxialLiftRotorBlock extends LiftRotorBlock {
    public static final int NEEDS = 6;

    @Override
    public double lift() {
        return 1000 * MobileConfig.partsLiftRotorCoaxialThrust();
    }

    @Override
    public int needs() {
        return NEEDS;
    }

    @Override
    public int heads() {
        return 2;
    }

    @Override
    public LiftRotorPartBlock part() {
        return ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL_PART.get();
    }
}
