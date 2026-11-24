package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.network.HealthPacket;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Sends the damaged blocks' bands to the players near each construct (MB-15f, the lag survey's L7): twice a second for
 * constructs whose bands changed, every ten seconds for every damaged one (for players who came near since). The
 * players near are those the shipyard chunk of its core is sent to.
 */
public final class HealthSync {
    private HealthSync() {}

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        int tick = event.getServer().getTickCount();
        boolean all = tick % 200 == 0;
        if (!all && (tick % 10 != 0 || Health.CHANGED.isEmpty())) {
            return;
        }
        List<Long> ids = new ArrayList<>(Health.CHANGED);
        Health.CHANGED.clear();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (long id : all ? ConstructCache.known() : ids) {
                ConstructCache.knownCore(level, id).ifPresent(core -> {
                    if (all && core.healthLost().isEmpty() && core.plated().isEmpty() && !ids.contains(id)) {
                        return;
                    }
                    MobileNetwork.CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> level.getChunkAt(core.getBlockPos())), packet(level, core));
                });
            }
        }
    }

    static HealthPacket packet(ServerLevel level, MobileCoreBlockEntity core) {
        Long2FloatOpenHashMap lost = core.healthLost();
        long[] at = new long[lost.size()];
        byte[] bands = new byte[lost.size()];
        int n = 0;
        for (var e : lost.long2FloatEntrySet()) {
            BlockPos where = core.at(e.getLongKey());
            int band = Health.band(Health.fraction(level, core, where));
            if (band > 0) {
                at[n] = where.asLong();
                bands[n++] = (byte) band;
            }
        }
        return new HealthPacket(core.shipId(), java.util.Arrays.copyOf(at, n), java.util.Arrays.copyOf(bands, n),
                core.plated().longStream().map(k -> core.at(k).asLong()).toArray());
    }
}
