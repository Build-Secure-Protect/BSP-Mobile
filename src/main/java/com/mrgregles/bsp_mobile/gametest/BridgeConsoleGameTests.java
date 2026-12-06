package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.BridgeConsoleBlock;
import com.mrgregles.bsp_mobile.construct.BridgeConsolePartBlock;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Damage;
import com.mrgregles.bsp_mobile.construct.HelmBlock;
import com.mrgregles.bsp_mobile.construct.HelmBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * MB-50f (D302 to D305): the Bridge Console. One item places the helm and its two desks (left slice 1, right slice 2,
 * looking the way it faces) only when both sides are free; breaking a desk breaks the console and drops its one item;
 * the desks follow the helm's {@code live}; a player who opened the core screen from the left desk may work it from
 * there while the desk stands on the same construct as the core, and not from farther, nor from the right desk; damage
 * spares the desks as it spares the helm; T3 and T4 are as tough as their helms and crafted by D304.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class BridgeConsoleGameTests {
    private static final int TIMEOUT = 600;

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 400)
    public void one_item_places_the_whole_console_and_a_desk_breaks_it(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BridgeConsoleBlock t3 = ModBlocks.MOBILE_BRIDGE_CONSOLE_T3.get();
        BlockPos mid = h.absolutePos(new BlockPos(5, 2, 5));
        if (!t3.place(level, mid, Direction.NORTH)) {
            h.fail("a console fits on open ground");
            return;
        }
        BlockState left = level.getBlockState(mid.west()), right = level.getBlockState(mid.east());
        if (!left.is(ModBlocks.MOBILE_BRIDGE_CONSOLE_T3_PART.get()) || left.getValue(BridgeConsolePartBlock.SLICE) != BridgeConsolePartBlock.LEFT
                || !right.is(ModBlocks.MOBILE_BRIDGE_CONSOLE_T3_PART.get()) || right.getValue(BridgeConsolePartBlock.SLICE) != BridgeConsolePartBlock.RIGHT
                || !(level.getBlockEntity(mid) instanceof HelmBlockEntity) || !t3.whole(level, mid, level.getBlockState(mid))) {
            h.fail("facing north: the left desk west, the right east, the middle a helm: " + left + " " + right);
            return;
        }
        BlockPos blocked = h.absolutePos(new BlockPos(5, 2, 10));
        level.setBlock(blocked.east(), Blocks.STONE.defaultBlockState(), 3);
        if (t3.place(level, blocked, Direction.NORTH) || !level.getBlockState(blocked).isAir() || !level.getBlockState(blocked.west()).isAir()) {
            h.fail("with a side taken, nothing is placed (D303)");
            return;
        }
        level.destroyBlock(mid.east(), true);
        Waits.afterTicking(h, 1, () -> Waits.pollThen(h, 100, () -> level.getBlockState(mid).isAir() && level.getBlockState(mid.west()).isAir(), () -> {
            long items = level.getEntitiesOfClass(ItemEntity.class, new AABB(mid).inflate(3)).stream()
                    .filter(e -> e.getItem().is(ModBlocks.MOBILE_BRIDGE_CONSOLE_T3_ITEM.get())).mapToInt(e -> e.getItem().getCount()).sum();
            level.getEntitiesOfClass(ItemEntity.class, new AABB(mid).inflate(3)).forEach(ItemEntity::discard);
            level.setBlock(blocked.east(), Blocks.AIR.defaultBlockState(), 3);
            if (items != 1) {
                h.fail("breaking a desk drops the console once: " + items);
                return;
            }
            h.succeed();
        }, () -> h.fail("breaking a desk breaks the whole console")));
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 400)
    public void the_desks_go_dark_and_light_with_the_helm(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos mid = h.absolutePos(new BlockPos(5, 2, 5));
        ModBlocks.MOBILE_BRIDGE_CONSOLE_T4.get().place(level, mid, Direction.EAST);
        for (BlockPos p : List.of(mid, mid.north(), mid.south())) {
            level.setBlock(p, level.getBlockState(p).setValue(HelmBlock.LIVE, true), 2);
        }
        // on no construct the helm goes dark within a second or two, and its desks with it
        Waits.afterTicking(h, 1, () -> Waits.pollThen(h, 200, () -> List.of(mid, mid.north(), mid.south()).stream()
                .noneMatch(p -> level.getBlockState(p).getValue(HelmBlock.LIVE)), h::succeed,
                () -> h.fail("the desks follow the helm's live: " + level.getBlockState(mid.north()) + " " + level.getBlockState(mid.south()))));
    }

    /** Audit fix: a structure turned or mirrored keeps the console whole (the helm turns; a mirror swaps the desks' sides). */
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_console_turns_and_mirrors_as_one(GameTestHelper h) {
        BridgeConsoleBlock t3 = ModBlocks.MOBILE_BRIDGE_CONSOLE_T3.get();
        BlockState middle = t3.defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH);
        if (middle.rotate(Rotation.CLOCKWISE_90).getValue(HelmBlock.FACING) != Direction.EAST
                || ModBlocks.MOBILE_HELM.get().defaultBlockState().rotate(Rotation.CLOCKWISE_180).getValue(HelmBlock.FACING) != Direction.SOUTH) {
            h.fail("a helm and a console's middle turn with a structure");
            return;
        }
        BridgeConsolePartBlock part = ModBlocks.MOBILE_BRIDGE_CONSOLE_T3_PART.get();
        BlockPos mid = new BlockPos(5, 2, 5);
        for (Mirror m : List.of(Mirror.LEFT_RIGHT, Mirror.FRONT_BACK)) {
            BlockState mirroredMiddle = middle.mirror(m);
            List<BlockPos> cells = BridgeConsoleBlock.cells(mid, Direction.NORTH);
            List<BlockPos> after = BridgeConsoleBlock.cells(mid, mirroredMiddle.getValue(HelmBlock.FACING));
            for (int slice = BridgeConsolePartBlock.LEFT; slice <= BridgeConsolePartBlock.RIGHT; slice++) {
                BlockPos at = cells.get(slice);
                // the desk's place mirrored about the middle (LEFT_RIGHT flips north and south, FRONT_BACK east and west)
                BlockPos moved = m == Mirror.FRONT_BACK ? new BlockPos(2 * mid.getX() - at.getX(), at.getY(), at.getZ())
                        : new BlockPos(at.getX(), at.getY(), 2 * mid.getZ() - at.getZ());
                BlockState desk = part.state(Direction.NORTH, slice, false).mirror(m);
                if (!BridgeConsolePartBlock.controllerPos(moved, desk).equals(mid) || !after.get(desk.getValue(BridgeConsolePartBlock.SLICE)).equals(moved)) {
                    h.fail(m + ": the mirrored desk " + slice + " still points at its middle and sits on its side: " + desk);
                    return;
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_console_tier_is_as_tough_as_its_helm_and_crafted_by_d304(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<Block> consoles = List.of(ModBlocks.MOBILE_BRIDGE_CONSOLE_T3.get(), ModBlocks.MOBILE_BRIDGE_CONSOLE_T4.get());
        List<Block> from = List.of(ModBlocks.MOBILE_HELM_T3.get(), ModBlocks.MOBILE_BRIDGE_CONSOLE_T3.get());
        for (int i = 0; i < 2; i++) {
            int t = 3 + i;
            Block b = consoles.get(i);
            if (((HelmBlock) b).tier() != t || b.defaultDestroyTime() != HelmBlock.hardness(t) || b.getExplosionResistance() != HelmBlock.resistance(t)) {
                h.fail("a T" + t + " console is as tough as a T" + t + " helm");
                return;
            }
            Optional<? extends Recipe<?>> r = level.getRecipeManager().byKey(ResourceLocation.tryParse(BSPMobile.MODID + ":mobile_bridge_console_t" + t));
            ItemStack in = new ItemStack(from.get(i));
            if (r.isEmpty() || r.get().getResultItem(level.registryAccess()).getItem() != b.asItem()
                    || r.get().getIngredients().stream().filter(x -> !x.isEmpty()).count() != 9 || r.get().getIngredients().stream().filter(x -> x.test(in)).count() != 1) {
                h.fail("a T" + t + " console is its middle ringed by eight (D304)");
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 2000)
    public void the_core_screen_is_worked_from_the_left_desk_aboard_and_damage_spares_the_desks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos core = new BlockPos(2, 3, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 1; x <= 17; x++) {
            h.setBlock(new BlockPos(x, 2, 2), Blocks.STONE_BRICKS);
        }
        ModBlocks.MOBILE_BRIDGE_CONSOLE_T3.get().place(level, h.absolutePos(new BlockPos(15, 3, 2)), Direction.NORTH);
        BlockPos corePos = h.absolutePos(core);
        AtomicReference<BlockPos> leftDesk = new AtomicReference<>(), rightDesk = new AtomicReference<>(), coreAboard = new AtomicReference<>();
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Runnable cleanUp = () -> {
                BridgeConsolePartBlock.forget(player);
                ValkyrienSkiesBridge.remove(level, id, true);
            };
            Waits.pollThen(h, TIMEOUT, () -> {
                Optional<ValkyrienSkiesBridge.Construct> c = ValkyrienSkiesBridge.construct(level.getServer(), id);
                if (c.isEmpty() || c.get().shipyardMin() == null || c.get().shipyardMax() == null) {
                    return false;
                }
                for (BlockPos q : BlockPos.betweenClosed(c.get().shipyardMin(), c.get().shipyardMax())) {
                    BlockState s = level.getBlockState(q);
                    if (s.getBlock() instanceof BridgeConsolePartBlock) {
                        (s.getValue(BridgeConsolePartBlock.SLICE) == BridgeConsolePartBlock.LEFT ? leftDesk : rightDesk).set(q.immutable());
                    } else if (s.is(ModBlocks.MOBILE_CORE.get())) {
                        coreAboard.set(q.immutable());
                    }
                }
                return leftDesk.get() != null && rightDesk.get() != null && coreAboard.get() != null;
            }, () -> {
                Vec3 desk = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(leftDesk.get()));
                player.setPos(desk.x, desk.y, desk.z + 1.5);
                String why = null;
                if (CoreService.canReach(player, level, coreAboard.get())) {
                    why = "thirteen blocks from the core, it is out of reach until the desk is used";
                } else {
                    BridgeConsolePartBlock.remember(player, leftDesk.get());
                    if (!CoreService.canReach(player, level, coreAboard.get())) {
                        why = "having opened it from the left desk, the core screen is worked from there (D302)";
                    } else {
                        player.setPos(desk.x, desk.y, desk.z + 12);
                        if (CoreService.canReach(player, level, coreAboard.get())) {
                            why = "twelve blocks from the desk, out of reach again";
                        } else {
                            player.setPos(desk.x, desk.y, desk.z + 1.5);
                            BridgeConsolePartBlock.remember(player, rightDesk.get());
                            if (CoreService.canReach(player, level, coreAboard.get())) {
                                why = "the right desk is Damage Control's, not the core's";
                            } else {
                                List<BlockPos> broken = Damage.knock(level, id, desk, 50);
                                if (broken.contains(leftDesk.get()) || broken.contains(rightDesk.get())
                                        || !(level.getBlockState(leftDesk.get()).getBlock() instanceof BridgeConsolePartBlock)) {
                                    why = "damage spares the desks as it spares the helm: " + broken.size();
                                }
                            }
                        }
                    }
                }
                cleanUp.run();
                if (why != null) {
                    h.fail(why);
                } else {
                    h.succeed();
                }
            }, () -> {
                cleanUp.run();
                h.fail("the construct never formed with its console aboard");
            });
        });
    }
}
