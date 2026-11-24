package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.ConsoleSummary;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.DamageConsole;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.network.ConsoleViewPacket;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-15i: the Damage Control console. The sums by kind and the colours; the view of an assembled construct with its
 * kinds and a damaged engine's health, packed and read back whole.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class ConsoleGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_sums_by_kind_and_the_colours(GameTestHelper h) {
        ConsoleSummary.Kind[] k = ConsoleSummary.summarise(new byte[]{0, 0, 1, 2}, new byte[]{100, 50, 20, 80});
        if (k[DamageConsole.HULL].count() != 2 || k[DamageConsole.HULL].average() != 75 || k[DamageConsole.HULL].damaged() != 1
                || k[DamageConsole.ENGINES].average() != 20 || k[DamageConsole.LIFT].count() != 0) {
            h.fail("two hull blocks at 75 on average with one hurt, an engine at 20, no lift");
            return;
        }
        if (ConsoleSummary.colour(90) != ConsoleSummary.SOUND || ConsoleSummary.colour(60) != ConsoleSummary.LIGHT
                || ConsoleSummary.colour(30) != ConsoleSummary.HEAVY || ConsoleSummary.colour(10) != ConsoleSummary.FAILING) {
            h.fail("teal, gold, orange, red by the quarters");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void the_view_shows_every_block_by_kind_and_health(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(core.east(), Blocks.OAK_PLANKS);
        h.setBlock(core.west(), ModBlocks.MOBILE_ENGINE.get());
        h.setBlock(core.north(), ModBlocks.MOBILE_FUEL_TANK.get());
        h.setBlock(core.south(), ModBlocks.MOBILE_DAMAGE_CONTROL.get());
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
                BlockPos engine = be.getBlockPos().west();
                Health.damage(level, id, engine, Health.maxAt(level, be, engine) / 2);
                ConsoleViewPacket v = DamageConsole.view(level, be.getBlockPos().south(), true).orElse(null);
                String fail = "";
                if (v == null || v.kinds().length != 5) {
                    fail = "the view lists the five blocks: " + (v == null ? "none" : v.kinds().length);
                } else {
                    FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                    v.encode(buf);
                    ConsoleViewPacket back = ConsoleViewPacket.decode(buf);
                    ConsoleSummary.Kind[] k = ConsoleSummary.summarise(back.kinds(), back.health());
                    if (k[DamageConsole.ENGINES].count() != 1 || k[DamageConsole.ENGINES].average() != 50 || k[DamageConsole.FUEL].count() != 1
                            || k[DamageConsole.CONTROLS].count() != 2 || k[DamageConsole.HULL].count() != 1 || back.xyz().length != 15) {
                        fail = "read back: an engine at half, a tank, the core and the console as controls, a plank";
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
