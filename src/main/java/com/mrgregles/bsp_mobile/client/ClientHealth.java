package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.network.HealthPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * The damaged blocks' bands as the server last sent them (MB-15f, D92), per construct, with its plated blocks (MB-15g):
 * the damage overlay, the plating and the effects pass ({@link ClientEffects}, MB-21b) read them. Forgotten on leaving a
 * world.
 */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, value = Dist.CLIENT)
public final class ClientHealth {
    private static final Map<Long, HealthPacket> CONSTRUCTS = new HashMap<>();
    private static Level seen;

    private ClientHealth() {}

    public static void receive(HealthPacket p) {
        if (p.at().length == 0 && p.plated().length == 0) {
            CONSTRUCTS.remove(p.shipId());
        } else {
            CONSTRUCTS.put(p.shipId(), p);
        }
    }

    /** The constructs' bands and plating as last sent (the plating's renderer reads it). */
    static java.util.Collection<HealthPacket> all() {
        return CONSTRUCTS.values();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END && seen != mc.level) {
            CONSTRUCTS.clear();
            seen = mc.level;
        }
    }
}
