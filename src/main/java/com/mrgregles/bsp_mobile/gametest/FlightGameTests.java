package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Drive.Body;
import com.mrgregles.bsp_mobile.construct.Drive.Command;
import com.mrgregles.bsp_mobile.construct.Drive.Forces;
import com.mrgregles.bsp_mobile.construct.Drive.Kind;
import com.mrgregles.bsp_mobile.construct.Drive.Part;
import com.google.gson.JsonParser;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

/**
 * MB-15a: the flight maths. Parts push from where they stand and the way they face; the helm's lifters share the lift
 * the construct needs and balance it about the centre of mass where they can; a construct short of lift falls at the
 * rate the shortfall leaves; drag sets the top speed and the speed a fall stops growing at; the world's gravity and air
 * come from the engine's data. The headless server has no physics body, so these check the forces themselves.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class FlightGameTests {
    private static final double F = 100_000; // 100 kN
    private static final double EPS = 1e-6;

    private static Part engine(double x, double y, double z, double dx, double dy, double dz) {
        return new Part(Kind.ENGINE, x, y, z, dx, dy, dz, F, -1, true, false);
    }

    private static Part jet(double x, double y, double z, double dx, double dy, double dz) {
        return new Part(Kind.JET, x, y, z, dx, dy, dz, F, -1, false, false);
    }

    private static Part balloon(double x, double y, double z, double force) {
        return new Part(Kind.BALLOON, x, y, z, 0, 1, 0, force, -1, false, true);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) <= EPS * Math.max(1, Math.max(Math.abs(a), Math.abs(b)));
    }

    /** No drag, no gyroscope: the parts' forces alone. */
    private static final Drive.Tuning BARE = new Drive.Tuning(30, 0, 0, 0, 1000, 6, 0.6, 0, 0);

    private static Command keys(List<Part> parts, double forward, double up, boolean sprint) {
        return new Command(parts, 10, forward, 0, up, sprint, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE, Drive.NO_CHANNELS);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void thrust_pushes_from_where_the_part_stands_and_the_way_it_faces(GameTestHelper h) {
        Body body = Body.still(10_000, 5_000);
        // an engine at the centre of mass pushing north (the helm faces north): W is the cruise throttle, sprint full
        Forces cruise = Drive.forces(body, keys(List.of(engine(0, 0, 0, 0, 0, -1)), 1, 0, false));
        Forces full = Drive.forces(body, keys(List.of(engine(0, 0, 0, 0, 0, -1)), 1, 0, true));
        if (!near(cruise.fz(), -0.6 * F) || !near(full.fz(), -F) || cruise.fx() != 0 || !near(cruise.ty(), 0)) {
            h.fail("W runs a forward engine at the cruise throttle and sprint at full, along its facing: " + cruise + " / " + full);
            return;
        }
        // the same engine two blocks to the east turns the construct as it pushes (positive about up: to the left)
        Forces off = Drive.forces(body, keys(List.of(engine(2, 0, 0, 0, 0, -1)), 1, 0, true));
        if (!near(off.fz(), -F) || !near(off.ty(), 2 * F)) {
            h.fail("a part off the centre turns the construct by its lever times its force: " + off);
            return;
        }
        // a jet pointing backward does nothing on W and pushes back on S; an engine runs backward at half on S
        Forces jetW = Drive.forces(body, keys(List.of(jet(0, 0, 0, 0, 0, 1)), 1, 0, true));
        Forces jetS = Drive.forces(body, keys(List.of(jet(0, 0, 0, 0, 0, 1)), -1, 0, true));
        Forces engineS = Drive.forces(body, keys(List.of(engine(0, 0, 0, 0, 0, -1)), -1, 0, false));
        if (jetW.fz() != 0 || !near(jetS.fz(), F) || !near(engineS.fz(), 0.5 * F)) {
            h.fail("a jet facing back answers S only; an engine reverses at half: " + jetW + " / " + jetS + " / " + engineS);
            return;
        }
        // a part on a dye channel runs at the channel's value whatever the keys
        float[] ch = new float[16];
        ch[3] = 0.25f;
        Command channelled = new Command(List.of(engine(0, 0, 0, 0, 0, -1).withChannel(3)), 10, 0, 0, 0, false, 0, -1, 10, 1, 64, Double.MAX_VALUE,
                Double.MAX_VALUE, 1, BARE, ch);
        if (!near(Drive.forces(body, channelled).fz(), -0.25 * F)) {
            h.fail("a channelled part runs at its channel's value");
            return;
        }
        // a dead part (no output) pushes nothing
        if (Drive.forces(body, keys(List.of(engine(0, 0, 0, 0, 0, -1).withOutput(0)), 1, 0, true)).fz() != 0) {
            h.fail("a part with no output must not push");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_construct_short_of_lift_falls_at_the_rate_the_shortfall_leaves(GameTestHelper h) {
        Body body = Body.still(10_000, 5_000); // weight 100 kN at gravity 10
        Forces half = Drive.forces(body, keys(List.of(balloon(0, 0, 0, 50_000)), 0, 0, false));
        double accel = half.fy() / body.mass() - 10; // the engine adds the gravity
        if (!near(half.fy(), 50_000) || !near(accel, -5) || !half.liftShort()) {
            h.fail("half the lift needed: the balloon gives all it has and the construct falls at half of gravity: " + half);
            return;
        }
        Forces none = Drive.forces(body, keys(List.of(), 0, 0, false));
        if (none.fy() != 0) {
            h.fail("no lift, no upward force: it falls at the world's gravity");
            return;
        }
        // the gravity is the world's: at gravity 4 the same balloon holds the construct
        Command moon = new Command(List.of(balloon(0, 0, 0, 50_000)), 10, 0, 0, 0, false, 0, -1, 4, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE, Drive.NO_CHANNELS);
        Forces held = Drive.forces(body, moon);
        if (!near(held.fy(), 40_000) || held.liftShort()) {
            h.fail("at gravity 4 the lift needed is 40 kN: " + held);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void enough_lift_holds_climbs_descends_and_more_weight_takes_more_throttle(GameTestHelper h) {
        List<Part> lift = List.of(balloon(0, 0, 0, 200_000));
        Body body = Body.still(10_000, 5_000);
        Forces hold = Drive.forces(body, keys(lift, 0, 0, false));
        if (!near(hold.fy(), 100_000) || !near(hold.throttles()[0], 0.5) || hold.liftShort()) {
            h.fail("standing still the lift cancels the weight exactly: " + hold);
            return;
        }
        Forces heavier = Drive.forces(Body.still(15_000, 5_000), keys(lift, 0, 0, false));
        if (!near(heavier.throttles()[0], 0.75)) {
            h.fail("half as heavy again, the flight computer opens the lift to three quarters: " + heavier.throttles()[0]);
            return;
        }
        // drifting down at 1 block a second it pushes back (2 a second each second)
        Forces drift = Drive.forces(body.moving(0, -1, 0), keys(lift, 0, 0, false));
        if (!near(drift.fy(), 10_000 * 12)) {
            h.fail("a drifting construct is brought back to a stand: " + drift.fy());
            return;
        }
        // space climbs toward the climb speed (6), easing off as it gets there
        Forces climb = Drive.forces(body.moving(0, 5, 0), keys(lift, 0, 1, false));
        if (!near(climb.fy(), 10_000 * 12)) {
            h.fail("climbing at 5 toward 6: two blocks a second each second more than the weight: " + climb.fy());
            return;
        }
        Forces descend = Drive.forces(body.moving(0, -5, 0), keys(lift, 0, -1, false));
        if (!near(descend.fy(), 10_000 * 8)) {
            h.fail("V descends toward -6: " + descend.fy());
            return;
        }
        // at the ceiling space only holds
        Command capped = new Command(lift, 10, 0, 0, 1, false, 0, -1, 10, 1, 100, 100, Double.MAX_VALUE, 1, BARE, Drive.NO_CHANNELS);
        if (!near(Drive.forces(body, capped).fy(), 100_000)) {
            h.fail("at the ceiling the lift only holds the height");
            return;
        }
        // a dye-channel lifter's lift is counted first: the helm's makes up the rest
        float[] ch = new float[16];
        ch[0] = 1f;
        Command mixed = new Command(List.of(balloon(0, 0, 0, 200_000), balloon(0, 0, 0, 40_000).withChannel(0)), 10, 0, 0, 0, false, 0, -1, 10, 1, 64,
                Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE, ch);
        Forces m = Drive.forces(body, mixed);
        if (!near(m.fy(), 100_000) || !near(m.throttles()[0], 0.3)) {
            h.fail("a channelled lifter at full gives 40 kN, the helm's the other 60: " + m);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void lifters_balance_about_the_centre_of_mass_and_a_one_sided_lift_tips(GameTestHelper h) {
        Body body = Body.still(10_000, 5_000);
        // two lift jets, one block west and three east of the centre of mass: three quarters on the near one
        List<Part> two = List.of(jet(-1, 0, 0, 0, 1, 0), jet(3, 0, 0, 0, 1, 0));
        Forces f = Drive.forces(body, keys(two, 0, 0, false));
        if (!near(f.fy(), 100_000) || !near(f.throttles()[0], 0.75) || !near(f.throttles()[1], 0.25) || Math.abs(f.tz()) > 1e-3) {
            h.fail("the lift must be shared so it balances about the centre of mass: " + f.throttles()[0] + ", " + f.throttles()[1] + ", torque " + f.tz());
            return;
        }
        // the same along z: pitch is balanced too
        List<Part> fore = List.of(jet(0, 0, -2, 0, 1, 0), jet(0, 0, 2, 0, 1, 0), jet(0, 0, 3, 0, 1, 0));
        Forces p = Drive.forces(body, keys(fore, 0, 0, false));
        if (!near(p.fy(), 100_000) || Math.abs(p.tx()) > 1e-3) {
            h.fail("pitch must be balanced as well: " + p);
            return;
        }
        // a single lifter three blocks east cannot be balanced: the construct tips (a torque about z)
        Forces one = Drive.forces(body, keys(List.of(jet(3, 0, 0, 0, 1, 0)), 0, 0, false));
        if (!near(one.fy(), 100_000) || !near(one.tz(), 3 * 100_000)) {
            h.fail("one lifter off the centre tips the construct toward the side without lift: " + one);
            return;
        }
        // with the centre of mass outside both lifters, the far one is shut and the construct still tips
        Forces outside = Drive.forces(body.centredAt(5, 0, 0), keys(two, 0, 0, false));
        if (Math.abs(outside.tz()) < 1) {
            h.fail("a centre of mass outside the lifters cannot be balanced: " + outside);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void drag_sets_the_top_speed_and_the_speed_a_fall_stops_growing_at(GameTestHelper h) {
        Drive.Tuning d = Drive.Tuning.DEFAULT;
        Drive.Tuning k = new Drive.Tuning(d.turnRate(), d.hullDrag(), d.airDrag(), d.fallDrag(), d.speedCap(), d.climbSpeed(), d.cruise(), 0, 0);
        double mass = 20_000;
        int blocks = 40;
        double top = Drive.topSpeed(2 * 40_000, mass, blocks, k, 1, 1000);
        Part forty = new Part(Kind.ENGINE, 0, 0, 0, 0, 0, -1, 40_000, -1, true, false);
        Command run = new Command(List.of(forty, forty), blocks, 1, 0, 0, true, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, k, Drive.NO_CHANNELS);
        Forces at = Drive.forces(Body.still(mass, 5_000).moving(0, 0, -top), run);
        if (top <= 2 || top >= 50 || Math.abs(at.fz()) > 1) {
            h.fail("at the top speed the thrust is all spent on drag: top " + top + ", force " + at.fz());
            return;
        }
        // more thrust, more speed, but less than in proportion (the air's drag grows with the square)
        double top4 = Drive.topSpeed(8 * 40_000, mass, blocks, k, 1, 1000);
        if (top4 <= top * 1.5 || top4 >= top * 4) {
            h.fail("four times the thrust: more than one and a half, less than four times the speed: " + top + " -> " + top4);
            return;
        }
        // falling with no lift: at the terminal speed the air holds the weight
        double vt = Math.sqrt(mass * 10 / (k.fallDrag() * Drive.area(blocks)));
        Forces falling = Drive.forces(Body.still(mass, 5_000).moving(0, -vt, 0), new Command(List.of(), blocks, 0, 0, 0, false, 0, -1, 10, 1, 64,
                Double.MAX_VALUE, Double.MAX_VALUE, 1, k, Drive.NO_CHANNELS));
        if (!near(falling.fy(), mass * 10) || vt < 15) {
            h.fail("at the terminal speed the air's drag equals the weight: " + falling.fy() + " at " + vt);
            return;
        }
        // past the hard cap a pull brings it back
        Forces over = Drive.forces(Body.still(mass, 5_000).moving(0, 0, -60), new Command(List.of(), blocks, 0, 0, 0, false, 0, -1, 10, 1, 64,
                Double.MAX_VALUE, Double.MAX_VALUE, 1, new Drive.Tuning(30, 0, 0, 0, 50, 6, 0.6, 0, 0), Drive.NO_CHANNELS));
        if (!near(over.fz(), 2 * mass * 10)) {
            h.fail("ten over the cap pulls back twice the mass times ten: " + over.fz());
            return;
        }
        // the air thins with height, and a balloon's lift with it
        double sea = Drive.airDensity(62, 62, 2000), high = Drive.airDensity(320, 62, 2000);
        if (!near(sea, 1) || high >= 0.75 || high <= 0.4) {
            h.fail("the air at sea level is 1 and at 320 between 0.4 and 0.75: " + sea + ", " + high);
            return;
        }
        Command thin = new Command(List.of(balloon(0, 0, 0, 50_000)), 10, 0, 0, 0, false, 0, -1, 10, high, 320, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE, Drive.NO_CHANNELS);
        if (!near(Drive.forces(Body.still(10_000, 5_000), thin).fy(), 50_000 * high)) {
            h.fail("a balloon's lift thins with the air");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_gyroscope_rights_a_tilted_construct_and_a_turn_seeks_its_rate(GameTestHelper h) {
        Command idle = Command.of(List.of(), 10, 0, 0, 0, false, 0, -1);
        Body still = new Body(100, 20, 50, 30, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0);
        Forces level = Drive.forces(still, idle);
        if (!near(level.tx(), 0) || !near(level.tz(), 0) || !near(level.ty(), 0)) {
            h.fail("a level, still construct gets no torque: " + level);
            return;
        }
        double s = Math.sin(Math.toRadians(30)), c = Math.cos(Math.toRadians(30));
        Forces rolled = Drive.forces(still.tilted(s, c, 0), idle);
        if (!near(rolled.tz(), -30 * 4.0 * s) || !near(rolled.tx(), 0)) {
            h.fail("a rolled construct is turned back about -z: " + rolled);
            return;
        }
        Forces pitched = Drive.forces(still.tilted(0, c, -s), idle);
        if (!near(pitched.tx(), -20 * 4.0 * s) || !near(pitched.tz(), 0)) {
            h.fail("a pitched construct is turned back about -x: " + pitched);
            return;
        }
        Forces spinning = Drive.forces(still.spinning(1, 0, 0), idle);
        if (!near(spinning.tx(), -20 * 2.0)) {
            h.fail("a spin about x is damped: " + spinning);
            return;
        }
        Forces turn = Drive.forces(still, Command.of(List.of(), 10, 0, 1, 0, false, 0, -1));
        Forces steady = Drive.forces(still.spinning(0, Math.toRadians(30), 0), Command.of(List.of(), 10, 0, 1, 0, false, 0, -1));
        if (turn.ty() <= 0 || !near(steady.ty(), 0)) {
            h.fail("A turns left (a positive torque about up) and needs none once at the turn rate: " + turn + " / " + steady);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_world_s_gravity_and_air_come_from_the_engine_s_data(GameTestHelper h) {
        ValkyrienSkiesBridge.Air air = ValkyrienSkiesBridge.air(h.getLevel());
        if (!near(air.gravity(), 10) || !near(air.seaLevel(), 62) || !near(air.maxY(), 2000)) {
            h.fail("the overworld's figures from the engine's data: " + air);
            return;
        }
        Map<String, ValkyrienSkiesBridge.Air> parsed = ValkyrienSkiesBridge.parseAir(List.of(
                JsonParser.parseString("{\"dimensionId\":\"x:moon\",\"gravity\":[0,-3,-4],\"seaLevel\":10,\"maxYPos\":500,\"priority\":5}"),
                JsonParser.parseString("{\"dimensionId\":\"x:moon\",\"gravity\":[0,-10,0],\"priority\":1}")));
        ValkyrienSkiesBridge.Air moon = parsed.get("x:moon");
        if (moon == null || !near(moon.gravity(), 5) || !near(moon.seaLevel(), 10) || !near(moon.maxY(), 500)) {
            h.fail("the highest priority wins and gravity is the vector's length: " + parsed);
            return;
        }
        h.succeed();
    }
}
