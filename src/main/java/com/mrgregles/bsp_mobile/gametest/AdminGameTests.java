package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.Blueprints;
import com.mrgregles.bsp_mobile.construct.Constructs;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

/** MB-8: the caps, save and paste, and the admin command's list and remove. */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class AdminGameTests {
    private static final int TIMEOUT = 600;

    private static MobileCoreBlockEntity build(GameTestHelper h, BlockPos core) {
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(core.below(), Blocks.STONE_BRICKS);
        h.setBlock(core.east(), Blocks.STONE_BRICKS);
        return (MobileCoreBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(core));
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_per_player_cap_refuses_a_second_construct(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer owner = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        MobileCoreBlockEntity first = build(h, new BlockPos(5, 3, 5));
        MobileCoreBlockEntity second = build(h, new BlockPos(15, 3, 15));
        first.setOwner(owner.getUUID(), owner.getGameProfile().getName());
        second.setOwner(owner.getUUID(), owner.getGameProfile().getName());
        BlockPos firstPos = h.absolutePos(new BlockPos(5, 3, 5)), secondPos = h.absolutePos(new BlockPos(15, 3, 15));
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, firstPos);
            if (!a.ok()) {
                h.fail("the first assembly must go through: " + a.reason());
                return;
            }
            Waits.pollThen(h, TIMEOUT, () -> CoreService.coreOf(level, a.shipId()).isPresent(), () -> {
                int before = MobileConfig.LIMIT_PER_PLAYER.get();
                CoreService.Outcome b;
                try {
                    MobileConfig.LIMIT_PER_PLAYER.set(1); // set and restored within this tick
                    b = CoreService.assemble(level, secondPos);
                } finally {
                    MobileConfig.LIMIT_PER_PLAYER.set(before);
                }
                ValkyrienSkiesBridge.remove(level, a.shipId(), true);
                if (b.ok()) {
                    ValkyrienSkiesBridge.remove(level, b.shipId(), true);
                    h.fail("a second construct for the same owner must be refused by the cap");
                    return;
                }
                if (!b.reason().equals("limit_player")) {
                    h.fail("the refusal must name the player cap: " + b.reason());
                    return;
                }
                h.succeed();
            }, () -> h.fail("the first construct never formed"));
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 2000)
    public void save_and_paste_make_a_working_copy(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer admin = MockPlayers.serverPlayer(h, GameType.CREATIVE);
        MobileCoreBlockEntity core = build(h, new BlockPos(5, 3, 5));
        core.setName("Blueprint Test");
        core.setTier(2);
        BlockPos corePos = h.absolutePos(new BlockPos(5, 3, 5));
        BlockPos pasteAt = h.absolutePos(new BlockPos(14, 2, 14));
        String name = "gametest_copy_" + (System.nanoTime() % 100000);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, TIMEOUT, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false), () -> {
                Optional<Blueprints.Saved> saved = Blueprints.save(level, id, name);
                ValkyrienSkiesBridge.remove(level, id, true);
                if (saved.isEmpty() || saved.get().blocks() != 3 || !Blueprints.names().contains(name)) {
                    try {
                        java.nio.file.Files.deleteIfExists(com.mrgregles.bsp_mobile.construct.Blueprints.file(name)); // no file left behind (MB-22g)
                    } catch (java.io.IOException ignored) {
                        // the file is gone or never was
                    }
                    h.fail("the save must hold the three blocks and be listed: " + saved + " " + Blueprints.names());
                    return;
                }
                Blueprints.Pasted pasted = Blueprints.paste(level, name, pasteAt, admin);
                try {
                    java.nio.file.Files.deleteIfExists(com.mrgregles.bsp_mobile.construct.Blueprints.file(name));
                } catch (java.io.IOException ignored) {
                    // the file is gone or never was
                }
                if (!pasted.ok() || pasted.shipId() == 0 || pasted.standing() != null || pasted.blocks() != 3) {
                    h.fail("the paste must set the blocks down and assemble them: " + pasted);
                    return;
                }
                long copy = pasted.shipId();
                Waits.pollThen(h, TIMEOUT, () -> CoreService.coreOf(level, copy).map(be -> be.shipId() == copy).orElse(false), () -> {
                    MobileCoreBlockEntity be = CoreService.coreOf(level, copy).orElseThrow();
                    boolean good = be.name().equals("Blueprint Test") && be.tier() == 2 && admin.getUUID().equals(be.owner())
                            && ValkyrienSkiesBridge.construct(level.getServer(), copy).map(ValkyrienSkiesBridge.Construct::parked).orElse(false);
                    ValkyrienSkiesBridge.remove(level, copy, true);
                    if (!good) {
                        h.fail("the copy must keep the name and tier, belong to the admin and be parked: " + be.name() + " " + be.tier() + " " + be.owner());
                        return;
                    }
                    h.succeed();
                }, () -> {
                    ValkyrienSkiesBridge.remove(level, copy, true);
                    h.fail("the pasted construct never formed");
                });
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the construct never formed");
            });
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 2000)
    public void the_command_lists_a_construct_and_sets_it_down(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        build(h, new BlockPos(10, 3, 10));
        BlockPos corePos = h.absolutePos(new BlockPos(10, 3, 10));
        BlockPos brick = h.absolutePos(new BlockPos(10, 2, 10));
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, TIMEOUT, () -> level.getBlockState(brick).isAir() && CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false), () -> {
                boolean listed = Constructs.all(server).stream().anyMatch(e -> e.id() == id);
                int rows = server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "mobile list");
                if (!listed || rows < 1) {
                    ValkyrienSkiesBridge.remove(level, id, true);
                    h.fail("the construct must be listed: listed " + listed + ", rows " + rows);
                    return;
                }
                CoreService.coreOf(level, id).ifPresent(be -> com.mrgregles.bsp_mobile.construct.ConstructCache.of(level, be)); // the cache knows it
                int done = server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "mobile remove " + id);
                Waits.pollThen(h, TIMEOUT, () -> ValkyrienSkiesBridge.construct(server, id).isEmpty(), () -> {
                    if (done != 1 || !level.getBlockState(brick).is(Blocks.STONE_BRICKS) || !(level.getBlockEntity(corePos) instanceof MobileCoreBlockEntity be) || be.isAssembled()) {
                        h.fail("remove must set the blocks back down with the core unassembled: " + done + " " + level.getBlockState(brick));
                        return;
                    }
                    if (com.mrgregles.bsp_mobile.construct.ConstructCache.peek(id).isPresent()) {
                        h.fail("remove forgets the construct, as the release key does (MB-22b)");
                        return;
                    }
                    h.succeed();
                }, () -> {
                    ValkyrienSkiesBridge.remove(level, id, true);
                    h.fail("remove did not take the construct away");
                });
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the construct never formed");
            });
        });
    }

    /** Writes the blocks in a box of the world as a saved construct, the way {@link Blueprints#save} does. */
    private static void write(ServerLevel level, BlockPos from, net.minecraft.core.Vec3i size, String name) throws java.io.IOException {
        StructureTemplate t = new StructureTemplate();
        t.fillFromWorld(level, from, size, true, Blocks.STRUCTURE_VOID);
        java.nio.file.Files.createDirectories(Blueprints.file(name).getParent());
        NbtIo.writeCompressed(t.save(new CompoundTag()), Blueprints.file(name).toFile());
    }

    /** Runs {@code /mobile paste} as this player and gives back everything it answered. */
    private static String paste(ServerPlayer admin, String name) {
        StringBuilder said = new StringBuilder();
        CommandSource ear = new CommandSource() {
            @Override
            public void sendSystemMessage(Component c) {
                said.append(c.getString()).append('\n');
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        admin.server.getCommands().performPrefixedCommand(admin.createCommandSourceStack().withSource(ear).withPermission(4), "mobile paste " + name);
        return said.toString().strip();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void a_refused_paste_says_why_and_where_its_blocks_stand(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer admin = MockPlayers.serverPlayer(h, GameType.CREATIVE);
        String name = "gametest_refused_" + (System.nanoTime() % 100000);
        // the command pastes one above the block four ahead of the eyes: looking south from here
        Vec3 stand = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(10, 3, 5)));
        admin.moveTo(stand.x, stand.y, stand.z, 0, 0);
        BlockPos at = BlockPos.containing(admin.getEyePosition().add(admin.getLookAngle().scale(4))).above();
        String where = at.getX() + ", " + at.getY() + ", " + at.getZ();
        BlockPos source = h.absolutePos(new BlockPos(3, 3, 3));
        Waits.afterTicking(h, 1, () -> {
            String wrong = "";
            try {
                // no file
                wrong = check(wrong, "a missing file", paste(admin, name), "No saved construct named " + name + ".");
                // a file that is no structure
                java.nio.file.Files.createDirectories(Blueprints.file(name).getParent());
                java.nio.file.Files.writeString(Blueprints.file(name), "not a structure");
                wrong = check(wrong, "an unreadable file", paste(admin, name), name + " was not pasted. Its file could not be read.");
                // blocks without a core: they stand where they were set down
                level.setBlockAndUpdate(source, Blocks.STONE_BRICKS.defaultBlockState());
                write(level, source, new net.minecraft.core.Vec3i(1, 1, 1), name);
                wrong = check(wrong, "a file without a core", paste(admin, name),
                        name + " was not assembled. Its file holds no Mobile Core. Its blocks are still standing at " + where + ".");
                if (wrong.isEmpty() && !level.getBlockState(at).is(Blocks.STONE_BRICKS)) {
                    wrong = "the blocks must stand where the message says";
                }
                level.removeBlock(at, false); // else there is no room for the next (D184)
                // a core alone: the assembly refuses with the core screen's line, and the core stands, the admin's
                level.setBlockAndUpdate(source, ModBlocks.MOBILE_CORE.get().defaultBlockState());
                write(level, source, new net.minecraft.core.Vec3i(1, 1, 1), name);
                wrong = check(wrong, "a core alone", paste(admin, name),
                        name + " was not assembled. Nothing touches the core. Its blocks are still standing at " + where + ".");
                if (wrong.isEmpty() && !(level.getBlockEntity(at) instanceof MobileCoreBlockEntity be && !be.isAssembled() && admin.getUUID().equals(be.owner()))) {
                    wrong = "the core must stand unassembled, the admin's: " + level.getBlockState(at);
                }
                level.removeBlock(at, false);
                // above the world: nothing is set down, so the message names no place
                Blueprints.Pasted high = Blueprints.paste(level, name, at.atY(level.getMaxBuildHeight()), admin);
                if (wrong.isEmpty() && (high.ok() || !high.reason().equals(Blueprints.Pasted.HEIGHT) || high.standing() != null)) {
                    wrong = "above the world there is no room, with nothing standing: " + high;
                }
            } catch (java.io.IOException e) {
                wrong = "the test's file could not be written: " + e;
            } finally {
                try {
                    java.nio.file.Files.deleteIfExists(Blueprints.file(name)); // no file left behind (MB-22g)
                } catch (java.io.IOException ignored) {
                    // the file is gone or never was
                }
            }
            if (wrong.isEmpty()) {
                h.succeed();
            } else {
                h.fail(wrong);
            }
        });
    }

    /** Every block state in a box, to tell whether a refused paste changed anything. */
    private static java.util.List<net.minecraft.world.level.block.state.BlockState> states(ServerLevel level, BlockPos from, BlockPos to) {
        return BlockPos.betweenClosedStream(from, to).map(p -> level.getBlockState(p)).toList();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void a_paste_without_room_changes_no_block(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer admin = MockPlayers.serverPlayer(h, GameType.CREATIVE);
        String name = "gametest_room_" + (System.nanoTime() % 100000);
        Vec3 stand = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(10, 3, 5)));
        admin.moveTo(stand.x, stand.y, stand.z, 0, 0);
        BlockPos at = BlockPos.containing(admin.getEyePosition().add(admin.getLookAngle().scale(4))).above();
        BlockPos source = h.absolutePos(new BlockPos(3, 3, 3));
        // three high and three wide: bricks below, the core on the middle one, air in the other cells
        for (int x = 0; x < 3; x++) {
            level.setBlockAndUpdate(source.offset(x, 0, 0), Blocks.STONE_BRICKS.defaultBlockState());
        }
        level.setBlockAndUpdate(source.offset(1, 1, 0), ModBlocks.MOBILE_CORE.get().defaultBlockState());
        Waits.afterTicking(h, 1, () -> {
            String wrong = "";
            try {
                write(level, source, new net.minecraft.core.Vec3i(3, 3, 1), name);
                // the last of its bricks would land on a chest
                BlockPos chest = at.offset(2, 0, 0);
                level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
                var before = states(level, at.offset(-1, -1, -1), at.offset(4, 4, 2));
                wrong = check(wrong, "a block in the way", paste(admin, name), name + " was not pasted. There isn't room: other blocks are in the way.");
                if (wrong.isEmpty() && !before.equals(states(level, at.offset(-1, -1, -1), at.offset(4, 4, 2)))) {
                    wrong = "a paste refused for a block in the way must change none";
                }
                level.removeBlock(chest, false);
                // the core would be above the world, the bricks still in it; then the bricks below it
                for (int y : new int[]{level.getMaxBuildHeight() - 1, level.getMinBuildHeight() - 1}) {
                    BlockPos edge = at.atY(y);
                    BlockPos low = edge.atY(Math.max(y - 1, level.getMinBuildHeight())), high = edge.offset(2, 0, 0).atY(Math.min(y + 2, level.getMaxBuildHeight() - 1));
                    before = states(level, low, high);
                    Blueprints.Pasted p = Blueprints.paste(level, name, edge, admin);
                    if (wrong.isEmpty() && (p.ok() || !p.reason().equals(Blueprints.Pasted.HEIGHT) || p.standing() != null || !before.equals(states(level, low, high)))) {
                        wrong = "past the edge of the world at " + y + " it must refuse and change nothing: " + p;
                    }
                }
                Vec3 up = new Vec3(stand.x, level.getMaxBuildHeight() - 3, stand.z);
                admin.moveTo(up.x, up.y, up.z, 0, 0);
                wrong = check(wrong, "the top of the world", paste(admin, name), name + " was not pasted. Part of it would be above or below the world.");
                // far away, where nothing is loaded, its last column in the next chunk: refused, and nothing loaded to look
                BlockPos far = new BlockPos((at.getX() >> 4) * 16 + 16 * 400 + 14, at.getY(), at.getZ());
                admin.moveTo(far.getX() + 0.5, stand.y, far.getZ() - 4 + 0.5, 0, 0);
                wrong = check(wrong, "a place not loaded", paste(admin, name), name + " was not pasted. Part of the place isn't loaded yet. Move closer, or wait.");
                if (wrong.isEmpty() && (level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) != null || level.hasChunk(far.getX() >> 4, far.getZ() >> 4))) {
                    wrong = "a refused paste must not load the place";
                }
            } catch (java.io.IOException e) {
                wrong = "the test's file could not be written: " + e;
            } finally {
                try {
                    java.nio.file.Files.deleteIfExists(Blueprints.file(name)); // no file left behind (MB-22g)
                } catch (java.io.IOException ignored) {
                    // the file is gone or never was
                }
            }
            if (wrong.isEmpty()) {
                h.succeed();
            } else {
                h.fail(wrong);
            }
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void a_paste_into_water_and_grass_works_and_its_air_clears_nothing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer admin = MockPlayers.serverPlayer(h, GameType.CREATIVE);
        String name = "gametest_water_" + (System.nanoTime() % 100000);
        BlockPos source = h.absolutePos(new BlockPos(3, 3, 3)), at = h.absolutePos(new BlockPos(10, 4, 10));
        for (int x = 0; x < 3; x++) {
            level.setBlockAndUpdate(source.offset(x, 0, 0), Blocks.STONE_BRICKS.defaultBlockState());
        }
        level.setBlockAndUpdate(source.offset(1, 1, 0), ModBlocks.MOBILE_CORE.get().defaultBlockState());
        Waits.afterTicking(h, 1, () -> {
            Blueprints.Pasted pasted;
            BlockPos kept = at.offset(1, 4, 0); // in a cell the file holds as air, too far up to touch the rest
            try {
                write(level, source, new net.minecraft.core.Vec3i(3, 5, 1), name);
                int quiet = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
                level.setBlock(at, Blocks.WATER.defaultBlockState(), quiet);
                level.setBlock(at.offset(1, 0, 0), Blocks.SEAGRASS.defaultBlockState(), quiet);
                level.setBlock(at.offset(2, 0, 0), Blocks.GRASS.defaultBlockState(), quiet);
                level.setBlock(at.offset(1, 1, 0), Blocks.WATER.defaultBlockState(), quiet);
                level.setBlock(kept, Blocks.GOLD_BLOCK.defaultBlockState(), quiet);
                pasted = Blueprints.paste(level, name, at, admin);
            } catch (java.io.IOException e) {
                h.fail("the test's file could not be written: " + e);
                return;
            } finally {
                try {
                    java.nio.file.Files.deleteIfExists(Blueprints.file(name)); // no file left behind (MB-22g)
                } catch (java.io.IOException ignored) {
                    // the file is gone or never was
                }
            }
            boolean gold = level.getBlockState(kept).is(Blocks.GOLD_BLOCK);
            level.removeBlock(kept, false);
            if (!pasted.ok() || !gold) {
                if (pasted.ok()) {
                    ValkyrienSkiesBridge.remove(level, pasted.shipId(), true);
                }
                h.fail("water, seagrass and grass give way, and the file's air clears nothing: " + pasted + ", kept " + gold);
                return;
            }
            Waits.pollThen(h, TIMEOUT, () -> CoreService.coreOf(level, pasted.shipId()).map(be -> be.shipId() == pasted.shipId()).orElse(false), () -> {
                BlockPos core = CoreService.coreOf(level, pasted.shipId()).orElseThrow().getBlockPos();
                boolean whole = true;
                for (int x = -1; x <= 1; x++) {
                    whole &= level.getBlockState(core.offset(x, -1, 0)).is(Blocks.STONE_BRICKS);
                }
                ValkyrienSkiesBridge.remove(level, pasted.shipId(), true);
                if (whole) {
                    h.succeed();
                } else {
                    h.fail("all three bricks must be aboard");
                }
            }, () -> {
                ValkyrienSkiesBridge.remove(level, pasted.shipId(), true);
                h.fail("the pasted construct never formed");
            });
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void a_paste_that_assembles_says_so(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer admin = MockPlayers.serverPlayer(h, GameType.CREATIVE);
        String name = "gametest_said_" + (System.nanoTime() % 100000);
        Vec3 stand = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(10, 3, 5)));
        admin.moveTo(stand.x, stand.y, stand.z, 0, 0);
        BlockPos source = h.absolutePos(new BlockPos(3, 3, 3));
        level.setBlockAndUpdate(source, Blocks.STONE_BRICKS.defaultBlockState());
        level.setBlockAndUpdate(source.above(), ModBlocks.MOBILE_CORE.get().defaultBlockState());
        Waits.afterTicking(h, 1, () -> {
            String said;
            try {
                write(level, source, new net.minecraft.core.Vec3i(1, 2, 1), name);
                said = paste(admin, name);
            } catch (java.io.IOException e) {
                h.fail("the test's file could not be written: " + e);
                return;
            } finally {
                try {
                    java.nio.file.Files.deleteIfExists(Blueprints.file(name)); // no file left behind (MB-22g)
                } catch (java.io.IOException ignored) {
                    // the file is gone or never was
                }
            }
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(name + " pasted as construct #(\\d+) .*parked\\.").matcher(said);
            if (!m.matches()) {
                h.fail("the paste must assemble and say so: " + said);
                return;
            }
            long id = Long.parseLong(m.group(1));
            Waits.pollThen(h, TIMEOUT, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false), () -> {
                ValkyrienSkiesBridge.remove(level, id, true);
                h.succeed();
            }, () -> {
                ValkyrienSkiesBridge.remove(level, id, true);
                h.fail("the construct named in the message never formed");
            });
        });
    }

    private static String check(String wrong, String what, String said, String expected) {
        return !wrong.isEmpty() || said.equals(expected) ? wrong : what + " must answer \"" + expected + "\", not \"" + said + "\"";
    }
}
