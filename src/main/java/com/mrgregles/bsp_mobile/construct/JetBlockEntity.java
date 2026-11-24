package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The controller's block entity: nothing saved, only the client's fan animation (D80) and the render box of the whole
 * engine, so the renderer draws while any cell of a multiblock is in view.
 */
public class JetBlockEntity extends BlockEntity {
    private double angle;
    private double rate;
    private double lastTime = Double.NaN;

    public JetBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_JET_ENTITY.get(), pos, state);
    }

    public JetSize size() {
        return getBlockState().getBlock() instanceof JetBlock jet ? jet.size() : JetSize.SMALL;
    }

    public Direction facing() {
        return getBlockState().hasProperty(JetBlock.FACING) ? getBlockState().getValue(JetBlock.FACING) : Direction.NORTH;
    }

    public Direction roll() {
        return getBlockState().hasProperty(JetBlock.ROLL) ? getBlockState().getValue(JetBlock.ROLL) : Direction.NORTH;
    }

    /**
     * Advances the fan: {@code time} in ticks (game time plus the partial tick), {@code target} the wanted spin in turns
     * a second. The spin eases toward it (a spool of about two thirds of a second). Returns the fan's angle in radians.
     */
    public double advance(double time, double target) {
        if (Double.isNaN(lastTime)) {
            lastTime = time;
        }
        double dt = Math.max(0, Math.min(5, time - lastTime)) / 20.0;
        lastTime = time;
        rate += (target - rate) * Math.min(1, dt * 1.5);
        angle = (angle + rate * 2 * Math.PI * dt) % (2 * Math.PI);
        return angle;
    }

    /** The fan's present spin, turns a second. */
    public double rate() {
        return rate;
    }

    @Override
    public AABB getRenderBoundingBox() {
        JetSize size = size();
        Direction facing = facing(), roll = roll();
        AABB box = new AABB(worldPosition);
        for (int i = 1; i < size.blocks(); i++) {
            box = box.minmax(new AABB(size.cell(worldPosition, i, facing, roll)));
        }
        return box.inflate(0.5);
    }
}
