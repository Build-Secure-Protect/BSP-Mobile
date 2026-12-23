package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Dual Throttle's two levers (MB-50d, D294 to D299; DR19: "two levers' level, hold and channel in the block
 * entity"): for each, left (0, toward the facing's counter-clockwise side) and right (1), its level 0 to 10, HOLD, the
 * lamp's short-of-lift flag, its channel 0 to 15 and the height a HOLD keeps. Every change goes to the players tracking
 * the chunk as this block entity's own packet (never a block update, so nothing re-meshes); a client that sees a lever's
 * channel change redraws the block for the plates' colours. Twice a second, a lever on HOLD shows what the flight
 * computer runs its channel at and whether the lift falls short, as the single throttle does.
 */
public class DualThrottleBlockEntity extends BlockEntity {
    private final int[] levels = new int[2], channels = new int[2];
    private final boolean[] holds = new boolean[2], shorts = new boolean[2];
    private final double[] holdYs = new double[2];

    public DualThrottleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_DUAL_THROTTLE_ENTITY.get(), pos, state);
    }

    /**
     * The slot a lever's settings are kept in: its own, or the other side's while the block is mirrored (MB-50h, D306),
     * so a mirrored paste shows each lever's settings on the mirrored side with the saved data untouched.
     */
    private int at(int lever) {
        int i = lever == 1 ? 1 : 0;
        BlockState s = getBlockState();
        return s.hasProperty(DualThrottleBlock.MIRRORED) && s.getValue(DualThrottleBlock.MIRRORED) ? 1 - i : i;
    }

    public int level(int lever) {
        return levels[at(lever)];
    }

    public boolean hold(int lever) {
        return holds[at(lever)];
    }

    public boolean shortOf(int lever) {
        return shorts[at(lever)];
    }

    public int channel(int lever) {
        return channels[at(lever)];
    }

    public double holdY(int lever) {
        return holdYs[at(lever)];
    }

    /** Sets a lever's level (0 to 10); touching it takes it off HOLD, as the single throttle's handle does. */
    public void setLevel(int lever, int level) {
        int i = at(lever);
        levels[i] = Math.max(0, Math.min(10, level));
        holds[i] = false;
        shorts[i] = false;
        changed();
    }

    /** HOLD on (keeping {@code y}) or off. */
    public void setHold(int lever, boolean hold, double y) {
        int i = at(lever);
        if (hold && !holds[i]) {
            holdYs[i] = y;
        }
        holds[i] = hold;
        shorts[i] = false;
        changed();
    }

    public void setHoldY(int lever, double y) {
        holdYs[at(lever)] = y;
        changed();
    }

    public void setChannel(int lever, int channel) {
        channels[at(lever)] = Math.max(0, Math.min(15, channel));
        changed();
    }

    /** Saved, and sent to the players tracking the chunk (the block entity's own packet only: no re-mesh). */
    private void changed() {
        setChanged();
        if (level instanceof ServerLevel server) {
            Packet<ClientGamePacketListener> packet = getUpdatePacket();
            server.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition), false).forEach(p -> p.connection.send(packet));
        }
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, DualThrottleBlockEntity be) {
        if ((!be.holds[0] && !be.holds[1]) || level.getGameTime() % 10 != 0) {
            return;
        }
        ValkyrienSkiesBridge.constructAt(level, pos).ifPresent(c -> {
            ValkyrienSkiesBridge.DriveStats stats = ValkyrienSkiesBridge.driveStats(c.id());
            boolean shortOf = stats.liftNeeded() > stats.liftAvailable() * 1.0001 && stats.liftAvailable() > 0;
            boolean moved = false;
            for (int i = 0; i < 2; i++) {
                if (!be.holds[i]) {
                    continue;
                }
                int lvl = (int) Math.round(Math.max(0, Math.min(1, stats.channelUse()[be.channels[i]])) * 10);
                if (lvl != be.levels[i] || shortOf != be.shorts[i]) {
                    be.levels[i] = lvl;
                    be.shorts[i] = shortOf;
                    moved = true;
                }
            }
            if (moved) {
                be.changed();
            }
        });
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putIntArray("Levels", levels);
        tag.putIntArray("Channels", channels);
        tag.putByte("Holds", (byte) ((holds[0] ? 1 : 0) | (holds[1] ? 2 : 0)));
        tag.putByte("Shorts", (byte) ((shorts[0] ? 1 : 0) | (shorts[1] ? 2 : 0)));
        tag.putDouble("HoldY0", holdYs[0]);
        tag.putDouble("HoldY1", holdYs[1]);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        int c0 = channels[0], c1 = channels[1];
        int[] l = tag.getIntArray("Levels"), c = tag.getIntArray("Channels");
        for (int i = 0; i < 2; i++) {
            levels[i] = l.length > i ? Math.max(0, Math.min(10, l[i])) : 0;
            channels[i] = c.length > i ? Math.max(0, Math.min(15, c[i])) : 0;
        }
        byte h = tag.getByte("Holds"), s = tag.getByte("Shorts");
        holds[0] = (h & 1) != 0;
        holds[1] = (h & 2) != 0;
        shorts[0] = (s & 1) != 0;
        shorts[1] = (s & 2) != 0;
        holdYs[0] = tag.getDouble("HoldY0");
        holdYs[1] = tag.getDouble("HoldY1");
        if (level != null && level.isClientSide && (c0 != channels[0] || c1 != channels[1])) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8); // the plates' colours: redraw the block
        }
    }
}
