package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Wreckage;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * MB-15f: block health. Points from hardness; bands for smoke; a part's output following its health and sputtering
 * below a quarter; a blast's falloff; damage kept on the core, saved with it and left out of the clients' update; a
 * block breaking at none but the core never; mending; the dust cloud settling a few blocks a tick; a blast beside a
 * construct taking health from its blocks.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class HealthGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void health_comes_from_hardness_and_a_part_sputters_below_a_quarter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos p = h.absolutePos(new BlockPos(2, 2, 2));
        float planks = Health.max(Blocks.OAK_PLANKS.defaultBlockState(), level, p), iron = Health.max(Blocks.IRON_BLOCK.defaultBlockState(), level, p);
        if (planks != 40 || iron != 70 || Health.max(Blocks.BEDROCK.defaultBlockState(), level, p) != Float.MAX_VALUE) {
            h.fail("planks 40, an iron block 70, bedrock without end: " + planks + " " + iron);
            return;
        }
        if (Health.band(0.8) != 0 || Health.band(0.6) != 1 || Health.band(0.3) != 2 || Health.band(0.1) != 3) {
            h.fail("the smoke bands at three quarters, a half and a quarter");
            return;
        }
        int on = 0, off = 0;
        for (int i = 0; i < 200; i++) {
            double o = Health.output(0.1, i * 0.05, 12345L);
            if (o == 0) {
                off++;
            } else if (o == 0.1) {
                on++;
            }
        }
        if (Health.output(0.5, 3, 1) != 0.5 || on == 0 || off == 0) {
            h.fail("at half health a part gives half; below a quarter it sputters on and off: " + on + " on, " + off + " off");
            return;
        }
        double centre = Health.blast(0, 4), half = Health.blast(2, 4), edge = Health.blast(4, 4);
        if (centre != 4 * MobileConfig.damageBlastPerRadius() || half != centre / 2 || edge != 0) {
            h.fail("a blast falls off to nothing at its edge: " + centre + " " + half + " " + edge);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_dust_cloud_settles_a_few_blocks_a_tick(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = 2; x < 12; x++) {
            h.setBlock(new BlockPos(x, 2, 6), Blocks.STONE);
            blocks.add(h.absolutePos(new BlockPos(x, 2, 6)));
        }
        Wreckage.queue(level, blocks);
        Wreckage.settle();
        long left = blocks.stream().filter(b -> !level.getBlockState(b).isAir()).count();
        if (left != 10 - MobileConfig.damageSettlePerTick()) {
            h.fail("one tick breaks " + MobileConfig.damageSettlePerTick() + " of ten: " + left + " left");
            return;
        }
        for (int i = 0; i < 5; i++) {
            Wreckage.settle();
        }
        if (blocks.stream().anyMatch(b -> !level.getBlockState(b).isAir()) || Wreckage.pending() != 0) {
            h.fail("a few ticks later the wreck has all come down");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void damage_is_kept_on_the_core_breaks_at_none_spares_the_core_and_mends(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 7; x <= 13; x++) {
            h.setBlock(new BlockPos(x, 2, 10), Blocks.OAK_PLANKS);
        }
        h.setBlock(core.north(), ModBlocks.MOBILE_ENGINE.get());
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
                BlockPos c = be.getBlockPos();
                BlockPos plank = c.below().east(), other = c.below().west(), engine = c.north();
                String fail = check(level, id, be, c, plank, other, engine);
                // a blast two blocks off the end of the deck takes health from the blocks near it, by distance
                if (fail.isEmpty()) {
                    Vec3 at = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(c.below().east(5)));
                    int before = be.healthLost().size(), queued = com.mrgregles.bsp_mobile.construct.Wreckage.pending();
                    level.explode(null, at.x, at.y + 1, at.z, 2.0f, Level.ExplosionInteraction.BLOCK); // a blast that breaks blocks (one that breaks none spares the hull, MB-16b)
                    com.mrgregles.bsp_mobile.construct.DamageEvents.settleHurts(); // its harm by distance lands at the end of the tick (MB-16e)
                    boolean endGone = level.getBlockState(c.below().east(3)).isAir();
                    if (be.healthLost().size() <= before && com.mrgregles.bsp_mobile.construct.Wreckage.pending() <= queued && !endGone) {
                        fail = "a blast beside the deck must hurt its end blocks, bring them down under dust or break them: " + be.healthLost();
                    }
                }
                ValkyrienSkiesBridge.remove(level, id, true);
                if (!fail.isEmpty()) {
                    h.fail(fail);
                    return;
                }
                h.succeed();
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the construct never loaded");
            });
        });
    }

    private static String check(ServerLevel level, long id, MobileCoreBlockEntity be, BlockPos core, BlockPos plank, BlockPos other, BlockPos engine) {
        Health.damage(level, id, plank, 10);
        Health.damage(level, id, plank, 15);
        if (be.healthLost().get(be.key(plank)) != 25 || Health.fraction(level, be, plank) != 15.0 / 40) {
            return "two hits add up: " + be.healthLost();
        }
        CompoundTag saved = be.saveWithoutMetadata();
        if (be.getUpdateTag().contains("Health")) {
            return "the clients' update must not carry the health";
        }
        be.healthLost().clear();
        be.load(saved);
        if (be.healthLost().get(be.key(plank)) != 25) {
            return "the health is saved with the core";
        }
        if (!Health.damage(level, id, plank, 20) || !level.getBlockState(plank).isAir() || be.healthLost().containsKey(be.key(plank))) {
            return "at none the plank breaks and is forgotten";
        }
        Health.damage(level, id, core, 10_000);
        if (level.getBlockState(core).isAir() || be.healthLost().get(be.key(core)) <= 0) {
            return "the core is hurt but never broken by damage";
        }
        Health.damage(level, id, other, 30);
        double mended = Health.heal(level, be, other, 20);
        if (Math.abs(mended - 30.0 / 40) > 1e-6) {
            return "mending gives health back: " + mended;
        }
        // an engine at half health gives half its thrust
        Health.damage(level, id, engine, Health.max(level.getBlockState(engine), level, engine) / 2);
        Drive.Part part = new Drive.Part(Drive.Kind.ENGINE, 0, 0, 0, 0, 0, -1, 1000, -1, true, false, engine.asLong());
        List<Drive.Part> out = Health.apply(level, be, List.of(part), 0);
        if (Math.abs(out.get(0).output() - 0.5) > 1e-6) {
            return "a part's output follows its health: " + out.get(0).output();
        }
        return "";
    }
}
