package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.Construct;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Save and paste (D60): a construct's blocks and block entities, core and helms included, as a vanilla structure file
 * under {@code config/bsp_mobile/constructs/<name>.nbt}; pasting sets them down at a target and assembles them into a
 * new construct owned by the admin, parked. Admin tools and the GameTests' fixtures.
 */
public final class Blueprints {
    private static final Path DIR = FMLPaths.CONFIGDIR.get().resolve(BSPMobile.MODID).resolve("constructs");

    private Blueprints() {}

    public record Saved(String name, int blocks) {}

    /**
     * What became of a paste (D182). {@code reason} is empty when it was assembled as {@code shipId}; else it is one of the
     * constants below, or the assembly's own refusal ({@link CoreService.Outcome#reason()}). {@code standing} is where the
     * blocks were left standing unassembled (the core, or the box's lowest corner without one), null when none were set down.
     */
    public record Pasted(long shipId, @Nullable BlockPos corePos, int blocks, String reason, @Nullable BlockPos standing) {
        public static final String NO_FILE = "no_file", UNREADABLE = "unreadable", EMPTY = "empty", NO_CORE_SAVED = "no_core_saved";
        /** No room for it (D184): nothing was set down. */
        public static final String HEIGHT = "outside_world", NOT_LOADED = "place_not_loaded", BLOCKED = "blocked";

        public boolean ok() {
            return reason.isEmpty();
        }

        static Pasted refused(String reason, @Nullable BlockPos standing) {
            return new Pasted(0, null, 0, reason, standing);
        }
    }

