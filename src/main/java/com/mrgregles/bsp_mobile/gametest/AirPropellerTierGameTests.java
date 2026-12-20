package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.AirPropellerBlock;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;

/**
 * MB-30a (D169, D170, D200 to D204): the T2 Air Propellers and the propellers' {@code roll}. A T2 on the T1's engine
 * pushes its own figure and its engine burns as much more, so the push per fuel is the T1's; a Heavy T2 on a one-tile
 * engine gives half; the T2s are a quarter tougher and their cards say T2; each is crafted from its T1 ringed by iron and
 * copper. Roll is the placer's facing when a propeller faces up or down and north otherwise, turns with a rotation and a
 * mirror, and the Marine Propellers carry it too.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class AirPropellerTierGameTests {
    private static Parts parts(GameTestHelper h, BlockPos... rel) {
        Set<BlockPos> blocks = new java.util.HashSet<>();
        for (BlockPos r : rel) {
            blocks.add(h.absolutePos(r));
        }
        return Parts.count(h.getLevel(), blocks);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6 * Math.max(1, Math.abs(b));
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t2_propeller_pushes_more_and_its_engine_burns_as_much_more(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos engine = new BlockPos(6, 4, 6), engine2 = new BlockPos(6, 4, 7), prop = new BlockPos(6, 4, 5);
        BlockState eng = ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH);
        h.setBlock(engine, eng);
        double rate = MobileConfig.fuelEngineRate();
        // the T1 Light on a one-tile engine, for the push per fuel
        h.setBlock(prop, ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        Drive.Part t1 = parts(h, engine, prop).thrusters().get(0);
        double t1PerFuel = t1.force() / Fuel.rate(t1, level);
        // the Light T2 on the same engine
        h.setBlock(prop, ModBlocks.MOBILE_AIR_PROPELLER_LIGHT_T2.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        List<Drive.Part> push = parts(h, engine, prop).thrusters();
        double light2 = 1000 * MobileConfig.partsPropellerLightT2Thrust();
        double burn = MobileConfig.partsPropellerLightT2Thrust() / MobileConfig.partsPropellerLightThrust();
        if (push.size() != 1 || push.get(0).kind() != Drive.Kind.PROPELLER || !near(push.get(0).force(), light2) || push.get(0).dz() != -1) {
            h.fail("the Light T2 on a one-tile engine pulls north with its full T2 thrust; the engine pushes nothing: " + push);
            return;
        }
        if (!near(Fuel.rate(push.get(0), level), rate * burn) || !near(push.get(0).force() / Fuel.rate(push.get(0), level), t1PerFuel)) {
            h.fail("its engine burns its tile rate x " + burn + ", so the push per fuel is the T1's: " + Fuel.rate(push.get(0), level));
            return;
        }
        // the Heavy T2: half on one tile, full on two
        h.setBlock(prop, ModBlocks.MOBILE_AIR_PROPELLER_HEAVY_T2.get().defaultBlockState().setValue(AirPropellerBlock.FACING, Direction.NORTH));
        double heavy2 = 1000 * MobileConfig.partsPropellerHeavyT2Thrust();
        double heavyBurn = MobileConfig.partsPropellerHeavyT2Thrust() / MobileConfig.partsPropellerHeavyThrust();
        Drive.Part half = parts(h, engine, prop).thrusters().get(0);
        if (!near(half.force(), heavy2 / 2) || !near(Fuel.rate(half, level), rate * heavyBurn)) {
            h.fail("a Heavy T2 on a one-tile engine gives half its thrust, its one tile burning x" + heavyBurn + ": " + half + " " + Fuel.rate(half, level));
            return;
        }
        h.setBlock(engine2, eng);
        if (Grown.box(level, h.absolutePos(engine)).size() != 2) {
            h.fail("two engine tiles one behind the other are one engine of two tiles");
            return;
        }
        Drive.Part full = parts(h, engine, engine2, prop).thrusters().get(0);
        if (!near(full.force(), heavy2) || !near(Fuel.rate(full, level), 2 * rate * heavyBurn)) {
            h.fail("a Heavy T2 on a two-tile engine gives its full thrust, both tiles burning x" + heavyBurn + ": " + full + " " + Fuel.rate(full, level));
            return;
        }
        // its disc is the Heavy's: a plank two above the hub stops it
        h.setBlock(prop.above(2), Blocks.OAK_PLANKS);
        if (parts(h, engine, engine2, prop, prop.above(2)).thrusters().get(0).force() != 0) {
            h.fail("the Heavy T2's 5-wide disc reaches two above the hub");
            return;
        }
        h.setBlock(prop.above(2), Blocks.AIR);
        for (BlockPos p : new BlockPos[]{engine, engine2, prop}) {
            h.setBlock(p, Blocks.AIR);
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_t2_propeller_is_tougher_says_t2_and_is_crafted_from_its_t1(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(4, 2, 4);
        Block t1 = ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get(), t2 = ModBlocks.MOBILE_AIR_PROPELLER_LIGHT_T2.get();
        float hard1 = t1.defaultBlockState().getDestroySpeed(level, h.absolutePos(at)), hard2 = t2.defaultBlockState().getDestroySpeed(level, h.absolutePos(at));
        if (Math.abs(hard2 - hard1 * 1.25F) > 1e-4 || Math.abs(t2.getExplosionResistance() - t1.getExplosionResistance() * 1.25F) > 1e-4) {
            h.fail("a T2 is a quarter harder and stronger than its T1: " + hard1 + " " + hard2);
            return;
        }
        PartCards.Card card = PartCards.of(ModBlocks.MOBILE_AIR_PROPELLER_HEAVY_T2_ITEM.get());
        if (card == null || card.tier() != 2 || !near(card.stats().get(0).value(), MobileConfig.partsPropellerHeavyT2Thrust())
                || PartCards.of(ModBlocks.MOBILE_AIR_PROPELLER_HEAVY_ITEM.get()).tier() != 1) {
            h.fail("the Heavy T2's card says T2 and its T2 thrust; the T1's says T1: " + card);
            return;
        }
        String[][] pairs = {{"mobile_air_propeller_light_t2", "mobile_air_propeller_light_t1"}, {"mobile_air_propeller_heavy_t2", "mobile_air_propeller_heavy_t1"}};
        for (String[] pair : pairs) {
            Recipe<?> r = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, pair[0])).orElse(null);
            if (r == null) {
                h.fail("a recipe for " + pair[0]);
                return;
            }
            ItemStack out = r.getResultItem(level.registryAccess());
            List<Ingredient> in = r.getIngredients();
            ItemStack t1Item = new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new ResourceLocation(BSPMobile.MODID, pair[1])));
            boolean ring = in.size() == 9 && in.get(4).test(t1Item) && in.get(0).test(new ItemStack(Items.COPPER_INGOT)) && in.get(1).test(new ItemStack(Items.IRON_INGOT))
                    && in.get(8).test(new ItemStack(Items.COPPER_INGOT)) && in.get(7).test(new ItemStack(Items.IRON_INGOT));
            if (out.getCount() != 1 || !BSPMobile.MODID.equals(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(out.getItem()).getNamespace())
                    || !pair[0].equals(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(out.getItem()).getPath()) || !ring) {
                h.fail(pair[0] + " is one, from its T1 ringed by iron on the sides and copper on the corners: " + out + " " + in.size());
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_propeller_facing_up_or_down_takes_the_placers_roll(GameTestHelper h) {
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        player.setYRot(90); // looking west
        BlockPos at = h.absolutePos(new BlockPos(5, 2, 5));
        for (Block b : new Block[]{ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get(), ModBlocks.MOBILE_AIR_PROPELLER_HEAVY_T2.get(),
                ModBlocks.MOBILE_MARINE_PROPELLER.get(), ModBlocks.MOBILE_MARINE_PROPELLER_LARGE.get()}) {
            ItemStack stack = new ItemStack(b);
            BlockState up = b.getStateForPlacement(new BlockPlaceContext(h.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
            BlockState side = b.getStateForPlacement(new BlockPlaceContext(h.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.EAST, at, false)));
            if (up == null || up.getValue(AirPropellerBlock.FACING) != Direction.UP || up.getValue(AirPropellerBlock.ROLL) != Direction.WEST) {
                h.fail(b + " placed on a top face faces up, its roll the way the placer looks (west): " + up);
                return;
            }
            if (side == null || side.getValue(AirPropellerBlock.FACING) != Direction.EAST || side.getValue(AirPropellerBlock.ROLL) != Direction.NORTH) {
                h.fail(b + " placed on a side faces that way, its roll north: " + side);
                return;
            }
            BlockState turned = up.rotate(Rotation.CLOCKWISE_90);
            BlockState mirrored = up.mirror(Mirror.FRONT_BACK);
            BlockState sideTurned = side.rotate(Rotation.CLOCKWISE_90);
            if (turned.getValue(AirPropellerBlock.ROLL) != Direction.NORTH || turned.getValue(AirPropellerBlock.FACING) != Direction.UP
                    || mirrored.getValue(AirPropellerBlock.ROLL) != Direction.EAST
                    || sideTurned.getValue(AirPropellerBlock.FACING) != Direction.SOUTH || sideTurned.getValue(AirPropellerBlock.ROLL) != Direction.NORTH) {
                h.fail(b + ": a quarter turn turns the roll (west to north), a mirror flips it (west to east), a sideways one keeps north: "
                        + turned + " " + mirrored + " " + sideTurned);
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_propellers_roll_changes_nothing_it_pushes(GameTestHelper h) {
        BlockPos engine = new BlockPos(8, 3, 8), prop = new BlockPos(8, 4, 8);
        h.setBlock(engine, ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.UP));
        double first = -1;
        for (Direction roll : Direction.Plane.HORIZONTAL) {
            h.setBlock(prop, AirPropellerBlock.facing(ModBlocks.MOBILE_AIR_PROPELLER_LIGHT_T2.get().defaultBlockState(), Direction.UP, roll));
            if (h.getBlockState(prop).getValue(AirPropellerBlock.ROLL) != roll) {
                h.fail("set facing up with roll " + roll);
                return;
            }
            Drive.Part p = parts(h, engine, prop).thrusters().get(0);
            if (p.dy() != 1 || p.force() <= 0 || (first >= 0 && !near(p.force(), first))) {
                h.fail("facing up it lifts the same whatever its roll: " + roll + " " + p);
                return;
            }
            first = p.force();
        }
        h.setBlock(prop, Blocks.AIR);
        h.setBlock(engine, Blocks.AIR);
        h.succeed();
    }
}
