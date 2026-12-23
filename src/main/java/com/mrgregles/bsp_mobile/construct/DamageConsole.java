package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.network.ConsoleViewPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * The Damage Control console's data (MB-15i, D93): every block of the construct the console stands on, by kind and
 * health, packed for the screen (positions from the construct's box corner, a byte of kind, a byte of health in
 * hundredths; at most {@link ConsoleViewPacket#MAX} blocks). Built only when a player has the screen open. Kinds:
 * hull, engines (engines and jets), fuel (tanks and lines), controls (the core, helms, throttles, receivers), lift
 * (balloons, floaters, wings).
 */
public final class DamageConsole {
    public static final int HULL = 0, ENGINES = 1, FUEL = 2, CONTROLS = 3, LIFT = 4, KINDS = 5;

    private DamageConsole() {}

    public static int kind(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof EngineBlock || b instanceof JetBlock || b instanceof JetPartBlock) {
            return ENGINES;
        }
        if (b instanceof FuelTankBlock || b instanceof FuelLineBlock) {
            return FUEL;
        }
        if (b instanceof MobileCoreBlock || b instanceof HelmBlock || b instanceof ThrottleBlock || b instanceof ChannelBlock || b instanceof ConsoleBlock
                || b instanceof DualThrottleBlock || b instanceof BridgeConsolePartBlock) {
            return CONTROLS;
        }
        if (b instanceof WheelBlock) {
            return ENGINES;
        }
        if (b instanceof PartBlock) {
            return LIFT;
        }
        return HULL;
    }

    /** The view of the construct whose shipyard holds {@code at}, or empty when it has no core. */
    public static Optional<ConsoleViewPacket> view(ServerLevel level, BlockPos at, boolean open) {
        Optional<ValkyrienSkiesBridge.Construct> c = ValkyrienSkiesBridge.constructAt(level, at);
        if (c.isEmpty()) {
            return Optional.empty();
        }
        long id = c.get().id();
        Optional<MobileCoreBlockEntity> core = ConstructCache.coreFor(level, id);
        if (core.isEmpty()) {
            return Optional.empty();
        }
        ConstructCache.Entry e = ConstructCache.of(level, core.get());
        long[] blocks = e.blocks();
        int n = Math.min(blocks.length, ConsoleViewPacket.MAX);
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            BlockPos p = BlockPos.of(blocks[i]);
            minX = Math.min(minX, p.getX());
            minY = Math.min(minY, p.getY());
            minZ = Math.min(minZ, p.getZ());
        }
        short[] xyz = new short[n * 3];
        byte[] kinds = new byte[n], health = new byte[n];
        for (int i = 0; i < n; i++) {
            BlockPos p = BlockPos.of(blocks[i]);
            xyz[i * 3] = (short) (p.getX() - minX);
            xyz[i * 3 + 1] = (short) (p.getY() - minY);
            xyz[i * 3 + 2] = (short) (p.getZ() - minZ);
            kinds[i] = (byte) kind(level.getBlockState(p));
            health[i] = (byte) Math.round(Health.fraction(level, core.get(), p) * 100);
        }
        return Optional.of(new ConsoleViewPacket(at, open, core.get().name(), e.unloaded(), xyz, kinds, health));
    }
}
