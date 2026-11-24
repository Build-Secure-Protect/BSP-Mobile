package com.mrgregles.bsp_mobile.network;

import com.mrgregles.bsp_mobile.BSPMobile;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** The mod's channel: {@code bsp_mobile:main}. The server decides, the client displays. Packet ids are positional: append only. */
public final class MobileNetwork {
    private static final String PROTOCOL = "18";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(BSPMobile.MODID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private MobileNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(CoreViewPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CoreViewPacket::encode).decoder(CoreViewPacket::decode).consumerMainThread(CoreViewPacket::handle).add();
        CHANNEL.messageBuilder(CoreOutlinePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CoreOutlinePacket::encode).decoder(CoreOutlinePacket::decode).consumerMainThread(CoreOutlinePacket::handle).add();
        CHANNEL.messageBuilder(CoreActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CoreActionPacket::encode).decoder(CoreActionPacket::decode).consumerMainThread(CoreActionPacket::handle).add();
        CHANNEL.messageBuilder(HealthPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HealthPacket::encode).decoder(HealthPacket::decode).consumerMainThread(HealthPacket::handle).add();
        CHANNEL.messageBuilder(ConsoleViewPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ConsoleViewPacket::encode).decoder(ConsoleViewPacket::decode).consumerMainThread(ConsoleViewPacket::handle).add();
        CHANNEL.messageBuilder(ConsoleRequestPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ConsoleRequestPacket::encode).decoder(ConsoleRequestPacket::decode).consumerNetworkThread(ConsoleRequestPacket::handle).add();
        CHANNEL.messageBuilder(PartStatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PartStatePacket::encode).decoder(PartStatePacket::decode).consumerMainThread(PartStatePacket::handle).add();
        CHANNEL.messageBuilder(WrenchActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WrenchActionPacket::encode).decoder(WrenchActionPacket::decode).consumerNetworkThread(WrenchActionPacket::handle).add();
        CHANNEL.messageBuilder(ThrottleActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ThrottleActionPacket::encode).decoder(ThrottleActionPacket::decode).consumerNetworkThread(ThrottleActionPacket::handle).add();
        CHANNEL.messageBuilder(HudPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HudPacket::encode).decoder(HudPacket::decode).consumerMainThread(HudPacket::handle).add();
        CHANNEL.messageBuilder(OverlayPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OverlayPacket::encode).decoder(OverlayPacket::decode).consumerMainThread(OverlayPacket::handle).add();
        CHANNEL.messageBuilder(TankRequestPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TankRequestPacket::encode).decoder(TankRequestPacket::decode).consumerNetworkThread(TankRequestPacket::handle).add();
        CHANNEL.messageBuilder(TankViewPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TankViewPacket::encode).decoder(TankViewPacket::decode).consumerMainThread(TankViewPacket::handle).add();
        CHANNEL.messageBuilder(LossPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(LossPacket::encode).decoder(LossPacket::decode).consumerMainThread(LossPacket::handle).add();
    }
}
