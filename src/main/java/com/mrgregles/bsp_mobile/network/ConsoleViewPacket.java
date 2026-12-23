package com.mrgregles.bsp_mobile.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server to client (MB-15i): the Damage Control screen's data, sent when it opens and every two seconds while open
 * (the client asks). {@code xyz} three shorts a block from the box's corner, {@code kinds} and {@code health} (0 to 100)
 * a byte each. {@code unloaded}: a part of the construct is not loaded, and the blocks here are only the rest (D177).
 */
public record ConsoleViewPacket(BlockPos pos, boolean open, String name, boolean unloaded, short[] xyz, byte[] kinds, byte[] health) {
    public static final int MAX = 8000;

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(open);
        buf.writeUtf(name, 64);
        buf.writeBoolean(unloaded);
        int n = Math.min(MAX, kinds.length);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeShort(xyz[i * 3]);
            buf.writeShort(xyz[i * 3 + 1]);
            buf.writeShort(xyz[i * 3 + 2]);
            buf.writeByte(kinds[i]);
            buf.writeByte(health[i]);
        }
    }

    public static ConsoleViewPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean();
        String name = buf.readUtf(64);
        boolean unloaded = buf.readBoolean();
        int n = Math.max(0, Math.min(MAX, buf.readVarInt()));
        short[] xyz = new short[n * 3];
        byte[] kinds = new byte[n], health = new byte[n];
        for (int i = 0; i < n; i++) {
            xyz[i * 3] = buf.readShort();
            xyz[i * 3 + 1] = buf.readShort();
            xyz[i * 3 + 2] = buf.readShort();
            kinds[i] = buf.readByte();
            health[i] = buf.readByte();
        }
        return new ConsoleViewPacket(pos, open, name, unloaded, xyz, kinds, health);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mrgregles.bsp_mobile.client.DamageConsoleScreen.receive(this));
        ctx.get().setPacketHandled(true);
    }
}
