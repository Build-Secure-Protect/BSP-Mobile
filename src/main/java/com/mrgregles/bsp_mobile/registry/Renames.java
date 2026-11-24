package com.mrgregles.bsp_mobile.registry;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.RenamedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.registries.ForgeRegistry;
import net.minecraftforge.registries.RegisterEvent;

import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Ids that changed (DR19's id list, section 4). An old item id stays an alias of its new item, so stacks in
 * inventories and chests keep their items with no missing-ids prompt. Blocks cannot be aliased the same way (lookups by
 * name, as chunks and structure files use, do not follow aliases, and a world that saved an alias keeps it), so an old
 * block id stays registered as a stand-in that becomes its new block: the tank's through its block entity's first tick
 * ({@code RenamedTankBlock}), the others ({@link RenamedBlock}) when set down and when their chunk loads, a few chunks a
 * tick. Append only.
 */
public final class Renames {
    /** Old item path to new item path. */
    public static final Map<String, String> IDS = Map.of(
            "mobile_fuel_tank", "mobile_fuel_tank_t1", // MB-17b
            "mobile_balloon", "mobile_balloon_t1", // MB-17c
            "mobile_wing", "mobile_wing_t1", // MB-17d
            "mobile_floater", "mobile_pontoon_t1", // MB-17e
            "mobile_jet_engine", "mobile_small_jet_t3", // MB-20k
            "mobile_helm", "mobile_helm_t1", // MB-22h (D165)
            "mobile_throttle", "mobile_throttle_t1",
            "mobile_fuel_line", "mobile_fuel_line_t1"
    );
    /** Chunks loaded with a stand-in in them, renewed on the server thread. */
    private static final Queue<Pending> PENDING = new ConcurrentLinkedQueue<>();
    private static final int CHUNKS_PER_TICK = 8;

    private record Pending(ResourceKey<Level> dim, ChunkPos at) {}

    private Renames() {}

    public static void onRegister(RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.ITEM)) {
            if (event.getForgeRegistry() instanceof ForgeRegistry<?> registry) {
                IDS.forEach((from, to) -> registry.addAlias(id(from), id(to)));
            }
        }
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(BSPMobile.MODID, path);
    }

    /** A chunk loaded: when any section may hold a stand-in, it is looked at on the next server ticks. */
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) {
            return;
        }
        for (LevelChunkSection section : chunk.getSections()) {
            if (!section.hasOnlyAir() && section.getStates().maybeHas(Renames::stale)) {
                PENDING.add(new Pending(level.dimension(), chunk.getPos()));
                return;
            }
        }
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        for (int i = 0; i < CHUNKS_PER_TICK && !PENDING.isEmpty(); i++) {
            Pending p = PENDING.poll();
            ServerLevel level = event.getServer().getLevel(p.dim());
            if (level != null && level.hasChunk(p.at().x, p.at().z)) {
                renew(level, level.getChunk(p.at().x, p.at().z));
            }
        }
    }

    /** True for a block that changes when found: a stand-in under an old id, or an old Medium or Large jet (MB-20k). */
    public static boolean stale(BlockState s) {
        return s.getBlock() instanceof com.mrgregles.bsp_mobile.construct.Renamed
                || (s.getBlock() instanceof com.mrgregles.bsp_mobile.construct.JetBlock jet && jet.size() != com.mrgregles.bsp_mobile.construct.JetSize.SMALL);
    }

    /** Renews every stand-in in a loaded chunk; returns how many. */
    public static int renew(ServerLevel level, LevelChunk chunk) {
        int n = 0;
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.getStates().maybeHas(Renames::stale)) {
                continue;
            }
            int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState s = section.getBlockState(x, y, z);
                        BlockPos at = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
                        if (s.getBlock() instanceof com.mrgregles.bsp_mobile.construct.Renamed r) {
                            r.renew(level, at, s); // any stand-in under an old id (MB-17c, MB-20k, MB-22h)
                            n++;
                        } else if (s.getBlock() instanceof com.mrgregles.bsp_mobile.construct.JetBlock jet && jet.size() != com.mrgregles.bsp_mobile.construct.JetSize.SMALL
                                && jet.toBuilt(level, at, s)) {
                            n++;
                        }
                    }
                }
            }
        }
        return n;
    }
}
