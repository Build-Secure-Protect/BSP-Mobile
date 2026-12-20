package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelLineBlock;
import com.mrgregles.bsp_mobile.construct.FuelTankBlock;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.PressureSphere;
import com.mrgregles.bsp_mobile.construct.PressureSphereBlock;
import com.mrgregles.bsp_mobile.construct.WholeBreak;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * MB-60i: the Pressure Sphere (D358, D359). 1,000 buckets, 200 health a block, a T4 card, four T4 tanks round a
 * Netherite Ingot; its blast at most 6 against a tank's 4. It does not fit where a block is in the way, stands as 27
 * blocks whose fillers find their controller, fills through any block, joins lines and is one network's tank with a
 * tank beyond them, and breaks as one with one item back. Aboard it leaks by its most damaged block and bursts once,
 * its fuel gone, however many of its blocks break.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class PressureSphereGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void its_figures_card_recipe_and_blast(GameTestHelper h) {
        Block sphere = ModBlocks.MOBILE_PRESSURE_SPHERE.get(), part = ModBlocks.MOBILE_PRESSURE_SPHERE_PART.get();
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        if (FuelTankBlock.capacity(sphere.defaultBlockState()) != 1_000_000 || Health.max(sphere.defaultBlockState(), h.getLevel(), at) != 200
                || Health.max(part.defaultBlockState(), h.getLevel(), at) != 200) {
            h.fail("1,000 buckets, 200 health a block");
            return;
        }
        PartCards.Card card = PartCards.of(ModBlocks.MOBILE_PRESSURE_SPHERE_ITEM.get());
        if (card == null || card.tier() != 4 || card.stats().get(0).value() != 1_000_000 || card.sizes().size() != 1 || card.sizes().get(0).tiles() != 27) {
            h.fail("its card: T4, 1,000,000 mB, 3 x 3 x 3: " + card);
            return;
        }
        var recipe = h.getLevel().getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_pressure_sphere"));
        var t4 = ModBlocks.MOBILE_FUEL_TANK_T4_ITEM.get().getDefaultInstance();
        if (recipe.isEmpty() || !recipe.get().getResultItem(h.getLevel().registryAccess()).is(ModBlocks.MOBILE_PRESSURE_SPHERE_ITEM.get())
                || recipe.get().getIngredients().stream().filter(g -> g.test(t4)).count() != 4
                || recipe.get().getIngredients().stream().noneMatch(g -> g.test(net.minecraft.world.item.Items.NETHERITE_INGOT.getDefaultInstance()))) {
            h.fail("four T4 tanks round a Netherite Ingot");
            return;
        }
        if (Fuel.burstPower(new Fuel.Charge(1_000_000, PressureSphere.BLAST, null)) != 6 || Fuel.burstPower(new Fuel.Charge(1_000_000, 4, null)) != 4
                || Fuel.burstPower(new Fuel.Charge(8000, PressureSphere.BLAST, null)) != 2) {
            h.fail("a full sphere's blast is 6, a tank's at most 4, a little fuel's small");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 200)
    public void it_stands_as_27_fills_through_any_block_joins_lines_and_breaks_as_one(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(5, 2, 5));
        List<BlockPos> cells = PressureSphere.cells(at);
        level.setBlock(cells.get(26), Blocks.STONE.defaultBlockState(), 3);
        if (PressureSphere.fits(level, at)) {
            h.fail("a block where its top corner would go: it does not fit");
            return;
        }
        level.setBlock(cells.get(26), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, ModBlocks.MOBILE_PRESSURE_SPHERE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 3);
        PressureSphereBlock.form(level, at, Direction.NORTH);
        if (!PressureSphere.whole(level, at) || !level.getBlockState(at).getValue(Grown.FORMED) || !cells.get(PressureSphere.CONTROLLER).equals(at)
                || cells.stream().anyMatch(p -> !PressureSphere.root(level, p).equals(at))) {
            h.fail("27 blocks stand, formed, each finding the controller at the middle of the bottom");
            return;
        }
        // buckets and pipes reach the fuel through a top corner
        IFluidHandler corner = level.getBlockEntity(cells.get(26)).getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(IllegalStateException::new);
        int put = corner.fill(new FluidStack(Fluids.LAVA, 2_000_000), IFluidHandler.FluidAction.EXECUTE);
        if (put != 1_000_000 || !(level.getBlockEntity(at) instanceof FuelTankBlockEntity tank) || tank.tank().getFluidAmount() != 1_000_000) {
            h.fail("1,000 buckets go in through any block, into the controller: " + put);
            return;
        }
        Fuel.Charge charge = Fuel.chargeAt(level, cells.get(26));
        if (charge.energy() != 1_000_000 || charge.most() != PressureSphere.BLAST) {
            h.fail("any block of it would burst with all its fuel, at most 6: " + charge);
            return;
        }
        // a line from its east face to a T1 tank: one network of two stores
        BlockPos line = at.east(2), far = at.east(3);
        level.setBlock(line, ModBlocks.MOBILE_FUEL_LINE.get().defaultBlockState(), 3);
        level.setBlock(far, ModBlocks.MOBILE_FUEL_TANK.get().defaultBlockState(), 3);
        level.setBlock(line, Block.updateFromNeighbourShapes(level.getBlockState(line), level, line), 3);
        Set<BlockPos> blocks = new HashSet<>(cells);
        blocks.add(line);
        blocks.add(far);
        Fuel.Networks n = Fuel.networks(level, blocks, List.of());
        if (!level.getBlockState(line).getValue(net.minecraft.world.level.block.PipeBlock.WEST) || !FuelLineBlock.joins(level.getBlockState(cells.get(5)))
                || n.tanks().size() != 1 || n.tanks().get(0).length != 2) {
            h.fail("a line joins its face; the sphere and the tank beyond are one network of two: " + n.tanks().size());
            return;
        }
        level.setBlock(line, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(far, Blocks.AIR.defaultBlockState(), 3);
        level.destroyBlock(cells.get(13), true); // the middle of the cube
        AABB area = new AABB(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(12, 8, 12)));
        Waits.afterTicking(h, 5, () -> {
            int items = level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(ModBlocks.MOBILE_PRESSURE_SPHERE_ITEM.get()))
                    .stream().mapToInt(e -> e.getItem().getCount()).sum();
            boolean gone = cells.stream().allMatch(p -> level.getBlockState(p).isAir());
            level.getEntitiesOfClass(ItemEntity.class, area).forEach(e -> e.discard());
            if (!gone || items != 1) {
                h.fail("a broken filler breaks the whole sphere, one item back: " + gone + " " + items);
                return;
            }
            h.succeed();
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 200)
    public void broken_through_a_filler_by_damage_a_whole_drops_by_damages_roll(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // B326: the Heavy Power Coupling's and the Gearbox Coupling's fillers find their controller for the note, once
        BlockPos heavy = h.absolutePos(new BlockPos(2, 2, 12)), gear = h.absolutePos(new BlockPos(8, 2, 12));
        com.mrgregles.bsp_mobile.construct.HeavyPowerCouplingBlock.place(level, heavy, Direction.NORTH);
        level.setBlock(gear, ModBlocks.MOBILE_GEARBOX_COUPLING.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 3);
        com.mrgregles.bsp_mobile.construct.DriveCoupling.placeFillers(level, gear, Direction.NORTH, ModBlocks.MOBILE_GEARBOX_COUPLING_PART.get(),
                com.mrgregles.bsp_mobile.construct.DriveCoupling.Mode.IN);
        BlockPos heavyPart = com.mrgregles.bsp_mobile.construct.HeavyPowerCouplingBlock.cells(heavy, Direction.NORTH).get(3);
        BlockPos gearPart = com.mrgregles.bsp_mobile.construct.DriveCoupling.cells(gear, Direction.NORTH).get(6);
        WholeBreak.note(level, heavyPart, false);
        WholeBreak.note(level, gearPart, false);
        boolean noted = !WholeBreak.drops(level, heavy) && !WholeBreak.drops(level, gear) && WholeBreak.drops(level, heavy) && WholeBreak.drops(level, gear);
        for (BlockPos p : com.mrgregles.bsp_mobile.construct.HeavyPowerCouplingBlock.cells(heavy, Direction.NORTH)) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        for (BlockPos p : com.mrgregles.bsp_mobile.construct.DriveCoupling.cells(gear, Direction.NORTH)) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        if (!noted) {
            h.fail("B326: a Heavy's or a Gearbox's filler notes damage's roll for its controller, read once");
            return;
        }
        // a sphere broken by damage that rolled no drop gives nothing back
        BlockPos at = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(at, ModBlocks.MOBILE_PRESSURE_SPHERE.get().defaultBlockState(), 3);
        PressureSphereBlock.form(level, at, Direction.NORTH);
        List<BlockPos> cells = PressureSphere.cells(at);
        WholeBreak.note(level, cells.get(22), false);
        level.destroyBlock(cells.get(22), false);
        AABB area = new AABB(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(14, 8, 14)));
        Waits.afterTicking(h, 5, () -> {
            int items = level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(ModBlocks.MOBILE_PRESSURE_SPHERE_ITEM.get())).size();
            boolean gone = cells.stream().allMatch(p -> level.getBlockState(p).isAir());
            level.getEntitiesOfClass(ItemEntity.class, area).forEach(e -> e.discard());
            if (!gone || items != 0) {
                h.fail("B326: a sphere broken by damage that rolled no drop: all gone, nothing back: " + gone + " " + items);
                return;
            }
            h.succeed();
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void aboard_it_leaks_by_its_worst_block_and_bursts_once(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 4; x <= 13; x++) {
            h.setBlock(new BlockPos(x, 2, 10), Blocks.OAK_PLANKS);
        }
        BlockPos sphere = h.absolutePos(new BlockPos(6, 3, 10));
        level.setBlock(sphere, ModBlocks.MOBILE_PRESSURE_SPHERE.get().defaultBlockState(), 3);
        PressureSphereBlock.form(level, sphere, Direction.NORTH);
        ((FuelTankBlockEntity) level.getBlockEntity(sphere)).tank().fill(new FluidStack(Fluids.LAVA, 1_000_000), IFluidHandler.FluidAction.EXECUTE);
        BlockPos corePos = h.absolutePos(core);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
                String fail = check(level, id, be, be.getBlockPos().offset(-4, 0, 0));
                Fuel.clearBursts(); // the burst is seen queued; it is not set off
                ValkyrienSkiesBridge.remove(level, id, true);
                Fuel.forget(id);
                if (!fail.isEmpty()) {
                    h.fail(fail);
                    return;
                }
                h.succeed();
            }, () -> {
                ValkyrienSkiesBridge.remove(h.getLevel(), id, true);
                h.fail("the construct never loaded");
            });
        });
    }

    private static String check(ServerLevel level, long id, MobileCoreBlockEntity be, BlockPos ctrl) {
        if (!(level.getBlockState(ctrl).getBlock() instanceof PressureSphereBlock) || !(level.getBlockEntity(ctrl) instanceof FuelTankBlockEntity tank)
                || tank.tank().getFluidAmount() != 1_000_000) {
            return "the full sphere came aboard: " + level.getBlockState(ctrl);
        }
        List<BlockPos> cells = PressureSphere.cells(ctrl);
        BlockPos top = cells.get(26), other = cells.get(18);
        Health.damage(level, id, top, Health.maxAt(level, be, top) * 0.6f);
        double whole = Fuel.healthOf(level, be, ctrl), own = Health.fraction(level, be, ctrl);
        if (whole > 0.45 || own != 1) {
            return "one block at 40 % leaves the sphere at 40 % (it leaks), its controller untouched: " + whole + " " + own;
        }
        int before = Fuel.burstsPending();
        if (!Health.damage(level, id, top, 10_000) || Fuel.burstsPending() != before + 1 || !tank.tank().isEmpty()) {
            return "the top corner breaks: one burst queued, the fuel gone with it: " + (Fuel.burstsPending() - before) + " " + tank.tank().getFluidAmount();
        }
        Health.damage(level, id, other, 10_000);
        if (Fuel.burstsPending() != before + 1) {
            return "a second block breaking with it adds no second burst: " + (Fuel.burstsPending() - before);
        }
        return "";
    }
}
