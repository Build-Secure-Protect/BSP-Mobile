package com.mrgregles.bsp_mobile.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server to client (MB-15f): a construct's damaged blocks and their bands (1 light, 2 heavy, 3 failing) and its plated
 * blocks (MB-15g), replacing what the client had for it; empty lists clear it. Sent to the players near the construct when the bands change and every
 * ten seconds, never the health itself.
 */
public record HealthPacket(long shipId, long[] at, byte[] bands, long[] plated) {
    public static final int MAX = 4096;

    public void encode(FriendlyByteBuf buf) {
        buf.writeLong(shipId);
        int n = Math.min(MAX, Math.min(at.length, bands.length));
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeLong(at[i]);
            buf.writeByte(bands[i]);
        }
        buf.writeLongArray(plated.length > MAX ? java.util.Arrays.copyOf(plated, MAX) : plated);
    }

    public static HealthPacket decode(FriendlyByteBuf buf) {
        long id = buf.readLong();
        int n = Math.max(0, Math.min(MAX, buf.readVarInt()));
        long[] at = new long[n];
        byte[] bands = new byte[n];
        for (int i = 0; i < n; i++) {
            at[i] = buf.readLong();
            bands[i] = buf.readByte();
        }
        long[] plated = buf.readLongArray(null, MAX);
        return new HealthPacket(id, at, bands, plated);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mrgregles.bsp_mobile.client.ClientHealth.receive(this));
        ctx.get().setPacketHandled(true);
    }
}
