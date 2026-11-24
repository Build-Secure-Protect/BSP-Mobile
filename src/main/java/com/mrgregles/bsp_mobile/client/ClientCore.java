package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.network.CoreOutlinePacket;
import com.mrgregles.bsp_mobile.network.CoreViewPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The client's side of the core's screen: opens it, passes fresh views to it, and keeps the outline. The outline is
 * drawn while the screen is open; with KEEP OUTLINE on (B3) it stays after the screen closes, until the key is pressed
 * again, the core is far away, the dimension changes or the player logs out.
 */
public final class ClientCore {
    @Nullable
    private static CoreOutlinePacket outline;
    @Nullable
    private static ResourceKey<Level> outlineDimension;
    private static boolean keep;

    private ClientCore() {}

    public static void view(CoreViewPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof CoreScreen screen) {
            screen.accept(packet);
        } else if (packet.open()) {
            mc.setScreen(new CoreScreen(packet));
        }
    }

    public static void outline(CoreOutlinePacket packet) {
        outline = packet;
        Minecraft mc = Minecraft.getInstance();
        outlineDimension = mc.level == null ? null : mc.level.dimension();
    }

    @Nullable
    static CoreOutlinePacket outline() {
        return outline;
    }

    @Nullable
    static ResourceKey<Level> outlineDimension() {
        return outlineDimension;
    }

    static void clearOutline() {
        outline = null;
    }

    /** KEEP OUTLINE: whether the outline stays once the screen closes. */
    static boolean keep() {
        return keep;
    }

    static void setKeep(boolean on) {
        keep = on;
        if (!on && !(Minecraft.getInstance().screen instanceof CoreScreen)) {
            outline = null;
        }
    }
}
