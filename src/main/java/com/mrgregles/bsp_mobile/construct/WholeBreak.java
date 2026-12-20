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
    private static final Map<String, Boolean> DROPS = new ConcurrentHashMap<>();

    private WholeBreak() {}

    private static String key(Level level, BlockPos controller) {
        return level.dimension().location() + "@" + controller.asLong();
    }

    /** The controller of a Stream F multiblock's filler at {@code pos}, or null when it is none. */
    public static BlockPos controllerOf(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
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
            DROPS.put(key(level, c), drop);
        }
    }

    /** Whether the whole whose controller is at {@code controller} drops as it breaks now (true unless damage said no). */
    public static boolean drops(Level level, BlockPos controller) {
        Boolean d = DROPS.remove(key(level, controller));
        return d == null || d;
    }

    /** Forgets every note (the server stopping). */
    public static void clear() {
        DROPS.clear();
    }
}
