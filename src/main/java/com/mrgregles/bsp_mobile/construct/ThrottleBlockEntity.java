package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The throttle's memory: the height a HOLD keeps (saved), and twice a second while holding, the handle and the lamp
 * set from what the flight computer runs the channel's parts at and whether the lift falls short.
 */
public class ThrottleBlockEntity extends BlockEntity {
    private double holdY;

    public ThrottleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_THROTTLE_ENTITY.get(), pos, state);
    }

    public double holdY() {
        return holdY;
    }

    public void setHoldY(double y) {
        this.holdY = y;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS); // the screen's target
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, ThrottleBlockEntity be) {
        if (!state.getValue(ThrottleBlock.HOLD) || level.getGameTime() % 10 != 0) {
            return;
        }
        ValkyrienSkiesBridge.constructAt(level, pos).ifPresent(c -> {
            ValkyrienSkiesBridge.DriveStats stats = ValkyrienSkiesBridge.driveStats(c.id());
            int ch = state.getValue(Channels.CONTROL_CHANNEL);
            int lvl = (int) Math.round(Math.max(0, Math.min(1, stats.channelUse()[ch])) * 10);
            boolean shortOf = stats.liftNeeded() > stats.liftAvailable() * 1.0001 && stats.liftAvailable() > 0;
            if (lvl != state.getValue(ThrottleBlock.LEVEL) || shortOf != state.getValue(ThrottleBlock.SHORT)) {
                level.setBlock(pos, state.setValue(ThrottleBlock.LEVEL, lvl).setValue(ThrottleBlock.SHORT, shortOf), 2); // a redraw only: no recount (MB-16d)
            }
        });
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble("HoldY", holdY);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        holdY = tag.getDouble("HoldY");
    }
}
