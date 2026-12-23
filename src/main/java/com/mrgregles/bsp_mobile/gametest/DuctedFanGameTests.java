package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.DuctedFanBlock;
import com.mrgregles.bsp_mobile.construct.DuctedFanPartBlock;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Preflight;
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
 * MB-30j (D413 to D420): the Ducted Fan. Set down whole, a hub in a 5×5 square to its facing, each filler finding its
 * hub, and refused where a cell is taken; on a 3-tile engine below the hub it lifts at half its thrust and on 6 at full,
 * burning the plain rate a tile, so its lift per fuel is the Lift Rotor's; blocks flush above, beside and below it leave
 * it turning and the disc check clear; an engine beside the square turns it, one on its lifting side does not; on a side
 * face it pushes that way; the wrench and a dye on a filler reach the hub; a filler mined breaks the whole and drops one;
 * it is a quarter tougher than the Lift Rotor, its card says T4, its thrust and a 6-tile engine, and it is crafted from a
 * Lift Rotor ringed by Magnatite.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class DuctedFanGameTests {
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
    public void a_ducted_fan_lifts_on_its_engine_with_no_clear_disc(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos hub = h.absolutePos(new BlockPos(12, 4, 12));
        if (!DuctedFanBlock.place(level, hub, Direction.UP, Direction.NORTH)) {
            h.fail("it fits on open ground");
            return;
        }
        List<BlockPos> fan = ModBlocks.MOBILE_DUCTED_FAN.get().cells(hub, Direction.UP, Direction.NORTH);
        List<BlockPos> engine = new ArrayList<>(List.of(hub.below(), hub.below().south(), hub.below().south(2)));
        for (BlockPos e : engine) {
            level.setBlock(e, engine(), 3);
        }
        List<BlockPos> blocks = new ArrayList<>(fan);
        blocks.addAll(engine);
        double full = 1000 * MobileConfig.partsDuctedFanThrust(), rate = MobileConfig.fuelEngineRate();
        Parts p = parts(h, blocks);
        Drive.Part part = p.thrusters().get(0);
        if (fan.size() != 25 || p.thrusters().size() != 1 || part.kind() != Drive.Kind.ROTOR || part.dy() != 1 || !near(part.force(), full / 2)
                || !near(Fuel.rate(part, level), 3 * rate) || Math.abs(part.x() - (hub.getX() + 0.5)) > 1e-9 || Math.abs(part.z() - (hub.getZ() + 0.5)) > 1e-9) {
            h.fail("on a 3-tile engine below the hub: one rotor part lifting from the hub at half, burning three tiles: " + p.thrusters());
            return;
        }
        for (BlockPos e : List.of(hub.below().east(), hub.below().south().east(), hub.below().south(2).east())) {
            level.setBlock(e, engine(), 3);
            engine.add(e);
            blocks.add(e);
        }
        part = parts(h, blocks).thrusters().get(0);
        double rotorPerFuel = MobileConfig.partsLiftRotorThrust() * 1000 / (4 * rate);
        if (Grown.box(level, hub.below()).size() != 6 || !near(part.force(), full) || !near(Fuel.rate(part, level), 6 * rate)
                || !near(part.force() / Fuel.rate(part, level), rotorPerFuel)) {
            h.fail("on 6 tiles it lifts with its full thrust, burning six tiles' rate: the Lift Rotor's lift per fuel: " + part + " " + Fuel.rate(part, level));
            return;
        }
        // blocks flush above the hub and a corner, beside an edge and below a filler: no disc beyond its duct (D416)
        List<BlockPos> around = List.of(hub.above(), hub.north(2).west(2).above(), hub.west(3), hub.north(2).below());
        for (BlockPos b : around) {
            level.setBlock(b, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        }
        List<BlockPos> with = new ArrayList<>(blocks);
        with.addAll(around);
        Parts flush = parts(h, with);
        if (!near(flush.thrusters().get(0).force(), full) || !disc(h, flush).ok()) {
            h.fail("planks flush above, beside and below it: it turns and the disc check passes: " + flush.thrusters() + " " + disc(h, flush));
            return;
        }
        for (BlockPos b : around) {
            level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
        }
        for (BlockPos e : engine) {
            level.setBlock(e, Blocks.AIR.defaultBlockState(), 3);
        }
        // an engine beside an edge filler turns it; one on its lifting side does not
        BlockPos side = hub.east(3);
        level.setBlock(side, engine(), 3);
        List<BlockPos> sideBlocks = new ArrayList<>(fan);
        sideBlocks.add(side);
        if (!near(parts(h, sideBlocks).thrusters().get(0).force(), full / 6)) {
            h.fail("a one-tile engine beside the square turns it at a sixth: " + parts(h, sideBlocks).thrusters());
            return;
        }
        level.setBlock(side, Blocks.AIR.defaultBlockState(), 3);
        BlockPos top = hub.east(2).above();
        level.setBlock(top, engine(), 3);
        sideBlocks.set(sideBlocks.size() - 1, top);
        if (parts(h, sideBlocks).thrusters().get(0).force() != 0) {
            h.fail("an engine on its lifting side does not turn it");
            return;
        }
        level.setBlock(top, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(hub, Blocks.AIR.defaultBlockState(), 3);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 40)
    public void its_square_is_whole_reaches_its_hub_and_breaks_as_one(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // on a side face: the square stands upright and the fan pushes the way it faces
        BlockPos hub = h.absolutePos(new BlockPos(6, 4, 6));
        if (!DuctedFanBlock.place(level, hub, Direction.NORTH, Direction.NORTH)) {
            h.fail("it fits facing north");
            return;
        }
        List<BlockPos> square = DuctedFanBlock.square(hub, Direction.NORTH, Direction.NORTH);
        for (BlockPos c : square) {
            BlockState s = level.getBlockState(c);
            if (c.getZ() != hub.getZ() || !s.is(ModBlocks.MOBILE_DUCTED_FAN_PART.get()) || !DuctedFanPartBlock.controllerPos(c, s).equals(hub)) {
                h.fail("facing north, every filler stands in the hub's plane and finds it: " + c);
                return;
            }
        }
        List<BlockPos> all = new ArrayList<>(square);
        all.add(hub);
        Drive.Part part = parts(h, all).thrusters().get(0);
        if (part.kind() != Drive.Kind.ROTOR || part.dz() != -1 || part.dy() != 0) {
            h.fail("on a side face it pushes the way it faces: " + part);
            return;
        }
        // refused where a cell is taken
        BlockPos taken = h.absolutePos(new BlockPos(16, 4, 16));
        level.setBlock(taken.north(2).east(2), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        if (DuctedFanBlock.place(level, taken, Direction.UP, Direction.NORTH) || level.getBlockState(taken).is(ModBlocks.MOBILE_DUCTED_FAN.get())) {
            h.fail("it is not set down where a cell is taken");
            return;
        }
        level.setBlock(taken.north(2).east(2), Blocks.AIR.defaultBlockState(), 3);
        // the wrench on a filler shows the hub; a dye on a filler sets the hub's channel
        BlockPos corner = square.get(0);
        if (!Wrench.view(level, corner).target().equals(hub)) {
            h.fail("the wrench on a filler shows its hub");
            return;
        }
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_DYE));
        int was = Channels.of(level, hub, level.getBlockState(hub));
        level.getBlockState(corner).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(corner), Direction.NORTH, corner, false));
        if (Channels.of(level, hub, level.getBlockState(hub)) == was) {
            h.fail("a dye on a filler sets the hub's channel: " + was);
            return;
        }
        // a filler mined breaks the whole and drops one
        // the test world is kept between runs: items an earlier run dropped here are not this run's
        AABB box = new AABB(hub).inflate(4);
        level.getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(ModBlocks.MOBILE_DUCTED_FAN_ITEM.get())).forEach(ItemEntity::discard);
        level.destroyBlock(square.get(10), false);
        h.succeedWhen(() -> {
            if (level.getBlockState(hub).is(ModBlocks.MOBILE_DUCTED_FAN.get()) || square.stream().anyMatch(c -> level.getBlockState(c).is(ModBlocks.MOBILE_DUCTED_FAN_PART.get()))) {
                throw new GameTestAssertException("a filler mined breaks the whole fan");
            }
            int drops = level.getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(ModBlocks.MOBILE_DUCTED_FAN_ITEM.get())).stream().mapToInt(i -> i.getItem().getCount()).sum();
            if (drops != 1) {
                throw new GameTestAssertException("it drops one: " + drops);
            }
            level.getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(ModBlocks.MOBILE_DUCTED_FAN_ITEM.get())).forEach(ItemEntity::discard); // none left for the next run
        });
    }


    /** B206: every filler of the shape, mirrored about its controller both ways, still finds the controller. */
    private static String mirrorFault(BlockPos hub, java.util.List<BlockPos> cells, java.util.function.IntFunction<BlockState> state,
                                      java.util.function.BiFunction<BlockPos, BlockState, BlockPos> controllerPos) {
        for (net.minecraft.world.level.block.Mirror m : new net.minecraft.world.level.block.Mirror[]{net.minecraft.world.level.block.Mirror.LEFT_RIGHT, net.minecraft.world.level.block.Mirror.FRONT_BACK}) {
            Direction ex = m.mirror(Direction.EAST), ez = m.mirror(Direction.SOUTH);
            for (int i = 0; i < cells.size(); i++) {
                BlockPos d = cells.get(i).subtract(hub);
                BlockPos moved = hub.relative(ex, d.getX()).relative(Direction.UP, d.getY()).relative(ez, d.getZ());
                BlockState s = state.apply(i + 1).mirror(m);
                if (!controllerPos.apply(moved, s).equals(hub)) {
                    return m + " slice " + (i + 1) + " -> " + controllerPos.apply(moved, s);
                }
            }
        }
        return null;
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_mirrored_ducted_fan_still_finds_its_hub(GameTestHelper h) {
        BlockPos hub = h.absolutePos(new BlockPos(12, 4, 12));
        for (Direction[] fr : new Direction[][]{{Direction.UP, Direction.NORTH}, {Direction.UP, Direction.EAST}, {Direction.DOWN, Direction.WEST}, {Direction.NORTH, Direction.NORTH}, {Direction.EAST, Direction.NORTH}}) {
            String fault = mirrorFault(hub, DuctedFanBlock.square(hub, fr[0], fr[1]), i -> ModBlocks.MOBILE_DUCTED_FAN_PART.get().state(fr[0], fr[1], i), DuctedFanPartBlock::controllerPos);
            if (fault != null) {
                h.fail("B206: facing " + fr[0] + " roll " + fr[1] + ", a mirrored filler finds its hub: " + fault);
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_ducted_fan_is_t4_tougher_and_crafted_from_a_lift_rotor(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        float rotor = ModBlocks.MOBILE_LIFT_ROTOR.get().defaultBlockState().getDestroySpeed(level, at);
        float hub = ModBlocks.MOBILE_DUCTED_FAN.get().defaultBlockState().getDestroySpeed(level, at);
        float part = ModBlocks.MOBILE_DUCTED_FAN_PART.get().defaultBlockState().getDestroySpeed(level, at);
        if (Math.abs(hub - rotor * 1.25F) > 1e-4 || hub != part) {
            h.fail("every block a quarter harder than the Lift Rotor: " + rotor + " " + hub + " " + part);
            return;
        }
        PartCards.Card c = PartCards.of(ModBlocks.MOBILE_DUCTED_FAN_ITEM.get()), r3 = PartCards.of(ModBlocks.MOBILE_LIFT_ROTOR_ITEM.get());
        if (c == null || c.tier() != 4 || !near(c.stats().get(0).value(), MobileConfig.partsDuctedFanThrust()) || c.stats().get(1).value() != 5
                || c.stats().get(2).value() != DuctedFanBlock.NEEDS || r3 == null || r3.tier() != 3) {
            h.fail("its card: T4, its thrust, 5 across, a 6-tile engine; the Lift Rotor's still T3: " + c + " " + r3);
            return;
        }
        Recipe<?> r = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_ducted_fan")).orElse(null);
        if (r == null) {
            h.fail("a recipe for it");
            return;
        }
        List<Ingredient> in = r.getIngredients();
        ItemStack out = r.getResultItem(level.registryAccess());
        boolean ring8 = in.size() == 9 && in.get(4).test(new ItemStack(ModBlocks.MOBILE_LIFT_ROTOR_ITEM.get()));
        Item magnatite = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "magnatite_ingot"));
        if (magnatite == null || magnatite == net.minecraft.world.item.Items.AIR) { // an unknown id gives air, not null (MB-30m)
            h.fail("BSP-Core's magnatite_ingot is registered: the recipe needs it");
            return;
        }
        for (int i = 0; ring8 && i < 9; i++) {
            if (i != 4) {
                ring8 = in.get(i).test(new ItemStack(magnatite));
            }
        }
        if (!out.is(ModBlocks.MOBILE_DUCTED_FAN_ITEM.get()) || out.getCount() != 1 || !ring8) {
            h.fail("one, from a Lift Rotor ringed by eight Magnatite ingots: " + out);
            return;
        }
        h.succeed();
    }
}
