package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraftforge.gametest.GameTestHolder;

import java.util.Collection;
import java.util.List;

/**
 * MB-60k: the GameTests that need Create, run only by the opt-in run with Create loaded
 * ({@code ./gradlew runGameTestServer -PwithCreate}). Without Create this makes no tests, so the plain runs are as
 * they were; the tests themselves live in {@code compat/create}, the one place that names a Create class.
 */
@GameTestHolder(BSPMobile.MODID)
public class CreateGameTests {
    @GameTestGenerator
    public static Collection<TestFunction> withCreate() {
        return ModBlocks.CREATE ? com.mrgregles.bsp_mobile.compat.create.CreateCouplingTests.functions() : List.of();
    }
}
