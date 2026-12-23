package com.mrgregles.bsp_mobile.network;

import com.mrgregles.bsp_mobile.construct.DamageConsole;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Client to server (MB-15i): the Damage Control screen is open at {@code pos}; send it fresh data (within reach only). */
public record ConsoleRequestPacket(BlockPos pos) {

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
    }

    public static ConsoleRequestPacket decode(FriendlyByteBuf buf) {
        return new ConsoleRequestPacket(buf.readBlockPos());
    }

    /** A Damage Control console, or a Bridge Console's right desk, which opens the same view (MB-50f, B13). */
    public static boolean console(net.minecraft.world.level.block.state.BlockState s) {
        return s.getBlock() instanceof com.mrgregles.bsp_mobile.construct.ConsoleBlock
                || s.getBlock() instanceof com.mrgregles.bsp_mobile.construct.BridgeConsolePartBlock
                && s.getValue(com.mrgregles.bsp_mobile.construct.BridgeConsolePartBlock.SLICE) == com.mrgregles.bsp_mobile.construct.BridgeConsolePartBlock.RIGHT;
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || !(player.level() instanceof net.minecraft.server.level.ServerLevel level) || !level.isLoaded(pos)
                    || !console(level.getBlockState(pos))) {
                return;
            }
            if (!com.mrgregles.bsp_mobile.construct.RateLimit.CONSOLE.allow(player, level.getGameTime())) {
                return; // one every 30 ticks a player, shared with opening the console (MB-16b, MB-22b)
            }
            if (!com.mrgregles.bsp_mobile.construct.Reach.within(player, pos, com.mrgregles.bsp_mobile.construct.Reach.CONSOLE, false)) {
                return;
            }
            DamageConsole.view(level, pos, false).ifPresent(v -> MobileNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), v));
        });
        ctx.get().setPacketHandled(true);
    }
}
