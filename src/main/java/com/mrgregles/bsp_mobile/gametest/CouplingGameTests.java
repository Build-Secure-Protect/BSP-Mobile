package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.EnergyBus;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.HeavyPowerCouplingBlock;
import com.mrgregles.bsp_mobile.construct.HeavyPowerCouplingPartBlock;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PowerCouplingBlock;
import com.mrgregles.bsp_mobile.construct.PowerCouplingBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-60e: the Power Couplings (D325, D343 to D347). The Heavy is placed as one upright 2 x 2 plate where it fits and
 * breaks as one, dropping its item once; off a construct a coupling trades nothing. Aboard, a coupling's back and sides
 * take FE into the bus up to 1,000 a tick, its front gives it out up to 1,000 a tick and never below a quarter of the
 * bus, neither face works the other way, the Heavy's four blocks share 4,000 a tick, the front pushes into what stores
 * FE there (not into another coupling), a redstone signal switches it off, and its state reads flowing after a second
 * of trade.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class CouplingGameTests {
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 200)
    public void the_heavy_is_placed_and_broken_as_one_and_off_a_construct_nothing_trades(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        if (MobileConfig.couplingRate(false) != 1000 || MobileConfig.couplingRate(true) != 4000
                || level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_power_coupling")).isEmpty()
                || level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_heavy_power_coupling")).isEmpty()) {
            h.fail("1,000 and 4,000 FE a tick; both have recipes");
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        BlockPos stone = at.above().relative(Direction.NORTH.getCounterClockWise());
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
        if (HeavyPowerCouplingBlock.fits(level, at, Direction.NORTH)) {
            h.fail("a block where its top right would go: it does not fit");
            return;
        }
        level.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
        if (!HeavyPowerCouplingBlock.place(level, at, Direction.NORTH)) {
            h.fail("with room it is placed");
            return;
        }
        var cells = HeavyPowerCouplingBlock.cells(at, Direction.NORTH);
        for (int i = 1; i < 4; i++) {
            var s = level.getBlockState(cells.get(i));
            if (!s.is(ModBlocks.MOBILE_HEAVY_POWER_COUPLING_PART.get()) || s.getValue(HeavyPowerCouplingPartBlock.SLICE) != i
                    || !HeavyPowerCouplingPartBlock.controllerPos(cells.get(i), s).equals(at)) {
                h.fail("four blocks: the controller and fillers 1 to 3 that find it: " + i);
                return;
            }
        }
        PowerCouplingBlockEntity part = (PowerCouplingBlockEntity) level.getBlockEntity(cells.get(3));
        IEnergyStorage side = part.getCapability(ForgeCapabilities.ENERGY, Direction.EAST).orElse(null);
        if (side == null || side.receiveEnergy(1000, false) != 0 || part.root() != level.getBlockEntity(at)) {
            h.fail("off a construct a coupling takes nothing; a filler answers for its controller");
            return;
        }
        level.destroyBlock(cells.get(3), true);
        AABB area = new AABB(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(10, 8, 10)));
        Waits.afterTicking(h, 5, () -> {
            int items = level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(ModBlocks.MOBILE_HEAVY_POWER_COUPLING_ITEM.get()))
                    .stream().mapToInt(e -> e.getItem().getCount()).sum();
            boolean gone = cells.stream().allMatch(p -> level.getBlockState(p).isAir());
            level.getEntitiesOfClass(ItemEntity.class, area).forEach(e -> e.discard());
            if (!gone || items != 1) {
                h.fail("a broken filler breaks the whole plate, one item back: " + gone + " " + items);
                return;
            }
            h.succeed();
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void aboard_it_takes_in_at_the_sides_and_gives_out_at_the_front_within_its_rate_and_reserve(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 3; x <= 14; x++) {
            h.setBlock(new BlockPos(x, 2, 10), Blocks.OAK_PLANKS);
        }
        h.setBlock(new BlockPos(13, 3, 10), ModBlocks.MOBILE_POWER_COUPLING.get()); // facing north
        HeavyPowerCouplingBlock.place(level, h.absolutePos(new BlockPos(5, 3, 10)), Direction.NORTH); // x 5..4, y 3..4
        BlockPos corePos = h.absolutePos(core);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Runnable gone = () -> {
                ValkyrienSkiesBridge.remove(level, id, true);
                Fuel.forget(id);
            };
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
                ConstructCache.Entry e = ConstructCache.of(level, be);
                PowerCouplingBlockEntity single = null, heavy = null, part = null;
                for (long b : e.blocks()) {
                    if (level.getBlockEntity(BlockPos.of(b)) instanceof PowerCouplingBlockEntity c) {
                        var block = level.getBlockState(BlockPos.of(b)).getBlock();
                        if (block instanceof PowerCouplingBlock) {
                            single = c;
                        } else if (block instanceof HeavyPowerCouplingBlock) {
                            heavy = c;
                        } else {
                            part = c;
                        }
                    }
                }
                String fail = single == null || heavy == null || part == null || EnergyBus.machines(level, e) != 5 ? "aboard: a coupling and a Heavy, five machines"
                        : firstTick(be, single, heavy, part);
                if (!fail.isEmpty()) {
                    EnergyBus.set(be, 0);
                    gone.run();
                    h.fail(fail);
                    return;
                }
                PowerCouplingBlockEntity s = single, hv = heavy;
                h.runAfterDelay(1, () -> {
                    String f2 = nextTick(level, be, s, hv);
                    EnergyBus.set(be, 0);
                    gone.run();
                    if (!f2.isEmpty()) {
                        h.fail(f2);
                        return;
                    }
                    h.succeed();
                });
            }, () -> {
                gone.run();
                h.fail("the construct never loaded");
            });
        });
    }

    /** Within one tick: the sides take, the front gives, each up to its rate; neither face works the other way; the Heavy shares its budget and keeps the reserve. */
    private static String firstTick(MobileCoreBlockEntity be, PowerCouplingBlockEntity single, PowerCouplingBlockEntity heavy, PowerCouplingBlockEntity part) {
        IEnergyStorage side = single.getCapability(ForgeCapabilities.ENERGY, Direction.EAST).orElseThrow(IllegalStateException::new);
        IEnergyStorage front = single.getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).orElseThrow(IllegalStateException::new);
        EnergyBus.set(be, 0);
        if (side.receiveEnergy(5000, false) != 1000 || side.receiveEnergy(5000, false) != 0 || EnergyBus.charge(be) != 1000) {
            return "the sides take 1,000 a tick and no more: " + EnergyBus.charge(be);
        }
        if (front.receiveEnergy(100, false) != 0 || side.extractEnergy(100, false) != 0 || front.canReceive() || side.canExtract()) {
            return "the front never takes and the sides never give";
        }
        EnergyBus.set(be, 100000);
        if (front.extractEnergy(5000, false) != 1000 || front.extractEnergy(5000, false) != 0 || EnergyBus.charge(be) != 99000) {
            return "the front gives 1,000 a tick and no more: " + EnergyBus.charge(be);
        }
        IEnergyStorage partSide = part.getCapability(ForgeCapabilities.ENERGY, Direction.EAST).orElseThrow(IllegalStateException::new);
        IEnergyStorage ctrlSide = heavy.getCapability(ForgeCapabilities.ENERGY, Direction.WEST).orElseThrow(IllegalStateException::new);
        if (partSide.receiveEnergy(5000, false) != 4000 || ctrlSide.receiveEnergy(5000, false) != 0) {
            return "the Heavy's four blocks share 4,000 a tick";
        }
        // the reserve: a quarter of 200,000 stays for the engines
        EnergyBus.set(be, 50500);
        IEnergyStorage heavyFront = heavy.getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).orElseThrow(IllegalStateException::new);
        if (heavyFront.extractEnergy(4000, false) != 500 || EnergyBus.charge(be) != 50000) {
            return "the front gives nothing below a quarter of the bus: " + EnergyBus.charge(be);
        }
        return "";
    }

    /** The next tick: the budget is renewed; the front pushes into a store, not into a coupling; redstone switches it off; the state reads flowing. */
    private static String nextTick(ServerLevel level, MobileCoreBlockEntity be, PowerCouplingBlockEntity single, PowerCouplingBlockEntity heavy) {
        EnergyBus.set(be, 100000);
        EnergyStorage battery = new EnergyStorage(10000);
        IEnergyStorage heavySide = heavy.getCapability(ForgeCapabilities.ENERGY, Direction.WEST).orElseThrow(IllegalStateException::new);
        if (single.pushTo(battery) != 1000 || battery.getEnergyStored() != 1000 || EnergyBus.charge(be) != 99000 || single.pushTo(heavySide) != 0) {
            return "the front pushes 1,000 into a battery, none into another coupling: " + battery.getEnergyStored() + " " + EnergyBus.charge(be);
        }
        for (int i = 0; i < 20; i++) {
            PowerCouplingBlockEntity.serverTick(level, single.getBlockPos(), level.getBlockState(single.getBlockPos()), single);
        }
        if (level.getBlockState(single.getBlockPos()).getValue(PowerCouplingBlock.STATE) != PowerCouplingBlock.Flow.FLOWING || single.inRate() <= 0 || single.outRate() <= 0) {
            return "after a second of trade it reads flowing: " + level.getBlockState(single.getBlockPos()).getValue(PowerCouplingBlock.STATE);
        }
        // a redstone signal beside the Heavy's controller (its budget and switch are first read this tick): it takes
        // nothing, while the lone coupling still takes
        BlockPos beside = heavy.getBlockPos().relative(Direction.EAST);
        level.setBlock(beside, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        int heavyTakes = heavy.getCapability(ForgeCapabilities.ENERGY, Direction.SOUTH).map(c -> c.receiveEnergy(100, true)).orElse(-1);
        int singleTakes = single.getCapability(ForgeCapabilities.ENERGY, Direction.SOUTH).map(c -> c.receiveEnergy(100, true)).orElse(-1);
        level.setBlock(beside, Blocks.AIR.defaultBlockState(), 3);
        if (heavyTakes != 0 || singleTakes != 100) {
            return "a redstone signal switches the Heavy off, the other coupling still takes: " + heavyTakes + " " + singleTakes;
        }
        return "";
    }
}
