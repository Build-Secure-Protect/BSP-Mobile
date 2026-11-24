package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Turbulence;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-15e: rough air. The roughness follows the server's tick time (calm below the start, roughest a span beyond); in
 * rough air a construct past the rough speed is held back on the excess, the faster the harder, and buffeted across;
 * slower constructs feel nothing.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class TurbulenceGameTests {
    private static final Drive.Tuning BARE = new Drive.Tuning(30, 0, 0, 0, 1000, 6, 0.6, 0, 0);

    private static Drive.Command air(double rough) {
        return new Drive.Command(List.of(), 10, 0, 0, 0, false, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE, Drive.NO_CHANNELS, 0, Double.NaN,
                Drive.NO_WATER, false, rough, 0, 20);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void rough_air_holds_back_the_fast_and_spares_the_slow(GameTestHelper h) {
        if (Turbulence.target(30, 40, 20) != 0 || Turbulence.target(50, 40, 20) != 0.5 || Turbulence.target(90, 40, 20) != 1) {
            h.fail("calm below 40 ms, half at 50, roughest from 60");
            return;
        }
        Drive.Body fast = Drive.Body.still(10_000, 5_000).moving(0, 0, -40);
        double calm = Drive.forces(fast, air(0)).fz();
        double rough = Drive.forces(fast, air(1)).fz();
        // 20 over the rough speed at full roughness: half the mass times the excess, against the motion (south)
        if (calm != 0 || Math.abs(rough - 10_000 * 0.5 * 20) > 1e-6) {
            h.fail("the excess speed is held back: " + calm + " -> " + rough);
            return;
        }
        double faster = Drive.forces(Drive.Body.still(10_000, 5_000).moving(0, 0, -50), air(1)).fz();
        if (faster <= rough) {
            h.fail("the faster, the harder: " + faster + " against " + rough);
            return;
        }
        Drive.Forces slow = Drive.forces(Drive.Body.still(10_000, 5_000).moving(0, 0, -10), air(1));
        if (slow.fx() != 0 || slow.fz() != 0) {
            h.fail("below the rough speed nothing changes: " + slow);
            return;
        }
        Drive.Forces gusty = Drive.forces(Drive.Body.still(10_000, 5_000).moving(0, 0, -40), air(1));
        if (gusty.fx() == 0) {
            h.fail("a fast construct in rough air is buffeted across");
            return;
        }
        h.succeed();
    }
}
