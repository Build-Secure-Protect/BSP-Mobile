package com.mrgregles.bsp_mobile.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server to client (MB-21b, D158): the blocks a construct lost to damage this tick, for the debris and the sounds of
 * their breaking. Each is a shipyard position, its block state's id and what it was
 * ({@link com.mrgregles.bsp_mobile.construct.Losses.Kind}); {@code alarm} when one was a part, for the crew aboard.
 */
public record LossPacket(long shipId, long[] at, int[] states, byte[] kinds, boolean alarm) {
    public static final int MAX = 64;

    public int size() {
        return Math.min(at.length, Math.min(states.length, kinds.length));
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeLong(shipId);
        int n = Math.min(MAX, size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeLong(at[i]);
            buf.writeVarInt(states[i]);
            buf.writeByte(kinds[i]);
        }
        buf.writeBoolean(alarm);
    }

    public static LossPacket decode(FriendlyByteBuf buf) {
        long id = buf.readLong();
        int n = Math.max(0, Math.min(MAX, buf.readVarInt()));
        long[] at = new long[n];
        int[] states = new int[n];
        byte[] kinds = new byte[n];
        for (int i = 0; i < n; i++) {
            at[i] = buf.readLong();
            states[i] = buf.readVarInt();
            kinds[i] = buf.readByte();
        }
        return new LossPacket(id, at, states, kinds, buf.readBoolean());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mrgregles.bsp_mobile.client.ClientEffects.lost(this));
        ctx.get().setPacketHandled(true);
    }
}
