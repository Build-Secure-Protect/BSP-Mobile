package com.mrgregles.bsp_mobile.compat.create;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.DriveCoupling;
import com.mrgregles.bsp_mobile.construct.EnergyBus;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;
import java.util.function.Consumer;

/**
 * MB-60k: the Drive Couplings with Create loaded, aboard an assembled construct (registered by
 * {@code gametest/CreateGameTests} only when Create is loaded). A ship's block entities do not tick on the headless
 * server, so the test ticks the kinetic ones by hand, looked up by position each tick (the server loads the ship's chunk
 * again between steps). A Creative Motor at 256 RPM drives an IN coupling; an OUT coupling drives a second IN coupling.
 * It checks the speeds, the stress and capacity Create's network counts, the FE each way (IN 128 and 32 a tick, OUT 40
 * drawn, so OUT into IN loses 8 a tick: no FE from nothing, B325), an OUT coupling saved and loaded still running (B328)
 * and the wrench's flip of OUT to IN letting the pair stop.
 */
public final class CreateCouplingTests {
    private CreateCouplingTests() {}

    public static List<TestFunction> functions() {
        return List.of(test("createcouplinggametests.in_and_out_with_create_aboard_a_construct", 1600, CreateCouplingTests::inAndOut));
    }

    private static TestFunction test(String name, int ticks, Consumer<GameTestHelper> body) {
        return new TestFunction("defaultBatch", name, "bsp_mobile:empty", Rotation.NONE, ticks, 0L, true, body);
    }

