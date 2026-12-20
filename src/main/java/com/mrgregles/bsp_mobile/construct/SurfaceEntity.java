package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A control surface tile's swing for the renderer (MB-40a, DR12, D244), and a flap's channel (MB-40d): the deflection, -1 to 1 (a flap's lowering 0 to 1), which the box's
 * controller carries. It is sent to the players tracking the chunk as the block entity's data packet only, never as a
 * block update (no re-mesh), and only when {@link Surfaces#syncDue} says so. Not saved: a loaded surface stands at
 * the centre until its helm swings it.
 */
public class SurfaceEntity extends BlockEntity implements Channels.Holder {
    private float deflection;
    /** A flap's dye channel (D265), the same across its box; the other surfaces keep the helm's. */
    private int channel = Channels.HELM;
    /** The game time it was last sent (server side). */
    private long sentAt = Long.MIN_VALUE / 2;

    public SurfaceEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_SURFACE_ENTITY.get(), pos, state);
    }

    public float deflection() {
        return deflection;
    }

    @Override
    public int channel() {
        return channel;
    }

    /** Sets the channel, saved and sent with a block update so the hinge's colour is drawn again (rare: a dye or the wrench). */
    @Override
    public void setChannel(int channel) {
        int c = Math.max(0, Math.min(Channels.HELM, channel));
        if (c == this.channel) {
            return;
        }
        this.channel = c;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (channel != Channels.HELM) {
            tag.putInt("Channel", channel);
        }
    }

    public long sentAt() {
        return sentAt;
    }

    /** Sets the swing and sends it to the players near it (server side). */
    public void send(ServerLevel level, float value, long now) {
        deflection = Math.max(-1, Math.min(1, value));
        sentAt = now;
        ClientboundBlockEntityDataPacket pkt = ClientboundBlockEntityDataPacket.create(this);
        for (ServerPlayer p : level.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition), false)) {
            p.connection.send(pkt);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = saveWithoutMetadata();
        tag.putFloat("Deflection", deflection);
        return tag;
    }

    /** The update tag and the data packet land here on the client; a saved tile has none and stands at the centre. */
    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        deflection = Math.max(-1, Math.min(1, tag.getFloat("Deflection")));
        channel = tag.contains("Channel") ? Math.max(0, Math.min(Channels.HELM, tag.getInt("Channel"))) : Channels.HELM;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
