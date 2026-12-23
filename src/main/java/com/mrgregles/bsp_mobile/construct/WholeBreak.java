package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether a fixed multiblock broken through one of its fillers gives its item back (B326): its controller breaks the
 * whole on its next scheduled tick and used to drop always, so a Pressure Sphere, Heavy Power Coupling or Gearbox
 * Coupling broken by damage came back whatever the damage's drop chance rolled. Damage notes its roll here before
 * breaking a filler; the controller's tick reads it once. A filler mined by hand notes nothing: it drops as before.
 */
public final class WholeBreak {
    /** A note: the roll, and the game time it was made (B31: a note the controller's tick never read goes stale). */
    private record Note(boolean drop, long tick) {}

    /** A controller's tick comes a tick after its filler went; a note older than this was never read and means nothing. */
    static final long FRESH = 20;

    private static final Map<String, Note> DROPS = new ConcurrentHashMap<>();

    private WholeBreak() {}

    private static String key(Level level, BlockPos controller) {
        return level.dimension().location() + "@" + controller.asLong();
    }

    /** The controller of a fixed multiblock's filler at {@code pos}, or null when it is none (every family, B30). */
    public static BlockPos controllerOf(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof LiftRotorPartBlock) {
            return LiftRotorPartBlock.controllerPos(pos, s); // the Lift Rotor and the Coaxial
        }
        if (s.getBlock() instanceof DuctedFanPartBlock) {
            return DuctedFanPartBlock.controllerPos(pos, s);
        }
        if (s.getBlock() instanceof DuctedMarinePropellerPartBlock) {
            return DuctedMarinePropellerPartBlock.controllerPos(pos, s);
        }
        if (s.getBlock() instanceof AzimuthPodPartBlock) {
            return AzimuthPodPartBlock.controllerPos(pos);
        }
        if (s.getBlock() instanceof GyroPartBlock gyro) {
            return gyro.controllerPos(pos, s);
        }
        if (s.getBlock() instanceof BridgeConsolePartBlock) {
            return BridgeConsolePartBlock.controllerPos(pos, s);
        }
        if (s.getBlock() instanceof JetPartBlock jet) {
            return jet.controllerPos(pos, s); // the old Medium and Large jets
        }
        if (s.getBlock() instanceof PressureSpherePartBlock) {
            return PressureSphere.controllerPos(pos, s.getValue(PressureSphere.SLICE));
        }
        if (s.getBlock() instanceof HeavyPowerCouplingPartBlock) {
            return HeavyPowerCouplingPartBlock.controllerPos(pos, s);
        }
        if (s.hasProperty(DriveCoupling.SLICE) && s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return DriveCoupling.controllerPos(pos, s.getValue(BlockStateProperties.HORIZONTAL_FACING), s.getValue(DriveCoupling.SLICE));
        }
        return null;
    }

    /** Damage is about to break the block at {@code pos} with {@code drop}: if it is a filler, its whole drops so too. */
    public static void note(Level level, BlockPos pos, boolean drop) {
        BlockPos c = controllerOf(level, pos);
        if (c != null) {
            long now = level.getGameTime();
            if (DROPS.size() > 64) {
                DROPS.values().removeIf(n -> now - n.tick() > FRESH);
            }
            DROPS.put(key(level, c), new Note(drop, now));
        }
    }

    /** Whether the whole whose controller is at {@code controller} drops as it breaks now (true unless damage said no). */
    public static boolean drops(Level level, BlockPos controller) {
        Note n = DROPS.remove(key(level, controller));
        return n == null || n.drop() || level.getGameTime() - n.tick() > FRESH; // a stale note (its whole broke another way) means nothing
    }

    /** Forgets every note (the server stopping). */
    public static void clear() {
        DROPS.clear();
    }
}