    private static void inAndOut(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 3; x <= 13; x++) {
            for (int z = 10; z <= 12; z++) {
                h.setBlock(new BlockPos(x, 2, z), Blocks.OAK_PLANKS);
            }
        }
        // a Creative Motor at 256 RPM into an IN coupling; an OUT coupling into an IN coupling
        h.setBlock(new BlockPos(4, 3, 10), net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.resources.ResourceLocation("create", "creative_motor")).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        h.setBlock(new BlockPos(5, 3, 10), ModBlocks.MOBILE_DRIVE_COUPLING.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        h.setBlock(new BlockPos(4, 3, 12), ModBlocks.MOBILE_DRIVE_COUPLING.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST)
                .setValue(DriveCoupling.MODE, DriveCoupling.Mode.OUT));
        h.setBlock(new BlockPos(5, 3, 12), ModBlocks.MOBILE_DRIVE_COUPLING.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        if (h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(4, 3, 10))) instanceof CreativeMotorBlockEntity motor) {
            motor.generatedSpeed.setValue(256);
        }
        BlockPos corePos = h.absolutePos(core);
        com.mrgregles.bsp_mobile.gametest.Waits.afterTicking(h, 5, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            com.mrgregles.bsp_mobile.gametest.Waits.pollThen(h, 600,
                    () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                        BlockPos c = core(level, id).getBlockPos();
                        BlockPos motorAt = c.offset(-6, 0, 0), in = c.offset(-5, 0, 0), out = c.offset(-6, 0, 2), in2 = c.offset(-5, 0, 2);
                        List<BlockPos> all = List.of(motorAt, in, out, in2);
                        EnergyBus.set(core(level, id), EnergyBus.capacity(core(level, id)) / 2);
                        tick(level, all, 40); // the networks settle aboard
                        String fail = check(level, id, all, motorAt, in, out, in2);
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

    private static String check(ServerLevel level, long id, List<BlockPos> all, BlockPos motorAt, BlockPos in, BlockPos out, BlockPos in2) {
        if (!(level.getBlockEntity(in) instanceof CreateDriveCouplingBlockEntity cin) || !(level.getBlockEntity(out) instanceof CreateDriveCouplingBlockEntity cout)
                || !(level.getBlockEntity(in2) instanceof CreateDriveCouplingBlockEntity cin2) || !(level.getBlockEntity(motorAt) instanceof CreativeMotorBlockEntity)) {
            return "aboard: the motor and three couplings, with Create's block entities: " + level.getBlockEntity(in) + " " + level.getBlockEntity(motorAt);
        }
        // the speeds, and what Create's networks count
        if (Math.abs(cin.getSpeed()) != 256 || cin.isOverStressed() || Math.abs(cin2.getSpeed()) != MobileConfig.driveOutRpm()
                || cout.getGeneratedSpeed() != MobileConfig.driveOutRpm()) {
            return "IN turns at the motor's 256 RPM; OUT turns its shaft and the second IN at 64: " + cin.getSpeed() + " " + cin2.getSpeed() + " " + cout.getGeneratedSpeed();
        }
        float outCapacity = cout.calculateAddedStressCapacity() * MobileConfig.driveOutRpm(), inStress = cin2.calculateStressApplied() * Math.abs(cin2.getSpeed());
        if (outCapacity != MobileConfig.driveOutCapacity() || inStress != DriveCoupling.stressIn(MobileConfig.driveOutRpm()) || cin2.isOverStressed()
                || !cin2.hasNetwork() || cin2.getOrCreateNetwork().calculateCapacity() != outCapacity || cin2.getOrCreateNetwork().calculateStress() != inStress) {
            return "OUT gives 1,024 SU at 64 RPM; the IN it turns uses 16 SU a RPM, and the network counts both: " + outCapacity + " " + inStress
                    + " " + (cin2.hasNetwork() ? cin2.getOrCreateNetwork().calculateCapacity() + "/" + cin2.getOrCreateNetwork().calculateStress() : "no network");
        }
        // a second of FE: IN 128 a tick from the motor, the second IN 32, OUT draws 40: OUT into IN loses 8 a tick (B325)
        long before = EnergyBus.charge(core(level, id));
        tick(level, all, 20);
        long delta = EnergyBus.charge(core(level, id)) - before, loop = delta - 20L * DriveCoupling.feIn(256);
        if (loop != 20L * (DriveCoupling.feIn(MobileConfig.driveOutRpm()) - MobileConfig.driveOutDraw()) || loop >= 0) {
            return "a second: +2,560 from the motor's IN, and OUT into IN loses (-160): " + delta + " (loop " + loop + ")";
        }
        // B328: an OUT coupling saved and loaded again still turns its shaft
        CompoundTag saved = ((BlockEntity) level.getBlockEntity(out)).saveWithFullMetadata(); // with its id, as a chunk saves it
        BlockEntity loaded = BlockEntity.loadStatic(out, level.getBlockState(out), saved);
        if (!(loaded instanceof CreateDriveCouplingBlockEntity copy) || copy.getGeneratedSpeed() != MobileConfig.driveOutRpm()) {
            return "B328: an OUT coupling loaded again still runs: " + (loaded instanceof KineticBlockEntity k ? k.getGeneratedSpeed() : loaded);
        }
        // the wrench's flip: OUT to IN; the pair has no source, stops, and the loop draws nothing
        DriveCoupling.flip(level, out);
        tick(level, all, 20);
        before = EnergyBus.charge(core(level, id));
        tick(level, all, 20);
        delta = EnergyBus.charge(core(level, id)) - before;
        if (!(level.getBlockEntity(out) instanceof CreateDriveCouplingBlockEntity flipped) || flipped.getGeneratedSpeed() != 0
                || !(level.getBlockEntity(in2) instanceof CreateDriveCouplingBlockEntity still) || still.getSpeed() != 0 || delta != 20L * DriveCoupling.feIn(256)) {
            return "flipped to IN, the pair stops and only the motor's IN feeds the bus: " + delta;
        }
        return "";
    }

    /** {@code n} ticks of the kinetic block entities at {@code at}, each looked up by position every tick. */
    private static void tick(ServerLevel level, List<BlockPos> at, int n) {
        for (int i = 0; i < n; i++) {
            for (BlockPos p : at) {
                if (level.getBlockEntity(p) instanceof KineticBlockEntity k) {
                    k.tick();
                }
            }
        }
    }

    private static MobileCoreBlockEntity core(ServerLevel level, long id) {
        return CoreService.coreOf(level, id).orElseThrow();
    }
}
