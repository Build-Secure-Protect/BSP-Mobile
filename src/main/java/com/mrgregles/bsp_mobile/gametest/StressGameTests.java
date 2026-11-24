package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Stress;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-15g: speed and strain. Strength by block, the safe speed (less as a construct grows, more as it is stronger and in
 * thin air), the strain, the leading face picked weakest first; plating doubles a block's health and triples its
 * strength in the construct's figure; a block gone takes its plate and its damage with it.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class StressGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_safe_speed_falls_with_size_and_rises_with_strength(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos p = h.absolutePos(new BlockPos(1, 2, 1));
        double plank = Stress.strength(Blocks.OAK_PLANKS.defaultBlockState(), level, p);
        double frame = Stress.strength(ModBlocks.MOBILE_STRUCTURAL_FRAME.get().defaultBlockState(), level, p);
        if (plank != 1.5 || frame != 10) {
            h.fail("a plank 1.5, a frame 10: " + plank + " " + frame);
            return;
        }
        double base = Stress.safeSpeed(1, 50, 1), big = Stress.safeSpeed(1, 1000, 1), strong = Stress.safeSpeed(4, 1000, 1), high = Stress.safeSpeed(1, 50, 0.5);
        if (Math.abs(base - 30) > 1e-9 || big >= base || Math.abs(strong - 2 * big) > 1e-9 || high <= base) {
            h.fail("30 at 50 blocks of strength 1; less when bigger; twice at four times the strength; more in thin air: " + base + " " + big + " " + strong + " " + high);
            return;
        }
        if (Stress.strain(30, 0, 30, 30) != 1 || Stress.strain(15, 0, 30, 30) != 0.25 || Stress.strain(0, 45, 30, 30) != 1.5) {
            h.fail("the strain is the speed's squared or the turning's, whichever is more");
            return;
        }
        long[] blocks = {new BlockPos(0, 0, 0).asLong(), new BlockPos(0, 0, -3).asLong(), new BlockPos(1, 0, -3).asLong(), new BlockPos(0, 0, -1).asLong()};
        List<BlockPos> face = Stress.leading(blocks, new Vec3(0, 0, -1), 1, q -> q.getX() == 1 ? 1 : 0);
        if (face.size() != 1 || !face.get(0).equals(new BlockPos(1, 0, -3))) {
            h.fail("moving north the leading face is z -3, and the weakest of it goes first: " + face);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void plating_doubles_health_and_triples_strength_and_goes_with_its_block(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(core.east(), Blocks.OAK_PLANKS);
        h.setBlock(core.west(), Blocks.OAK_PLANKS);
        BlockPos corePos = h.absolutePos(core);
        ServerPlayer player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
                BlockPos plank = be.getBlockPos().east(), other = be.getBlockPos().west();
                double before = ConstructCache.of(level, be).strength();
                ItemStack plates = new ItemStack(ModBlocks.MOBILE_HULL_PLATING.get(), 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, plates);
                plates.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(plank), Direction.UP, plank, false)));
                String fail = "";
                double after = ConstructCache.of(level, be, level.getGameTime() + ConstructCache.MIN_TICKS).strength();
                if (plates.getCount() != 1 || !be.plated().contains(be.key(plank)) || Health.maxAt(level, be, plank) != 80) {
                    fail = "a plate is fitted and used up, and the plank has 80 health: " + plates.getCount() + " " + Health.maxAt(level, be, plank);
                } else if (Math.abs(after - (before * 3 + 1.5 * 2) / 3) > 1e-6) {
                    fail = "the construct's strength counts the plated plank three times: " + before + " -> " + after;
                } else {
                    Health.damage(level, id, other, 5);
                    level.setBlock(other, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(plank, Blocks.AIR.defaultBlockState(), 3);
                    if (be.plated().contains(be.key(plank)) || be.healthLost().containsKey(be.key(other))) {
                        fail = "a block gone takes its plate and its damage with it";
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
}
