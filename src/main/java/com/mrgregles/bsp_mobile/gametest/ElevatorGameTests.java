package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.HelmTable;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.SurfaceBlock;
import com.mrgregles.bsp_mobile.construct.SurfaceEntity;
import com.mrgregles.bsp_mobile.construct.Surfaces;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * MB-40b: the Elevator T1 (D249 to D256). In the maths: an elevator pushes up or down by its tiles, its swing, the air's
 * density and the airspeed squared, always pitching the nose the way the keys ask wherever it sits fore or aft, the
 * other way flying backward; nothing at standstill, at the centre of mass or under water; its push fades as the nose
 * pitches and never holds it back. Its keys: space and V, only on a construct with wings and no lifter for the helm.
 * In the world: it lies flat by default and grows as the rudder, a box is one part, with its row, card and recipe, and
 * the swing reaches each surface by its own key.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class ElevatorGameTests {
    private static final double K = 40;

    private static Drive.Part elevator(double x, double y, double z, double output) {
        return new Drive.Part(Drive.Kind.ELEVATOR, x, y, z, 0, 0, 0, K, -1, false, false, output, 0L);
    }

    private static Drive.Command command(List<Drive.Part> parts, double swing, float[] water) {
        return new Drive.Command(parts, 10, 0, 0, 0, false, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, Drive.Tuning.DEFAULT,
                Drive.NO_CHANNELS, 0, Double.NaN, water, false).withSurfaces(new Drive.Deflection(0, swing, 0, 25));
    }

    /** The elevator's own share of the pitch torque (about x, facing north): with it swung, less with it at the centre. */
    private static double pitch(Drive.Part p, Drive.Body b, double swing, float[] water) {
        Drive.Forces with = Drive.forces(b, command(List.of(p), swing, water));
        Drive.Forces centre = Drive.forces(b, command(List.of(p), 0, water));
        return with.tx() - centre.tx();
    }

    private static double pitch(Drive.Part p, Drive.Body b, double swing) {
        return pitch(p, b, swing, Drive.NO_WATER);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) <= 1e-6 * Math.max(1, Math.abs(b));
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void an_elevator_pitches_the_nose_the_way_the_keys_ask_by_the_air_it_meets(GameTestHelper h) {
        Drive.Body still = Drive.Body.still(1000, 1000), north = still.moving(0, 0, -20);
        Drive.Part tail = elevator(0, 0, 5, 1);
        double full = K * 20 * 20 * 5;
        double up = pitch(tail, north, 1), down = pitch(tail, north, -1);
        if (!near(up, full) || !near(down, -full)) {
            h.fail("a tail elevator at full swing, flying north at 20: nose-up the way space pitches it, nose-down the other way, 16 kN on a 5-block arm: "
                    + up + " " + down);
            return;
        }
        Drive.Forces f = Drive.forces(north, command(List.of(tail), 1, Drive.NO_WATER));
        Drive.Forces c = Drive.forces(north, command(List.of(tail), 0, Drive.NO_WATER));
        if (!near(f.fy() - c.fy(), -K * 400) || !near(f.fx(), c.fx()) || !near(f.ty(), c.ty())) {
            h.fail("nose-up, a tail elevator pushes the tail down, and turns nothing about up: " + (f.fy() - c.fy()));
            return;
        }
        if (!near(pitch(elevator(0, 0, -5, 1), north, 1), full) || !near(pitch(tail, still.moving(0, 0, 20), 1), -full)) {
            h.fail("ahead of the centre of mass it pitches the same way (a canard); flying backward the other way");
            return;
        }
        if (pitch(tail, still, 1) != 0 || pitch(elevator(0, 0, 0, 1), north, 1) != 0 || pitch(elevator(3, 0, 0, 1), north, 1) != 0) {
            h.fail("nothing at standstill, at the centre of mass or beside it");
            return;
        }
        double limit = Math.toRadians(25) * 20 / 5;
        double half = pitch(tail, north.spinning(limit / 2, 0, 0), 1), at = pitch(tail, north.spinning(limit * 1.2, 0, 0), 1),
                against = pitch(tail, north.spinning(-limit, 0, 0), 1);
        if (!near(half, full / 2) || at != 0 || !near(against, full)) {
            h.fail("its push fades as the nose pitches its way, stops at its limit and never holds the pitch back: " + half + " " + at + " " + against);
            return;
        }
        Drive.Body low = north.atHeight(0);
        if (pitch(tail, low, 1, new float[]{5F}) != 0 || !near(pitch(tail, low, 1, new float[]{Float.NaN}), full)) {
            h.fail("under water an elevator does nothing");
            return;
        }
        if (!near(f.throttles()[0], 1)) {
            h.fail("an elevator's throttle is its swing: " + f.throttles()[0]);
            return;
        }
        h.succeed();
    }

    private static Drive.Command keys(List<Drive.Part> parts, double up, boolean sprint, boolean wings) {
        return new Drive.Command(parts, 10, 0, 0, up, sprint, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, Drive.Tuning.DEFAULT,
                Drive.NO_CHANNELS, 0, Double.NaN, Drive.NO_WATER, wings);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void an_elevator_follows_space_and_v_only_where_they_pitch_the_nose(GameTestHelper h) {
        List<Drive.Part> none = List.of();
        if (Surfaces.pitchTarget(keys(none, 1, false, true)) != 1 || Surfaces.pitchTarget(keys(none, -1, false, true)) != -1
                || Surfaces.pitchTarget(keys(none, 1, true, true)) != -1 || Surfaces.pitchTarget(keys(none, 0, false, true)) != 0) {
            h.fail("with wings and no lifter: space nose-up, V (or sprint and space) nose-down, nothing held the centre (D250)");
            return;
        }
        if (Surfaces.pitchTarget(keys(none, 1, false, false)) != 0) {
            h.fail("without wings space and V do not pitch, so the elevators stay at the centre");
            return;
        }
        Drive.Part balloon = new Drive.Part(Drive.Kind.BALLOON, 0, 2, 0, 0, 1, 0, 200_000, -1, false, true);
        Drive.Part onChannel = balloon.withChannel(3), burst = balloon.withOutput(0);
        if (Surfaces.pitchTarget(keys(List.of(balloon), 1, false, true)) != 0) {
            h.fail("a balloon for the helm: space climbs on it and the elevators stay at the centre");
            return;
        }
        if (Surfaces.pitchTarget(keys(List.of(onChannel), 1, false, true)) != 1 || Surfaces.pitchTarget(keys(List.of(burst), 1, false, true)) != 1) {
            h.fail("a balloon on a dye channel, or one burst, is no lifter for the helm: space pitches");
            return;
        }
        h.succeed();
    }

    private static BlockState elevator(boolean upright, Direction facing) {
        return ModBlocks.MOBILE_ELEVATOR.get().defaultBlockState().setValue(SurfaceBlock.UPRIGHT, upright).setValue(Grown.FACING, facing);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void an_elevator_box_lies_flat_and_is_one_part_with_its_row_card_and_recipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        if (ModBlocks.MOBILE_ELEVATOR.get().defaultBlockState().getValue(SurfaceBlock.UPRIGHT)) {
            h.fail("an elevator lies flat unless placed sneaking (D253)");
            return;
        }
        for (int x = 10; x <= 12; x++) {
            for (int z = 10; z <= 11; z++) {
                h.setBlock(new BlockPos(x, 2, z), elevator(false, Direction.NORTH));
            }
        }
        h.setBlock(new BlockPos(13, 2, 10), elevator(true, Direction.NORTH));
        h.setBlock(new BlockPos(10, 2, 12), ModBlocks.MOBILE_RUDDER.get().defaultBlockState().setValue(SurfaceBlock.UPRIGHT, false));
        if (Grown.box(level, h.absolutePos(new BlockPos(11, 2, 10))).size() != 6 || Grown.box(level, h.absolutePos(new BlockPos(13, 2, 10))).size() != 1
                || Grown.box(level, h.absolutePos(new BlockPos(10, 2, 12))).size() != 1) {
            h.fail("three across by two deep is one elevator; an upright one, or a rudder, never joins it");
            return;
        }
        for (int x = 2; x <= 5; x++) {
            h.setBlock(new BlockPos(x, 1, 2), Blocks.OAK_PLANKS);
        }
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(3, 2, 2), elevator(false, Direction.NORTH));
        h.setBlock(new BlockPos(4, 2, 2), elevator(false, Direction.NORTH));
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        List<Drive.Part> found = parts.thrusters().stream().filter(p -> p.kind() == Drive.Kind.ELEVATOR).toList();
        BlockPos west = h.absolutePos(new BlockPos(3, 2, 2));
        if (found.size() != 1 || found.get(0).force() != 2 * MobileConfig.partsElevatorForce() || found.get(0).x() != west.getX() + 1.0
                || found.get(0).y() != west.getY() + 0.5 || found.get(0).block() != west.asLong() || parts.hasLift()) {
            h.fail("two flat tiles, one elevator at their middle, held by the west (left) tile, lifting nothing: " + parts.thrusters());
            return;
        }
        if (!(level.getBlockEntity(west) instanceof SurfaceEntity)) {
            h.fail("an elevator tile keeps the surfaces' block entity");
            return;
        }
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        double[] throttles = new double[parts.thrusters().size()];
        throttles[parts.thrusters().indexOf(found.get(0))] = 0.4;
        List<HelmTable.Row> live = HelmTable.rows(level, be, parts, true, throttles, 0);
        if (live.size() != 1 || live.get(0).kind() != HelmTable.ELEVATOR || live.get(0).output() != 40) {
            h.fail("one Elevator row, its swing as its output (D256): " + live);
            return;
        }
        PartCards.Card card = PartCards.of(ModBlocks.MOBILE_ELEVATOR.get().asItem());
        if (card == null || !card.rule().equals("card.rule.elevator") || !card.stats().get(0).label().equals("card.pitch_force")
                || Math.abs(card.stats().get(0).value() - 16) > 1e-9 || card.sizes().size() != 3 || card.sizes().get(2).tiles() != 6) {
            h.fail("the card: its pitching force, 16 kN a tile at 20 blocks a second, up to three by two: " + card);
            return;
        }
        var recipe = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_elevator_t1"));
        if (recipe.isEmpty() || recipe.get().getResultItem(level.registryAccess()).getCount() != 1
                || !new ResourceLocation(BSPMobile.MODID, "mobile_elevator_t1").equals(ForgeRegistries.ITEMS.getKey(recipe.get().getResultItem(level.registryAccess()).getItem()))) {
            h.fail("a wing between two iron ingots under a piston makes one elevator (D255)");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_surface_gets_its_own_swing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos r = h.absolutePos(new BlockPos(18, 2, 18)), e = h.absolutePos(new BlockPos(20, 2, 18));
        h.setBlock(new BlockPos(18, 2, 18), ModBlocks.MOBILE_RUDDER.get());
        h.setBlock(new BlockPos(20, 2, 18), ModBlocks.MOBILE_ELEVATOR.get());
        List<Drive.Part> parts = List.of(
                new Drive.Part(Drive.Kind.RUDDER, r.getX() + 0.5, r.getY() + 0.5, r.getZ() + 0.5, 0, 0, 0, K, -1, false, false, 1, r.asLong()),
                new Drive.Part(Drive.Kind.ELEVATOR, e.getX() + 0.5, e.getY() + 0.5, e.getZ() + 0.5, 0, 0, 0, K, -1, false, false, 1, e.asLong()));
        Surfaces.sync(level, parts, Surfaces.of(0.4, -0.8));
        if (!(level.getBlockEntity(r) instanceof SurfaceEntity re) || !(level.getBlockEntity(e) instanceof SurfaceEntity ee)
                || re.deflection() != 0.4F || ee.deflection() != -0.8F) {
            h.fail("the rudder gets the yaw, the elevator the pitch");
            return;
        }
        h.succeed();
    }
}
