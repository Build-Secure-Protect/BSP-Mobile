package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.AirPropellerBlock;
import com.mrgregles.bsp_mobile.construct.AzimuthPodBlock;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.MarinePropellerBlock;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Preflight;
import com.mrgregles.bsp_mobile.construct.Water;
import com.mrgregles.bsp_mobile.construct.Wrench;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * MB-30i (D405 to D412): the Azimuth Pod. On a 2-tile engine behind it it pushes at half its thrust and on 4 at full,
 * each tile burning more than the plain rate so its push per fuel is the Large's; its part swings; an engine beside the
 * mount turns it, one in front of the pod does not; a block in front of it leaves it turning and the disc check clear; it
 * pushes by the pod's depth. A and D swing its push 45 degrees the way that turns the construct, going ahead and astern.
 * Its item puts the mount where it is aimed and the pod below, facing the placer, and is refused where the cell below
 * is taken; the wrench's LOOK and a dye on the mount reach the pod; the mount mined breaks the whole and drops one. It is
 * a quarter tougher than the Ducted, its card says T4, its thrust, a 4-tile engine and 45 degrees, and it is crafted
 * from a Large, a piston and Magnatite.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class AzimuthPodGameTests {
    private static final Drive.Tuning BARE = new Drive.Tuning(30, 0, 0, 0, 1000, 6, 0.6, 0, 0);

    private static Parts parts(GameTestHelper h, List<BlockPos> abs) {
        return Parts.count(h.getLevel(), new HashSet<>(abs));
    }

    private static Preflight.Result disc(GameTestHelper h, Parts p) {
        return Preflight.run(h.getLevel(), p, Fuel.Networks.NONE, 0, 1).stream().filter(r -> r.check() == Preflight.Check.DISC).findFirst().orElseThrow();
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6 * Math.max(1, Math.abs(b));
    }

    private static BlockState engine() {
        return ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH);
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void an_azimuth_pod_pushes_on_its_engine_and_its_push_swings(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pod = h.absolutePos(new BlockPos(6, 4, 6)), mount = pod.above();
        if (!AzimuthPodBlock.place(level, pod, Direction.NORTH) || !level.getBlockState(mount).is(ModBlocks.MOBILE_AZIMUTH_POD_PART.get())) {
            h.fail("it fits on open ground, its mount above the pod");
            return;
        }
        List<BlockPos> engine = new ArrayList<>(List.of(pod.south(), pod.south(2)));
        for (BlockPos e : engine) {
            level.setBlock(e, engine(), 3);
        }
        List<BlockPos> blocks = new ArrayList<>(List.of(pod, mount));
        blocks.addAll(engine);
        AzimuthPodBlock block = ModBlocks.MOBILE_AZIMUTH_POD.get();
        double full = 1000 * MobileConfig.partsMarineAzimuthThrust(), rate = MobileConfig.fuelEngineRate() * block.burn();
        Parts p = parts(h, blocks);
        Drive.Part part = p.thrusters().get(0);
        if (p.thrusters().size() != 1 || part.kind() != Drive.Kind.MARINE || !part.vector() || part.dz() != -1 || !near(part.force(), full / 2)
                || !near(Fuel.rate(part, level), 2 * rate) || Math.abs(part.y() - (pod.getY() + 0.5)) > 1e-9) {
            h.fail("on a 2-tile engine behind it: one part, the water's kind, swinging, pushing north from the pod at half, burning two tiles: " + p.thrusters());
            return;
        }
        for (BlockPos e : List.of(pod.south().east(), pod.south(2).east())) {
            level.setBlock(e, engine(), 3);
            engine.add(e);
            blocks.add(e);
        }
        part = parts(h, blocks).thrusters().get(0);
        double largePerFuel = MobileConfig.partsMarineLargeThrust() * 1000 / (2 * MobileConfig.fuelEngineRate());
        if (Grown.box(level, pod.south()).size() != 4 || !near(part.force(), full) || !near(Fuel.rate(part, level), 4 * rate)
                || !near(part.force() / Fuel.rate(part, level), largePerFuel) || block.burn() <= 1) {
            h.fail("on 4 tiles it pushes with its full thrust, each tile burning more than the plain rate: the Large's push per fuel: " + part + " " + Fuel.rate(part, level));
            return;
        }
        // a block right in front of the pod: the Small's clear space, none beyond itself
        level.setBlock(pod.north(), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        List<BlockPos> with = new ArrayList<>(blocks);
        with.add(pod.north());
        Parts front = parts(h, with);
        if (!near(front.thrusters().get(0).force(), full) || !disc(h, front).ok()) {
            h.fail("a plank in front of the pod: it turns and the disc check passes: " + front.thrusters() + " " + disc(h, front));
            return;
        }
        level.setBlock(pod.north(), Blocks.AIR.defaultBlockState(), 3);
        // the pod's depth: water above the mount is a full bite, water below the pod none
        level.setBlock(pod.above(2), Blocks.WATER.defaultBlockState(), 3);
        float[] wet = Water.sample(level, List.of(part));
        level.setBlock(pod.above(2), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pod.below(2), Blocks.WATER.defaultBlockState(), 3);
        float[] dry = Water.sample(level, List.of(part));
        level.setBlock(pod.below(2), Blocks.AIR.defaultBlockState(), 3);
        if (Drive.submerged(part.y(), wet[0]) != 1 || Drive.submerged(part.y(), dry[0]) != 0) {
            h.fail("it bites by the pod's depth: under water full, above it nothing: " + wet[0] + " " + dry[0]);
            return;
        }
        for (BlockPos e : engine) {
            level.setBlock(e, Blocks.AIR.defaultBlockState(), 3);
        }
        // an engine beside the mount turns it; one in front of the pod does not
        BlockPos side = mount.east();
        level.setBlock(side, engine(), 3);
        if (!near(parts(h, List.of(pod, mount, side)).thrusters().get(0).force(), full / 4)) {
            h.fail("a one-tile engine beside the mount turns it at a quarter: " + parts(h, List.of(pod, mount, side)).thrusters());
            return;
        }
        level.setBlock(side, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pod.north(), engine(), 3);
        if (parts(h, List.of(pod, mount, pod.north())).thrusters().get(0).force() != 0) {
            h.fail("an engine in front of the pod does not turn it");
            return;
        }
        level.setBlock(pod.north(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pod, Blocks.AIR.defaultBlockState(), 3);
        // the force maths: a pod 3 behind the centre of mass pushing north under water, A held, ahead and astern
        Drive.Part plain = new Drive.Part(Drive.Kind.MARINE, 0, 0, 3, 0, 0, -1, 100_000, -1, true, false, 0L);
        Drive.Body still = new Drive.Body(1000, 1000, 1000, 1000, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0);
        for (double ahead : new double[]{1, -1}) {
            Drive.Forces v = Drive.forces(still, command(plain.withVector(true), ahead)), q = Drive.forces(still, command(plain, ahead));
            double push = Math.abs(q.fz()), sin = Math.sin(Math.toRadians(Drive.POD_DEGREES)), cos = Math.cos(Math.toRadians(Drive.POD_DEGREES));
            if (push == 0 || q.fx() != 0 || Math.abs(Math.abs(v.fx()) - push * sin) > 1e-6 || Math.abs(Math.abs(v.fz()) - push * cos) > 1e-6
                    || Math.abs((v.ty() - q.ty()) - 3 * push * sin) > 1e-6) {
                h.fail((ahead > 0 ? "ahead" : "astern") + ", its push swings 45 degrees and turns the construct left harder: " + v.fx() + " " + v.fz() + " " + (v.ty() - q.ty()));
                return;
            }
        }
        h.succeed();
    }

    private static Drive.Command command(Drive.Part part, double ahead) {
        return new Drive.Command(List.of(part), 10, ahead, 1, 0, false, 0, -1, 10, 1, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, BARE,
                Drive.NO_CHANNELS, 0, Double.NaN, new float[]{100f}, false, 0, 0, 20);
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 40)
    public void its_item_hangs_the_pod_below_and_the_mount_reaches_it(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos stand = h.absolutePos(new BlockPos(2, 1, 2));
        player.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        player.setYRot(180); // looking north
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MOBILE_AZIMUTH_POD_ITEM.get(), 2));
        // aimed at a plank's underside: the mount below the plank, the pod below the mount, its blades toward the placer
        BlockPos ceiling = h.absolutePos(new BlockPos(10, 6, 10)), mount = ceiling.below(), pod = mount.below();
        level.setBlock(ceiling, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        player.getItemInHand(InteractionHand.MAIN_HAND).useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ceiling), Direction.DOWN, ceiling, false)));
        BlockState ps = level.getBlockState(pod);
        if (!ps.is(ModBlocks.MOBILE_AZIMUTH_POD.get()) || ps.getValue(AirPropellerBlock.FACING) != Direction.SOUTH
                || !level.getBlockState(mount).is(ModBlocks.MOBILE_AZIMUTH_POD_PART.get())) {
            h.fail("the mount where it is aimed, the pod below facing the placer: " + level.getBlockState(mount) + " " + ps);
            return;
        }
        // refused where the cell below is taken
        BlockPos ceiling2 = h.absolutePos(new BlockPos(14, 6, 10));
        level.setBlock(ceiling2, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        level.setBlock(ceiling2.below(3), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        level.setBlock(ceiling2.below(2), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        player.getItemInHand(InteractionHand.MAIN_HAND).useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ceiling2), Direction.DOWN, ceiling2, false)));
        if (!level.getBlockState(ceiling2.below()).isAir() || player.getItemInHand(InteractionHand.MAIN_HAND).getCount() != 1) {
            h.fail("not placed where the cell below is taken: " + level.getBlockState(ceiling2.below()));
            return;
        }
        // deep snow in the pod's cell (replaceable, but not by placing): not placed, never a cell further off (B205)
        BlockPos ceiling3 = h.absolutePos(new BlockPos(18, 6, 10));
        level.setBlock(ceiling3, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        level.setBlock(ceiling3.below(2), Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 3), 3);
        player.getItemInHand(InteractionHand.MAIN_HAND).useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ceiling3), Direction.DOWN, ceiling3, false)));
        if (!level.getBlockState(ceiling3.below()).isAir() || !level.getBlockState(ceiling3.below(2)).is(Blocks.SNOW)
                || level.getBlockState(ceiling3.below(3)).is(ModBlocks.MOBILE_AZIMUTH_POD.get())
                || player.getItemInHand(InteractionHand.MAIN_HAND).getCount() != 1) {
            h.fail("B205: deep snow in the pod's cell: not placed, nothing moved a cell off: " + level.getBlockState(ceiling3.below()) + " " + level.getBlockState(ceiling3.below(2)));
            return;
        }
        // the wrench's LOOK from the mount switches the pod's style, the player beside it
        player.setPos(pod.getX() + 0.5, pod.getY(), pod.getZ() + 3.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ENGINEERS_WRENCHES.get(0).get()));
        String before = Wrench.view(level, mount).look();
        var why = Wrench.apply(player, mount, Wrench.Action.LOOK, 0);
        if (!"look.bsp_mobile.cast_bronze".equals(before) || why != null
                || !(level.getBlockEntity(pod) instanceof MarinePropellerBlock.Entity e) || e.style() != MarinePropellerBlock.Style.SCIMITAR) {
            h.fail("Cast Bronze when placed; the wrench's LOOK on the mount makes the pod Scimitar: " + before + " " + why);
            return;
        }
        // a dye on the mount sets the pod's channel
        int was = Channels.of(level, pod, level.getBlockState(pod));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_DYE));
        level.getBlockState(mount).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(mount), Direction.NORTH, mount, false));
        if (Channels.of(level, pod, level.getBlockState(pod)) == was) {
            h.fail("a dye on the mount sets the pod's channel: " + was);
            return;
        }
        // the mount mined breaks the whole and drops one
        // the test world is kept between runs: items an earlier run dropped here are not this run's
        AABB box = new AABB(pod).inflate(3);
        level.getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(ModBlocks.MOBILE_AZIMUTH_POD_ITEM.get())).forEach(ItemEntity::discard);
        level.destroyBlock(mount, false);
        h.succeedWhen(() -> {
            if (level.getBlockState(pod).is(ModBlocks.MOBILE_AZIMUTH_POD.get()) || level.getBlockState(mount).is(ModBlocks.MOBILE_AZIMUTH_POD_PART.get())) {
                throw new GameTestAssertException("the mount mined breaks the whole pod");
            }
            int drops = level.getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(ModBlocks.MOBILE_AZIMUTH_POD_ITEM.get())).stream().mapToInt(i -> i.getItem().getCount()).sum();
            if (drops != 1) {
                throw new GameTestAssertException("it drops one: " + drops);
            }
            level.getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(ModBlocks.MOBILE_AZIMUTH_POD_ITEM.get())).forEach(ItemEntity::discard); // none left for the next run
        });
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void an_azimuth_pod_is_t4_tougher_and_crafted_from_a_large(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        float ducted = ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED.get().defaultBlockState().getDestroySpeed(level, at);
        float pod = ModBlocks.MOBILE_AZIMUTH_POD.get().defaultBlockState().getDestroySpeed(level, at);
        float mount = ModBlocks.MOBILE_AZIMUTH_POD_PART.get().defaultBlockState().getDestroySpeed(level, at);
        if (Math.abs(pod - ducted * 1.25F) > 1e-4 || pod != mount) {
            h.fail("both blocks a quarter harder than the Ducted: " + ducted + " " + pod + " " + mount);
            return;
        }
        PartCards.Card c = PartCards.of(ModBlocks.MOBILE_AZIMUTH_POD_ITEM.get()), d = PartCards.of(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_ITEM.get());
        if (c == null || c.tier() != 4 || c.stats().size() != 4 || !near(c.stats().get(0).value(), MobileConfig.partsMarineAzimuthThrust()) || c.stats().get(1).value() != 1
                || c.stats().get(2).value() != AzimuthPodBlock.NEEDS || c.stats().get(3).value() != Drive.POD_DEGREES || d == null || d.tier() != 3 || d.stats().size() != 3) {
            h.fail("its card: T4, its thrust, 1 across, a 4-tile engine, 45 degrees; the Ducted's still T3 with no swing: " + c + " " + d);
            return;
        }
        Recipe<?> r = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_azimuth_pod")).orElse(null);
        if (r == null) {
            h.fail("a recipe for it");
            return;
        }
        List<Ingredient> in = r.getIngredients();
        ItemStack out = r.getResultItem(level.registryAccess());
        Item magnatite = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "magnatite_ingot"));
        if (magnatite == null || magnatite == net.minecraft.world.item.Items.AIR) { // an unknown id gives air, not null (MB-30m)
            h.fail("BSP-Core's magnatite_ingot is registered: the recipe needs it");
            return;
        }
        boolean shape = in.size() == 9 && in.get(4).test(new ItemStack(ModBlocks.MOBILE_MARINE_PROPELLER_LARGE_ITEM.get())) && in.get(1).test(new ItemStack(Items.PISTON));
        for (int i = 0; shape && i < 9; i++) {
            if (i != 1 && i != 4) {
                shape = in.get(i).test(new ItemStack(magnatite));
            }
        }
        if (!out.is(ModBlocks.MOBILE_AZIMUTH_POD_ITEM.get()) || out.getCount() != 1 || !shape) {
            h.fail("one, from a Large Marine Propeller, a piston and seven Magnatite ingots: " + out);
            return;
        }
        h.succeed();
    }
}
