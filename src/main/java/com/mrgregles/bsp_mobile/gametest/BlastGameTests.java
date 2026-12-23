package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.DamageEvents;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Wreckage;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.function.BiConsumer;

/**
 * B39 (D183): a blast's harm by distance counts once per blast per construct, though the engine runs one explosion
 * again for every ship near it. The blast's reach differs a little from one to the next, but two blocks lose health
 * apart by exactly their difference in distance, so that difference tells how often a blast was counted.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class BlastGameTests {
    private static final int TIMEOUT = 600;
    /** Two decks along x with two blocks of air between them, so neither gathers the other. */
    private static final BlockPos ONE = new BlockPos(6, 3, 9), TWO = new BlockPos(6, 3, 12);

    private record Deck(ServerLevel level, long id, BlockPos core) {
        BlockPos block(int along) {
            return core.offset(along, 0, 0);
        }

        float lost(int along) {
            MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(core);
            return be.healthLost().get(be.key(block(along)));
        }

        double distance(int along, Vec3 from) {
            return ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(block(along))).distanceTo(from);
        }

        /** How many times over the blasts at {@code at} were counted on this deck. */
        double times(Vec3 at) {
            return (lost(4) - lost(7)) / ((distance(7, at) - distance(4, at)) * MobileConfig.damageBlastPerRadius());
        }

        String check(Vec3 at, int times) {
            if (!level.getBlockState(block(4)).is(Blocks.OBSIDIAN) || !level.getBlockState(block(7)).is(Blocks.OBSIDIAN)) {
                return "the blocks measured must outlast the blast";
            }
            return Math.abs(times(at) - times) < 0.02 ? "" : "the harm must count " + times + " times, not " + times(at) + ": " + lost(4) + ", " + lost(7);
        }

        void remove() {
            ValkyrienSkiesBridge.remove(level, id, true);
        }
    }

    private static void decks(GameTestHelper h, BiConsumer<Deck, Deck> then) {
        ServerLevel level = h.getLevel();
        for (BlockPos core : new BlockPos[]{ONE, TWO}) {
            h.setBlock(core, ModBlocks.MOBILE_CORE.get());
            for (int x = 1; x <= 8; x++) {
                h.setBlock(core.offset(x, 0, 0), Blocks.OBSIDIAN);
            }
        }
        h.setBlock(ONE.offset(4, 1, 0), Blocks.GLASS);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, h.absolutePos(ONE)), b = CoreService.assemble(level, h.absolutePos(TWO));
            Runnable away = () -> {
                for (CoreService.Outcome o : new CoreService.Outcome[]{a, b}) {
                    if (o.ok()) {
                        ValkyrienSkiesBridge.remove(level, o.shipId(), true);
                    }
                }
            };
            if (!a.ok() || !b.ok()) {
                away.run();
                h.fail("assembly refused: " + a.reason() + " " + b.reason());
                return;
            }
            Waits.pollThen(h, TIMEOUT, () -> formed(level, a.shipId()) && formed(level, b.shipId()), () -> then.accept(
                    new Deck(level, a.shipId(), CoreService.coreOf(level, a.shipId()).orElseThrow().getBlockPos()),
                    new Deck(level, b.shipId(), CoreService.coreOf(level, b.shipId()).orElseThrow().getBlockPos())), () -> {
                away.run();
                h.fail("the constructs never formed");
            });
        });
    }

    private static boolean formed(ServerLevel level, long id) {
        return CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id);
    }

    private static void tnt(ServerLevel level, Vec3 at) {
        level.explode(null, at.x, at.y, at.z, 4f, Level.ExplosionInteraction.TNT);
    }

    private static void end(GameTestHelper h, Deck one, Deck two, String wrong) {
        one.remove();
        two.remove();
        if (wrong.isEmpty()) {
            h.succeed();
        } else {
            h.fail(wrong);
        }
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void one_blast_by_one_construct_hurts_each_block_once(GameTestHelper h) {
        decks(h, (one, two) -> {
            two.remove(); // the other deck away, so one construct stands near
            Waits.pollThen(h, 100, () -> !ValkyrienSkiesBridge.isLoaded(one.level().getServer(), two.id()), () -> {
                Vec3 at = ValkyrienSkiesBridge.toWorld(one.level(), Vec3.atCenterOf(one.block(4))).add(0, 2.5, 0);
                int before = Wreckage.pending();
                tnt(one.level(), at);
                int queued = Wreckage.pending() - before;
                DamageEvents.settleHurts();
                String wrong = one.check(at, 1);
                end(h, one, two, !wrong.isEmpty() ? wrong : queued == 1 ? "" : "the one glass block settles once: " + queued);
            }, () -> end(h, one, two, "the second deck was never taken away"));
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void one_blast_between_two_constructs_hurts_each_once_and_two_blasts_twice(GameTestHelper h) {
        decks(h, (one, two) -> {
            ServerLevel level = one.level();
            Vec3 at = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(one.block(4))).add(0, 2.5, 1.5);
            tnt(level, at);
            DamageEvents.settleHurts();
            String first = one.check(at, 1), second = two.check(at, 1);
            // two more in one tick, on the same spot: both count
            tnt(level, at);
            tnt(level, at);
            DamageEvents.settleHurts();
            String firstMore = one.check(at, 3), secondMore = two.check(at, 3);
            end(h, one, two, !first.isEmpty() ? "one blast, first deck: " + first : !second.isEmpty() ? "one blast, second deck: " + second
                    : !firstMore.isEmpty() ? "two more, first deck: " + firstMore : !secondMore.isEmpty() ? "two more, second deck: " + secondMore : "");
        });
    }
}
