package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.DamageEvents;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.JetSize;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-16: the audit's fixes. A tank's burst waits for the next tick; a jet moved whole (as Valkyrien Skies moves blocks)
 * drops nothing and one really broken drops once; commands go stale by server ticks; only arrows, tridents and
 * fireballs harm a hull; health and plating go with their blocks through a release. MB-16e (C12): a jet's filler drops
 * the engine only to the right tool, and a blast's decay applies to it.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class FixesGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_burst_waits_for_the_next_tick_and_commands_go_stale_by_ticks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        int before = Fuel.burstsPending();
        Fuel.burst(level, h.absolutePos(new BlockPos(12, 4, 12)), 1000);
        if (Fuel.burstsPending() != before + 1) {
            h.fail("a burst is queued, not set off at once");
            return;
        }
        Fuel.fireBursts();
        if (Fuel.burstsPending() != 0) {
            h.fail("the next tick sets it off");
            return;
        }
        if (ValkyrienSkiesBridge.stale(100, 100 + ValkyrienSkiesBridge.STALE_TICKS) || !ValkyrienSkiesBridge.stale(100, 101 + ValkyrienSkiesBridge.STALE_TICKS)) {
            h.fail("a command is stale only after " + ValkyrienSkiesBridge.STALE_TICKS + " server ticks");
            return;
        }
        Snowball snowball = new Snowball(EntityType.SNOWBALL, level);
        Arrow arrow = new Arrow(EntityType.ARROW, level);
        arrow.setDeltaMovement(0, 0, 3);
        if (DamageEvents.projectileDamage(snowball) != 0 || DamageEvents.projectileDamage(arrow) <= 0) {
            h.fail("a snowball harms no hull; an arrow does: " + DamageEvents.projectileDamage(arrow));
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void a_jet_moved_whole_drops_nothing_and_one_broken_drops_once(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos moved = h.absolutePos(new BlockPos(4, 2, 6)), broken = h.absolutePos(new BlockPos(14, 2, 6));
        JetBlock.place(level, moved, Direction.NORTH, JetSize.MEDIUM);
        JetBlock.place(level, broken, Direction.NORTH, JetSize.MEDIUM);
        // moved as Valkyrien Skies moves blocks: every cell set to air without updates, a filler first
        for (int i = JetSize.MEDIUM.blocks() - 1; i >= 0; i--) {
            level.setBlock(JetSize.MEDIUM.cell(moved, i, Direction.NORTH), Blocks.AIR.defaultBlockState(), 2);
        }
        // broken: one filler mined
        level.destroyBlock(JetSize.MEDIUM.cell(broken, 5, Direction.NORTH), false);
        Waits.afterTicking(h, 5, () -> {
            AABB all = new AABB(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(24, 10, 24)));
            long items = level.getEntitiesOfClass(ItemEntity.class, all).stream()
                    .filter(e -> e.getItem().is(ModBlocks.jetItem(JetSize.MEDIUM))).mapToInt(e -> e.getItem().getCount()).sum();
            boolean gone = level.getBlockState(broken).isAir();
            level.getEntitiesOfClass(ItemEntity.class, all).forEach(e -> e.discard());
            if (items != 1 || !gone) {
                h.fail("one item from the broken jet and none from the moved one: " + items + ", broken gone " + gone);
                return;
            }
            h.succeed();
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void health_and_plating_go_with_their_blocks_through_a_release(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(core.east(), Blocks.OAK_PLANKS);
        h.setBlock(core.west(), Blocks.OAK_PLANKS);
        BlockPos corePos = h.absolutePos(core);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
                BlockPos east = be.getBlockPos().east(), west = be.getBlockPos().west();
                Health.damage(level, id, east, 10);
                be.plated().add(be.key(west));
                CoreService.Outcome r = CoreService.release(level, be.getBlockPos());
                if (!r.ok() || r.corePos() == null || !(level.getBlockEntity(r.corePos()) instanceof MobileCoreBlockEntity back)) {
                    ValkyrienSkiesBridge.remove(level, id, true);
                    h.fail("the release must set the core down: " + r);
                    return;
                }
                // the world rotation is none here, so east stays east and west west of the core
                boolean hurt = Health.fraction(level, back, r.corePos().east()) < 1, plated = back.plated().contains(back.key(r.corePos().west()));
                level.setBlock(r.corePos(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(r.corePos().east(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(r.corePos().west(), Blocks.AIR.defaultBlockState(), 3);
                if (!hurt || !plated) {
                    h.fail("after the release the plank is still hurt (" + hurt + ") and the other still plated (" + plated + ")");
                    return;
                }
                h.succeed();
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the construct never loaded");
            });
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void a_jets_drop_follows_the_tool_and_the_blasts_decay(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos[] at = {h.absolutePos(new BlockPos(3, 2, 6)), h.absolutePos(new BlockPos(9, 2, 6)), h.absolutePos(new BlockPos(15, 2, 6)), h.absolutePos(new BlockPos(21, 2, 6))};
        for (BlockPos p : at) {
            JetBlock.place(level, p, Direction.NORTH, JetSize.MEDIUM);
        }
        // mined by hand, then with a pickaxe (C12): a filler gives the engine only to the tool it needs
        net.minecraft.server.level.ServerPlayer player = MockPlayers.serverPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
        player.gameMode.destroyBlock(JetSize.MEDIUM.cell(at[0], 5, Direction.NORTH));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
        player.gameMode.destroyBlock(JetSize.MEDIUM.cell(at[1], 5, Direction.NORTH));
        // blown up: a blast that drops everything, and a huge one whose decay leaves almost nothing (one in a thousand)
        BlockPos keep = JetSize.MEDIUM.cell(at[2], 5, Direction.NORTH), decay = JetSize.MEDIUM.cell(at[3], 5, Direction.NORTH);
        level.getBlockState(keep).onBlockExploded(level, keep, new net.minecraft.world.level.Explosion(level, null, keep.getX(), keep.getY(), keep.getZ(), 4,
                false, net.minecraft.world.level.Explosion.BlockInteraction.DESTROY));
        level.getBlockState(decay).onBlockExploded(level, decay, new net.minecraft.world.level.Explosion(level, null, decay.getX(), decay.getY(), decay.getZ(), 1000,
                false, net.minecraft.world.level.Explosion.BlockInteraction.DESTROY_WITH_DECAY));
        Waits.afterTicking(h, 5, () -> {
            long[] items = new long[4];
            boolean gone = true;
            for (int k = 0; k < 4; k++) {
                AABB box = new AABB(at[k]).inflate(2.5);
                items[k] = level.getEntitiesOfClass(ItemEntity.class, box).stream()
                        .filter(e -> e.getItem().is(ModBlocks.jetItem(JetSize.MEDIUM))).mapToInt(e -> e.getItem().getCount()).sum();
                for (int i = 0; i < JetSize.MEDIUM.blocks(); i++) {
                    gone &= level.getBlockState(JetSize.MEDIUM.cell(at[k], i, Direction.NORTH)).isAir();
                }
            }
            level.getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(24, 10, 24)))).forEach(ItemEntity::discard);
            if (!gone || items[0] != 0 || items[1] != 1 || items[2] != 1 || items[3] != 0) {
                h.fail("by hand none, with a pickaxe one, a plain blast one, a huge decaying blast none; every engine gone: "
                        + java.util.Arrays.toString(items) + ", gone " + gone);
                return;
            }
            h.succeed();
        });
    }
}
