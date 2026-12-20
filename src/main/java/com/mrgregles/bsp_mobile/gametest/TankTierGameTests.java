package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelTankBlock;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * MB-60g: the Fuel Tank T2 to T4 (D356, D359). Each tier holds more a tile (8, 12, 16, 24 buckets), grows a side longer
 * (3, 4, 5, 6) and has more health (50, 65, 80, 100); its card says so; its recipe is the tier below in its ring. A T2
 * drum grows 4 wide, holds 16 tiles' worth through any tile, and a T1 beside it stays apart; tiers of tanks joined by
 * lines are one fuel network.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class TankTierGameTests {
    private static List<Block> tiers() {
        return List.of(ModBlocks.MOBILE_FUEL_TANK.get(), ModBlocks.MOBILE_FUEL_TANK_T2.get(), ModBlocks.MOBILE_FUEL_TANK_T3.get(), ModBlocks.MOBILE_FUEL_TANK_T4.get());
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_tier_holds_more_grows_further_and_is_tougher(GameTestHelper h) {
        int[] buckets = {8, 12, 16, 24}, caps = {3, 4, 5, 6}, health = {50, 65, 80, 100};
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        var recipes = h.getLevel().getRecipeManager();
        for (int i = 0; i < 4; i++) {
            Block b = tiers().get(i);
            int tier = i + 1;
            if (!(b instanceof FuelTankBlock tank) || tank.tier() != tier) {
                h.fail("T" + tier + " is a Fuel Tank of its tier");
                return;
            }
            int mb = FuelTankBlock.capacity(b.defaultBlockState()), side = tank.limit(Direction.Axis.X, Direction.NORTH, b.defaultBlockState());
            float most = Health.max(b.defaultBlockState(), h.getLevel(), at);
            if (mb != buckets[i] * 1000 || MobileConfig.fuelTankCapacity(tier) != mb || side != caps[i] || FuelTankBlock.cap(tier) != caps[i] || most != health[i]) {
                h.fail("T" + tier + ": " + buckets[i] + " buckets a tile, up to " + caps[i] + ", " + health[i] + " health: " + mb + " " + side + " " + most);
                return;
            }
            PartCards.Card card = PartCards.of(b.asItem());
            if (card == null || card.tier() != tier || card.stats().get(0).value() != mb || card.sizes().size() != caps[i]
                    || card.sizes().get(caps[i] - 1).tiles() != caps[i] * caps[i] * caps[i]) {
                h.fail("T" + tier + "'s card: its tier, its buckets a tile, its drums up to " + caps[i] + " each way: " + card);
                return;
            }
            if (tier > 1) {
                var below = tiers().get(i - 1).asItem().getDefaultInstance();
                var recipe = recipes.byKey(new ResourceLocation(BSPMobile.MODID, "mobile_fuel_tank_t" + tier));
                if (recipe.isEmpty() || !recipe.get().getResultItem(h.getLevel().registryAccess()).is(b.asItem())
                        || recipe.get().getIngredients().stream().noneMatch(g -> g.test(below))) {
                    h.fail("T" + tier + "'s recipe rings the T" + (tier - 1));
                    return;
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t2_drum_grows_four_wide_holds_its_tiles_and_a_t1_beside_it_stays_apart(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 2; x <= 5; x++) {
            for (int z = 2; z <= 5; z++) {
                h.setBlock(new BlockPos(x, 2, z), ModBlocks.MOBILE_FUEL_TANK_T2.get());
            }
        }
        h.setBlock(new BlockPos(6, 2, 2), ModBlocks.MOBILE_FUEL_TANK.get());
        BlockPos corner = h.absolutePos(new BlockPos(5, 2, 5));
        int box = Grown.box(level, corner).size(), t1 = Grown.box(level, h.absolutePos(new BlockPos(6, 2, 2))).size();
        if (box != 16 || t1 != 1 || !h.getBlockState(new BlockPos(2, 2, 2)).getValue(Grown.FORMED)) {
            h.fail("sixteen T2 tiles are one 4 x 1 x 4 drum (the T1 limit is 3); the T1 beside it is its own: " + box + " " + t1);
            return;
        }
        IFluidHandler drum = level.getBlockEntity(corner).getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(IllegalStateException::new);
        int room = drum.getTankCapacity(0), put = drum.fill(new FluidStack(Fluids.LAVA, 1_000_000), IFluidHandler.FluidAction.EXECUTE);
        if (room != 16 * 12000 || put != 16 * 12000) {
            h.fail("the drum holds 16 tiles of 12 buckets, through any tile: " + room + " " + put);
            return;
        }
        if (!(level.getBlockEntity(h.absolutePos(new BlockPos(6, 2, 2))) instanceof FuelTankBlockEntity alone) || alone.tank().getCapacity() != 8000
                || !alone.tank().isEmpty()) {
            h.fail("the T1 beside it keeps 8 buckets of room and none of the T2's fuel");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_tank_saved_fuller_than_its_capacity_loads_full_and_fills_no_further(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(at, ModBlocks.MOBILE_FUEL_TANK_T2.get().defaultBlockState(), 3);
        FuelTankBlockEntity tank = (FuelTankBlockEntity) level.getBlockEntity(at);
        // B327: saved with 20,000 mB when the tier held more; it loads at its 12,000 and a bucket goes nowhere
        net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag(), fluid = new net.minecraft.nbt.CompoundTag();
        new FluidStack(Fluids.LAVA, 20000).writeToNBT(fluid);
        saved.put("Tank", fluid);
        tank.load(saved);
        IFluidHandler handler = tank.getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(IllegalStateException::new);
        int put = handler.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
        int amount = tank.tank().getFluidAmount();
        level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        if (amount != 12000 || put != 0) {
            h.fail("B327: loaded at its capacity, 12,000, and fills no further: " + amount + " " + put);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void tanks_of_any_tier_joined_by_lines_are_one_network(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.setBlock(new BlockPos(2, 2, 2), ModBlocks.MOBILE_FUEL_TANK_T4.get());
        h.setBlock(new BlockPos(3, 2, 2), ModBlocks.MOBILE_FUEL_LINE.get());
        h.setBlock(new BlockPos(4, 2, 2), ModBlocks.MOBILE_FUEL_TANK_T2.get());
        h.setBlock(new BlockPos(5, 2, 2), ModBlocks.MOBILE_FUEL_TANK_T3.get());
        Set<BlockPos> blocks = new HashSet<>();
        for (int x = 2; x <= 5; x++) {
            blocks.add(h.absolutePos(new BlockPos(x, 2, 2)));
        }
        Fuel.Networks n = Fuel.networks(level, blocks, List.of());
        if (n.tanks().size() != 1 || n.tanks().get(0).length != 3) {
            h.fail("a T4, a line, a T2 and a T3 touching it: one network of three tanks: " + n.tanks().size()
                    + " " + (n.tanks().isEmpty() ? 0 : n.tanks().get(0).length));
            return;
        }
        h.succeed();
    }
}
