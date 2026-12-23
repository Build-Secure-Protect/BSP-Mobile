package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.DuctedMarinePropellerBlock;
import com.mrgregles.bsp_mobile.construct.DuctedMarinePropellerPartBlock;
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
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * MB-30h (D238, D239, D400 to D404): the Ducted Marine Propeller. Set down whole, a hub in a 3×3 ring square to its facing
 * (facing up, square to up), each ring block finding its hub, and refused where a ring cell is taken; on a 2-tile engine
 * behind it pulls at two thirds of its thrust and on 3 at full, burning the plain rate a tile, so its push per fuel is the
 * Large's; an engine beside a ring block turns it, one in front of the ring does not; blocks flush round the ring and in
 * front of the hub leave it turning and the disc check clear; it pushes by its hub's depth; a ring block mined breaks the
 * whole and drops one; the wrench's LOOK from a ring block switches the hub's style; it is a quarter tougher than the
 * Large, its card says T3, its thrust and a 3-tile engine, and it is crafted from a Large ringed by Tetrium.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class DuctedMarinePropellerGameTests {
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
    public void a_ducted_marine_propeller_pulls_on_its_engine_with_no_clear_disc(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos hub = h.absolutePos(new BlockPos(6, 4, 6));
        if (!DuctedMarinePropellerBlock.place(level, hub, Direction.NORTH, Direction.NORTH)) {
            h.fail("it fits on open ground");
            return;
        }
        List<BlockPos> ring = DuctedMarinePropellerBlock.ring(hub, Direction.NORTH, Direction.NORTH);
        List<BlockPos> engine = new ArrayList<>(List.of(hub.south(), hub.south(2)));
        for (BlockPos e : engine) {
            level.setBlock(e, engine(), 3);
        }
        List<BlockPos> blocks = new ArrayList<>(ring);
        blocks.add(hub);
        blocks.addAll(engine);
        double full = 1000 * MobileConfig.partsMarineDuctedThrust(), rate = MobileConfig.fuelEngineRate();
        Parts p = parts(h, blocks);
        Drive.Part part = p.thrusters().get(0);
        if (p.thrusters().size() != 1 || part.kind() != Drive.Kind.MARINE || part.dz() != -1 || !near(part.force(), full * 2 / 3) || !near(Fuel.rate(part, level), 2 * rate)
                || Math.abs(part.x() - (hub.getX() + 0.5)) > 1e-9 || Math.abs(part.y() - (hub.getY() + 0.5)) > 1e-9) {
            h.fail("on a 2-tile engine behind it: one part, the water's kind, pulling north from its hub at two thirds, burning two tiles' rate: " + p.thrusters());
            return;
        }
        engine.add(hub.south(3));
        level.setBlock(hub.south(3), engine(), 3);
        blocks.add(hub.south(3));
        part = parts(h, blocks).thrusters().get(0);
        double largePerFuel = MobileConfig.partsMarineLargeThrust() * 1000 / (2 * rate);
        if (Grown.box(level, hub.south()).size() != 3 || !near(part.force(), full) || !near(Fuel.rate(part, level), 3 * rate)
                || !near(part.force() / Fuel.rate(part, level), largePerFuel)) {
            h.fail("on 3 tiles it pulls with its full thrust, burning three tiles' rate: the Large's push per fuel: " + part + " " + Fuel.rate(part, level));
            return;
        }
        // blocks flush round the ring in its plane, and right in front of the hub: no disc beyond its ring (D239)
        List<BlockPos> around = List.of(hub.west(2), hub.east(2), hub.above(2), hub.below(2), hub.north(), hub.west().above().north());
        for (BlockPos b : around) {
            level.setBlock(b, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        }
        List<BlockPos> with = new ArrayList<>(blocks);
        with.addAll(around);
        Parts flush = parts(h, with);
        if (!near(flush.thrusters().get(0).force(), full) || !disc(h, flush).ok()) {
            h.fail("planks flush round its ring and in front of its hub: it turns and the disc check passes: " + flush.thrusters() + " " + disc(h, flush));
            return;
        }
        for (BlockPos b : around) {
            level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
        }
        // its hub's depth: water two above the hub is a full bite, water two below none
        level.setBlock(hub.above(2), Blocks.WATER.defaultBlockState(), 3);
        float[] wet = Water.sample(level, List.of(part));
        level.setBlock(hub.above(2), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(hub.below(2), Blocks.WATER.defaultBlockState(), 3);
        float[] dry = Water.sample(level, List.of(part));
        level.setBlock(hub.below(2), Blocks.AIR.defaultBlockState(), 3);
        if (Drive.submerged(part.y(), wet[0]) != 1 || Drive.submerged(part.y(), dry[0]) != 0) {
            h.fail("it bites by its hub's depth: under water full, above it nothing: " + wet[0] + " " + dry[0]);
            return;
        }
        for (BlockPos e : engine) {
            level.setBlock(e, Blocks.AIR.defaultBlockState(), 3);
        }
        // an engine beside a ring block (not the hub) turns it; one in front of a ring block does not
        BlockPos side = ring.get(7).east(); // slice 8 is the top east corner
        level.setBlock(side, engine(), 3);
        List<BlockPos> sideBlocks = new ArrayList<>(ring);
        sideBlocks.add(hub);
        sideBlocks.add(side);
        if (!near(parts(h, sideBlocks).thrusters().get(0).force(), full / 3)) {
            h.fail("a one-tile engine beside a ring block turns it at a third: " + parts(h, sideBlocks).thrusters());
            return;
        }
        level.setBlock(side, Blocks.AIR.defaultBlockState(), 3);
        BlockPos front = ring.get(7).north();
        level.setBlock(front, engine(), 3);
        sideBlocks.set(sideBlocks.size() - 1, front);
        if (!near(parts(h, sideBlocks).thrusters().get(0).force(), full / 3)) {
            h.fail("B204: an engine touching a ring block from the front turns it too (D400: any of its nine blocks): " + parts(h, sideBlocks).thrusters());
            return;
        }
        level.setBlock(front, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(hub, Blocks.AIR.defaultBlockState(), 3);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 40)
    public void its_ring_is_whole_switches_its_look_and_breaks_as_one(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // facing up: the ring lies flat round the hub
        BlockPos up = h.absolutePos(new BlockPos(16, 3, 16));
        if (!DuctedMarinePropellerBlock.place(level, up, Direction.UP, Direction.EAST)) {
            h.fail("it fits facing up");
            return;
        }
        for (BlockPos c : DuctedMarinePropellerBlock.ring(up, Direction.UP, Direction.EAST)) {
            BlockState s = level.getBlockState(c);
            if (c.getY() != up.getY() || !s.is(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_PART.get()) || !DuctedMarinePropellerPartBlock.controllerPos(c, s).equals(up)) {
                h.fail("facing up, every ring block lies level with the hub and finds it: " + c);
                return;
            }
        }
        // refused where a ring cell is taken
        BlockPos taken = h.absolutePos(new BlockPos(6, 4, 14));
        level.setBlock(taken.above().east(), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        if (DuctedMarinePropellerBlock.place(level, taken, Direction.NORTH, Direction.NORTH) || level.getBlockState(taken).is(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED.get())) {
            h.fail("it is not set down where a ring cell is taken");
            return;
        }
        level.setBlock(taken.above().east(), Blocks.AIR.defaultBlockState(), 3);
        // the wrench's LOOK from a ring block switches the hub's style
        BlockPos hub = h.absolutePos(new BlockPos(6, 4, 6));
        DuctedMarinePropellerBlock.place(level, hub, Direction.NORTH, Direction.NORTH);
        List<BlockPos> ring = DuctedMarinePropellerBlock.ring(hub, Direction.NORTH, Direction.NORTH);
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos stand = h.absolutePos(new BlockPos(6, 3, 3));
        player.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ENGINEERS_WRENCHES.get(0).get()));
        String before = Wrench.view(level, ring.get(0)).look();
        var why = Wrench.apply(player, ring.get(0), Wrench.Action.LOOK, 0);
        if (!"look.bsp_mobile.cast_bronze".equals(before) || why != null
                || !(level.getBlockEntity(hub) instanceof MarinePropellerBlock.Entity e) || e.style() != MarinePropellerBlock.Style.SCIMITAR) {
            h.fail("Cast Bronze when placed; the wrench's LOOK on a ring block makes the hub Scimitar: " + before + " " + why);
            return;
        }
        // a ring block mined breaks the whole and drops one
        // the test world is kept between runs: items an earlier run dropped here are not this run's
        AABB box = new AABB(hub).inflate(3);
        level.getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_ITEM.get())).forEach(ItemEntity::discard);
        level.destroyBlock(ring.get(4), false);
        h.succeedWhen(() -> {
            if (level.getBlockState(hub).is(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED.get()) || ring.stream().anyMatch(c -> level.getBlockState(c).is(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_PART.get()))) {
                throw new GameTestAssertException("a ring block mined breaks the whole propeller");
            }
            int drops = level.getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_ITEM.get())).stream().mapToInt(i -> i.getItem().getCount()).sum();
            if (drops != 1) {
                throw new GameTestAssertException("it drops one: " + drops);
            }
            level.getEntitiesOfClass(ItemEntity.class, box, i -> i.getItem().is(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_ITEM.get())).forEach(ItemEntity::discard); // none left for the next run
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
    public void a_mirrored_ducted_marine_propeller_still_finds_its_hub(GameTestHelper h) {
        BlockPos hub = h.absolutePos(new BlockPos(12, 4, 12));
        for (Direction[] fr : new Direction[][]{{Direction.NORTH, Direction.NORTH}, {Direction.EAST, Direction.NORTH}, {Direction.UP, Direction.EAST}, {Direction.DOWN, Direction.SOUTH}}) {
            String fault = mirrorFault(hub, DuctedMarinePropellerBlock.ring(hub, fr[0], fr[1]),
                    i -> ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_PART.get().state(fr[0], fr[1], i), DuctedMarinePropellerPartBlock::controllerPos);
            if (fault != null) {
                h.fail("B206: facing " + fr[0] + " roll " + fr[1] + ", a mirrored ring block finds its hub: " + fault);
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_ducted_marine_propeller_is_t3_tougher_and_crafted_from_a_large(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        float large = ModBlocks.MOBILE_MARINE_PROPELLER_LARGE.get().defaultBlockState().getDestroySpeed(level, at);
        float hub = ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED.get().defaultBlockState().getDestroySpeed(level, at);
        float ring = ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_PART.get().defaultBlockState().getDestroySpeed(level, at);
        if (Math.abs(hub - large * 1.25F) > 1e-4 || hub != ring) {
            h.fail("every block a quarter harder than the Large: " + large + " " + hub + " " + ring);
            return;
        }
        PartCards.Card c = PartCards.of(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_ITEM.get()), l = PartCards.of(ModBlocks.MOBILE_MARINE_PROPELLER_LARGE_ITEM.get());
        if (c == null || c.tier() != 3 || !near(c.stats().get(0).value(), MobileConfig.partsMarineDuctedThrust()) || c.stats().get(1).value() != 3
                || c.stats().get(2).value() != DuctedMarinePropellerBlock.NEEDS || l == null || l.tier() != 2) {
            h.fail("its card: T3, its thrust, 3 across, a 3-tile engine; the Large's still T2: " + c + " " + l);
            return;
        }
        Recipe<?> r = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_marine_propeller_ducted")).orElse(null);
        if (r == null) {
            h.fail("a recipe for it");
            return;
        }
        List<Ingredient> in = r.getIngredients();
        ItemStack out = r.getResultItem(level.registryAccess());
        boolean ring8 = in.size() == 9 && in.get(4).test(new ItemStack(ModBlocks.MOBILE_MARINE_PROPELLER_LARGE_ITEM.get()));
        Item tetrium = ForgeRegistries.ITEMS.getValue(new ResourceLocation("bsp_core", "tetrium_ingot"));
        if (tetrium == null || tetrium == net.minecraft.world.item.Items.AIR) { // an unknown id gives air, not null (MB-30m)
            h.fail("BSP-Core's tetrium_ingot is registered: the recipe needs it");
            return;
        }
        for (int i = 0; ring8 && i < 9; i++) {
            if (i != 4) {
                ring8 = in.get(i).test(new ItemStack(tetrium));
            }
        }
        if (!out.is(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_ITEM.get()) || out.getCount() != 1 || !ring8) {
            h.fail("one, from a Large Marine Propeller ringed by eight Tetrium ingots: " + out);
            return;
        }
        h.succeed();
    }
}
