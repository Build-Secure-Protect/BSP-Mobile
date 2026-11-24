package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.ChannelBlock;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.JetSize;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import com.mrgregles.bsp_mobile.construct.ThrottleBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-15b: the channels. A dye puts a part on a channel and the same dye gives it back to the helm; the bus reads the
 * throttles and receivers aboard (the strongest source wins); a throttle's handle moves a step from its top and HOLD
 * keeps the height; a channelled part runs at its channel's power, a held channel's lifters join the flight computer.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class ControlGameTests {
    private static final BlockPos CORE = new BlockPos(10, 2, 10);
    private static final int ORANGE = 1, MAGENTA = 2, LIGHT_BLUE = 3;

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_dye_puts_a_part_on_a_channel_and_the_same_dye_gives_it_back(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        h.setBlock(CORE, ModBlocks.MOBILE_CORE.get());
        h.setBlock(CORE.east(), ModBlocks.MOBILE_ENGINE.get());
        BlockPos engine = h.absolutePos(CORE.east());
        ItemStack orange = new ItemStack(Items.ORANGE_DYE);
        Channels.dye(level, engine, level.getBlockState(engine), player, orange);
        if (Channels.of(level, engine, level.getBlockState(engine)) != ORANGE || orange.getCount() != 1) {
            h.fail("an orange dye puts the engine on the orange channel and is not used up");
            return;
        }
        BlockPos jet = h.absolutePos(CORE.west());
        JetBlock.place(level, jet, Direction.WEST, JetSize.MEDIUM);
        BlockPos filler = JetSize.MEDIUM.cell(jet, 5, Direction.WEST);
        level.getBlockState(filler).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(filler), Direction.UP, filler, false));
        Parts p = CoreService.aboard(level, Gather.gather(level, h.absolutePos(CORE), 200)).parts();
        Drive.Part e = p.thrusters().stream().filter(t -> t.kind() == Drive.Kind.ENGINE).findFirst().orElseThrow();
        Drive.Part j = p.thrusters().stream().filter(t -> t.kind() == Drive.Kind.JET).findFirst().orElseThrow();
        if (e.channel() != ORANGE || j.channel() != -1) {
            h.fail("the engine is on orange, the jet (an empty hand on its filler) still the helm's: " + e.channel() + ", " + j.channel());
            return;
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LIGHT_BLUE_DYE));
        level.getBlockState(filler).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(filler), Direction.UP, filler, false));
        Channels.dye(level, engine, level.getBlockState(engine), player, orange);
        p = CoreService.aboard(level, Gather.gather(level, h.absolutePos(CORE), 200)).parts();
        e = p.thrusters().stream().filter(t -> t.kind() == Drive.Kind.ENGINE).findFirst().orElseThrow();
        j = p.thrusters().stream().filter(t -> t.kind() == Drive.Kind.JET).findFirst().orElseThrow();
        if (e.channel() != -1 || j.channel() != LIGHT_BLUE || level.getBlockState(jet).getValue(Channels.PART_CHANNEL) != LIGHT_BLUE) {
            h.fail("the same dye gives the engine back to the helm; a dye on a filler puts the whole jet (its controller) on the channel: " + e.channel() + ", " + j.channel());
            return;
        }
        level.destroyBlock(jet, false);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_bus_reads_the_throttles_and_receivers_and_the_strongest_wins(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.setBlock(CORE, ModBlocks.MOBILE_CORE.get());
        h.setBlock(CORE.east(), ModBlocks.MOBILE_THROTTLE.get().defaultBlockState().setValue(Channels.CONTROL_CHANNEL, ORANGE).setValue(ThrottleBlock.LEVEL, 7));
        h.setBlock(CORE.west(), ModBlocks.MOBILE_CHANNEL_RECEIVER.get().defaultBlockState().setValue(Channels.CONTROL_CHANNEL, ORANGE));
        h.setBlock(CORE.west().below(), Blocks.REDSTONE_BLOCK);
        h.setBlock(CORE.north(), ModBlocks.MOBILE_CHANNEL_RECEIVER.get().defaultBlockState().setValue(Channels.CONTROL_CHANNEL, MAGENTA));
        h.setBlock(CORE.south(), ModBlocks.MOBILE_THROTTLE.get().defaultBlockState().setValue(Channels.CONTROL_CHANNEL, LIGHT_BLUE).setValue(ThrottleBlock.HOLD, true));
        ((ThrottleBlockEntity) level.getBlockEntity(h.absolutePos(CORE.south()))).setHoldY(80);
        // the receiver updates its power from its neighbour
        BlockPos rx = h.absolutePos(CORE.west());
        level.getBlockState(rx).neighborChanged(level, rx, Blocks.REDSTONE_BLOCK, rx.below(), false);
        Parts p = CoreService.aboard(level, Gather.gather(level, h.absolutePos(CORE), 200)).parts();
        Channels.Bus bus = Channels.read(level, p.controls());
        if (p.controls().size() != 4 || level.getBlockState(rx).getValue(ChannelBlock.POWER) != 15) {
            h.fail("four controls aboard and the powered receiver at 15: " + p.controls().size());
            return;
        }
        if (bus.values()[ORANGE] != 1f || bus.values()[MAGENTA] != 0f || bus.holdMask() != 1 << LIGHT_BLUE || bus.holdY() != 80) {
            h.fail("orange at full (the receiver beats the throttle's 0.7), magenta off, light blue held at 80: "
                    + bus.values()[ORANGE] + " " + bus.values()[MAGENTA] + " " + bus.holdMask() + " " + bus.holdY());
            return;
        }
        if (!com.mrgregles.bsp_mobile.construct.HelmService.active(bus) || com.mrgregles.bsp_mobile.construct.HelmService.active(Channels.Bus.NONE)) {
            h.fail("channels at work count as driving (D101); none at work do not");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_throttle_steps_from_its_top_and_holds_the_height(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos pos = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(pos, ModBlocks.MOBILE_THROTTLE.get().defaultBlockState().setValue(ThrottleBlock.FACING, Direction.NORTH), 3);
        Vec3 front = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.2); // north half of the top
        Vec3 back = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.8);
        for (int i = 0; i < 3; i++) {
            level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(front, Direction.UP, pos, false));
        }
        level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(back, Direction.UP, pos, false));
        if (level.getBlockState(pos).getValue(ThrottleBlock.LEVEL) != 2) {
            h.fail("three steps up and one down leave it at 2: " + level.getBlockState(pos).getValue(ThrottleBlock.LEVEL));
            return;
        }
        player.setShiftKeyDown(true);
        level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(front, Direction.UP, pos, false));
        BlockState held = level.getBlockState(pos);
        double y = ((ThrottleBlockEntity) level.getBlockEntity(pos)).holdY();
        if (!held.getValue(ThrottleBlock.HOLD) || y != pos.getY()) {
            h.fail("sneaking switches HOLD on and keeps the height where it stands: " + held + " " + y);
            return;
        }
        player.setShiftKeyDown(false);
        level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(front, Direction.UP, pos, false));
        if (level.getBlockState(pos).getValue(ThrottleBlock.HOLD)) {
            h.fail("touching the handle takes it off HOLD");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_channel_runs_its_parts_and_a_held_channel_joins_the_flight_computer(GameTestHelper h) {
        Drive.Tuning bare = new Drive.Tuning(30, 0, 0, 0, 1000, 6, 0.6, 0, 0);
        Drive.Part lifter = new Drive.Part(Drive.Kind.JET, 0, 0, 0, 0, 1, 0, 300_000, MAGENTA, false, false);
        float[] ch = new float[16];
        ch[MAGENTA] = 0.5f;
        Drive.Body body = Drive.Body.still(10_000, 5_000); // weight 100 kN
        Drive.Command manual = new Drive.Command(List.of(lifter), 10, 0, 0, 0, false, 0, -1, 10, 1, 70, Double.MAX_VALUE, Double.MAX_VALUE, 1, bare, ch);
        Drive.Forces m = Drive.forces(body, manual);
        if (Math.abs(m.fy() - 150_000) > 1e-6 || Math.abs(m.channelUse()[MAGENTA] - 0.5f) > 1e-6) {
            h.fail("a manual channel at half runs the jet at half, whatever the weight: " + m.fy());
            return;
        }
        // held at 80 from 70: the flight computer takes the jet and climbs (5 a second wanted, 10 a second each second)
        Drive.Command held = new Drive.Command(List.of(lifter), 10, 0, 0, 0, false, 0, -1, 10, 1, 70, Double.MAX_VALUE, Double.MAX_VALUE, 1, bare,
                new float[16], 1 << MAGENTA, 80);
        Drive.Forces f = Drive.forces(body, held);
        if (Math.abs(f.fy() - 10_000 * 20) > 1e-6 || f.channelUse()[MAGENTA] <= 0.5f) {
            h.fail("a held channel's lifter climbs toward the held height: " + f.fy() + ", use " + f.channelUse()[MAGENTA]);
            return;
        }
        // at the held height it only holds
        Drive.Command there = new Drive.Command(List.of(lifter), 10, 0, 0, 0, false, 0, -1, 10, 1, 80, Double.MAX_VALUE, Double.MAX_VALUE, 1, bare,
                new float[16], 1 << MAGENTA, 80);
        if (Math.abs(Drive.forces(body, there).fy() - 100_000) > 1e-6) {
            h.fail("at the held height the lift holds the weight");
            return;
        }
        h.succeed();
    }

    /** MB-19b: what the Throttle screen asks, done on the server: channel, handle, HOLD and its target, within limits. */
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_throttle_screen_sets_channel_handle_hold_and_target(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.setBlock(CORE, ModBlocks.MOBILE_THROTTLE.get());
        BlockPos t = h.absolutePos(CORE);
        ThrottleBlock.act(level, t, ThrottleBlock.Action.CHANNEL, 4);
        ThrottleBlock.act(level, t, ThrottleBlock.Action.LEVEL, 7);
        ThrottleBlock.act(level, t, ThrottleBlock.Action.TARGET, 5); // not holding: no target to move
        BlockState s = level.getBlockState(t);
        ThrottleBlockEntity be = (ThrottleBlockEntity) level.getBlockEntity(t);
        if (s.getValue(Channels.CONTROL_CHANNEL) != 4 || s.getValue(ThrottleBlock.LEVEL) != 7 || s.getValue(ThrottleBlock.HOLD) || be.holdY() != 0) {
            h.fail("channel 4, handle at 7, no HOLD and no target yet: " + s + " " + be.holdY());
            return;
        }
        ThrottleBlock.act(level, t, ThrottleBlock.Action.HOLD, 1);
        double held = be.holdY();
        ThrottleBlock.act(level, t, ThrottleBlock.Action.TARGET, 3);
        ThrottleBlock.act(level, t, ThrottleBlock.Action.TARGET, 50); // at most ten at a time
        if (!level.getBlockState(t).getValue(ThrottleBlock.HOLD) || be.holdY() != held + 13) {
            h.fail("HOLD holds the height it had, the target moves by 3 then by no more than 10: " + held + " -> " + be.holdY());
            return;
        }
        ThrottleBlock.act(level, t, ThrottleBlock.Action.LEVEL, 2);
        if (level.getBlockState(t).getValue(ThrottleBlock.HOLD) || level.getBlockState(t).getValue(ThrottleBlock.LEVEL) != 2
                || ThrottleBlock.act(level, t.above(5), ThrottleBlock.Action.LEVEL, 3)) {
            h.fail("setting the handle takes it off HOLD; nothing else is a throttle");
            return;
        }
        h.succeed();
    }
}
