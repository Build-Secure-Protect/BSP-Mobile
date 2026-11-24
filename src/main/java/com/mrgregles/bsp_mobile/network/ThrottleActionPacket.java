package com.mrgregles.bsp_mobile.network;

import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client to server (MB-19b): the Throttle screen asks for a change; within reach of the throttle only. */
public record ThrottleActionPacket(BlockPos pos, ThrottleBlock.Action action, int value) {

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeEnum(action);
        buf.writeVarInt(value);
    }

    public static ThrottleActionPacket decode(FriendlyByteBuf buf) {
        return new ThrottleActionPacket(buf.readBlockPos(), buf.readEnum(ThrottleBlock.Action.class), buf.readVarInt());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || !com.mrgregles.bsp_mobile.construct.Reach.within(player, pos, com.mrgregles.bsp_mobile.construct.Reach.THROTTLE, true)) {
                return;
            }
            if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)
                    || !com.mrgregles.bsp_mobile.construct.RateLimit.THROTTLE.allow(player, level.getGameTime())) {
                return;
            }
            if (!com.mrgregles.bsp_mobile.construct.Access.mayWork(level, pos, player)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.bsp_mobile.locked_part"), true);
                return; // only those the lock admits (D159)
            }
            ThrottleBlock.act(level, pos, action, value);
        });
        ctx.get().setPacketHandled(true);
    }
}
