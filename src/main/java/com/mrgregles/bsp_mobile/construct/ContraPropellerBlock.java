package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * The Contra-rotating Air Propeller T2 (MB-30b, DS28; D205 to D210; a stand-in look until the hand-over: D142): an Air
 * Propeller with two 5-wide discs turning opposite ways, one in the hub's plane and one a block in front of it (the way
 * it pulls), with the front disc's middle cell, where its second hub turns (D207). Both must stay clear of the hull. It
 * pushes {@code parts.propellerContraThrust} at sea level with a 3-tile engine, less with a smaller one, and its engine
 * burns more a tile so its push per fuel is the Heavy's (D205). No propeller twists a construct, so it cancels nothing
 * (D206). T2: a quarter tougher than a T1 (D169).
 */
public class ContraPropellerBlock extends AirPropellerBlock {
    public ContraPropellerBlock() {
        super(true, 2);
    }

    @Override
    public int needs() {
        return 3;
    }

    @Override
    public double thrust() {
        return 1000 * MobileConfig.partsPropellerContraThrust();
    }

    /** Its engine's burn a tile against the plain rate: its thrust a tile over the Heavy T1's thrust a tile (D205). */
    @Override
    public double burn() {
        double perTile = MobileConfig.partsPropellerHeavyThrust() / 2;
        return perTile <= 0 ? 1 : thrust() / (1000 * perTile * needs());
    }

    /** Both discs (D207): the Heavy's round disc round the hub, and the same disc a block in front with its middle cell. */
    @Override
    public List<BlockPos> sweep(BlockPos pos, Direction facing) {
        List<BlockPos> back = super.sweep(pos, facing);
        BlockPos front = pos.relative(facing);
        List<BlockPos> out = new ArrayList<>(back);
        out.add(front);
        out.addAll(super.sweep(front, facing));
        return out;
    }
}
