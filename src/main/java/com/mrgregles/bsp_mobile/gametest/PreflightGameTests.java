package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Preflight;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-19d: the pre-flight check (C3, DS48, D133, D134). Lift short of the weight fails red with the share it holds;
 * engines on one dye channel facing opposite ways fail gold (on the helm's keys they are forward and reverse); a tank
 * with no line to an engine, or an engine with none to a tank, fails gold; empty tanks under burning parts fail red.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class PreflightGameTests {
    private static final int ORANGE = DyeColor.ORANGE.getId();

    private static Preflight.Result of(List<Preflight.Result> all, Preflight.Check which) {
        return all.stream().filter(r -> r.check() == which).findFirst().orElseThrow();
    }

    private static List<Preflight.Result> run(GameTestHelper h, BlockPos core, double lift, double mass) {
        ServerLevel level = h.getLevel();
        Gather.Result g = Gather.gather(level, h.absolutePos(core), 200);
        Parts parts = CoreService.aboard(level, g).parts();
        return Preflight.run(level, parts, Fuel.networks(level, g.blocks(), parts.thrusters()), lift, mass);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_preflight_check_finds_what_is_wrong(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 2; x <= 9; x++) {
            for (int z = 2; z <= 6; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.OAK_PLANKS);
            }
        }
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(4, 2, 2), ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.NORTH));
        h.setBlock(new BlockPos(6, 2, 2), ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));

        List<Preflight.Result> r = run(h, core, 0.82, 1.0);
        if (r.size() != Preflight.Check.values().length || of(r, Preflight.Check.LIFT).ok() || of(r, Preflight.Check.LIFT).a() != 82) {
            h.fail("every check listed; lift for 82% of the weight fails with 82: " + r);
            return;
        }
        if (!of(run(h, core, 0, 1.0), Preflight.Check.LIFT).ok() || !of(run(h, core, 2, 1.0), Preflight.Check.LIFT).ok()) {
            h.fail("no lift aboard (it drives or floats), or lift enough: the lift check passes");
            return;
        }
        if (!of(r, Preflight.Check.CANCEL).ok()) {
            h.fail("engines facing both ways on the helm's keys are forward and reverse, not cancelling: " + r);
            return;
        }
        Preflight.Result tank = of(r, Preflight.Check.TANK);
        if (tank.ok() || tank.a() != 0 || tank.b() != 2 || of(r, Preflight.Check.FUEL).ok()) {
            h.fail("two engines with no tank: the tank check fails for both, and there is no fuel: " + r);
            return;
        }

        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        for (int x : new int[]{4, 6}) {
            BlockPos at = h.absolutePos(new BlockPos(x, 2, 2));
            Channels.dye(level, at, level.getBlockState(at), player, new ItemStack(Items.ORANGE_DYE));
        }
        r = run(h, core, 0, 1.0);
        Preflight.Result cancel = of(r, Preflight.Check.CANCEL);
        if (cancel.ok() || cancel.a() != 2 || cancel.b() != ORANGE) {
            h.fail("both engines on orange facing opposite ways cancel: " + r);
            return;
        }

        h.setBlock(new BlockPos(4, 2, 3), ModBlocks.MOBILE_FUEL_TANK.get()); // joined to the north engine
        h.setBlock(new BlockPos(9, 2, 5), ModBlocks.MOBILE_FUEL_TANK.get()); // joined to nothing
        r = run(h, core, 0, 1.0);
        tank = of(r, Preflight.Check.TANK);
        if (tank.ok() || tank.a() != 1 || tank.b() != 1 || of(r, Preflight.Check.FUEL).ok()) {
            h.fail("one tank alone and one engine dry; both tanks empty: " + r);
            return;
        }
        FuelTankBlockEntity joined = (FuelTankBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(4, 2, 3)));
        joined.tank().fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
        if (!of(run(h, core, 0, 1.0), Preflight.Check.FUEL).ok()) {
            h.fail("lava in a tank: there is fuel aboard");
            return;
        }
        h.succeed();
    }
}
