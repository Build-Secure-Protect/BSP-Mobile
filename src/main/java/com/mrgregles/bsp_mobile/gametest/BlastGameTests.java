package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_core.api.BspTotems;
import com.mrgregles.bsp_core.totem.ShatterTotemBlockEntity;
import com.mrgregles.bsp_core.totem.TotemOwner;
import com.mrgregles.bsp_core.totem.TotemUpgrades;
import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.api.MobilePositions;
import com.mrgregles.bsp_mobile.compat.BspCore;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.DamageEvents;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Wreckage;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * B39 (D183): a blast's harm by distance counts once per blast per construct, though the engine runs one explosion
 * again for every ship near it. The blast's reach differs a little from one to the next, but two blocks lose health
 * apart by exactly their difference in distance, so that difference tells how often a blast was counted.
 * Both blocks measured are within 4 of every blast here, its least reach: it is more only while there is ground to break.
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
            return (lost(4) - lost(6)) / ((distance(6, at) - distance(4, at)) * MobileConfig.damageBlastPerRadius());
        }

        String check(Vec3 at, int times) {
            if (!level.getBlockState(block(4)).is(Blocks.OBSIDIAN) || !level.getBlockState(block(6)).is(Blocks.OBSIDIAN)) {
                return "the blocks measured must outlast the blast";
            }
            return Math.abs(times(at) - times) < 0.02 ? "" : "the harm must count " + times + " times, not " + times(at) + ": " + lost(4) + ", " + lost(6);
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

    // ------------------------------------------------------------------ Fortify aboard (MR-B1, D186) and M-R1

    /** On the first deck: the totem's place, and the glass every blast here would break. */
    private static final BlockPos TOTEM = new BlockPos(7, 1, 0), GLASS = new BlockPos(4, 1, 0);

    private static ShatterTotemBlockEntity totem(Deck d) {
        return (ShatterTotemBlockEntity) d.level().getBlockEntity(d.core().offset(TOTEM));
    }

    private static boolean glass(Deck d) {
        return d.level().getBlockState(d.core().offset(GLASS)).is(Blocks.GLASS);
    }

    /** Over the glass, between the two decks. */
    private static Vec3 between(Deck one) {
        return ValkyrienSkiesBridge.toWorld(one.level(), Vec3.atCenterOf(one.block(4))).add(0, 2.5, 1.5);
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void fortify_aboard_keeps_a_blast_off_what_it_covers(GameTestHelper h) {
        h.setBlock(ONE.offset(TOTEM), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("bsp_core", "shatter_totem")));
        decks(h, (one, two) -> {
            ServerLevel level = one.level();
            UUID owner = UUID.randomUUID();
            String wrong = "";
            ShatterTotemBlockEntity totem = totem(one);
            if (totem == null) {
                end(h, one, two, "the totem must come aboard");
                return;
            }
            try {
                totem.setOwner(new TotemOwner(owner, "mb_owner"));
                // M-R1, with the real projection: the totem is where the construct is drawn, and named by its own block
                BlockPos drawn = MobilePositions.toWorld(level, totem.getBlockPos());
                boolean near = BspTotems.placedNear(level, drawn.north(3), 4).stream().anyMatch(t -> t.owner().equals(owner) && t.where().pos().equals(totem.getBlockPos()));
                boolean far = BspTotems.placedNear(level, drawn.north(300), 4).stream().anyMatch(t -> t.owner().equals(owner));
                if (drawn.equals(totem.getBlockPos()) || !near || far) {
                    wrong = "BSP-Core must find the totem where the construct is: drawn " + drawn + ", near " + near + ", far " + far;
                }
                totem.setTier(TotemUpgrades.MAX_TIER);
                totem.setUpgradeLevel(TotemUpgrades.Buff.FORTIFY, 10);
                double chance = BspCore.blastProtection(level, one.block(4));
                if (wrong.isEmpty() && (chance != 1 || BspCore.blastProtection(level, two.block(4)) != 1)) {
                    wrong = "Fortify 10 aboard must cover both decks for certain: " + chance;
                }
                int before = Wreckage.pending();
                tnt(level, between(one));
                DamageEvents.settleHurts();
                if (wrong.isEmpty() && (one.lost(4) != 0 || one.lost(6) != 0 || two.lost(4) != 0 || !glass(one) || Wreckage.pending() != before)) {
                    wrong = "nothing Fortify covers may be hurt or come down: " + one.lost(4) + ", " + one.lost(6) + ", " + two.lost(4) + ", queued " + (Wreckage.pending() - before);
                }
                // the same blast without Fortify hurts the decks once each and brings the glass down
                totem.setUpgradeLevel(TotemUpgrades.Buff.FORTIFY, 0);
                before = Wreckage.pending();
                tnt(level, between(one));
                DamageEvents.settleHurts();
                if (wrong.isEmpty()) {
                    String first = one.check(between(one), 1), second = two.check(between(one), 1);
                    wrong = !first.isEmpty() ? "without Fortify, first deck: " + first : !second.isEmpty() ? "without Fortify, second deck: " + second
                            : Wreckage.pending() > before ? "" : "without Fortify the glass must come down";
                }
            } finally {
                totem.setOwner(null); // so it is not sent back to its made-up owner
            }
            end(h, one, two, wrong);
        });
    }

    /** Stands in for Fortify's roll: takes one block off the list the first time it is on one, and never again. */
    private static final class SavesOnce {
        private final BlockPos block;
        private int seen;

        private SavesOnce(BlockPos block) {
            this.block = block;
        }

        @SubscribeEvent
        public void onDetonate(ExplosionEvent.Detonate event) {
            if (event.getAffectedBlocks().contains(block) && seen++ == 0) {
                event.getAffectedBlocks().removeIf(block::equals);
            }
        }
    }

    /**
     * D186: a block a protection takes off a blast's list is not hurt by its distance either; and were it on the list
     * of a later run of the same blast, the first verdict stands. The engine lists a block in the run for its own ship
     * only, so the second part announces one explosion twice by hand.
     */
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void a_block_saved_from_a_blast_is_saved_from_all_of_it(GameTestHelper h) {
        decks(h, (one, two) -> {
            ServerLevel level = one.level();
            BlockPos glass = one.core().offset(GLASS);
            Vec3 at = between(one);
            int before = Wreckage.pending();
            SavesOnce real = new SavesOnce(glass), byHand = new SavesOnce(glass);
            under(real, () -> tnt(level, at));
            String first = saved(one, glass, before, real.seen, 1), deck = one.check(at, 1);
            float lost = one.lost(4);
            under(byHand, () -> {
                Explosion blast = new Explosion(level, null, at.x, at.y, at.z, 4f, false, Explosion.BlockInteraction.DESTROY);
                for (int run = 0; run < 2; run++) {
                    blast.getToBlow().clear();
                    blast.getToBlow().add(glass);
                    ForgeEventFactory.onExplosionDetonate(level, blast, new ArrayList<>(), 8);
                }
            });
            String second = saved(one, glass, before, byHand.seen, 2);
            // this one breaks nothing in the world, so its reach is its own radius
            float more = one.lost(4) - lost, once = Health.blast(one.distance(4, at), 4);
            end(h, one, two, !first.isEmpty() ? "a real blast: " + first : !deck.isEmpty() ? "a real blast, the rest of the deck: " + deck
                    : !second.isEmpty() ? "one announced twice: " + second
                    : Math.abs(more - once) > 0.05 ? "one announced twice must hurt the rest of the deck once, by " + once + ", not " + more : "");
        });
    }

    private static void under(SavesOnce protection, Runnable blast) {
        MinecraftForge.EVENT_BUS.register(protection);
        try {
            blast.run();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(protection);
        }
        DamageEvents.settleHurts();
    }

    /** Empty when the glass was listed {@code wanted} times and is whole. */
    private static String saved(Deck d, BlockPos glass, int before, int seen, int wanted) {
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) d.level().getBlockEntity(d.core());
        float lost = be.healthLost().get(be.key(glass));
        int queued = Wreckage.pending() - before;
        return seen != wanted ? "the glass must be listed " + wanted + " times, not " + seen
                : lost != 0 || queued != 0 || !glass(d) ? "the saved glass must be whole: lost " + lost + ", queued " + queued : "";
    }
}
