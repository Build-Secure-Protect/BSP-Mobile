package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CombustorBlock;
import com.mrgregles.bsp_mobile.construct.CombustorBlockEntity;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EnergyBus;
import com.mrgregles.bsp_mobile.construct.FireboxBlockEntity;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.MachineSounds;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartStates;
import com.mrgregles.bsp_mobile.construct.SoundRules;
import com.mrgregles.bsp_mobile.network.PartStatePacket;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import com.mrgregles.bsp_mobile.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-60j: the machines' sounds (D341, D440 to D442). A Firebox and a Combustor sound as the {@code combustor} family,
 * whose loop and start, stop and sputter one-shots are registered, heard to 24 blocks. Their state in the sync: running
 * while they burnt within 60 ticks, banked (idle) with fuel and a full bus, sputtering for 160 ticks after their fuel
 * runs out, then off; heard on a parked construct.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class MachineSoundGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_machines_sound_as_the_combustor_family_by_how_they_burn(GameTestHelper h) {
        if (!"combustor".equals(SoundRules.family(ModBlocks.MOBILE_FIREBOX.get().defaultBlockState()))
                || !"combustor".equals(SoundRules.family(ModBlocks.MOBILE_COMBUSTOR_T2.get().defaultBlockState()))
                || !"combustor".equals(SoundRules.family(ModBlocks.MOBILE_COMBUSTOR_T3.get().defaultBlockState()))
                || !"combustor.loop".equals(SoundRules.loop("combustor")) || SoundRules.range("combustor") != 24) {
            h.fail("the Firebox and both Combustors are the combustor family: its loop, heard to 24 blocks");
            return;
        }
        for (String id : new String[]{"combustor.loop", "combustor.start", "combustor.stop", "combustor.sputter"}) {
            if (ModSounds.get(id) == null) {
                h.fail("registered: " + id);
                return;
            }
        }
        long never = MachineSounds.since(100, -1);
        if (MachineSounds.state(0, false) != PartStates.RUNNING || MachineSounds.state(60, true) != PartStates.RUNNING
                || MachineSounds.state(61, true) != PartStates.IDLE || MachineSounds.state(61, false) != PartStates.STARVING
                || MachineSounds.state(160, false) != PartStates.STARVING || MachineSounds.state(161, false) != PartStates.OFF
                || MachineSounds.state(never, true) != PartStates.IDLE || MachineSounds.state(never, false) != PartStates.OFF) {
            h.fail("running within 60 ticks of burning; banked idles; out of fuel it sputters to 160 ticks, then off");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void on_a_parked_construct_they_run_bank_sputter_and_go_quiet(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 3; x <= 13; x++) {
            h.setBlock(new BlockPos(x, 2, 10), Blocks.OAK_PLANKS);
        }
        h.setBlock(new BlockPos(4, 3, 10), ModBlocks.MOBILE_FIREBOX.get());
        h.setBlock(new BlockPos(6, 3, 10), ModBlocks.MOBILE_COMBUSTOR_T2.get());
        h.setBlock(new BlockPos(7, 3, 10), ModBlocks.MOBILE_FUEL_TANK.get());
        ((FuelTankBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(7, 3, 10)))).tank().fill(new FluidStack(Fluids.LAVA, 4000), IFluidHandler.FluidAction.EXECUTE);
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
                ConstructCache.Entry e = ConstructCache.of(level, be);
                FireboxBlockEntity fire = null;
                CombustorBlockEntity comb = null;
                FuelTankBlockEntity tank = null;
                for (long b : e.blocks()) {
                    var t = level.getBlockEntity(BlockPos.of(b));
                    if (t instanceof FireboxBlockEntity f) {
                        fire = f;
                    } else if (t instanceof CombustorBlockEntity c && CombustorBlock.controller(c.getBlockState())) {
                        comb = c;
                    } else if (t instanceof FuelTankBlockEntity k) {
                        tank = k;
                    }
                }
                if (fire == null || comb == null || tank == null) {
                    end(h, level, id, "aboard: a Firebox, a Combustor and a tank");
                    return;
                }
                // by position: with no player near, the headless server saves and loads the ship's chunk again, and
                // its block entities with it, between steps
                BlockPos f = fire.getBlockPos(), c = comb.getBlockPos(), k = tank.getBlockPos();
                // burning, the bus empty: one stick, 100 ticks of fire
                ((FireboxBlockEntity) level.getBlockEntity(f)).slot().setStackInSlot(0, new ItemStack(Items.STICK, 1));
                EnergyBus.set(core(level, id), 0);
                second(level, f, c);
                String fail = expect(level, e, id, f, c, PartStates.RUNNING, PartStates.RUNNING, "both burning");
                if (!fail.isEmpty()) {
                    end(h, level, id, fail);
                    return;
                }
                // a full bus: still running within 60 ticks of burning (no stop and start each second), then banked
                EnergyBus.set(core(level, id), EnergyBus.capacity(core(level, id)));
                second(level, f, c);
                fail = expect(level, e, id, f, c, PartStates.RUNNING, PartStates.RUNNING, "a full bus at once: still running");
                if (!fail.isEmpty()) {
                    end(h, level, id, fail);
                    return;
                }
                Waits.afterTicking(h, 70, () -> {
                    second(level, f, c);
                    String f2 = expect(level, e, id, f, c, PartStates.IDLE, PartStates.IDLE, "banked by a full bus: idle");
                    if (!f2.isEmpty()) {
                        end(h, level, id, f2);
                        return;
                    }
                    // room again: the stick burns out and the Combustor burns its tank; then the tank is drained
                    EnergyBus.set(core(level, id), 0);
                    for (int i = 0; i < 5; i++) {
                        second(level, f, c);
                    }
                    ((FuelTankBlockEntity) level.getBlockEntity(k)).tank().drain(100000, IFluidHandler.FluidAction.EXECUTE);
                    Waits.afterTicking(h, 70, () -> {
                        second(level, f, c);
                        String f3 = expect(level, e, id, f, c, PartStates.STARVING, PartStates.STARVING, "out of fuel: sputtering");
                        if (!f3.isEmpty()) {
                            end(h, level, id, f3);
                            return;
                        }
                        Waits.afterTicking(h, 100, () -> {
                            second(level, f, c);
                            end(h, level, id, expect(level, e, id, f, c, PartStates.OFF, PartStates.OFF, "cold: off"));
                        });
                    });
                });
            }, () -> {
                ValkyrienSkiesBridge.remove(h.getLevel(), id, true);
                h.fail("the construct never loaded");
            });
        });
    }

    /** A second of both machines, ticked by hand (a ship's block entities do not tick on the headless server). */
    private static void second(ServerLevel level, BlockPos fp, BlockPos cp) {
        for (int i = 0; i < 20; i++) {
            FireboxBlockEntity f = (FireboxBlockEntity) level.getBlockEntity(fp);
            CombustorBlockEntity c = (CombustorBlockEntity) level.getBlockEntity(cp);
            FireboxBlockEntity.serverTick(level, fp, level.getBlockState(fp), f);
            CombustorBlockEntity.serverTick(level, cp, level.getBlockState(cp), c);
        }
    }

    /** The parked construct's sync (live false) has both controllers in the states wanted. */
    /** The core's block entity now (it is loaded again with its chunk, as the machines are). */
    private static MobileCoreBlockEntity core(ServerLevel level, long id) {
        return CoreService.coreOf(level, id).orElseThrow();
    }

    private static String expect(ServerLevel level, ConstructCache.Entry e, long id, BlockPos fp, BlockPos cp,
                                 byte fireWant, byte combWant, String what) {
        FireboxBlockEntity f = (FireboxBlockEntity) level.getBlockEntity(fp);
        CombustorBlockEntity c = (CombustorBlockEntity) level.getBlockEntity(cp);
        PartStatePacket p = PartStates.snapshot(level, e, core(level, id), false, new double[0], Drive.NO_CHANNELS);
        byte fs = -9, cs = -9;
        int fThrottle = 0;
        for (int i = 0; i < p.size(); i++) {
            if (p.at()[i] == f.getBlockPos().asLong()) {
                fs = p.data()[i * PartStatePacket.WIDTH];
                fThrottle = p.data()[i * PartStatePacket.WIDTH + 1];
            } else if (p.at()[i] == c.getBlockPos().asLong()) {
                cs = p.data()[i * PartStatePacket.WIDTH];
            }
        }
        if (fs != fireWant || cs != combWant || (fireWant == PartStates.RUNNING && fThrottle <= 0)) {
            return what + ": Firebox " + fs + " (throttle " + fThrottle + "), Combustor " + cs + " " + f.status() + " " + c.status();
        }
        return "";
    }

    private static void end(GameTestHelper h, ServerLevel level, long id, String fail) {
        ValkyrienSkiesBridge.remove(level, id, true);
        Fuel.forget(id);
        if (!fail.isEmpty()) {
            h.fail(fail);
            return;
        }
        h.succeed();
    }
}
