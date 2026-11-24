package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Ground;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.WheelBlock;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-15j: wheels and tracks. The spring bears by how far the wheel stands over the ground and nothing out of reach;
 * the wheel drives along the heading and grips across within its load; front wheels steer, tracks do not; the server
 * finds the ground under a wheel; a wheel is listed as a part and has no collision box. MB-16e: the spring holds each
 * wheel's share of the weight (C7); the heading lies along the ground on a pitched and rolled construct (C12).
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class WheelGameTests {
    private static final Drive.Tuning BARE = new Drive.Tuning(30, 0, 0, 0, 1000, 6, 0.6, 0, 0);

    private static Drive.Command on(List<Drive.Part> parts, float ground, double forward, double left) {
        float[] g = new float[parts.size()];
        java.util.Arrays.fill(g, ground);
        return new Drive.Command(parts, 10, forward, left, 0, true, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE, Drive.NO_CHANNELS, 0, Double.NaN,
                Drive.NO_WATER, false, 0, 0, 20, g);
    }

    private static Drive.Part wheel(Drive.Kind kind, double z) {
        return new Drive.Part(kind, 0, 0, z, 0, 0, -1, 20_000, -1, true, false);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_wheel_bears_drives_and_grips_within_its_load(GameTestHelper h) {
        // the wheel's middle at 64.6 over ground at 64: its bottom 0.1 over, the spring pressed 0.23
        Drive.Body body = new Drive.Body(10_000, 5_000, 5_000, 5_000, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 64.6);
        Drive.Forces still = Drive.forces(body, on(List.of(wheel(Drive.Kind.WHEEL, 0)), 64f, 0, 0));
        double load = Drive.wheelSpring(10_000, 10, 1) * (Drive.WHEEL_REACH - 0.1);
        if (Math.abs(still.fy() - load) > 1 || Math.abs(still.fz()) > 1e-6) {
            h.fail("standing, the spring bears by how far it is pressed: " + still.fy() + " against " + load);
            return;
        }
        Drive.Forces go = Drive.forces(body, on(List.of(wheel(Drive.Kind.WHEEL, 0)), 64f, 1, 0));
        if (Math.abs(go.fz() + 20_000) > 1) {
            h.fail("W at full drives it along the heading (north): " + go.fz());
            return;
        }
        Drive.Forces slide = Drive.forces(body.moving(5, 0, 0), on(List.of(wheel(Drive.Kind.WHEEL, 0)), 64f, 0, 0));
        if (slide.fx() >= 0 || Math.abs(slide.fx()) > load * 1.0001) {
            h.fail("sliding east it grips back west, no harder than its load: " + slide.fx());
            return;
        }
        if (Drive.forces(body, on(List.of(wheel(Drive.Kind.WHEEL, 0)), 63f, 0, 0)).fy() != 0
                || Drive.forces(body, on(List.of(wheel(Drive.Kind.WHEEL, 0)), Float.NaN, 0, 0)).fy() != 0) {
            h.fail("out of reach, or with no ground, a wheel bears nothing");
            return;
        }
        // a front wheel (two blocks north of the centre) turns the construct as it rolls; a track does not steer
        Drive.Body rolling = body.moving(0, 0, -5);
        double steer = Drive.forces(rolling, on(List.of(wheel(Drive.Kind.WHEEL, -2)), 64f, 0, 1)).ty();
        double track = Drive.forces(rolling, on(List.of(wheel(Drive.Kind.TRACK, -2)), 64f, 0, 1)).ty()
                - Drive.forces(rolling, on(List.of(), 64f, 0, 1)).ty();
        if (steer <= 1 || Math.abs(track) > 1) {
            h.fail("a front wheel steers left (a positive torque about up), a track does not: " + steer + " " + track);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_wheel_spring_holds_its_share_of_the_weight_and_drives_along_the_ground(GameTestHelper h) {
        // four wheels, standing pressed half their reach: each bears a quarter of the weight, light or heavy (C7)
        double sag = Drive.WHEEL_REACH * Drive.WHEEL_SAG;
        for (double mass : new double[]{2_000, 10_000, 200_000}) {
            double spring = Drive.wheelSpring(mass, 10, 4);
            if (Math.abs(spring * sag - mass * 10 / 4) > 1) {
                h.fail("a wheel of " + mass + " on four bears its quarter at rest: " + spring * sag + " against " + mass * 10 / 4);
                return;
            }
        }
        Drive.Body heavy = new Drive.Body(200_000, 5_000, 5_000, 5_000, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 64.5 + Drive.WHEEL_REACH - sag);
        List<Drive.Part> four = List.of(wheel(Drive.Kind.WHEEL, 0), wheel(Drive.Kind.WHEEL, 0), wheel(Drive.Kind.WHEEL, 0), wheel(Drive.Kind.WHEEL, 0));
        double fy = Drive.forces(heavy, on(four, 64f, 0, 0)).fy();
        if (Math.abs(fy - 200_000 * 10) > 10) {
            h.fail("a heavy car at rest on four wheels is held up by its whole weight, not sunk onto its hull: " + fy);
            return;
        }
        if (Drive.wheelSpring(0, 10, 4) != Drive.WHEEL_SPRING_MIN || Drive.wheelDamping(10_000, 4, Drive.wheelSpring(10_000, 10, 4)) <= 0) {
            h.fail("a weightless construct still has the softest spring, and every spring is damped");
            return;
        }
        // pitched and rolled at once, the heading still lies along the ground: square to the world's up (C12)
        double ux = 0.3, uz = 0.3, uy = Math.sqrt(1 - ux * ux - uz * uz);
        double[] f = Drive.heading(0, -1, ux, uy, uz);
        if (f == null || Math.abs(f[0] * ux + f[1] * uy + f[2] * uz) > 1e-9 || f[2] > -0.9) {
            h.fail("the heading lies square to up and still points north: " + (f == null ? "none" : f[0] + ", " + f[1] + ", " + f[2]));
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_ground_under_a_wheel_and_the_wheel_as_a_part(GameTestHelper h) {
        h.setBlock(new BlockPos(5, 2, 5), Blocks.STONE);
        h.setBlock(new BlockPos(7, 2, 5), Blocks.STONE_SLAB);
        BlockPos stone = h.absolutePos(new BlockPos(5, 2, 5)), slab = h.absolutePos(new BlockPos(7, 2, 5));
        float onStone = Ground.under(h.getLevel(), Vec3.atCenterOf(stone.above()));
        float onSlab = Ground.under(h.getLevel(), Vec3.atCenterOf(slab.above()));
        if (onStone != stone.getY() + 1 || onSlab != slab.getY() + 0.5f) {
            h.fail("the top of the stone and of the slab: " + onStone + " " + onSlab);
            return;
        }
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(core.east(), ModBlocks.MOBILE_WHEEL.get().defaultBlockState().setValue(WheelBlock.FACING, Direction.EAST));
        h.setBlock(core.west(), ModBlocks.MOBILE_TRACK.get());
        Parts p = CoreService.aboard(h.getLevel(), Gather.gather(h.getLevel(), h.absolutePos(core), 200)).parts();
        long wheels = p.thrusters().stream().filter(t -> t.kind() == Drive.Kind.WHEEL && t.dx() == 1).count();
        long tracks = p.thrusters().stream().filter(t -> t.kind() == Drive.Kind.TRACK).count();
        BlockPos w = h.absolutePos(core.east());
        if (wheels != 1 || tracks != 1 || !h.getLevel().getBlockState(w).getCollisionShape(h.getLevel(), w).isEmpty()) {
            h.fail("a wheel rolling east and a track are listed, and a wheel has no collision box");
            return;
        }
        h.succeed();
    }
}
