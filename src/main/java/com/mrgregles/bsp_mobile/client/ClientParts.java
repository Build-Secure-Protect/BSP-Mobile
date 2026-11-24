package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.PartStates;
import com.mrgregles.bsp_mobile.network.PartStatePacket;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * What the server last said each construct's parts and machines are doing (MB-17a, DR12, DR14), for the renderers and
 * models: {@link #at(BlockPos)} by a block's shipyard position, {@link #live(long)} per construct. Values come at most
 * four times a second, so a renderer eases toward them itself. Forgotten on leaving a world and after twenty seconds
 * without word (the server sends every five).
 */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, value = Dist.CLIENT)
public final class ClientParts {
    /**
     * One block's state ({@link PartStates#OFF} and the rest) and values: a part's throttle (-0.5 to 1), channel value (0 to
     * 1, or -0.01 on the helm's keys), deflection (-1 to 1) and spin (0 to 1); a tank's level (0 to 1) as {@code a}; the
     * fuel's id for a tank or line, or null.
     */
    public record Part(int state, float a, float b, float c, float d, @Nullable String fluid) {
        public float throttle() {
            return a;
        }

        public float spin() {
            return d;
        }
    }

    private record Snapshot(PartStatePacket packet, Long2IntOpenHashMap index, long at) {}

    private static final Map<Long, Snapshot> CONSTRUCTS = new HashMap<>();
    private static final Long2LongOpenHashMap OWNER = new Long2LongOpenHashMap();
    private static final int FORGET = 400;
    private static Level seen;
    private static long ticks;

    private ClientParts() {}

    public static void receive(PartStatePacket p) {
        drop(p.shipId());
        Long2IntOpenHashMap index = new Long2IntOpenHashMap();
        for (int i = 0; i < p.size(); i++) {
            index.put(p.at()[i], i);
            OWNER.put(p.at()[i], p.shipId());
        }
        CONSTRUCTS.put(p.shipId(), new Snapshot(p, index, ticks));
    }

    private static void drop(long id) {
        Snapshot old = CONSTRUCTS.remove(id);
        if (old != null) {
            for (long at : old.packet().at()) {
                if (OWNER.get(at) == id) {
                    OWNER.remove(at);
                }
            }
        }
    }

    /** The block's state as last sent, or null (not aboard a construct, or nothing heard yet). */
    @Nullable
    public static Part at(BlockPos pos) {
        long key = pos.asLong();
        if (!OWNER.containsKey(key)) {
            return null;
        }
        Snapshot s = CONSTRUCTS.get(OWNER.get(key));
        if (s == null || !s.index().containsKey(key)) {
            return null;
        }
        PartStatePacket p = s.packet();
        int o = s.index().get(key) * PartStatePacket.WIDTH;
        byte[] d = p.data();
        int fuel = d[o + 2];
        String fluid = fuel >= 0 && fuel < p.fluids().length ? p.fluids()[fuel] : null;
        return new Part(d[o], d[o + 1] / 100f, d[o + 2] / 100f, d[o + 3] / 100f, d[o + 4] / 100f, fluid);
    }

    /** Every construct's last packet, by ship id (the sounds, MB-21a). */
    public static Map<Long, PartStatePacket> all() {
        Map<Long, PartStatePacket> out = new HashMap<>();
        CONSTRUCTS.forEach((id, s) -> out.put(id, s.packet()));
        return out;
    }

    /** True when the construct is assembled and not parked, as last sent. */
    public static boolean live(long shipId) {
        Snapshot s = CONSTRUCTS.get(shipId);
        return s != null && s.packet().live();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != seen) {
            CONSTRUCTS.clear();
            OWNER.clear();
            seen = mc.level;
        }
        ticks++;
        if (ticks % 100 == 0) {
            CONSTRUCTS.entrySet().stream().filter(e -> ticks - e.getValue().at() > FORGET).map(Map.Entry::getKey).toList().forEach(ClientParts::drop);
        }
    }
}
