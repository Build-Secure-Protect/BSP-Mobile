package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Water;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-15c: water and wings. A floater lifts by how deep it lies, from where it stands; the server finds the water's
 * surface over it; floaters are not lift for the flight computer; with wings and no lifter the helm's space and V
 * work an elevator that pitches the nose against the gyroscope.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class WaterGameTests {
    private static final Drive.Tuning BARE = new Drive.Tuning(30, 0, 0, 0, 1000, 6, 0.6, 4.0, 2.0);

    private static Drive.Command with(List<Drive.Part> parts, float[] water, boolean wings, double up, boolean sprint) {
        return new Drive.Command(parts, 10, 0, 0, up, sprint, 0, -1, 10, 1, 62, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE, Drive.NO_CHANNELS, 0, Double.NaN,
                water, wings);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_floater_lifts_by_how_deep_it_lies_from_where_it_stands(GameTestHelper h) {
        Drive.Body body = Drive.Body.still(10_000, 5_000).atHeight(62);
        Drive.Part floater = new Drive.Part(Drive.Kind.FLOATER, 0, -1, 0, 0, 1, 0, 60_000, -1, false, true);
        double under = Drive.forces(body, with(List.of(floater), new float[]{62f}, false, 0, false)).fy();
        double half = Drive.forces(body, with(List.of(floater), new float[]{61f}, false, 0, false)).fy();
        double dry = Drive.forces(body, with(List.of(floater), new float[]{Float.NaN}, false, 0, false)).fy();
        if (Math.abs(under - 60_000) > 1e-6 || Math.abs(half - 30_000) > 1e-6 || dry != 0) {
            h.fail("a floater a block below the centre: wholly under at 62 (60 kN), half at 61, nothing dry: " + under + " " + half + " " + dry);
            return;
        }
        Drive.Part side = new Drive.Part(Drive.Kind.FLOATER, 2, -1, 0, 0, 1, 0, 60_000, -1, false, true);
        Drive.Forces tilt = Drive.forces(body, with(List.of(side), new float[]{62f}, false, 0, false));
        if (Math.abs(tilt.tz() - 2 * 60_000) > 1e-6) {
            h.fail("a floater off the centre lifts that side: " + tilt.tz());
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_server_finds_the_water_s_surface_and_floaters_are_not_lift(GameTestHelper h) {
        BlockPos low = h.absolutePos(new BlockPos(5, 2, 5));
        h.setBlock(new BlockPos(5, 2, 5), Blocks.WATER);
        h.setBlock(new BlockPos(5, 3, 5), Blocks.WATER);
        float s = Water.surface(h.getLevel(), Vec3.atCenterOf(low));
        float expected = low.getY() + 1 + 8f / 9f; // the top source block's own height
        if (Math.abs(s - expected) > 1e-3 || !Float.isNaN(Water.surface(h.getLevel(), Vec3.atCenterOf(low.offset(4, 0, 4))))) {
            h.fail("the surface over two blocks of still water, and none where it is dry: " + s + " against " + expected);
            return;
        }
        BlockPos core = new BlockPos(10, 2, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(core.east(), ModBlocks.MOBILE_FLOATER.get());
        h.setBlock(core.west(), ModBlocks.MOBILE_BALLOON.get());
        Parts p = CoreService.aboard(h.getLevel(), Gather.gather(h.getLevel(), h.absolutePos(core), 200)).parts();
        if (Math.abs(p.lift(1) - 1000 * MobileConfig.partsBalloonLift()) > 1e-6 || p.thrusters().size() != 2) {
            h.fail("the floater is listed but is not lift: " + p.lift(1));
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void with_wings_and_no_lifter_space_and_v_work_an_elevator(GameTestHelper h) {
        Drive.Body body = new Drive.Body(10_000, 20, 50, 30, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0);
        // facing north the pitch axis is +x: space raises the nose (a positive torque about x), V lowers it
        double up = Drive.forces(body, with(List.of(), Drive.NO_WATER, true, 1, false)).tx();
        double down = Drive.forces(body, with(List.of(), Drive.NO_WATER, true, -1, false)).tx();
        double none = Drive.forces(body, with(List.of(), Drive.NO_WATER, false, 1, false)).tx();
        if (up <= 0 || down >= 0 || none != 0) {
            h.fail("the elevator pitches with wings aboard and does nothing without: " + up + " " + down + " " + none);
            return;
        }
        // already pitched up: the gyroscope would push the nose down, but gives way while space is held
        double s = Math.sin(Math.toRadians(20)), c = Math.cos(Math.toRadians(20));
        double held = Drive.forces(body.tilted(0, c, -s), with(List.of(), Drive.NO_WATER, true, 1, false)).tx();
        double free = Drive.forces(body.tilted(0, c, -s), with(List.of(), Drive.NO_WATER, true, 0, false)).tx();
        if (held <= 0 || free >= 0) {
            h.fail("while space is held the gyroscope gives way; let go and it levels the nose: " + held + " " + free);
            return;
        }
        // with a lifter for the helm, space climbs on it instead
        Drive.Part lift = new Drive.Part(Drive.Kind.JET, 0, 0, 0, 0, 1, 0, 300_000, -1, false, false);
        if (Drive.forces(body, with(List.of(lift), Drive.NO_WATER, true, 1, false)).tx() != 0) {
            h.fail("with lift aboard space climbs and the elevator rests");
            return;
        }
        h.succeed();
    }
}