    public static Path file(String name) {
        return DIR.resolve(name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_") + ".nbt");
    }

    public static List<String> names() {
        List<String> out = new ArrayList<>();
        if (!Files.isDirectory(DIR)) {
            return out;
        }
        try (Stream<Path> s = Files.list(DIR)) {
            s.filter(p -> p.toString().endsWith(".nbt")).forEach(p -> out.add(p.getFileName().toString().replaceAll("\\.nbt$", "")));
        } catch (IOException ignored) {
            // an unreadable folder lists nothing
        }
        out.sort(String::compareTo);
        return out;
    }

    /** Writes the construct's shipyard box as a structure file; the core's name and tier travel in its block entity. */
    public static Optional<Saved> save(ServerLevel level, long shipId, String name) {
        Construct c = ValkyrienSkiesBridge.construct(level.getServer(), shipId).orElse(null);
        if (c == null || c.shipyardMin() == null || c.shipyardMax() == null) {
            return Optional.empty();
        }
        Vec3i size = c.shipyardMax().subtract(c.shipyardMin());
        StructureTemplate t = new StructureTemplate();
        t.fillFromWorld(level, c.shipyardMin(), size, true, Blocks.STRUCTURE_VOID);
        CompoundTag tag = t.save(new CompoundTag());
        int blocks = 0;
        for (int x = 0; x < size.getX(); x++) {
            for (int y = 0; y < size.getY(); y++) {
                for (int z = 0; z < size.getZ(); z++) {
                    if (!level.getBlockState(c.shipyardMin().offset(x, y, z)).isAir()) {
                        blocks++;
                    }
                }
            }
        }
        tag.putInt("MobileBlocks", blocks);
        try {
            Files.createDirectories(DIR);
            NbtIo.writeCompressed(tag, file(name).toFile());
        } catch (IOException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: could not save construct {} as {}", shipId, name, e);
            return Optional.empty();
        }
        return Optional.of(new Saved(name, blocks));
    }

    /** The file's own air leaves whatever is in its place alone (D184). */
    private static final BlockIgnoreProcessor NO_AIR = new BlockIgnoreProcessor(List.of(Blocks.AIR, Blocks.CAVE_AIR, Blocks.VOID_AIR, Blocks.STRUCTURE_VOID, Blocks.STRUCTURE_BLOCK));

    /** Where a saved construct's blocks go with its lowest corner at {@code at}: every cell of the file that is not air. */
    private static List<BlockPos> cells(ServerLevel level, CompoundTag tag, BlockPos at) {
        ListTag palette = tag.getList("palette", Tag.TAG_COMPOUND);
        boolean[] solid = new boolean[palette.size()];
        for (int i = 0; i < solid.length; i++) {
            BlockState s = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(i));
            solid[i] = !s.isAir() && !s.is(Blocks.STRUCTURE_VOID) && !s.is(Blocks.STRUCTURE_BLOCK);
        }
        List<BlockPos> out = new ArrayList<>();
        ListTag blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag b = blocks.getCompound(i);
            int state = b.getInt("state");
            ListTag pos = b.getList("pos", Tag.TAG_INT);
            if (state >= 0 && state < solid.length && solid[state]) {
                out.add(at.offset(pos.getInt(0), pos.getInt(1), pos.getInt(2)));
            }
        }
        return out;
    }

    /**
     * Why there is no room for these blocks, or null when there is (D184): one would be above or below the world, part of
     * the file's box is not loaded (it is never loaded to look), or one would replace a block that is not air, a liquid
     * or replaceable, as grass is.
     */
    @Nullable
    private static String noRoom(ServerLevel level, BlockPos at, Vec3i size, List<BlockPos> cells) {
        for (BlockPos p : cells) {
            if (level.isOutsideBuildHeight(p)) {
                return Pasted.HEIGHT;
            }
        }
        for (int x = at.getX() >> 4; x <= at.getX() + size.getX() - 1 >> 4; x++) {
            for (int z = at.getZ() >> 4; z <= at.getZ() + size.getZ() - 1 >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return Pasted.NOT_LOADED;
                }
            }
        }
        for (BlockPos p : cells) {
            BlockState there = level.getBlockState(p);
            if (!there.isAir() && !(there.getBlock() instanceof LiquidBlock) && !there.canBeReplaced()) {
                return Pasted.BLOCKED;
            }
        }
        return null;
    }

    /**
     * Sets a saved construct down with its lowest corner at {@code at}, gives its core to {@code owner}, and assembles it
     * parked. Without room for it nothing is set down (D184); refused by the assembly, the blocks set down stay.
     */
    public static Pasted paste(ServerLevel level, String name, BlockPos at, ServerPlayer owner) {
        Path f = file(name);
        if (!Files.isRegularFile(f)) {
            return Pasted.refused(Pasted.NO_FILE, null);
        }
        CompoundTag tag;
        try {
            tag = NbtIo.readCompressed(f.toFile());
        } catch (IOException e) {
            BSPMobile.LOGGER.error("BSP-Mobile: could not read the saved construct {}", name, e);
            return Pasted.refused(Pasted.UNREADABLE, null);
        }
        StructureTemplate t = new StructureTemplate();
        t.load(level.holderLookup(Registries.BLOCK), tag);
        List<BlockPos> cells = cells(level, tag, at);
        if (cells.isEmpty()) {
            return Pasted.refused(Pasted.EMPTY, null);
        }
        String noRoom = noRoom(level, at, t.getSize(), cells);
        if (noRoom != null) {
            return Pasted.refused(noRoom, null);
        }
        if (!t.placeInWorld(level, at, at, new StructurePlaceSettings().addProcessor(NO_AIR), level.getRandom(), 2)) {
            return Pasted.refused(Pasted.EMPTY, null);
        }
        BlockPos corePos = null;
        for (BlockPos p : cells) {
            if (level.getBlockEntity(p) instanceof MobileCoreBlockEntity be) {
                be.setOwner(owner.getUUID(), owner.getGameProfile().getName());
                be.setShipId(0);
                corePos = p;
                break;
            }
        }
        if (corePos == null) {
            return Pasted.refused(Pasted.NO_CORE_SAVED, at);
        }
        CoreService.Outcome out = CoreService.assemble(level, corePos);
        return new Pasted(out.ok() ? out.shipId() : 0, corePos, tag.getInt("MobileBlocks"), out.reason(), out.ok() ? null : corePos);
    }
}
