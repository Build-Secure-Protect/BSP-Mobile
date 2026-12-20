package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.CoaxialLiftRotorBlock;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.LiftRotorBlock;
import com.mrgregles.bsp_mobile.construct.LiftRotorPartBlock;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Preflight;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * MB-30g (D231 to D237): the Coaxial Lift Rotor. Set down whole, its fillers are its own and find their controller; a
 * 4-tile engine touching the base turns it at two thirds and a 6-tile engine (3 by 2) at full, each tile burning the
 * plain rate, so its lift per fuel is the Lift Rotor's; a block in its mast or either disc (two and three above the base)
 * stops it and the pre-flight check counts it, while one beyond the upper disc's round edge or four above does not, and
 * a block three above a Lift Rotor still leaves the Lift Rotor turning; a filler mined breaks the whole rotor; it is as
 * tough as the Lift Rotor, its card says T3, its lift and a 6-tile engine, and it is crafted from two Lift Rotors.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class CoaxialLiftRotorGameTests {
    private static Parts parts(GameTestHelper h, List<BlockPos> abs) {
        return Parts.count(h.getLevel(), Set.copyOf(abs));
    }

    private static Preflight.Result disc(GameTestHelper h, Parts p) {
        return Preflight.run(h.getLevel(), p, Fuel.Networks.NONE, 0, 1).stream().filter(r -> r.check() == Preflight.Check.DISC).findFirst().orElseThrow();
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6 * Math.max(1, Math.abs(b));
    }

    /** Engine tiles west of a base whose controller is {@code ctrl} (facing up, rolled north): two banks, {@code rows} cylinders from the base's north edge. */
    private static List<BlockPos> engine(ServerLevel level, BlockPos ctrl, int rows) {
        BlockState eng = ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH);
        List<BlockPos> out = new ArrayList<>();
        for (int x = -2; x <= -1; x++) {
            for (int z = -1; z < rows - 1; z++) {
                BlockPos p = ctrl.offset(x, 0, z);
                level.setBlock(p, eng, 3);
                out.add(p);
            }
        }
        return out;
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_coaxial_lifts_with_its_engine_and_the_lift_rotors_lift_per_fuel(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos ctrl = h.absolutePos(new BlockPos(6, 2, 6));
        if (!ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL.get().set(level, ctrl, Direction.UP, Direction.NORTH)) {
            h.fail("a Coaxial fits on open ground");
            return;
        }
        List<BlockPos> base = LiftRotorBlock.base(ctrl, Direction.UP, Direction.NORTH);
        for (int i = 1; i < 4; i++) {
            BlockState s = level.getBlockState(base.get(i));
            if (!s.is(ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL_PART.get()) || !LiftRotorPartBlock.controllerPos(base.get(i), s).equals(ctrl)) {
                h.fail("every filler of the base is the Coaxial's own and finds its controller: slice " + i);
                return;
            }
        }
        double lift = 1000 * MobileConfig.partsLiftRotorCoaxialThrust(), rate = MobileConfig.fuelEngineRate();
        List<BlockPos> four = engine(level, ctrl, 2);
        List<BlockPos> blocks = new ArrayList<>(base);
        blocks.addAll(four);
        Parts p = parts(h, blocks);
        Drive.Part rotor = p.thrusters().get(0);
        if (Grown.box(level, four.get(0)).size() != 4 || p.thrusters().size() != 1 || rotor.kind() != Drive.Kind.ROTOR || rotor.dy() != 1
                || !near(rotor.force(), lift * 4 / 6) || !near(Fuel.rate(rotor, level), 4 * rate)
                || Math.abs(rotor.x() - (ctrl.getX() + 1)) > 1e-9 || Math.abs(rotor.z() - ctrl.getZ()) > 1e-9) {
            h.fail("on a 4-tile engine: one part lifting up from the base's middle at two thirds, burning four tiles' rate: " + p.thrusters() + " " + Fuel.rate(rotor, level));
            return;
        }
        List<BlockPos> six = engine(level, ctrl, 3);
        blocks = new ArrayList<>(base);
        blocks.addAll(six);
        p = parts(h, blocks);
        rotor = p.thrusters().get(0);
        if (Grown.box(level, six.get(0)).size() != 6 || p.thrusters().size() != 1 || !near(rotor.force(), lift) || !near(Fuel.rate(rotor, level), 6 * rate)) {
            h.fail("on a 6-tile engine (3 by 2) it lifts with its full thrust, burning six tiles' rate: " + p.thrusters());
            return;
        }
        double liftRotorPerFuel = LiftRotorBlock.thrust() / (LiftRotorBlock.NEEDS * rate);
        if (!near(rotor.force() / Fuel.rate(rotor, level), liftRotorPerFuel) || !disc(h, p).ok() || Drive.strength(rotor, 0.5) != rotor.force() * 0.5) {
            h.fail("its lift per fuel is the Lift Rotor's, its discs are clear, and it thins with the air: " + rotor.force() / Fuel.rate(rotor, level) + " against " + liftRotorPerFuel);
            return;
        }
        for (BlockPos b : six) {
            level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(ctrl, Blocks.AIR.defaultBlockState(), 3);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 40)
    public void a_block_in_its_mast_or_either_disc_stops_it_and_a_filler_mined_breaks_it(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos ctrl = h.absolutePos(new BlockPos(6, 2, 6));
        ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL.get().set(level, ctrl, Direction.UP, Direction.NORTH);
        List<BlockPos> base = LiftRotorBlock.base(ctrl, Direction.UP, Direction.NORTH);
        List<BlockPos> blocks = new ArrayList<>(base);
        blocks.addAll(engine(level, ctrl, 3));
        if (parts(h, blocks).thrusters().get(0).force() <= 0) {
            h.fail("clear: it lifts");
            return;
        }
        // the mast, the lower disc (two above), the upper disc (three above), and the upper head's middle
        BlockPos[] blocking = {ctrl.above(), ctrl.offset(2, 2, -2), ctrl.offset(2, 3, -2), ctrl.offset(-1, 3, 1), ctrl.above(3)};
        for (BlockPos b : blocking) {
            level.setBlock(b, Blocks.OAK_PLANKS.defaultBlockState(), 3);
            List<BlockPos> with = new ArrayList<>(blocks);
            with.add(b);
            Parts p = parts(h, with);
            Preflight.Result d = disc(h, p);
            if (p.thrusters().get(0).force() != 0 || d.ok() || d.a() != 1) {
                h.fail("a plank at " + h.relativePos(b) + " is in its mast or a disc: it stops and the check counts it: " + p.thrusters() + " " + d);
                return;
            }
            level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
        }
        // beyond the upper disc's round edge, and four above the base: outside
        for (BlockPos b : new BlockPos[]{ctrl.offset(3, 3, -3), ctrl.above(4)}) {
            level.setBlock(b, Blocks.OAK_PLANKS.defaultBlockState(), 3);
            List<BlockPos> with = new ArrayList<>(blocks);
            with.add(b);
            if (parts(h, with).thrusters().get(0).force() <= 0) {
                h.fail("a plank at " + h.relativePos(b) + " is outside its swept space");
                return;
            }
            level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
        }
        // a plain Lift Rotor keeps its one disc: a plank three above its base leaves it turning
        BlockPos single = h.absolutePos(new BlockPos(14, 2, 14));
        LiftRotorBlock.place(level, single, Direction.UP, Direction.NORTH);
        List<BlockPos> lr = new ArrayList<>(LiftRotorBlock.base(single, Direction.UP, Direction.NORTH));
        lr.addAll(engine(level, single, 2));
        BlockPos high = single.above(3);
        level.setBlock(high, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        lr.add(high);
        if (!LiftRotorBlock.whole(level, single, level.getBlockState(single)) || parts(h, lr).thrusters().get(0).force() <= 0) {
            h.fail("a Lift Rotor is whole with its own fillers and a plank three above its base leaves it turning");
            return;
        }
        level.destroyBlock(base.get(3), false);
        h.succeedWhen(() -> {
            if (level.getBlockState(ctrl).is(ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL.get()) || level.getBlockState(base.get(1)).is(ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL_PART.get())) {
                throw new GameTestAssertException("a filler mined breaks the whole Coaxial");
            }
        });
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_coaxial_is_t3_as_tough_as_the_lift_rotor_and_crafted_from_two(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        float lr = ModBlocks.MOBILE_LIFT_ROTOR.get().defaultBlockState().getDestroySpeed(level, at);
        float coax = ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL.get().defaultBlockState().getDestroySpeed(level, at);
        if (lr != coax) {
            h.fail("as tough as the Lift Rotor (the same tier): " + lr + " " + coax);
            return;
        }
        PartCards.Card c = PartCards.of(ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL_ITEM.get()), l = PartCards.of(ModBlocks.MOBILE_LIFT_ROTOR_ITEM.get());
        if (c == null || c.tier() != 3 || !near(c.stats().get(0).value(), MobileConfig.partsLiftRotorCoaxialThrust()) || c.stats().get(1).value() != LiftRotorBlock.DISC
                || c.stats().get(2).value() != CoaxialLiftRotorBlock.NEEDS || l == null || !near(l.stats().get(0).value(), MobileConfig.partsLiftRotorThrust())
                || l.stats().get(2).value() != LiftRotorBlock.NEEDS) {
            h.fail("its card: T3, its lift, a disc 5 across, a 6-tile engine; the Lift Rotor's still its own: " + c + " " + l);
            return;
        }
        Recipe<?> r = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_lift_rotor_coaxial")).orElse(null);
        if (r == null) {
            h.fail("a recipe for it");
            return;
        }
        List<Ingredient> in = r.getIngredients();
        ItemStack rotor = new ItemStack(ModBlocks.MOBILE_LIFT_ROTOR_ITEM.get());
        ItemStack out = r.getResultItem(level.registryAccess());
        boolean shape = in.size() == 9 && in.get(1).test(rotor) && in.get(7).test(rotor) && in.get(4).test(new ItemStack(Items.GOLD_BLOCK))
                && in.get(3).test(new ItemStack(Items.IRON_INGOT)) && in.get(5).test(new ItemStack(Items.IRON_INGOT))
                && in.get(0).test(new ItemStack(Items.COPPER_INGOT)) && in.get(8).test(new ItemStack(Items.COPPER_INGOT));
        if (!out.is(ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL_ITEM.get()) || out.getCount() != 1 || !shape) {
            h.fail("one, from two Lift Rotors above and below a gold block, iron either side, copper in the corners: " + out);
            return;
        }
        h.succeed();
    }
}
