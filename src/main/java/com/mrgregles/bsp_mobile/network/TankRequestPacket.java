package com.mrgregles.bsp_mobile.network;

import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Client to server (MB-19g): the tank's screen asks for its figures, twice a second while it is open; within reach only. */
public record TankRequestPacket(BlockPos pos) {

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
    }

    public static TankRequestPacket decode(FriendlyByteBuf buf) {
        return new TankRequestPacket(buf.readBlockPos());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || !player.level().isLoaded(pos)
                    || !com.mrgregles.bsp_mobile.construct.RateLimit.TANK.allow(player, player.level().getGameTime())) {
                return;
            }
            boolean near = com.mrgregles.bsp_mobile.construct.Reach.within(player, pos, com.mrgregles.bsp_mobile.construct.Reach.TANK, true);
            TankViewPacket view = near && player.level().getBlockEntity(pos) instanceof FuelTankBlockEntity tank
                    ? TankViewPacket.of(pos, tank.summary(), player.level().getGameTime())
                    : TankViewPacket.gone(pos);
            MobileNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view);
        });
        ctx.get().setPacketHandled(true);
    }
}
