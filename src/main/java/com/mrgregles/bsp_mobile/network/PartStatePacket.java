package com.mrgregles.bsp_mobile.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.Arrays;
import java.util.function.Supplier;

/**
 * Server to client (MB-17a, DR12, DR14): what a construct's moving parts and machines are doing, for their renderers
 * and models, replacing what the client had for it. {@code live}: assembled and not parked. {@code fluids}: the fuels
 * named by the entries. Each entry is a block (packed shipyard position) and {@link #WIDTH} bytes, read through
 * {@link com.mrgregles.bsp_mobile.construct.PartStates}: a state, then four values whose meaning is the block's own.
 * Never the parts' forces or the fuel's amounts.
 */
public record PartStatePacket(long shipId, boolean live, String[] fluids, long[] at, byte[] data) {
    public static final int MAX = 4096, MAX_FLUIDS = 64, WIDTH = 5;

    public int size() {
        return Math.min(at.length, data.length / WIDTH);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeLong(shipId);
        buf.writeBoolean(live);
        int f = Math.min(MAX_FLUIDS, fluids.length);
        buf.writeVarInt(f);
        for (int i = 0; i < f; i++) {
            buf.writeUtf(fluids[i], 256);
        }
        int n = Math.min(MAX, size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeLong(at[i]);
        }
        buf.writeBytes(data, 0, n * WIDTH);
    }

    public static PartStatePacket decode(FriendlyByteBuf buf) {
        long id = buf.readLong();
        boolean live = buf.readBoolean();
        int f = Math.max(0, Math.min(MAX_FLUIDS, buf.readVarInt()));
        String[] fluids = new String[f];
        for (int i = 0; i < f; i++) {
            fluids[i] = buf.readUtf(256);
        }
        int n = Math.max(0, Math.min(MAX, buf.readVarInt()));
        long[] at = new long[n];
        for (int i = 0; i < n; i++) {
            at[i] = buf.readLong();
        }
        byte[] data = new byte[n * WIDTH];
        buf.readBytes(data);
        return new PartStatePacket(id, live, fluids, at, data);
    }

    /** True when another packet says the same (nothing to send). */
    public boolean same(PartStatePacket o) {
        return o != null && o.shipId == shipId && o.live == live && Arrays.equals(o.fluids, fluids) && Arrays.equals(o.at, at) && Arrays.equals(o.data, data);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mrgregles.bsp_mobile.client.ClientParts.receive(this));
        ctx.get().setPacketHandled(true);
    }
}
