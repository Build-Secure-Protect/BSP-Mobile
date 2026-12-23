package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.RegionGuard;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Wreckage;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.function.Consumer;

/**
 * MB-25b (MR-R1, D178): a construct standing across a region's edge. The blocks drawn inside are spared from what the
 * region forbids, the ones outside are hurt as ever.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class RegionDamageGameTests {
    private static final int TIMEOUT = 600;
    private static final BlockPos CORE = new BlockPos(8, 3, 10);
    /** On the deck, by its place in the test: the last block inside the region, and the first outside. */
    private static final BlockPos INSIDE = new BlockPos(11, 3, 10), OUTSIDE = new BlockPos(12, 3, 10);

    /** An assembled obsidian deck from x 8 to 16, the region over it up to x 11, and a glass block on it on either side. */
    private record Scene(ServerLevel level, long id, BlockPos corePos, String region, ServerPlayer member) {
        /** The core as it is now: with nobody near, its chunk may unload and load again between two looks. */
        MobileCoreBlockEntity core() {
            return (MobileCoreBlockEntity) level.getBlockEntity(corePos);
        }

        /** The shipyard position of a block by its place in the test. */
        BlockPos aboard(BlockPos rel) {
            return corePos.offset(rel.subtract(CORE));
        }

        float lost(BlockPos rel) {
            return core().healthLost().get(core().key(aboard(rel)));
        }

        void flag(String flag, String value) {
            rg(member, "flag " + region + " " + flag + " " + value);
        }
    }

    private static void rg(ServerPlayer as, String command) {
        CommandSourceStack src = as.createCommandSourceStack().withPermission(4).withSuppressedOutput();
        as.server.getCommands().performPrefixedCommand(src, "rg " + command);
    }

    private static void scene(GameTestHelper h, String region, Consumer<Scene> then) {
        ServerLevel level = h.getLevel();
        if (!RegionGuard.isPresent()) {
            h.fail("Region Guard is not on the test server; its rules cannot be checked");
            return;
        }
        h.setBlock(CORE, ModBlocks.MOBILE_CORE.get());
        for (int x = 9; x <= 16; x++) {
            h.setBlock(new BlockPos(x, 3, 10), Blocks.OBSIDIAN);
        }
        h.setBlock(INSIDE.above(), Blocks.GLASS);
        h.setBlock(OUTSIDE.above(), Blocks.GLASS);
        ServerPlayer member = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos from = h.absolutePos(new BlockPos(0, 1, 0)), to = h.absolutePos(new BlockPos(11, 12, 22));
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, h.absolutePos(CORE));
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, TIMEOUT, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false)
                    && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                rg(member, "define " + region);
                rg(member, "redefine " + region + " " + from.getX() + " " + from.getY() + " " + from.getZ() + " " + to.getX() + " " + to.getY() + " " + to.getZ());
                rg(member, "addmember " + region + " @s[type=player]"); // a bare @s may be any entity, which the command refuses
                then.accept(new Scene(level, id, CoreService.coreOf(level, id).orElseThrow().getBlockPos(), region, member));
            }, () -> {
                ValkyrienSkiesBridge.remove(level, id, true);
                h.fail("the construct never formed");
            });
        });
    }

    private static void end(GameTestHelper h, Scene s, String wrong) {
        rg(s.member(), "remove " + s.region());
        ValkyrienSkiesBridge.remove(s.level(), s.id(), true);
        if (wrong.isEmpty()) {
            h.succeed();
        } else {
            h.fail(wrong);
        }
    }

    /** What one hit by this projectile takes from the block, through the game's own event. */
    private static float hit(Scene s, Projectile projectile, BlockPos rel) {
        BlockPos at = s.aboard(rel);
        Vec3 world = ValkyrienSkiesBridge.toWorld(s.level(), Vec3.atCenterOf(at));
        projectile.setPos(world);
        projectile.setDeltaMovement(0, -2, 0);
        float before = s.lost(rel);
        MinecraftForge.EVENT_BUS.post(new ProjectileImpactEvent(projectile, new BlockHitResult(world, Direction.UP, at, false)));
        return s.lost(rel) - before;
    }

    private static Projectile by(Projectile p, ServerPlayer shooter) {
        p.setOwner(shooter);
        return p;
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void a_region_spares_a_construct_from_strangers_projectiles(GameTestHelper h) {
        ServerPlayer stranger = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        scene(h, "gt_mobile_arrows", s -> {
            ServerLevel level = s.level();
            String wrong = "";
            float member = hit(s, by(new Arrow(EntityType.ARROW, level), s.member()), INSIDE);
            float strangers = hit(s, by(new Arrow(EntityType.ARROW, level), stranger), INSIDE);
            float nobodys = hit(s, new Arrow(EntityType.ARROW, level), INSIDE);
            float outside = hit(s, by(new Arrow(EntityType.ARROW, level), stranger), OUTSIDE);
            float outsideNobodys = hit(s, new Arrow(EntityType.ARROW, level), OUTSIDE);
            if (member <= 0) {
                wrong = "a member's arrow wears the block inside the region: " + member;
            } else if (strangers != 0 || nobodys != 0) {
                wrong = "a stranger's arrow and a mob's do nothing inside: " + strangers + " " + nobodys;
            } else if (outside <= 0 || outsideNobodys <= 0) {
                wrong = "outside the region both wear the block, as before: " + outside + " " + outsideNobodys;
            }
            // fireballs: a stranger's by the same right, a ghast's by the region's ghast-fireball flag
            float ghasts = hit(s, new LargeFireball(EntityType.FIREBALL, level), INSIDE);
            float strangersBall = hit(s, by(new LargeFireball(EntityType.FIREBALL, level), stranger), INSIDE);
            s.flag("ghast-fireball", "deny");
            float ghastsDenied = hit(s, new LargeFireball(EntityType.FIREBALL, level), INSIDE);
            float ghastsOutside = hit(s, new LargeFireball(EntityType.FIREBALL, level), OUTSIDE);
            if (wrong.isEmpty() && (ghasts <= 0 || strangersBall != 0 || ghastsDenied != 0 || ghastsOutside <= 0)) {
                wrong = "a ghast's fireball follows ghast-fireball, a stranger's the right to break: allowed " + ghasts + ", stranger " + strangersBall
                        + ", denied " + ghastsDenied + ", outside " + ghastsOutside;
            }
            end(h, s, wrong);
        });
    }

    private static void tnt(Scene s) {
        // over the deck, just outside the region: Region Guard lets a blast start there
        Vec3 at = ValkyrienSkiesBridge.toWorld(s.level(), Vec3.atCenterOf(s.aboard(OUTSIDE))).add(0.2, 2.5, 0);
        PrimedTnt tnt = new PrimedTnt(s.level(), at.x, at.y, at.z, null);
        s.level().explode(tnt, at.x, at.y, at.z, 4f, Level.ExplosionInteraction.TNT);
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void a_region_denying_tnt_spares_the_blocks_drawn_inside_it(GameTestHelper h) {
        scene(h, "gt_mobile_tnt", s -> {
            s.flag("tnt", "deny");
            tnt(s);
            Waits.pollThen(h, 100, () -> s.lost(OUTSIDE) > 0 && s.level().getBlockState(s.aboard(OUTSIDE.above())).isAir(), () -> h.runAfterDelay(20, () -> {
                if (!s.level().getBlockState(s.aboard(INSIDE)).is(Blocks.OBSIDIAN) || s.lost(INSIDE) != 0 || !s.level().getBlockState(s.aboard(INSIDE.above())).is(Blocks.GLASS)) {
                    end(h, s, "inside a region denying tnt no block may lose health or break: " + s.lost(INSIDE) + ", " + s.level().getBlockState(s.aboard(INSIDE.above())));
                    return;
                }
                // allowed again, the same blast reaches in as it always did
                s.flag("tnt", "allow");
                tnt(s);
                Waits.pollThen(h, 100, () -> s.lost(INSIDE) > 0 && s.level().getBlockState(s.aboard(INSIDE.above())).isAir(), () -> end(h, s, ""),
                        () -> end(h, s, "with tnt allowed the blast must reach the blocks inside: " + s.lost(INSIDE) + ", " + s.level().getBlockState(s.aboard(INSIDE.above()))));
            }), () -> end(h, s, "outside the region the blast must hurt the deck and break the glass: " + s.lost(OUTSIDE) + ", "
                    + s.level().getBlockState(s.aboard(OUTSIDE.above()))));
        });
    }

    /** B38: nothing aboard gathers a construct without a helm, and a blast then broke its blocks, core and all, as the world's. */
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void a_blast_treats_a_construct_without_a_helm_as_any_other(GameTestHelper h) {
        scene(h, "gt_mobile_helmless", s -> {
            int before = Wreckage.pending();
            Vec3 at = ValkyrienSkiesBridge.toWorld(s.level(), Vec3.atCenterOf(s.aboard(INSIDE))).add(0, 2.5, 0);
            s.level().explode(null, at.x, at.y, at.z, 4f, Level.ExplosionInteraction.TNT);
            // the glass is taken out of the blast's own tick and comes down under dust in the ticks after
            String wrong = !s.level().getBlockState(s.aboard(INSIDE.above())).is(Blocks.GLASS) || Wreckage.pending() <= before
                    ? "the blast must leave the block to settle: " + s.level().getBlockState(s.aboard(INSIDE.above())) + ", queued " + Wreckage.pending() : "";
            Vec3 core = ValkyrienSkiesBridge.toWorld(s.level(), Vec3.atCenterOf(s.corePos())).add(0, 1.2, 0);
            s.level().explode(null, core.x, core.y, core.z, 8f, Level.ExplosionInteraction.TNT);
            if (wrong.isEmpty() && !(s.level().getBlockEntity(s.corePos()) instanceof MobileCoreBlockEntity)) {
                wrong = "a blast never breaks the core of a construct";
            }
            end(h, s, wrong);
        });
    }
}
