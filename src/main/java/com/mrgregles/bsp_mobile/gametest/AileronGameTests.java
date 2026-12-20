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
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * MB-40c: the Aileron T1 (D257 to D263). In the maths: an aileron pushes up or down by its tiles, its swing, the air's
 * density and the airspeed squared, its arm its distance left or right of the centre of mass, so A dips the left side
 * and lifts the right, a pair rolling with no net lift; nothing on the centre line, at standstill or under water; its
 * push fades as the construct rolls and never holds the roll back. While A or D is held with working ailerons aboard,
 * the gyroscope gives way about the roll axis up to the bank limit and holds it there; released, it levels as before.
 * In the world: it lies flat, is one part a box, with its row, card and a recipe making two, and each side's swing is
 * sent signed for its side.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class AileronGameTests {
    private static final double K = 40;

    private static Drive.Part aileron(double x, double y, double z, double output) {
        return new Drive.Part(Drive.Kind.AILERON, x, y, z, 0, 0, 0, K, -1, false, false, output, 0L);
    }

    private static Drive.Command command(List<Drive.Part> parts, double left, double swing, float[] water) {
        return new Drive.Command(parts, 10, 0, left, 0, false, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, Drive.Tuning.DEFAULT,
                Drive.NO_CHANNELS, 0, Double.NaN, water, false).withSurfaces(new Drive.Deflection(0, 0, swing, 25, 30));
    }

    /** The ailerons' own share of the roll torque (about z, facing north: the left side dipping positive), no key held. */
    private static double roll(List<Drive.Part> parts, Drive.Body b, double swing, float[] water) {
        return Drive.forces(b, command(parts, 0, swing, water)).tz() - Drive.forces(b, command(parts, 0, 0, water)).tz();
    }

    private static double roll(Drive.Part p, Drive.Body b, double swing) {
        return roll(List.of(p), b, swing, Drive.NO_WATER);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) <= 1e-6 * Math.max(1, Math.abs(b));
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void ailerons_bank_the_construct_the_two_sides_opposite(GameTestHelper h) {
        Drive.Body still = Drive.Body.still(1000, 1000), north = still.moving(0, 0, -20);
        Drive.Part left = aileron(-3, 0, 0, 1), right = aileron(3, 0, 0, 1);
        double full = K * 20 * 20 * 3; // 16 kN at 20 blocks a second, three blocks out
        if (!near(roll(left, north, 1), full) || !near(roll(right, north, 1), full) || !near(roll(left, north, -1), -full)) {
            h.fail("A banks left by either side's aileron, D right: " + roll(left, north, 1) + " " + roll(right, north, 1) + " " + roll(left, north, -1));
            return;
        }
        Drive.Forces a = Drive.forces(north, command(List.of(left), 0, 1, Drive.NO_WATER)), c = Drive.forces(north, command(List.of(left), 0, 0, Drive.NO_WATER));
        Drive.Forces pa = Drive.forces(north, command(List.of(left, right), 0, 1, Drive.NO_WATER)), pc = Drive.forces(north, command(List.of(left, right), 0, 0, Drive.NO_WATER));
        if (!near(a.fy() - c.fy(), -K * 400) || !near(pa.fy(), pc.fy()) || !near(pa.tz() - pc.tz(), 2 * full) || !near(pa.ty(), pc.ty())) {
            h.fail("for A the left aileron pushes down; a pair rolls twice as hard with no net lift and no turn: " + (a.fy() - c.fy()) + " " + (pa.fy() - pc.fy()));
            return;
        }
        if (roll(aileron(0, 0, 5, 1), north, 1) != 0 || roll(left, still, 1) != 0 || !near(roll(left, still.moving(0, 0, 20), 1), -full)) {
            h.fail("nothing on the centre line or at standstill; flying backward the other way");
            return;
        }
        double limit = Math.toRadians(25) * 20 / 3;
        double half = roll(left, north.spinning(0, 0, limit / 2), 1), at = roll(left, north.spinning(0, 0, limit * 1.2), 1),
                against = roll(left, north.spinning(0, 0, -limit), 1);
        if (!near(half, full / 2) || at != 0 || !near(against, full)) {
            h.fail("its push fades as the construct rolls its way, stops at its limit and never holds the roll back: " + half + " " + at + " " + against);
            return;
        }
        Drive.Body low = north.atHeight(0);
        if (roll(List.of(left), low, 1, new float[]{5F}) != 0 || !near(a.throttles()[0], 1)) {
            h.fail("under water an aileron does nothing; its throttle is its swing");
            return;
        }
        h.succeed();
    }

    /** A still body banked {@code degrees} to the left (the world's up leaning to its right, +x facing north). */
    private static Drive.Body banked(double degrees) {
        double r = Math.toRadians(degrees);
        return Drive.Body.still(1000, 1000).tilted(Math.sin(r), Math.cos(r), 0);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_gyroscope_lets_ailerons_bank_to_the_limit_while_a_or_d_is_held(GameTestHelper h) {
        List<Drive.Part> working = List.of(aileron(0, 0, 0, 1)), broken = List.of(aileron(0, 0, 0, 0));
        double righting = -1000 * Drive.Tuning.DEFAULT.levelling() * Math.sin(Math.toRadians(10)); // the gyroscope levelling a 10-degree bank
        double free = Drive.forces(banked(10), command(working, 1, 1, Drive.NO_WATER)).tz();
        double other = Drive.forces(banked(10), command(working, -1, -1, Drive.NO_WATER)).tz();
        if (Math.abs(free) > 1e-9 || Math.abs(other) > 1e-9) {
            h.fail("within the limit, with A or D held, the gyroscope gives way about the roll axis: " + free + " " + other);
            return;
        }
        double past = Drive.forces(banked(40), command(working, 1, 1, Drive.NO_WATER)).tz();
        if (!near(past, righting)) {
            h.fail("ten degrees past the limit it holds the bank back to 30: " + past + " against " + righting);
            return;
        }
        double released = Drive.forces(banked(10), command(working, 0, 0, Drive.NO_WATER)).tz();
        double without = Drive.forces(banked(10), command(List.of(), 1, 1, Drive.NO_WATER)).tz();
        double dead = Drive.forces(banked(10), command(broken, 1, 1, Drive.NO_WATER)).tz();
        if (!near(released, righting) || !near(without, righting) || !near(dead, righting)) {
            h.fail("released, without ailerons or with them broken, the gyroscope levels as before: " + released + " " + without + " " + dead);
            return;
        }
        // B241: an aileron under water does nothing, so it never lets the gyroscope give way either
        double wet = Drive.forces(banked(10).atHeight(0), command(working, 1, 1, new float[]{5F})).tz();
        if (!near(wet, righting)) {
            h.fail("with its only aileron under water the gyroscope levels as before: " + wet + " against " + righting);
            return;
        }
        Drive.Deflection d = Surfaces.of(0, 0, 0.5);
        if (d.roll() != 0.5 || d.bank() != MobileConfig.aileronBank() || Surfaces.CENTRE.roll() != 0) {
            h.fail("the command carries the ailerons' swing and the config's bank limit");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void an_aileron_box_lies_flat_and_is_one_part_with_its_row_card_and_recipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        if (ModBlocks.MOBILE_AILERON.get().defaultBlockState().getValue(SurfaceBlock.UPRIGHT)) {
            h.fail("an aileron lies flat unless placed sneaking (D260)");
            return;
        }
        for (int x = 2; x <= 5; x++) {
            h.setBlock(new BlockPos(x, 1, 2), Blocks.OAK_PLANKS);
        }
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 3; x <= 5; x++) {
            h.setBlock(new BlockPos(x, 2, 2), ModBlocks.MOBILE_AILERON.get().defaultBlockState().setValue(Grown.FACING, Direction.NORTH));
        }
        if (Grown.box(level, h.absolutePos(new BlockPos(4, 2, 2))).size() != 3) {
            h.fail("three ailerons side by side are one");
            return;
        }
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        List<Drive.Part> found = parts.thrusters().stream().filter(p -> p.kind() == Drive.Kind.AILERON).toList();
        BlockPos west = h.absolutePos(new BlockPos(3, 2, 2));
        if (found.size() != 1 || found.get(0).force() != 3 * MobileConfig.partsAileronForce() || found.get(0).block() != west.asLong() || parts.hasLift()
                || !(level.getBlockEntity(west) instanceof SurfaceEntity)) {
            h.fail("one aileron of three tiles, held by its west tile, lifting nothing: " + parts.thrusters());
            return;
        }
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        double[] throttles = new double[parts.thrusters().size()];
        throttles[parts.thrusters().indexOf(found.get(0))] = -1;
        List<HelmTable.Row> live = HelmTable.rows(level, be, parts, true, throttles, 0);
        if (live.size() != 1 || live.get(0).kind() != HelmTable.AILERON || live.get(0).output() != 100) {
            h.fail("one Aileron row, its swing as its output (D263): " + live);
            return;
        }
        PartCards.Card card = PartCards.of(ModBlocks.MOBILE_AILERON.get().asItem());
        if (card == null || !card.rule().equals("card.rule.aileron") || !card.stats().get(0).label().equals("card.roll_force")
                || Math.abs(card.stats().get(0).value() - 16) > 1e-9) {
            h.fail("the card: its rolling force, 16 kN a tile at 20 blocks a second: " + card);
            return;
        }
        var recipe = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_aileron_t1"));
        if (recipe.isEmpty() || recipe.get().getResultItem(level.registryAccess()).getCount() != 2
                || !new ResourceLocation(BSPMobile.MODID, "mobile_aileron_t1").equals(ForgeRegistries.ITEMS.getKey(recipe.get().getResultItem(level.registryAccess()).getItem()))) {
            h.fail("a wing between two pistons, iron above and below, makes a pair (D262)");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_aileron_gets_its_swing_signed_for_its_side(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos l = h.absolutePos(new BlockPos(14, 2, 18)), r = h.absolutePos(new BlockPos(20, 2, 18)), helm = h.absolutePos(new BlockPos(17, 2, 18));
        h.setBlock(new BlockPos(14, 2, 18), ModBlocks.MOBILE_AILERON.get());
        h.setBlock(new BlockPos(20, 2, 18), ModBlocks.MOBILE_AILERON.get());
        List<Drive.Part> parts = List.of(
                new Drive.Part(Drive.Kind.AILERON, l.getX() + 0.5, l.getY() + 0.5, l.getZ() + 0.5, 0, 0, 0, K, -1, false, false, 1, l.asLong()),
                new Drive.Part(Drive.Kind.AILERON, r.getX() + 0.5, r.getY() + 0.5, r.getZ() + 0.5, 0, 0, 0, K, -1, false, false, 1, r.asLong()));
        // facing north, the west aileron is on the left: for A it pushes down (-), the east one up (+)
        Surfaces.sync(level, parts, Surfaces.of(0, 0, 0.5), 0, -1, helm.getX() + 0.5, helm.getZ() + 0.5);
        if (!(level.getBlockEntity(l) instanceof SurfaceEntity le) || !(level.getBlockEntity(r) instanceof SurfaceEntity re)
                || le.deflection() != -0.5F || re.deflection() != 0.5F) {
            h.fail("the left aileron's swing is sent negative for A, the right one's positive");
            return;
        }
        h.succeed();
    }
}
