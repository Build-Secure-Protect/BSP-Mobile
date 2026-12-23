package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A grown part tile's dye channel (MB-17c, MB-17f; DR19: grown parts keep it out of blockstate), the same for its whole
 * box; sent to clients for the part's colour. One class, a block entity type per family.
 */
public class PartChannelEntity extends BlockEntity implements Channels.Holder {
    private int channel = Channels.HELM;
    /** STEER and REV for a grown part that carries them ({@link Steering.Switched}; D166). */
    private boolean steer, rev;

    protected PartChannelEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** The Mobile Engine's tiles. */
    public static class Engine extends PartChannelEntity {
        public Engine(BlockPos pos, BlockState state) {
            super(ModBlocks.MOBILE_ENGINE_ENTITY.get(), pos, state);
        }
    }

    /** The Lift Fan's tiles (MB-20j). */
    public static class LiftFan extends PartChannelEntity {
        public LiftFan(BlockPos pos, BlockState state) {
            super(ModBlocks.MOBILE_LIFT_FAN_ENTITY.get(), pos, state);
        }
    }

    /** The Built Jet's tiles (MB-20h). */
    public static class BuiltJet extends PartChannelEntity {
        /** Where the jet's Combustion Chamber sits (B27): {@link #SEAT} on the one tile it was fitted to, {@link #CARRIES} on
         * the jet's other tiles, {@link #NONE} with no chamber or in a save from before. */
        public static final byte NONE = 0, SEAT = 1, CARRIES = 2;
        private byte chamber = NONE;

        public BuiltJet(BlockPos pos, BlockState state) {
            super(ModBlocks.MOBILE_BUILT_JET_ENTITY.get(), pos, state);
        }

        public byte chamber() {
            return chamber;
        }

        public void setChamber(byte mark) {
            if (chamber != mark) {
                chamber = mark;
                setChanged();
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            if (chamber != NONE) {
                tag.putByte("ChamberSeat", chamber);
            }
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            chamber = tag.getByte("ChamberSeat");
        }
    }

    /** The Paddlewheel's tiles (MB-20c). */
    public static class Paddlewheel extends PartChannelEntity {
        public Paddlewheel(BlockPos pos, BlockState state) {
            super(ModBlocks.MOBILE_PADDLEWHEEL_ENTITY.get(), pos, state);
        }
    }

    /** Gives every tile of a box the channel most of them had (ties: the lowest). */
    public static void agree(Level level, List<BlockPos> cells) {
        Map<Integer, Integer> votes = new HashMap<>();
        for (BlockPos p : cells) {
            if (level.getBlockEntity(p) instanceof Channels.Holder h) {
                votes.merge(h.channel(), 1, Integer::sum);
            }
        }
        int channel = votes.entrySet().stream().max(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(e -> -e.getKey()))
                .map(Map.Entry::getKey).orElse(Channels.HELM);
        for (BlockPos p : cells) {
            if (level.getBlockEntity(p) instanceof Channels.Holder h && h.channel() != channel) {
                h.setChannel(channel);
            }
        }
    }

    @Override
    public int channel() {
        return channel;
    }

    @Override
    public void setChannel(int channel) {
        int c = Math.max(0, Math.min(Channels.HELM, channel));
        if (c == this.channel) {
            return;
        }
        this.channel = c;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public boolean steer() {
        return steer;
    }

    public boolean rev() {
        return rev;
    }

    /** Sets STEER ({@code steerSwitch}) or REV, sent to clients for the wrench's pop-up. */
    public void setSwitch(boolean steerSwitch, boolean on) {
        if ((steerSwitch ? steer : rev) == on) {
            return;
        }
        if (steerSwitch) {
            steer = on;
        } else {
            rev = on;
        }
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Channel", channel);
        if (steer) {
            tag.putBoolean("Steer", true);
        }
        if (rev) {
            tag.putBoolean("Rev", true);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        channel = tag.contains("Channel") ? Math.max(0, Math.min(Channels.HELM, tag.getInt("Channel"))) : Channels.HELM;
        steer = tag.getBoolean("Steer");
        rev = tag.getBoolean("Rev");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** New colour on the client: the tile is drawn again. */
    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt) {
        super.onDataPacket(net, pkt);
        if (level != null && level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }
}
