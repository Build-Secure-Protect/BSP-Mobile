package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.HelmService;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Reach;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import com.mrgregles.bsp_mobile.registry.Renames;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-22g (audit F6): the server's gates that had no test. The reach the throttle, tank and console packets ask; the
 * admin commands refused to a player who is not an operator; the anchor refused without a core, before assembly and to
 * a stranger at a locked core; a stand-in found as a chunk loads renewed through the queue; an old small jet set down
 * renewed by its own tick.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class GateGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_packets_reach_from_where_the_player_stands_and_load_nothing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(10, 2, 10));
        ServerPlayer p = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        p.setPos(at.getX() + 3.5, at.getY(), at.getZ() + 0.5);
        if (!Reach.within(p, at, Reach.THROTTLE, true) || !Reach.within(p, at, Reach.CONSOLE, false)) {
            h.fail("three blocks off, a block is within the throttle's and the console's reach");
            return;
        }
        p.setPos(at.getX() + 12.5, at.getY(), at.getZ() + 0.5);
        if (Reach.within(p, at, Reach.TANK, true) || Reach.within(p, at, Reach.CONSOLE, false)) {
            h.fail("twelve blocks off, it is beyond the tank's and the console's reach");
            return;
        }
        BlockPos far = at.offset(3_000_000, 0, 0);
        ChunkPos chunk = new ChunkPos(far);
        p.setPos(far.getX() + 1.5, far.getY(), far.getZ() + 0.5);
        if (level.hasChunk(chunk.x, chunk.z) || Reach.within(p, far, Reach.THROTTLE, true) || level.hasChunk(chunk.x, chunk.z)) {
            h.fail("a block in a chunk not loaded is out of reach, and asking does not load it");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_admin_commands_are_refused_to_a_player_who_is_not_an_operator(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var mobile = server.getCommands().getDispatcher().getRoot().getChild("mobile");
        ServerPlayer p = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        if (mobile == null || !mobile.canUse(server.createCommandSourceStack()) || mobile.canUse(p.createCommandSourceStack())) {
            h.fail("the server may use /mobile, a player who is not an operator may not");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_anchor_needs_a_core_an_assembled_construct_and_the_lock(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos empty = h.absolutePos(new BlockPos(4, 2, 4)), core = h.absolutePos(new BlockPos(10, 2, 10));
        ServerPlayer owner = MockPlayers.serverPlayer(h, GameType.SURVIVAL), stranger = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        if (!HelmService.anchor(level, empty, owner, true).reason().equals("no_core")) {
            h.fail("no core: refused as no_core");
            return;
        }
        h.setBlock(new BlockPos(10, 2, 10), ModBlocks.MOBILE_CORE.get());
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(core);
        if (!HelmService.anchor(level, core, owner, true).reason().equals("not_assembled")) {
            h.fail("a core not assembled: refused as not_assembled");
            return;
        }
        be.lock(owner.getUUID(), owner.getGameProfile().getName());
        String why = HelmService.anchor(level, core, stranger, true).reason();
        if (!why.equals("locked") || !HelmService.anchor(level, core, owner, true).reason().equals("not_assembled")) {
            h.fail("at a locked core a stranger is refused as locked, the owner gets as far as not_assembled: " + why);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void a_stand_in_found_as_its_chunk_loads_is_renewed_through_the_queue(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(16, 2, 16));
        // set straight into the chunk's section, as a chunk read from disk has it: no placement, so no tick of its own
        LevelChunk chunk = level.getChunkAt(at);
        chunk.getSection(chunk.getSectionIndex(at.getY())).setBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15,
                ModBlocks.RENAMED_BALLOON.get().defaultBlockState().setValue(Channels.PART_CHANNEL, DyeColor.CYAN.getId()));
        Renames.onChunkLoad(new ChunkEvent.Load(chunk, false));
        Waits.pollThen(h, 600, () -> level.getBlockState(at).is(ModBlocks.MOBILE_BALLOON.get()), h::succeed,
                () -> h.fail("the stand-in found in a loaded chunk becomes the T1 balloon on the server's next ticks: " + level.getBlockState(at)));
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void an_old_small_jet_set_down_becomes_the_t3_small_jet(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(6, 2, 16));
        h.getLevel().setBlock(at, ModBlocks.RENAMED_SMALL_JET.get().defaultBlockState(), 3);
        Waits.afterTicking(h, 1, () -> Waits.pollThen(h, 40, () -> h.getLevel().getBlockState(at).is(ModBlocks.MOBILE_JET_ENGINE.get()), h::succeed,
                () -> h.fail("set down, the old small jet becomes mobile_small_jet_t3 on its first tick: " + h.getLevel().getBlockState(at))));
    }
}
