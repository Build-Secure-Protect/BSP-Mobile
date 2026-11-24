package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartStates;
import com.mrgregles.bsp_mobile.network.PartStatePacket;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-17a: the state sync. A part is off on a parked construct, starving without fuel, running with a throttle, idle
 * without; a packet goes out when it changes and every five seconds; an assembled construct's engine, tank and line
 * are listed with their throttle, level, fuel and flow, and read back whole.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class PartStateGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_parts_state_follows_the_construct_its_fuel_and_its_throttle(GameTestHelper h) {
        if (PartStates.state(false, false, 1) != PartStates.OFF || PartStates.state(true, true, 1) != PartStates.STARVING
                || PartStates.state(true, false, 0.5) != PartStates.RUNNING || PartStates.state(true, false, -0.3) != PartStates.RUNNING
                || PartStates.state(true, false, 0) != PartStates.IDLE) {
            h.fail("off when parked, starving without fuel, running at any throttle (backward too), idle at none");
            return;
        }
        PartStatePacket a = new PartStatePacket(7, true, new String[0], new long[]{1}, new byte[]{2, 50, -1, 0, 50});
        PartStatePacket same = new PartStatePacket(7, true, new String[0], new long[]{1}, new byte[]{2, 50, -1, 0, 50});
        PartStatePacket moved = new PartStatePacket(7, true, new String[0], new long[]{1}, new byte[]{2, 60, -1, 0, 60});
        if (PartStates.due(a, 100, same, 105) || !PartStates.due(a, 100, moved, 105) || !PartStates.due(a, 100, same, 100 + PartStates.RESEND)) {
            h.fail("sent when it changes or every " + PartStates.RESEND + " ticks, not otherwise");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void a_constructs_engine_tank_and_line_are_listed_and_read_back(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10), engine = core.west(), tank = engine.north(), line = tank.north();
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(engine, ModBlocks.MOBILE_ENGINE.get());
        h.setBlock(tank, ModBlocks.MOBILE_FUEL_TANK.get());
        h.setBlock(line, ModBlocks.MOBILE_FUEL_LINE.get());
        FuelTankBlockEntity t = (FuelTankBlockEntity) level.getBlockEntity(h.absolutePos(tank));
        t.tank().fill(new FluidStack(Fluids.LAVA, t.tank().getCapacity() / 2), IFluidHandler.FluidAction.EXECUTE);
        BlockPos corePos = h.absolutePos(core);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome out = CoreService.assemble(level, corePos);
            if (!out.ok()) {
                h.fail("assembly refused: " + out.reason());
                return;
            }
            long id = out.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
                ConstructCache.Entry e = ConstructCache.of(level, be);
                BlockPos eng = be.getBlockPos().west(), tk = eng.north(), ln = tk.north();
                PartStatePacket live = PartStates.snapshot(level, e, be, true, new double[]{1.0}, Drive.NO_CHANNELS);
                PartStatePacket parked = PartStates.snapshot(level, e, be, false, new double[0], Drive.NO_CHANNELS);
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                live.encode(buf);
                PartStatePacket back = PartStatePacket.decode(buf);
                boolean present = PartStates.current(level, id).isPresent();
                ValkyrienSkiesBridge.remove(level, id, true);
                String fail = check(live, eng, tk, ln, true);
                if (fail.isEmpty()) {
                    fail = check(parked, eng, tk, ln, false);
                }
                if (fail.isEmpty() && (!back.same(live) || !present)) {
                    fail = "the packet reads back the same, and the server has one for the construct: " + back.same(live) + " " + present;
                }
                if (!fail.isEmpty()) {
                    h.fail(fail);
                    return;
                }
                h.succeed();
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the construct never loaded");
            });
        });
    }

    /** The engine running at full on the helm's keys (or off), the tank half full of lava, the line flowing (or not). */
    private static String check(PartStatePacket p, BlockPos engine, BlockPos tank, BlockPos line, boolean live) {
        int e = -1, t = -1, l = -1;
        for (int i = 0; i < p.size(); i++) {
            long at = p.at()[i];
            e = at == engine.asLong() ? i : e;
            t = at == tank.asLong() ? i : t;
            l = at == line.asLong() ? i : l;
        }
        if (e < 0 || t < 0 || l < 0 || p.size() != 3 || p.live() != live) {
            return "three entries, the engine, the tank and the line, and the construct " + (live ? "live" : "parked") + ": " + p.size();
        }
        byte[] d = p.data();
        int w = PartStatePacket.WIDTH;
        boolean engineOk = live ? d[e * w] == PartStates.RUNNING && d[e * w + 1] == 100 && d[e * w + 2] == -1 && d[e * w + 4] == 100
                : d[e * w] == PartStates.OFF && d[e * w + 1] == 0 && d[e * w + 4] == 0;
        boolean tankOk = d[t * w] == PartStates.IDLE && d[t * w + 1] == 50 && d[t * w + 2] == 0 && p.fluids().length == 1 && p.fluids()[0].equals("minecraft:lava");
        boolean lineOk = d[l * w] == (live ? PartStates.RUNNING : PartStates.OFF) && d[l * w + 2] == 0;
        if (!engineOk || !tankOk || !lineOk) {
            return (live ? "live: " : "parked: ") + "engine " + engineOk + ", tank " + tankOk + ", line " + lineOk + " " + java.util.Arrays.toString(d);
        }
        return "";
    }
}
