package com.mrgregles.bsp_mobile.network;

import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client (MB-19g): the tank's figures ({@link FuelTankBlockEntity.Summary}) at a game time, or {@code present} false: out of reach or gone. */
public record TankViewPacket(BlockPos pos, boolean present, FuelTankBlockEntity.Summary summary, long time) {
    public static TankViewPacket of(BlockPos pos, FuelTankBlockEntity.Summary s, long time) {
        return new TankViewPacket(pos, true, s, time);
    }

    public static TankViewPacket gone(BlockPos pos) {
        return new TankViewPacket(pos, false, new FuelTankBlockEntity.Summary("", 0, 0, 0, 0, 0, 0), 0);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(present);
        buf.writeUtf(summary.fluid(), 256);
        buf.writeVarInt(summary.amount());
        buf.writeVarInt(summary.capacity());
        buf.writeDouble(summary.worth());
        buf.writeVarLong(summary.filled());
        buf.writeVarLong(summary.drained());
        buf.writeVarInt(summary.tiles());
        buf.writeVarLong(time);
    }

    public static TankViewPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean present = buf.readBoolean();
        FuelTankBlockEntity.Summary s = new FuelTankBlockEntity.Summary(buf.readUtf(256), Math.max(0, buf.readVarInt()), Math.max(0, buf.readVarInt()),
                buf.readDouble(), buf.readVarLong(), buf.readVarLong(), Math.max(0, buf.readVarInt()));
        return new TankViewPacket(pos, present, s, buf.readVarLong());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mrgregles.bsp_mobile.client.TankScreen.receive(this));
        ctx.get().setPacketHandled(true);
    }
}
