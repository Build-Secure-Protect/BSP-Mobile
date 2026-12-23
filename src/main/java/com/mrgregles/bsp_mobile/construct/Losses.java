package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.network.LossPacket;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Blocks a construct loses to damage (MB-21b, D158): an impact's, a blast's wreckage, or a block whose health ran out.
 * Each is noted as it breaks, with what it was, and at the end of the tick every construct's losses go to the players
 * near it in one {@link LossPacket}, so their clients throw the debris, play the break, the balloon's pop or the tank's
 * burst, and sound the alarm aboard when a part (not a plain block) was lost. Server thread.
 */
public final class Losses {
    /** What a lost block was: a plain block, one of the mod's parts, a balloon tile, a fuel tank. */
    public enum Kind { BLOCK, PART, BALLOON, TANK }

    private record Lost(long at, int state, Kind kind) {}

    private record Pending(ServerLevel level, List<Lost> lost) {}

    private static final Map<Long, Pending> PENDING = new LinkedHashMap<>();

    private Losses() {}

    /** What a block counts as when it is lost. */
    public static Kind kind(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof BalloonBlock) {
            return Kind.BALLOON;
        }
        if (b instanceof FuelTankBlock || b instanceof RenamedTankBlock || b instanceof PressureSphereBlock || b instanceof PressureSpherePartBlock) {
            return Kind.TANK;
        }
        var key = ForgeRegistries.BLOCKS.getKey(b);
        return key != null && BSPMobile.MODID.equals(key.getNamespace()) ? Kind.PART : Kind.BLOCK;
    }

    /** Notes a block about to break by damage, if it belongs to a construct (call before breaking it). */
    public static void note(ServerLevel level, BlockPos p, BlockState s) {
        if (s.isAir()) {
            return;
        }
        ValkyrienSkiesBridge.constructAt(level, p).ifPresent(c -> note(level, c.id(), p, s));
    }

    /** A rigid cell popped (MB-40g): the balloon's pop and shreds for the players near it, though its frame stays. */
    public static void pop(ServerLevel level, long shipId, BlockPos p, BlockState s) {
        List<Lost> list = PENDING.computeIfAbsent(shipId, k -> new Pending(level, new ArrayList<>())).lost();
        if (list.size() < LossPacket.MAX) {
            list.add(new Lost(p.asLong(), Block.getId(s), Kind.BALLOON));
        }
    }

    /** Notes a block of a known construct about to break by damage. */
    public static void note(ServerLevel level, long shipId, BlockPos p, BlockState s) {
        if (s.isAir()) {
            return;
        }
        List<Lost> list = PENDING.computeIfAbsent(shipId, k -> new Pending(level, new ArrayList<>())).lost();
        if (list.size() < LossPacket.MAX) {
            list.add(new Lost(p.asLong(), Block.getId(s), kind(s)));
        }
    }

    /** The construct's losses noted since the last take, as the packet its players get (empty when none). */
    public static Optional<LossPacket> take(long shipId) {
        Pending p = PENDING.remove(shipId);
        if (p == null || p.lost().isEmpty()) {
            return Optional.empty();
        }
        int n = p.lost().size();
        long[] at = new long[n];
        int[] states = new int[n];
        byte[] kinds = new byte[n];
        boolean alarm = false;
        for (int i = 0; i < n; i++) {
            Lost l = p.lost().get(i);
            at[i] = l.at();
            states[i] = l.state();
            kinds[i] = (byte) l.kind().ordinal();
            alarm |= l.kind() != Kind.BLOCK;
        }
        return Optional.of(new LossPacket(shipId, at, states, kinds, alarm));
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) {
            return;
        }
        for (Long id : new ArrayList<>(PENDING.keySet())) {
            ServerLevel level = PENDING.get(id).level();
            take(id).ifPresent(packet -> {
                BlockPos at = BlockPos.of(packet.at()[0]);
                if (level.isLoaded(at)) { // nobody tracks a chunk that is not loaded, and looking must not load it (B32)
                    MobileNetwork.CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> level.getChunkAt(at)), packet);
                }
            });
        }
    }

    public static void clear() {
        PENDING.clear();
    }
}
