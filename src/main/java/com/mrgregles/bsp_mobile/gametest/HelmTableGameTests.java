package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.HelmTable;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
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
 * MB-19c: the HELM tab's parts table (C4, DS49, D130 to D132). One row per grown part, numbered by kind in a fixed
 * order (engines, jets, wings, balloons, pontoons); a part's channel or none; no output while parked; while live an
 * engine's throttle, a passive balloon or pontoon full, a balloon on a channel by its throttle, a wing by its speed
 * share; a part's health its weakest tile's. The FUEL line's fill is the tanks' fluid against their room.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class HelmTableGameTests {
    private static final int ORANGE = DyeColor.ORANGE.getId();

    private static String show(List<HelmTable.Row> rows) {
        StringBuilder sb = new StringBuilder();
        for (HelmTable.Row r : rows) {
            sb.append('[').append(r.kind()).append(' ').append(r.number()).append(" ch").append(r.channel())
                    .append(" out").append(r.output()).append(" hp").append(r.health()).append(']');
        }
        return sb.toString();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_parts_table_lists_each_grown_part_once(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 2; x <= 9; x++) {
            for (int z = 2; z <= 6; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.OAK_PLANKS);
            }
        }
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(3, 2, 2), ModBlocks.MOBILE_BALLOON.get()); // balloon 1: two tiles
        h.setBlock(new BlockPos(4, 2, 2), ModBlocks.MOBILE_BALLOON.get());
        h.setBlock(new BlockPos(6, 2, 2), ModBlocks.MOBILE_ENGINE.get());
        h.setBlock(new BlockPos(8, 2, 2), ModBlocks.MOBILE_FLOATER.get());
        h.setBlock(new BlockPos(3, 2, 4), ModBlocks.MOBILE_WING.get()); // one wing of two tiles
        h.setBlock(new BlockPos(4, 2, 4), ModBlocks.MOBILE_WING.get());
        h.setBlock(new BlockPos(6, 2, 4), ModBlocks.MOBILE_BALLOON.get()); // balloon 2, to go on orange
        BlockPos second = h.absolutePos(new BlockPos(6, 2, 4));
        Channels.dye(level, second, level.getBlockState(second), MockPlayers.serverPlayer(h, GameType.SURVIVAL), new ItemStack(Items.ORANGE_DYE));
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        // the first balloon's far tile at a fifth of its health
        BlockPos hurt = h.absolutePos(new BlockPos(4, 2, 2));
        be.healthLost().put(be.key(hurt), Health.maxAt(level, be, hurt) * 0.8f);
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();

        List<HelmTable.Row> parked = HelmTable.rows(level, be, parts, false, new double[0], 0);
        int[][] want = {{HelmTable.ENGINE, 1}, {HelmTable.WING, 1}, {HelmTable.BALLOON, 1}, {HelmTable.BALLOON, 2}, {HelmTable.PONTOON, 1}};
        if (parked.size() != want.length) {
            h.fail("five parts, a grown one once: " + show(parked));
            return;
        }
        for (int i = 0; i < want.length; i++) {
            HelmTable.Row r = parked.get(i);
            if (r.kind() != want[i][0] || r.number() != want[i][1] || r.output() != 0) {
                h.fail("engines, wings, balloons, pontoons in order, numbered by kind, nothing out while parked: " + show(parked));
                return;
            }
        }
        if (parked.get(2).health() != 20 || parked.get(3).health() != 100 || parked.get(0).health() != 100) {
            h.fail("a part's health is its weakest tile's: " + show(parked));
            return;
        }
        if (parked.get(2).channel() != -1 || parked.get(3).channel() != ORANGE || parked.get(1).channel() != -1 || parked.get(4).channel() != -1) {
            h.fail("the dyed balloon on orange, the rest on none: " + show(parked));
            return;
        }

        double[] half = new double[parts.thrusters().size()];
        java.util.Arrays.fill(half, 0.5);
        List<HelmTable.Row> live = HelmTable.rows(level, be, parts, true, half, 0.3);
        int[] outs = {50, 30, 100, 50, 100};
        for (int i = 0; i < outs.length; i++) {
            if (live.get(i).output() != outs[i]) {
                h.fail("live: the engine and the orange balloon by throttle, the wing by speed, the rest full: " + show(live));
                return;
            }
        }

        // the FUEL line's fill: a quarter of the tank's room
        BlockPos tankAt = h.absolutePos(new BlockPos(8, 2, 5));
        level.setBlock(tankAt, ModBlocks.MOBILE_FUEL_TANK.get().defaultBlockState(), 3);
        FuelTankBlockEntity tank = (FuelTankBlockEntity) level.getBlockEntity(tankAt);
        tank.tank().fill(new FluidStack(Fluids.LAVA, tank.tank().getCapacity() / 4), IFluidHandler.FluidAction.EXECUTE);
        Fuel.Networks nets = new Fuel.Networks(new int[0], List.of(new long[]{tankAt.asLong()}), List.of());
        double fill = HelmTable.fill(level, nets);
        if (Math.abs(fill - 0.25) > 1e-6 || HelmTable.fill(level, Fuel.Networks.NONE) != -1) {
            h.fail("the fill is the fluid against the room, -1 without a tank: " + fill);
            return;
        }
        h.succeed();
    }
}
