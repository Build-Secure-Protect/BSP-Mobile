package com.mrgregles.bsp_mobile.network;

import com.mrgregles.bsp_mobile.construct.Wrench;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client to server (MB-19a): the wrench pop-up asks for an action on the part at {@code pos}; the server checks everything. */
public record WrenchActionPacket(BlockPos pos, Wrench.Action action, int value) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeEnum(action);
        buf.writeVarInt(value);
    }

    public static WrenchActionPacket decode(FriendlyByteBuf buf) {
        return new WrenchActionPacket(buf.readBlockPos(), buf.readEnum(Wrench.Action.class), buf.readVarInt());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || !com.mrgregles.bsp_mobile.construct.RateLimit.WRENCH.allow(player, player.level().getGameTime())) {
                return;
            }
            Component why = Wrench.apply(player, pos, action, value);
            if (why != null) {
                player.displayClientMessage(why, true);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
