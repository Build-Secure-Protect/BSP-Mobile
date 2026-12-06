package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.DualThrottleBlock;
import com.mrgregles.bsp_mobile.construct.DualThrottleBlockEntity;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.Health;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import com.mrgregles.bsp_mobile.network.ThrottleActionPacket;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * MB-50d (D294 to D299): the Dual Throttle. Two levers in one block, each its own throttle: worked by hand from its two
 * halves (D295), each driving its own channel and holding its own height on the bus, never joining a bank (D296),
 * counted as a control aboard, its state saved, the screen's packet carrying the lever; T1 to T4 tougher by D292 and
 * crafted by D297.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class DualThrottleGameTests {
    private static Block tier(int t) {
        return ModBlocks.DUAL_THROTTLES.get(t - 1).get();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_half_of_its_top_works_its_own_lever(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos pos = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(pos, tier(1).defaultBlockState().setValue(DualThrottleBlock.FACING, Direction.NORTH), 3);
        // facing north: the left lever is the west half, the right the east; the front is the north half
        Vec3 leftFront = new Vec3(pos.getX() + 0.25, pos.getY() + 0.5, pos.getZ() + 0.2), rightFront = new Vec3(pos.getX() + 0.75, pos.getY() + 0.5, pos.getZ() + 0.2),
                rightBack = new Vec3(pos.getX() + 0.75, pos.getY() + 0.5, pos.getZ() + 0.8);
        if (DualThrottleBlock.leverAt(Direction.NORTH, pos, leftFront) != DualThrottleBlock.LEFT || DualThrottleBlock.leverAt(Direction.SOUTH, pos, leftFront) != DualThrottleBlock.RIGHT) {
            h.fail("the west half is the left lever facing north, the right facing south");
            return;
        }
        for (int i = 0; i < 3; i++) {
            level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(leftFront, Direction.UP, pos, false));
        }
        level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(rightFront, Direction.UP, pos, false));
        level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(rightFront, Direction.UP, pos, false));
        level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(rightBack, Direction.UP, pos, false));
        DualThrottleBlockEntity be = (DualThrottleBlockEntity) level.getBlockEntity(pos);
        if (be.level(DualThrottleBlock.LEFT) != 3 || be.level(DualThrottleBlock.RIGHT) != 1) {
            h.fail("three steps on the left, two up and one down on the right: " + be.level(0) + " " + be.level(1));
            return;
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ORANGE_DYE));
        level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(rightFront, Direction.UP, pos, false));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(leftFront, Direction.UP, pos, false));
        player.setShiftKeyDown(false);
        if (be.channel(DualThrottleBlock.RIGHT) != 1 || be.channel(DualThrottleBlock.LEFT) != 0 || !be.hold(DualThrottleBlock.LEFT)
                || be.hold(DualThrottleBlock.RIGHT) || be.holdY(DualThrottleBlock.LEFT) != pos.getY()) {
            h.fail("the dye sets the right lever's channel only; sneaking holds the left lever at its height");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void its_levers_drive_their_own_channels_and_it_is_a_control_aboard(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(pos, tier(2).defaultBlockState(), 3);
        DualThrottleBlock.act(level, pos, DualThrottleBlock.LEFT, ThrottleBlock.Action.CHANNEL, 4);
        DualThrottleBlock.act(level, pos, DualThrottleBlock.LEFT, ThrottleBlock.Action.LEVEL, 7);
        DualThrottleBlock.act(level, pos, DualThrottleBlock.RIGHT, ThrottleBlock.Action.CHANNEL, 9);
        DualThrottleBlock.act(level, pos, DualThrottleBlock.RIGHT, ThrottleBlock.Action.HOLD, 1);
        DualThrottleBlock.act(level, pos, DualThrottleBlock.RIGHT, ThrottleBlock.Action.TARGET, 50); // ten at most
        Channels.Bus bus = Channels.read(level, List.of(pos));
        DualThrottleBlockEntity be = (DualThrottleBlockEntity) level.getBlockEntity(pos);
        if (bus.values()[4] != 0.7f || bus.holdMask() != 1 << 9 || bus.holdY() != pos.getY() + 10 || be.level(DualThrottleBlock.RIGHT) != 0) {
            h.fail("the left lever drives yellow at 0.7, the right holds cyan ten blocks up: " + bus.values()[4] + " " + bus.holdMask() + " " + bus.holdY());
            return;
        }
        Parts parts = Parts.count(level, Set.of(pos));
        if (!parts.controls().contains(pos)) {
            h.fail("the Dual Throttle is one of the controls aboard: " + parts.controls());
            return;
        }
        CompoundTag saved = be.saveWithoutMetadata();
        DualThrottleBlockEntity copy = new DualThrottleBlockEntity(pos, level.getBlockState(pos));
        copy.load(saved);
        if (copy.level(0) != 7 || copy.channel(0) != 4 || copy.channel(1) != 9 || !copy.hold(1) || copy.hold(0) || copy.holdY(1) != pos.getY() + 10) {
            h.fail("both levers are saved and read back: " + saved);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void it_never_joins_a_bank_and_the_screen_packet_names_the_lever(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos a = new BlockPos(4, 2, 4), dual = new BlockPos(5, 2, 4), c = new BlockPos(6, 2, 4);
        h.setBlock(a, ModBlocks.MOBILE_THROTTLE.get().defaultBlockState().setValue(ThrottleBlock.FACING, Direction.NORTH));
        h.setBlock(dual, tier(1).defaultBlockState().setValue(DualThrottleBlock.FACING, Direction.NORTH));
        h.setBlock(c, ModBlocks.MOBILE_THROTTLE.get().defaultBlockState().setValue(ThrottleBlock.FACING, Direction.NORTH));
        for (BlockPos p : List.of(a, c)) {
            if (level.getBlockState(h.absolutePos(p)).getValue(Grown.ACROSS) != Grown.Place.SINGLE) {
                h.fail("throttles either side of a Dual Throttle stay lone levers (D296)");
                return;
            }
        }
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new ThrottleActionPacket(h.absolutePos(dual), 1, ThrottleBlock.Action.LEVEL, 6).encode(buf);
        ThrottleActionPacket back = ThrottleActionPacket.decode(buf);
        FriendlyByteBuf single = new FriendlyByteBuf(Unpooled.buffer());
        new ThrottleActionPacket(h.absolutePos(a), ThrottleBlock.Action.LEVEL, 3).encode(single);
        if (back.lever() != 1 || back.value() != 6 || back.action() != ThrottleBlock.Action.LEVEL || ThrottleActionPacket.decode(single).lever() != 0) {
            h.fail("the screen's packet carries the lever (1 for the right) and 0 for a single throttle: " + back);
            return;
        }
        if (ThrottleBlock.act(level, h.absolutePos(dual), ThrottleBlock.Action.LEVEL, 5) || DualThrottleBlock.act(level, h.absolutePos(a), 0, ThrottleBlock.Action.LEVEL, 5)) {
            h.fail("each kind's action refuses the other kind's block");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_tier_is_tougher_and_crafted_from_the_one_below(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        float[] health = {40f, 45f, 50f, 55f};
        for (int t = 1; t <= 4; t++) {
            Block b = tier(t);
            BlockPos p = h.absolutePos(new BlockPos(3 + t, 2, 8));
            level.setBlock(p, b.defaultBlockState(), 3);
            if (((DualThrottleBlock) b).tier() != t || b.defaultDestroyTime() != ThrottleBlock.hardness(t) || b.getExplosionResistance() != ThrottleBlock.resistance(t)
                    || Health.max(level.getBlockState(p), level, p) != health[t - 1] || !(level.getBlockEntity(p) instanceof DualThrottleBlockEntity)) {
                h.fail("a T" + t + " Dual Throttle is as tough as a T" + t + " throttle (D292) and keeps its levers in its block entity");
                return;
            }
            Optional<? extends Recipe<?>> r = level.getRecipeManager().byKey(ResourceLocation.tryParse(BSPMobile.MODID + ":mobile_dual_throttle_t" + t));
            ItemStack from = new ItemStack(t == 1 ? ModBlocks.MOBILE_THROTTLE.get() : tier(t - 1));
            long count = r.map(x -> x.getIngredients().stream().filter(i -> !i.isEmpty()).count()).orElse(0L);
            long ofFrom = r.map(x -> x.getIngredients().stream().filter(i -> i.test(from)).count()).orElse(0L);
            if (r.isEmpty() || r.get().getResultItem(level.registryAccess()).getItem() != b.asItem() || r.get().getResultItem(level.registryAccess()).getCount() != 1
                    || (t == 1 ? count != 3 || ofFrom != 2 : count != 5 || ofFrom != 1)) {
                h.fail("a T" + t + " Dual Throttle is crafted as D297 says, making one: " + count + " " + ofFrom);
                return;
            }
        }
        h.succeed();
    }
}
