package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.HelmHud;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-19e: the Helm HUD's warnings (C1, DS46, D135). Out of fuel when a part starves or the tanks are dry under a burn;
 * low under a quarter or two minutes; too heavy when the lift aboard is short of the weight (none when there is no
 * lift); unbalanced toward the side away from the lift past 1.5 blocks; overstress from the strain's warning; rough air.
 * The stress bar puts harm at three quarters.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class HelmHudGameTests {
    /** Calm, fed, lifted and balanced. */
    private static HelmHud.Figures fine() {
        return new HelmHud.Figures(0.8, 30, 1, 0, 1.2, 10, 0, 20, 0.1, 0, 0);
    }

    private static HelmHud.Figures with(HelmHud.Figures f, double fill, double minutes, int starved, double lift, double strain, double rough, double side) {
        return new HelmHud.Figures(fill, minutes, f.burn(), starved, lift, f.speed(), f.climb(), f.ground(), strain, rough, side);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_helm_hud_warns_of_what_matters(GameTestHelper h) {
        HelmHud.Figures f = fine();
        if (HelmHud.warnings(f) != 0) {
            h.fail("all well: no warnings, got " + HelmHud.warnings(f));
            return;
        }
        if (HelmHud.warnings(with(f, 0.2, 30, 0, 1.2, 0.1, 0, 0)) != HelmHud.LOW_FUEL || HelmHud.warnings(with(f, 0.8, 1.5, 0, 1.2, 0.1, 0, 0)) != HelmHud.LOW_FUEL) {
            h.fail("low fuel under a quarter or under two minutes");
            return;
        }
        if (HelmHud.warnings(with(f, 0.8, 30, 2, 1.2, 0.1, 0, 0)) != HelmHud.OUT_OF_FUEL || HelmHud.warnings(with(f, 0, -1, 0, 1.2, 0.1, 0, 0)) != HelmHud.OUT_OF_FUEL) {
            h.fail("out of fuel (and not low too) when a part starves or the tanks are dry under a burn");
            return;
        }
        if (HelmHud.warnings(with(f, -1, -1, 0, 1.2, 0.1, 0, 0)) != 0) {
            h.fail("no fuel needed: no fuel warning");
            return;
        }
        if (HelmHud.warnings(with(f, 0.8, 30, 0, 0.9, 0.1, 0, 0)) != HelmHud.TOO_HEAVY || HelmHud.warnings(with(f, 0.8, 30, 0, -1, 0.1, 0, 0)) != 0) {
            h.fail("too heavy when the lift is short; a car with no lift is not");
            return;
        }
        if (HelmHud.warnings(with(f, 0.8, 30, 0, 1.2, 0.1, 0, 2)) != HelmHud.UNBALANCED_RIGHT || HelmHud.warnings(with(f, 0.8, 30, 0, 1.2, 0.1, 0, -2)) != HelmHud.UNBALANCED_LEFT
                || HelmHud.warnings(with(f, 0.8, 30, 0, 1.2, 0.1, 0, 1)) != 0) {
            h.fail("lift 2 blocks left: rolls right; 2 right: rolls left; 1 block: balanced enough");
            return;
        }
        if (HelmHud.warnings(with(f, 0.8, 30, 0, 1.2, 0.85, 0, 0)) != HelmHud.OVERSTRESS || HelmHud.warnings(with(f, 0.8, 30, 0, 1.2, 0.1, 0.5, 0)) != HelmHud.ROUGH_AIR) {
            h.fail("overstress from the strain's warning; rough air");
            return;
        }
        if (HelmHud.stressBar(1) != 0.75 || HelmHud.stressBar(5) != 1 || HelmHud.stressBar(-1) != 0) {
            h.fail("harm at three quarters of the stress bar, held to the bar");
            return;
        }
        h.succeed();
    }
}
