package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.Inputs;
import com.mrgregles.bsp_mobile.construct.ConstructRules;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.HelmService;
import com.mrgregles.bsp_mobile.construct.HelmTable;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.RudderBlock;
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
 * MB-40a: the Rudder T1 and how a control surface acts (D240 to D248). In the maths: a rudder pushes sideways by its
 * tiles, its swing, the air's density and the airspeed squared, always turning the construct the way A or D ask
 * wherever it sits fore or aft, the other way flying backward; nothing at standstill, at the centre of mass or under
 * water; its push fades as the construct turns and never holds the turn back. The swing takes a quarter second side to
 * side and goes to the clients on a change of a tenth at most every five ticks. In the world: rudders grow along the
 * hinge line (3) and two deep, a box is one part at its middle, and it has its table row, card and recipe.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class RudderGameTests {
    /** One rudder tile's full-swing force a (block a second) squared, the default figure (D246). */
    private static final double K = 40;

    private static Drive.Part rudder(double x, double y, double z, double output) {
        return new Drive.Part(Drive.Kind.RUDDER, x, y, z, 0, 0, 0, K, -1, false, false, output, 0L);
    }

    private static Drive.Command command(List<Drive.Part> parts, double swing, double rho, float[] water) {
        return new Drive.Command(parts, 10, 0, swing, 0, false, 0, -1, 10, rho, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, Drive.Tuning.DEFAULT,
                Drive.NO_CHANNELS, 0, Double.NaN, water, false).withSurfaces(new Drive.Deflection(swing, 0, 0, 25));
    }

    /** The rudder's own share of the yaw torque: the forces with it swung, less the same keys with it at the centre. */
    private static double yaw(Drive.Part p, Drive.Body b, double swing, double rho, float[] water) {
        Drive.Forces with = Drive.forces(b, command(List.of(p), swing, rho, water));
        Drive.Forces centre = Drive.forces(b, command(List.of(p), swing, rho, water).withSurfaces(new Drive.Deflection(0, 0, 0, 25)));
        return with.ty() - centre.ty();
    }

    private static double yaw(Drive.Part p, Drive.Body b, double swing) {
        return yaw(p, b, swing, 1, Drive.NO_WATER);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) <= 1e-6 * Math.max(1, Math.abs(b));
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_rudder_turns_the_construct_the_way_a_and_d_ask_by_the_air_it_meets(GameTestHelper h) {
        Drive.Body still = Drive.Body.still(1000, 1000), north = still.moving(0, 0, -20);
        Drive.Part tail = rudder(0, 0, 5, 1);
        double full = K * 20 * 20 * 5; // 16 kN at 20 blocks a second, five blocks behind the centre of mass
        double a = yaw(tail, north, 1), d = yaw(tail, north, -1);
        if (!near(a, full) || !near(d, -full)) {
            h.fail("a tail rudder at full swing, flying north at 20: A turns the helm's way, D the other, 16 kN on a 5-block arm: " + a + " " + d);
            return;
        }
        if (!near(yaw(rudder(0, 0, -5, 1), north, 1), full)) {
            h.fail("a rudder ahead of the centre of mass turns the same way (D242): " + yaw(rudder(0, 0, -5, 1), north, 1));
            return;
        }
        if (!near(yaw(tail, still.moving(0, 0, 20), 1), -full)) {
            h.fail("flying backward a rudder turns the other way (D242): " + yaw(tail, still.moving(0, 0, 20), 1));
            return;
        }
        if (yaw(tail, still, 1) != 0 || yaw(rudder(0, 0, 0, 1), north, 1) != 0 || yaw(rudder(3, 0, 0, 1), north, 1) != 0) {
            h.fail("nothing at standstill, nothing at the centre of mass or beside it (no fore-and-aft arm)");
            return;
        }
        if (!near(yaw(tail, north, 0.5), full / 2) || !near(yaw(tail, still.moving(0, 0, -10), 1), full / 4)) {
            h.fail("half the swing half the push; half the speed a quarter: " + yaw(tail, north, 0.5) + " " + yaw(tail, still.moving(0, 0, -10), 1));
            return;
        }
        if (!near(yaw(tail, north, 1, 0.5, Drive.NO_WATER), full / 2) || !near(yaw(rudder(0, 0, 5, 0.5), north, 1), full / 2)) {
            h.fail("it thins with the air and weakens with its health");
            return;
        }
        // the turn it makes: at 20 blocks a second, 25 degrees, 5 blocks back it stops pushing at 1.745 radians a second
        double limit = Math.toRadians(25) * 20 / 5;
        double half = yaw(tail, north.spinning(0, limit / 2, 0), 1), at = yaw(tail, north.spinning(0, limit * 1.2, 0), 1),
                against = yaw(tail, north.spinning(0, -limit, 0), 1);
        if (!near(half, full / 2) || at != 0 || !near(against, full)) {
            h.fail("its push fades as the construct turns its way, stops at its limit and never holds the turn back; against a spin it pushes no more than full: "
                    + half + " " + at + " " + against);
            return;
        }
        float[] wet = {5F}, dry = {Float.NaN};
        Drive.Body low = north.atHeight(0);
        if (yaw(tail, low, 1, 1, wet) != 0 || !near(yaw(tail, low, 1, 1, dry), full)) {
            h.fail("under water a rudder does nothing (the Ship's Rudder steers there); in the air it pushes");
            return;
        }
        Drive.Forces f = Drive.forces(north, command(List.of(tail), -0.6, 1, Drive.NO_WATER).withSurfaces(new Drive.Deflection(-0.6, 0, 0, 25)));
        if (f.throttles().length != 1 || !near(f.throttles()[0], -0.6)) {
            h.fail("a rudder's throttle is its swing, for the parts table: " + java.util.Arrays.toString(f.throttles()));
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_rudder_swings_side_to_side_in_a_quarter_second_and_back_on_release(GameTestHelper h) {
        double s = 0;
        double[] up = new double[3];
        for (int i = 0; i < 3; i++) {
            s = Surfaces.swing(s, 1, 0.25, 0.05);
            up[i] = s;
        }
        if (!near(up[0], 0.4) || !near(up[1], 0.8) || up[2] != 1) {
            h.fail("from the centre to a side in three ticks: " + java.util.Arrays.toString(up));
            return;
        }
        int ticks = 0;
        while (s > -1 && ticks < 20) {
            s = Surfaces.swing(s, -1, 0.25, 0.05);
            ticks++;
        }
        if (ticks != 5) {
            h.fail("from one side to the other in five ticks, a quarter second (D243): " + ticks);
            return;
        }
        double back = -1;
        for (int i = 0; i < 3; i++) {
            back = Surfaces.swing(back, 0, 0.25, 0.05);
        }
        if (back != 0 || Surfaces.swing(0.3, -1, 0, 0.05) != -1 || Surfaces.swing(0, 4, 0, 0.05) != 1) {
            h.fail("released it comes back to the centre; with no swing time it jumps; never past a side: " + back);
            return;
        }
        // what goes to the clients (D244): a tenth's change, or coming to rest, at most every five ticks
        if (!Surfaces.syncDue(0, 0.1F, 0, 5) || Surfaces.syncDue(0, 0.1F, 0, 4) || Surfaces.syncDue(0.5F, 0.55F, 0, 100)
                || !Surfaces.syncDue(0.95F, 1F, 0, 100) || !Surfaces.syncDue(0.05F, 0F, 0, 100) || Surfaces.syncDue(1F, 1F, 0, 100)) {
            h.fail("a swing is sent on a change of a tenth or on coming to rest at a side or the centre, never sooner than five ticks");
            return;
        }
        Drive.Command cmd = HelmService.command(new Inputs(0, 1, 0, false), Direction.NORTH, Parts.NONE, ConstructRules.of(1), false, 70, 100, ValkyrienSkiesBridge.Air.DEFAULT)
                .withSurfaces(Surfaces.yaw(0.5));
        if (cmd.surfaces().yaw() != 0.5 || cmd.surfaces().degrees() != MobileConfig.surfaceDeflection() || cmd.left() != 1
                || HelmService.command(new Inputs(0, 1, 0, false), Direction.NORTH, Parts.NONE, ConstructRules.of(1), false, 70, 100, ValkyrienSkiesBridge.Air.DEFAULT).surfaces().yaw() != 0) {
            h.fail("the helm's command carries the swing, at the config's full angle; without one the surfaces stand at the centre");
            return;
        }
        h.succeed();
    }

    private static String places(BlockState s) {
        return s.getValue(Grown.ALONG).getSerializedName() + "/" + s.getValue(Grown.ACROSS).getSerializedName();
    }

    private static BlockState rudder(boolean upright, Direction facing) {
        return ModBlocks.MOBILE_RUDDER.get().defaultBlockState().setValue(RudderBlock.UPRIGHT, upright).setValue(Grown.FACING, facing);
    }

    private static int box(GameTestHelper h, int x, int y, int z) {
        return Grown.box(h.getLevel(), h.absolutePos(new BlockPos(x, y, z))).size();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void rudders_join_along_the_hinge_line_and_two_deep(GameTestHelper h) {
        if (!ModBlocks.MOBILE_RUDDER.get().defaultBlockState().getValue(RudderBlock.UPRIGHT)) {
            h.fail("a rudder stands upright unless placed sneaking (D245)");
            return;
        }
        // upright, facing north (the trailing edge north): the hinge line up, the depth along z
        for (int y = 2; y <= 4; y++) {
            for (int z = 10; z <= 11; z++) {
                h.setBlock(new BlockPos(10, y, z), rudder(true, Direction.NORTH));
            }
        }
        if (box(h, 10, 3, 10) != 6 || !places(h.getBlockState(new BlockPos(10, 2, 10))).equals("first/first")
                || !places(h.getBlockState(new BlockPos(10, 4, 11))).equals("last/last")) {
            h.fail("three up by two deep is one rudder: the bottom of the trailing edge first, the top of the hinge last: " + box(h, 10, 3, 10) + " "
                    + places(h.getBlockState(new BlockPos(10, 2, 10))) + " " + places(h.getBlockState(new BlockPos(10, 4, 11))));
            return;
        }
        h.setBlock(new BlockPos(10, 1, 10), rudder(false, Direction.NORTH));
        h.setBlock(new BlockPos(10, 5, 11), rudder(true, Direction.SOUTH));
        if (box(h, 10, 1, 10) != 1 || box(h, 10, 5, 11) != 1 || box(h, 10, 3, 10) != 6) {
            h.fail("a flat rudder or one facing the other way never joins: " + box(h, 10, 1, 10) + " " + box(h, 10, 5, 11));
            return;
        }
        // four in a line up: three and one (T1's hinge cap); three deep: two and one
        for (int y = 2; y <= 5; y++) {
            h.setBlock(new BlockPos(16, y, 4), rudder(true, Direction.EAST));
        }
        for (int x = 4; x <= 6; x++) {
            h.setBlock(new BlockPos(x, 2, 18), rudder(true, Direction.EAST));
        }
        int a = box(h, 16, 2, 4), b = box(h, 16, 5, 4), c = box(h, 4, 2, 18), d = box(h, 6, 2, 18);
        if (a + b != 4 || Math.max(a, b) != RudderBlock.HINGE || c + d != 3 || Math.max(c, d) != RudderBlock.DEEP) {
            h.fail("the hinge line is at most three, the depth two: " + a + " " + b + " " + c + " " + d);
            return;
        }
        // flat, facing north: the hinge line from the west (the left) to the east, the depth along z
        for (int x = 16; x <= 18; x++) {
            for (int z = 16; z <= 17; z++) {
                h.setBlock(new BlockPos(x, 2, z), rudder(false, Direction.NORTH));
            }
        }
        if (box(h, 17, 2, 16) != 6 || !places(h.getBlockState(new BlockPos(16, 2, 16))).equals("first/first")
                || !places(h.getBlockState(new BlockPos(18, 2, 17))).equals("last/last")) {
            h.fail("a flat rudder: its hinge line from the left, its depth from the trailing edge: " + box(h, 17, 2, 16) + " "
                    + places(h.getBlockState(new BlockPos(16, 2, 16))));
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_rudder_box_is_one_part_with_its_row_card_and_recipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 2; x <= 5; x++) {
            h.setBlock(new BlockPos(x, 1, 2), Blocks.OAK_PLANKS);
        }
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(3, 2, 2), rudder(true, Direction.NORTH));
        h.setBlock(new BlockPos(3, 3, 2), rudder(true, Direction.NORTH));
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        List<Drive.Part> rudders = parts.thrusters().stream().filter(p -> p.kind() == Drive.Kind.RUDDER).toList();
        BlockPos foot = h.absolutePos(new BlockPos(3, 2, 2));
        if (rudders.size() != 1) {
            h.fail("two tiles, one rudder: " + parts.thrusters());
            return;
        }
        Drive.Part r = rudders.get(0);
        if (r.force() != 2 * MobileConfig.partsRudderForce() || r.x() != foot.getX() + 0.5 || r.y() != foot.getY() + 1.0 || r.z() != foot.getZ() + 0.5
                || r.block() != foot.asLong() || r.channel() != -1 || parts.hasLift() || parts.lift(1) != 0) {
            h.fail("its force is its tiles', it pushes from the box's middle, the bottom tile holds it, it follows the helm, it lifts nothing: " + r);
            return;
        }
        if (!(level.getBlockEntity(foot) instanceof SurfaceEntity)) {
            h.fail("every rudder tile keeps the swing's block entity");
            return;
        }
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        double[] throttles = new double[parts.thrusters().size()];
        throttles[parts.thrusters().indexOf(r)] = -0.6;
        List<HelmTable.Row> live = HelmTable.rows(level, be, parts, true, throttles, 0), parked = HelmTable.rows(level, be, parts, false, throttles, 0);
        if (live.size() != 1 || live.get(0).kind() != HelmTable.RUDDER || live.get(0).number() != 1 || live.get(0).output() != 60 || live.get(0).channel() != -1
                || parked.get(0).output() != 0) {
            h.fail("one row for the rudder, its swing as its output while live (D248): " + live);
            return;
        }
        PartCards.Card card = PartCards.of(ModBlocks.MOBILE_RUDDER.get().asItem());
        if (card == null || !card.rule().equals("card.rule.rudder") || card.stats().size() != 2 || Math.abs(card.stats().get(0).value() - 16) > 1e-9
                || card.stats().get(1).value() != MobileConfig.surfaceDeflection() || card.sizes().size() != 3 || card.sizes().get(2).tiles() != 6) {
            h.fail("the card: 16 kN a tile at 20 blocks a second, its 25-degree swing, from one tile to three by two: " + card);
            return;
        }
        var recipe = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_rudder_t1"));
        if (recipe.isEmpty() || recipe.get().getResultItem(level.registryAccess()).getCount() != 1
                || !new ResourceLocation(BSPMobile.MODID, "mobile_rudder_t1").equals(ForgeRegistries.ITEMS.getKey(recipe.get().getResultItem(level.registryAccess()).getItem()))) {
            h.fail("a wing between two iron ingots over a piston makes one rudder (D247)");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 200)
    public void a_rudder_sends_its_swing_on_a_tenth_at_most_every_five_ticks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(20, 2, 20));
        h.setBlock(new BlockPos(20, 2, 20), rudder(true, Direction.NORTH));
        List<Drive.Part> parts = List.of(new Drive.Part(Drive.Kind.RUDDER, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 0, 0, 0, K, -1, false, false, 1, at.asLong()));
        SurfaceEntity e = (SurfaceEntity) level.getBlockEntity(at);
        Surfaces.sync(level, parts, Surfaces.of(0.7, 0));
        Surfaces.sync(level, parts, Surfaces.of(0.95, 0));
        if (e == null || e.deflection() != 0.7F) {
            h.fail("the first swing is sent, the next within five ticks is not: " + (e == null ? "no entity" : e.deflection()));
            return;
        }
        h.runAfterDelay(6, () -> {
            Surfaces.sync(level, parts, Surfaces.of(0.75, 0));
            if (e.deflection() != 0.7F) {
                h.fail("a change under a tenth is not sent: " + e.deflection());
                return;
            }
            Surfaces.sync(level, parts, Surfaces.of(1, 0));
            if (e.deflection() != 1F || e.getUpdateTag().getFloat("Deflection") != 1F) {
                h.fail("coming to rest at a side is sent, in the entity's update: " + e.deflection());
                return;
            }
            h.succeed();
        });
    }
}
