package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.AirPropellerBlock;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.MarinePropellerBlock;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Water;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Set;

/**
 * MB-20d: the Marine Propeller (DS30, D110, D142, D149). On an engine it pulls the way it faces at full thrust, as the
 * water's kind (no thinning with the air), burning for its engine, which pushes nothing; a screw has no disc beyond its
 * block, a Large's 3-wide disc must be clear, and on a one-tile engine it gives half; the water at its hub is sampled
 * for the bite; the wrench's LOOK switches Cast Bronze and Scimitar, kept in its block entity.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class MarinePropellerGameTests {
    private static Parts parts(GameTestHelper h, BlockPos... rel) {
        Set<BlockPos> blocks = new java.util.HashSet<>();
        for (BlockPos r : rel) {
            blocks.add(h.absolutePos(r));
        }
        return Parts.count(h.getLevel(), blocks);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_marine_propeller_pushes_under_water_and_changes_its_look(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos engine = new BlockPos(4, 4, 4), prop = new BlockPos(4, 4, 3);
        h.setBlock(engine, ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));
        h.setBlock(prop, ModBlocks.MOBILE_MARINE_PROPELLER.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        h.setBlock(new BlockPos(3, 4, 3), Blocks.OAK_PLANKS); // beside the screw: it sweeps no wider than its block
        Parts p = parts(h, engine, prop, new BlockPos(3, 4, 3));
        Drive.Part part = p.thrusters().get(0);
        if (p.thrusters().size() != 1 || part.kind() != Drive.Kind.MARINE || part.force() != 1000 * MobileConfig.partsMarineThrust() || part.dz() != -1) {
            h.fail("one part, the water's kind, full thrust pulling north, a block beside it no matter: " + p.thrusters());
            return;
        }
        if (Fuel.rate(part, level) != MobileConfig.fuelEngineRate() || Drive.strength(part, 0.5) != part.force() * part.output()) {
            h.fail("it burns for its engine and does not thin with the air");
            return;
        }
        h.setBlock(new BlockPos(4, 3, 3), Blocks.WATER); // under the hub
        float[] water = Water.sample(level, p.thrusters());
        if (water.length != 1 || Float.isNaN(water[0])) {
            h.fail("the water at its hub is sampled for the bite");
            return;
        }
        h.setBlock(new BlockPos(4, 3, 3), Blocks.AIR);
        h.setBlock(prop, ModBlocks.MOBILE_MARINE_PROPELLER_LARGE.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        if (parts(h, engine, prop, new BlockPos(3, 4, 3)).thrusters().get(0).force() != 0) {
            h.fail("the Large's 3-wide disc reaches the plank beside it: it does not turn");
            return;
        }
        h.setBlock(new BlockPos(3, 4, 3), Blocks.AIR);
        if (Math.abs(parts(h, engine, prop).thrusters().get(0).force() - 500 * MobileConfig.partsMarineLargeThrust()) > 1e-6) {
            h.fail("a Large on a one-tile engine gives half");
            return;
        }
        BlockPos at = h.absolutePos(prop);
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos stand = h.absolutePos(new BlockPos(4, 3, 1));
        player.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ENGINEERS_WRENCHES.get(0).get()));
        String before = Wrench.view(level, at).look();
        var why = Wrench.apply(player, at, Wrench.Action.LOOK, 0);
        String after = Wrench.view(level, at).look();
        if (!"look.bsp_mobile.cast_bronze".equals(before) || why != null || !"look.bsp_mobile.scimitar".equals(after)
                || !(level.getBlockEntity(at) instanceof MarinePropellerBlock.Entity e) || e.style() != MarinePropellerBlock.Style.SCIMITAR) {
            h.fail("Cast Bronze when placed; the wrench's LOOK makes it Scimitar, kept in its block entity: " + before + " " + why + " " + after);
            return;
        }
        h.succeed();
    }
}
