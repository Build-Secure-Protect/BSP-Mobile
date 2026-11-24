package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-17f: the grown Mobile Engine (D117, D120 to D123). A turn steps the top clockwise about the front; engines facing
 * and turned alike join, cylinders along the front up to three, banks across up to two, one tile thick; a vertical
 * engine's cylinders run up and down; the plinth's bays alternate; one dye puts the whole engine on a channel and every
 * tile still pushes.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class EngineGameTests {
    private static BlockState engine(Direction facing, int turn) {
        return ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, facing).setValue(EngineBlock.TURN, turn);
    }

    private static int box(GameTestHelper h, int x, int y, int z) {
        return Grown.box(h.getLevel(), h.absolutePos(new BlockPos(x, y, z))).size();
    }

    private static String places(BlockState s) {
        return s.getValue(Grown.ALONG).getSerializedName() + "/" + s.getValue(Grown.ACROSS).getSerializedName();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_turn_steps_the_top_round_the_front(GameTestHelper h) {
        if (EngineBlock.top(Direction.NORTH, 0) != Direction.UP || EngineBlock.top(Direction.NORTH, 1) != Direction.EAST || EngineBlock.top(Direction.NORTH, 2) != Direction.DOWN
                || EngineBlock.top(Direction.UP, 0) != Direction.NORTH || EngineBlock.turnFor(Direction.UP, Direction.SOUTH) != 2
                || EngineBlock.turnFor(Direction.EAST, Direction.UP) != 0) {
            h.fail("facing north the top goes up, east, down; facing up it starts north and south is two turns");
            return;
        }
        // every one of the 24 ways keeps its front, top and left at right angles
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Direction f : Direction.values()) {
            for (int t = 0; t < 4; t++) {
                Grown.Frame fr = ((EngineBlock) ModBlocks.MOBILE_ENGINE.get()).frame(engine(f, t));
                if (fr.front().getAxis() == fr.left().getAxis() || fr.front().getAxis() == fr.down().getAxis() || fr.left().getAxis() == fr.down().getAxis()) {
                    h.fail("a frame with two parallel sides: " + f + " " + t + " " + fr);
                    return;
                }
                seen.add(f + "/" + fr.down());
            }
        }
        if (seen.size() != 24) {
            h.fail("the six facings and four turns sit 24 different ways: " + seen.size());
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void engines_join_cylinders_along_and_banks_across(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        // a V facing north: three cylinders north to south, two banks west and east
        for (int x = 3; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                h.setBlock(new BlockPos(x, 2, z), engine(Direction.NORTH, 0));
            }
        }
        BlockState crank = h.getBlockState(new BlockPos(3, 2, 2)), tail = h.getBlockState(new BlockPos(4, 2, 4));
        if (box(h, 4, 2, 3) != 6 || !places(crank).equals("first/first") || !places(tail).equals("last/last")
                || crank.getValue(EngineBlock.BAY) != EngineBlock.Bay.HATCH || h.getBlockState(new BlockPos(3, 2, 3)).getValue(EngineBlock.BAY) != EngineBlock.Bay.LOUVRE) {
            h.fail("a V of six: the north-west tile leads, the south-east tile ends, hatch and louvre down the plinth: " + box(h, 4, 2, 3) + " " + places(crank) + " " + places(tail));
            return;
        }
        // a third bank and a fourth cylinder pass the limits; a layer on top is another engine
        h.setBlock(new BlockPos(5, 2, 2), engine(Direction.NORTH, 0));
        h.setBlock(new BlockPos(3, 3, 2), engine(Direction.NORTH, 0));
        h.setBlock(new BlockPos(3, 2, 5), engine(Direction.NORTH, 0));
        if (box(h, 4, 2, 3) != 6 || box(h, 5, 2, 2) != 1 || box(h, 3, 3, 2) != 1 || box(h, 3, 2, 5) != 1) {
            h.fail("three cylinders, two banks and one tile thick at most: " + box(h, 4, 2, 3) + " " + box(h, 5, 2, 2) + " " + box(h, 3, 3, 2) + " " + box(h, 3, 2, 5));
            return;
        }
        // facing or turned another way, it does not join
        h.setBlock(new BlockPos(10, 2, 10), engine(Direction.NORTH, 0));
        h.setBlock(new BlockPos(10, 2, 11), engine(Direction.SOUTH, 0));
        h.setBlock(new BlockPos(12, 2, 10), engine(Direction.NORTH, 0));
        h.setBlock(new BlockPos(12, 2, 11), engine(Direction.NORTH, 1));
        if (box(h, 10, 2, 10) != 1 || box(h, 12, 2, 10) != 1) {
            h.fail("engines facing or turned differently stay apart");
            return;
        }
        // facing up: the cylinders run up and down, the front on top
        for (int y = 2; y <= 4; y++) {
            h.setBlock(new BlockPos(16, y, 16), engine(Direction.UP, 0));
        }
        if (box(h, 16, 3, 16) != 3 || !h.getBlockState(new BlockPos(16, 4, 16)).getValue(Grown.ALONG).equals(Grown.Place.FIRST)) {
            h.fail("three engines facing up make one, the top tile first: " + box(h, 16, 3, 16));
            return;
        }
        // one dye on any tile, the whole engine on its channel; every tile still pushes
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos dyed = h.absolutePos(new BlockPos(4, 2, 4));
        Channels.dye(level, dyed, level.getBlockState(dyed), player, new ItemStack(Items.RED_DYE));
        long red = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts().thrusters().stream()
                .filter(p -> p.kind() == Drive.Kind.ENGINE && p.channel() == DyeColor.RED.getId()).count();
        if (red != 6) {
            h.fail("the V's six tiles on red, each pushing: " + red);
            return;
        }
        h.succeed();
    }
}
