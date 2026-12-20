package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** A Pressure Sphere filler's block entity (MB-60i): holds nothing, hands buckets and pipes the controller's fuel. */
public class PressureSpherePartBlockEntity extends BlockEntity {
    public PressureSpherePartBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_PRESSURE_SPHERE_PART_ENTITY.get(), pos, state);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER && level != null && getBlockState().hasProperty(PressureSphere.SLICE)) {
            BlockPos ctrl = PressureSphere.controllerPos(worldPosition, getBlockState().getValue(PressureSphere.SLICE));
            if (level.getBlockEntity(ctrl) instanceof FuelTankBlockEntity tank) {
                return tank.getCapability(cap, side);
            }
        }
        return super.getCapability(cap, side);
    }
}
