package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Steering;
import com.mrgregles.bsp_mobile.construct.Wrench;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;

/**
 * MB-20g: STEER and REV (D143, DS52). The wrench's REV makes an engine push against its facing and its STEER marks it
 * steering; a grown engine takes both on every tile; a part without them refuses; in the force maths, with A held, two
 * steering engines either side of the centre of mass run opposite ways (the right one forward, the left one back), and
 * without STEER neither moves.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class SteeringGameTests {
    private static final Drive.Tuning BARE = new Drive.Tuning(30, 0, 0, 0, 1000, 6, 0.6, 0, 0);

    private static Drive.Command turning(List<Drive.Part> parts) {
        return new Drive.Command(parts, 10, 0, 1, 0, false, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE, Drive.NO_CHANNELS, 0, Double.NaN,
                Drive.NO_WATER, false, 0, 0, 20);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void steer_and_rev_turn_and_reverse_a_part(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos stand = h.absolutePos(new BlockPos(4, 2, 1));
        player.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ENGINEERS_WRENCHES.get(0).get()));
        BlockPos a = h.absolutePos(new BlockPos(4, 2, 3)), b = h.absolutePos(new BlockPos(4, 2, 4));
        var south = ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH);
        level.setBlock(a, south, 3);
        level.setBlock(b, south, 3);
        if (Grown.box(level, a).size() != 2 || Parts.count(level, Set.of(a)).thrusters().get(0).dz() != -1) {
            h.fail("two engine tiles in one engine, pushing north");
            return;
        }
        Wrench.View v = Wrench.view(level, a);
        if (v == null || !v.thrusts() || v.steer() || v.rev() || Wrench.apply(player, a, Wrench.Action.REV, 0) != null) {
            h.fail("an engine shows STEER and REV off, and the wrench sets REV");
            return;
        }
        if (!Steering.rev(level, b, level.getBlockState(b)) || Parts.count(level, Set.of(a, b)).thrusters().stream().anyMatch(p -> p.dz() != 1)) {
            h.fail("REV on every tile of the engine; it pushes south now");
            return;
        }
        if (Wrench.apply(player, a, Wrench.Action.STEER, 0) != null || Parts.count(level, Set.of(a, b)).thrusters().stream().anyMatch(p -> !p.steer())) {
            h.fail("STEER marks every tile steering");
            return;
        }
        BlockPos tank = h.absolutePos(new BlockPos(6, 2, 3));
        level.setBlock(tank, ModBlocks.MOBILE_FUEL_TANK.get().defaultBlockState(), 3);
        if (Wrench.apply(player, tank, Wrench.Action.STEER, 0) == null) {
            h.fail("a tank neither steers nor reverses");
            return;
        }
        // the force maths: two forward-pushing engines 2 blocks either side of the centre of mass, A held, no W
        Drive.Part right = new Drive.Part(Drive.Kind.ENGINE, 2, 0, 0, 0, 0, -1, 40_000, -1, true, false, 0L).withSteer(true);
        Drive.Part left = new Drive.Part(Drive.Kind.ENGINE, -2, 0, 0, 0, 0, -1, 40_000, -1, true, false, 0L).withSteer(true);
        Drive.Body still = new Drive.Body(1000, 1000, 1000, 1000, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0);
        double[] t = Drive.forces(still, turning(List.of(right, left))).throttles();
        double[] plain = Drive.forces(still, turning(List.of(right.withSteer(false), left.withSteer(false)))).throttles();
        if (t[0] != Drive.STEER_GAIN || t[1] != -Drive.STEER_GAIN || plain[0] != 0 || plain[1] != 0) {
            h.fail("A runs the right engine forward and the left one back; without STEER neither moves: " + t[0] + " " + t[1]);
            return;
        }
        h.succeed();
    }

    /**
     * MB-22d (D166, audit D1): a grown part keeps STEER and REV in its tiles' block entities, so the Built Jet has 24,576
     * block states (it had 98,304). REV set on a 2-long jet reverses its push; a third tile joining keeps it (the majority).
     */
    @GameTest(template = SetupGameTests.EMPTY)
    public void grown_parts_keep_their_switches_in_their_tiles(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        int jetStates = ModBlocks.MOBILE_BUILT_JET.get().getStateDefinition().getPossibleStates().size();
        int engineStates = ModBlocks.MOBILE_ENGINE.get().getStateDefinition().getPossibleStates().size();
        if (jetStates != 24_576 || engineStates != 1_536 || Steering.has(ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState()) == false) {
            h.fail("the switches are not blockstate: the Built Jet has 24,576 states, the engine 1,536: " + jetStates + " " + engineStates);
            return;
        }
        var north = ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState().setValue(com.mrgregles.bsp_mobile.construct.JetBlock.FACING, Direction.NORTH);
        BlockPos a = h.absolutePos(new BlockPos(16, 2, 3)), b = h.absolutePos(new BlockPos(16, 2, 4)), c = h.absolutePos(new BlockPos(16, 2, 5));
        level.setBlock(a, north, 3);
        level.setBlock(b, north, 3);
        Steering.set(level, a, Steering.REV, true);
        if (!Steering.rev(level, b, level.getBlockState(b)) || Steering.steer(level, a, level.getBlockState(a))) {
            h.fail("REV set on one tile reaches the whole jet, STEER stays off");
            return;
        }
        level.setBlock(c, north, 3);
        if (!Steering.rev(level, c, level.getBlockState(c))) {
            h.fail("a tile joining a reversed jet takes its REV (two against one)");
            return;
        }
        if (Parts.count(level, Set.of(a, b, c)).thrusters().stream().anyMatch(p -> p.dz() != -1)) {
            h.fail("a reversed jet facing north pushes north");
            return;
        }
        h.succeed();
    }
}
