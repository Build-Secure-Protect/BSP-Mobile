package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.FuelTankBlock;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * MB-17b: grow-to-fit with the T1 fuel tank (D120 to D124). Tanks join into a box that grows as tiles are added and
 * splits at the T1 limit, largest first; a base that is not square stays apart; breaking a tile leaves the largest boxes
 * the rest still make; the box fills from the bottom and empties from the top through any tile, one fuel; the old id
 * still names the tank.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class GrowGameTests {
    private static void tanks(GameTestHelper h, int x0, int x1, int y0, int y1, int z0, int z1) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    h.setBlock(new BlockPos(x, y, z), ModBlocks.MOBILE_FUEL_TANK.get());
                }
            }
        }
    }

    private static int box(GameTestHelper h, int x, int y, int z) {
        return Grown.box(h.getLevel(), h.absolutePos(new BlockPos(x, y, z))).size();
    }

    private static String places(BlockState s) {
        return s.getValue(Grown.ALONG).getSerializedName() + "/" + s.getValue(Grown.ACROSS).getSerializedName() + "/" + s.getValue(Grown.UP).getSerializedName();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void tanks_join_into_a_box_that_grows_and_splits_at_its_limit(GameTestHelper h) {
        tanks(h, 2, 3, 2, 3, 2, 3);
        BlockState first = h.getBlockState(new BlockPos(2, 2, 2)), last = h.getBlockState(new BlockPos(3, 3, 3));
        if (!places(first).equals("first/first/first") || !places(last).equals("last/last/last") || box(h, 3, 2, 2) != 8
                || !first.getValue(FuelTankBlock.WINDOW) || h.getBlockState(new BlockPos(3, 2, 2)).getValue(FuelTankBlock.WINDOW)) {
            h.fail("a 2 x 2 x 2 drum facing north: the north-west bottom tile leads, the south-east top tile ends, the glass on the front's first column: "
                    + places(first) + " " + places(last) + " " + box(h, 3, 2, 2));
            return;
        }
        tanks(h, 2, 3, 4, 4, 2, 3);
        if (box(h, 2, 2, 2) != 12 || !places(h.getBlockState(new BlockPos(2, 3, 2))).equals("first/first/middle")) {
            h.fail("a third layer grows it to 2 x 2 x 3: " + box(h, 2, 2, 2));
            return;
        }
        tanks(h, 2, 3, 5, 5, 2, 3);
        if (box(h, 2, 2, 2) != 12 || box(h, 2, 5, 2) != 4) {
            h.fail("a fourth layer passes the T1 limit of 3: the lower three stay one drum, the top a drum of its own: " + box(h, 2, 2, 2) + " " + box(h, 2, 5, 2));
            return;
        }
        tanks(h, 10, 11, 2, 2, 10, 10);
        if (box(h, 10, 2, 10) != 1 || box(h, 11, 2, 10) != 1 || !places(h.getBlockState(new BlockPos(10, 2, 10))).equals("single/single/single")) {
            h.fail("two side by side make no square base: each stays a tank of its own");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_drum_fills_from_the_bottom_and_what_is_left_joins_again(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        tanks(h, 2, 3, 2, 3, 2, 3);
        IFluidHandler drum = level.getBlockEntity(h.absolutePos(new BlockPos(2, 3, 2))).getCapability(ForgeCapabilities.FLUID_HANDLER).resolve().orElseThrow();
        int each = ((FuelTankBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(2, 2, 2)))).tank().getCapacity();
        int lava = drum.fill(new FluidStack(Fluids.LAVA, 20_000), IFluidHandler.FluidAction.EXECUTE);
        int water = drum.fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE);
        if (lava != 20_000 || water != 0 || drum.getTankCapacity(0) != 8 * each || drum.getFluidInTank(0).getAmount() != 20_000
                || layer(h, 2) != 20_000 || layer(h, 3) != 0) {
            h.fail("lava taken into the bottom layer first, water refused, the drum eight tanks big: " + lava + " " + water + " " + layer(h, 2) + " " + layer(h, 3));
            return;
        }
        drum.drain(5_000, IFluidHandler.FluidAction.EXECUTE);
        if (drum.getFluidInTank(0).getAmount() != 15_000) {
            h.fail("drained through any tile: " + drum.getFluidInTank(0).getAmount());
            return;
        }
        level.destroyBlock(h.absolutePos(new BlockPos(3, 3, 3)), false);
        if (box(h, 2, 2, 2) != 4 || box(h, 2, 3, 2) != 1 || box(h, 3, 3, 2) != 1 || layer(h, 2) != 15_000) {
            h.fail("a top corner broken: the full bottom layer stays a drum, the three left above stand alone, no fuel lost: "
                    + box(h, 2, 2, 2) + " " + box(h, 2, 3, 2) + " " + layer(h, 2));
            return;
        }
        h.succeed();
    }

    private static int layer(GameTestHelper h, int y) {
        int sum = 0;
        for (int x = 2; x <= 3; x++) {
            for (int z = 2; z <= 3; z++) {
                if (h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(x, y, z))) instanceof FuelTankBlockEntity t) {
                    sum += t.tank().getFluidAmount();
                }
            }
        }
        return sum;
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void a_tank_saved_under_its_old_id_becomes_the_t1_tank_with_its_fuel(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", BSPMobile.MODID + ":mobile_fuel_tank");
        CompoundTag props = new CompoundTag();
        props.putString("level", "4");
        tag.put("Properties", props);
        BlockState read = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), tag);
        CompoundTag stack = new CompoundTag();
        stack.putString("id", BSPMobile.MODID + ":mobile_fuel_tank");
        stack.putByte("Count", (byte) 3);
        net.minecraft.world.item.ItemStack item = net.minecraft.world.item.ItemStack.of(stack);
        if (!read.is(ModBlocks.RENAMED_FUEL_TANK.get()) || !item.is(ModBlocks.MOBILE_FUEL_TANK_ITEM.get()) || item.getCount() != 3) {
            h.fail("the old id reads as the stand-in block, and an old stack as the T1 tank: " + read + " " + item);
            return;
        }
        // set down as a world or structure loads it: the stand-in with a tank's fuel, beside a T1 tank
        BlockPos old = h.absolutePos(new BlockPos(4, 2, 4));
        h.setBlock(new BlockPos(4, 3, 4), ModBlocks.MOBILE_FUEL_TANK.get());
        level.setBlock(old, read, 3);
        ((FuelTankBlockEntity) level.getBlockEntity(old)).tank().fill(new FluidStack(Fluids.LAVA, 5_000), IFluidHandler.FluidAction.EXECUTE);
        // its scheduled tick runs once the area's block ticks run, which on a fresh world can be late (B240, B284): wait for it,
        // then the block, its five buckets and the joined drum must all hold, so a lost block or lost fuel still fails
        Waits.pollThen(h, 600, () -> level.getBlockState(old).is(ModBlocks.MOBILE_FUEL_TANK.get())
                        && level.getBlockEntity(old) instanceof FuelTankBlockEntity t && t.tank().getFluidAmount() == 5_000 && box(h, 4, 2, 4) == 2,
                h::succeed,
                () -> h.fail("on its first tick it is the T1 tank with its five buckets, joined with the tank above: " + level.getBlockState(old)
                        + (level.getBlockEntity(old) instanceof FuelTankBlockEntity t ? " fuel " + t.tank().getFluidAmount() : " no tank entity")
                        + " drum " + box(h, 4, 2, 4)));
    }

    /**
     * MB-22d (audit D5): a group of tiles spread far (a 1,024-tile diagonal) is not scanned box by box over its huge
     * bounding box: its tiles stay loose, at once. A compact 3×3×3 still forms one box.
     */
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_spread_out_group_stays_loose_and_quick(GameTestHelper h) {
        var tank = com.mrgregles.bsp_mobile.registry.ModBlocks.MOBILE_FUEL_TANK.get();
        var kind = tank.defaultBlockState();
        java.util.Set<BlockPos> stairs = new java.util.HashSet<>();
        for (int i = 0; i < 1024; i++) {
            stairs.add(new BlockPos(i, i, i));
        }
        long start = System.nanoTime();
        var boxes = com.mrgregles.bsp_mobile.construct.Grown.partition(stairs, (com.mrgregles.bsp_mobile.construct.Grown.Tile) tank, kind);
        long ms = (System.nanoTime() - start) / 1_000_000;
        if (boxes.size() != 1024 || ms > 500) {
            h.fail("a spread-out group's tiles stay loose, quickly: " + boxes.size() + " boxes in " + ms + " ms");
            return;
        }
        java.util.Set<BlockPos> cube = new java.util.HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(2, 2, 2))) {
            cube.add(p.immutable());
        }
        if (com.mrgregles.bsp_mobile.construct.Grown.partition(cube, (com.mrgregles.bsp_mobile.construct.Grown.Tile) tank, kind).size() != 1) {
            h.fail("a compact 3×3×3 still forms one box");
            return;
        }
        h.succeed();
    }
}
