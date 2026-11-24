package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

/**
 * The fuel tank under its old id, {@code mobile_fuel_tank} (MB-17b): what an older world, saved construct or
 * structure file holds. It keeps its fuel in a tank's block entity and, on its first server tick, becomes the T1 tank
 * with that fuel, joining any tanks beside it. Block lookups by name do not follow registry aliases, so the old id has
 * to stay a block. Not in the creative tab and drops nothing (it never lasts a tick in play).
 */
public class RenamedTankBlock extends BaseEntityBlock {
    /** The old gauge, read from old saves and ignored. */
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 4);

    public RenamedTankBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(SoundType.METAL).noLootTable());
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FuelTankBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlocks.MOBILE_FUEL_TANK_ENTITY.get(), (lvl, pos, st, be) -> renew(lvl, pos, be));
    }

    /** Becomes the T1 tank, keeping its fuel. */
    public static void renew(Level level, BlockPos pos, FuelTankBlockEntity old) {
        CompoundTag fuel = old.saveWithoutMetadata();
        level.setBlock(pos, ModBlocks.MOBILE_FUEL_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof FuelTankBlockEntity tank) {
            tank.load(fuel);
            tank.setChanged();
        }
    }
}
