package com.mrgregles.bsp_mobile.network;

import com.mrgregles.bsp_mobile.construct.HelmHud;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to the player at a helm: the Helm HUD's figures ({@link HelmHud.Figures}) and its warning bits (MB-19e). */
public record HudPacket(float fill, float minutes, float burn, int starved, float lift, float speed, float climb, float ground,
                        float strain, float rough, int warnings) {
    public static HudPacket of(HelmHud.Figures f, int warnings) {
        return new HudPacket((float) f.fill(), (float) f.minutes(), (float) f.burn(), f.starved(), (float) f.lift(), (float) f.speed(),
                (float) f.climb(), (float) f.ground(), (float) f.strain(), (float) f.rough(), warnings);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeFloat(fill);
        buf.writeFloat(minutes);
        buf.writeFloat(burn);
        buf.writeVarInt(starved);
        buf.writeFloat(lift);
        buf.writeFloat(speed);
        buf.writeFloat(climb);
        buf.writeFloat(ground);
        buf.writeFloat(strain);
        buf.writeFloat(rough);
        buf.writeVarInt(warnings);
    }

    public static HudPacket decode(FriendlyByteBuf buf) {
        return new HudPacket(buf.readFloat(), buf.readFloat(), buf.readFloat(), Math.max(0, buf.readVarInt()), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mrgregles.bsp_mobile.client.HelmHudOverlay.accept(this));
        ctx.get().setPacketHandled(true);
    }
}
