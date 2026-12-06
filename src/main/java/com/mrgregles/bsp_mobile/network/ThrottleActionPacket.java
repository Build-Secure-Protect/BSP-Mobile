package com.mrgregles.bsp_mobile.network;

import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client to server (MB-19b): the Throttle screen asks for a change; within reach of the throttle only. {@code lever}
 * picks one of a Dual Throttle's two levers (MB-50d: 0 left, 1 right); a single throttle ignores it.
 */
public record ThrottleActionPacket(BlockPos pos, int lever, ThrottleBlock.Action action, int value) {

    public ThrottleActionPacket(BlockPos pos, ThrottleBlock.Action action, int value) {
        this(pos, 0, action, value);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeByte(lever);
        buf.writeEnum(action);
        buf.writeVarInt(value);
    }

    public static ThrottleActionPacket decode(FriendlyByteBuf buf) {
        return new ThrottleActionPacket(buf.readBlockPos(), buf.readByte() == 1 ? 1 : 0, buf.readEnum(ThrottleBlock.Action.class), buf.readVarInt());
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
            if (!com.mrgregles.bsp_mobile.construct.DualThrottleBlock.act(level, pos, lever, action, value)) {
                ThrottleBlock.act(level, pos, action, value);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
