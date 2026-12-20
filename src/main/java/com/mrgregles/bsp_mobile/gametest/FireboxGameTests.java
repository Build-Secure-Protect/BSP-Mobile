package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.EnergyBus;
import com.mrgregles.bsp_mobile.construct.FireboxBlock;
import com.mrgregles.bsp_mobile.construct.FireboxBlockEntity;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * MB-60c: the Firebox (D323, D330, D331). Aboard a construct a lone Firebox burns a piece of fuel for its furnace time,
 * giving the bus 40 FE a tick, and a Boiler (2 x 2 x N) gives a quarter more a tile while counting its piece down a
 * tile's worth a tick; a lava bucket leaves its bucket; a full bus holds the fire with nothing burnt; off a construct
 * it does not light. Four tiles on a square base join into one box with one controller, whose slot takes the others'
 * fuel (what it cannot stack drops); a one-tile column stays loose. Hoppers reach the controller's slot from any side but
 * the doors, put in only fuel and take out none; a broken tile drops its fuel; the recipe is there.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class FireboxGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_output_is_forty_a_tile_and_a_boiler_a_quarter_more(GameTestHelper h) {
        if (FireboxBlockEntity.output(1) != 40 || FireboxBlockEntity.output(4) != 200 || FireboxBlockEntity.output(8) != 400 || FireboxBlockEntity.output(12) != 600) {
            h.fail("40 FE a tick alone; a Boiler 50 a tile: " + FireboxBlockEntity.output(1) + " " + FireboxBlockEntity.output(4) + " " + FireboxBlockEntity.output(12));
            return;
        }
        if (!FireboxBlockEntity.fuel(new ItemStack(Items.COAL)) || !FireboxBlockEntity.fuel(new ItemStack(Items.OAK_PLANKS))
                || FireboxBlockEntity.fuel(new ItemStack(Items.DIRT)) || FireboxBlockEntity.fuel(new ItemStack(Items.BUCKET))) {
            h.fail("furnace fuel is fuel; dirt and an empty bucket are not");
            return;
        }
        if (h.getLevel().getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_firebox")).isEmpty()) {
            h.fail("the Firebox has a recipe");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 400)
    public void off_a_construct_it_does_not_light(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlock(at, ModBlocks.MOBILE_FIREBOX.get().defaultBlockState(), 3);
        FireboxBlockEntity fb = (FireboxBlockEntity) level.getBlockEntity(at);
        fb.slot().setStackInSlot(0, new ItemStack(Items.COAL, 4));
        Waits.afterTicking(h, 40, () -> {
            FireboxBlockEntity be = (FireboxBlockEntity) level.getBlockEntity(at);
            if (be.status() != FireboxBlockEntity.Status.NO_BUS || be.burnLeft() != 0 || be.slot().getStackInSlot(0).getCount() != 4
                    || level.getBlockState(at).getValue(FireboxBlock.HEAT) != 0) {
                h.fail("no bus: no fire, the coal kept, cold: " + be.status() + " " + be.burnLeft() + " " + be.slot().getStackInSlot(0));
                return;
            }
            h.succeed();
        });
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void four_on_a_square_base_join_into_one_boiler_and_share_its_slot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // a 2 x 2 x 2 box facing north; a one-tile column of two beside it
        List<BlockPos> box = new ArrayList<>();
        for (int y = 2; y <= 3; y++) {
            for (int x = 3; x <= 4; x++) {
                for (int z = 3; z <= 4; z++) {
                    BlockPos p = h.absolutePos(new BlockPos(x, y, z));
                    level.setBlock(p, ModBlocks.MOBILE_FIREBOX.get().defaultBlockState(), 3);
                    box.add(p);
                }
            }
        }
        BlockPos colLow = h.absolutePos(new BlockPos(8, 2, 3)), colHigh = colLow.above();
        level.setBlock(colLow, ModBlocks.MOBILE_FIREBOX.get().defaultBlockState(), 3);
        level.setBlock(colHigh, ModBlocks.MOBILE_FIREBOX.get().defaultBlockState(), 3);
        List<BlockPos> controllers = box.stream().filter(p -> FireboxBlock.controller(level.getBlockState(p))).toList();
        if (controllers.size() != 1 || box.stream().anyMatch(p -> !level.getBlockState(p).getValue(Grown.FORMED)) || Grown.box(level, box.get(0)).size() != 8) {
            h.fail("eight tiles on a 2 x 2 base: one box, one controller: " + controllers.size());
            return;
        }
        if (level.getBlockState(colLow).getValue(Grown.FORMED) || level.getBlockState(colHigh).getValue(Grown.FORMED)
                || !FireboxBlock.controller(level.getBlockState(colLow)) || !FireboxBlock.controller(level.getBlockState(colHigh))) {
            h.fail("a one-tile column stays two lone Fireboxes");
            return;
        }
        BlockPos ctrl = controllers.get(0);
        List<BlockPos> others = box.stream().filter(p -> !p.equals(ctrl)).toList();
        FireboxBlockEntity c = (FireboxBlockEntity) level.getBlockEntity(ctrl);
        c.slot().setStackInSlot(0, new ItemStack(Items.COAL, 10));
        ((FireboxBlockEntity) level.getBlockEntity(others.get(0))).slot().setStackInSlot(0, new ItemStack(Items.COAL, 20));
        ((FireboxBlockEntity) level.getBlockEntity(others.get(1))).slot().setStackInSlot(0, new ItemStack(Items.CHARCOAL, 3));
        Grown.reform(level, ModBlocks.MOBILE_FIREBOX.get(), List.of(ctrl)); // as a tile joining does
        AABB area = new AABB(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(12, 8, 12)));
        int charcoal = level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(Items.CHARCOAL)).stream().mapToInt(e -> e.getItem().getCount()).sum();
        if (c.slot().getStackInSlot(0).getCount() != 30 || !c.slot().getStackInSlot(0).is(Items.COAL) || charcoal != 3
                || others.stream().anyMatch(p -> !((FireboxBlockEntity) level.getBlockEntity(p)).slot().getStackInSlot(0).isEmpty())) {
            h.fail("joined: the coal in the controller's slot (30), the charcoal it cannot stack dropped (3): " + c.slot().getStackInSlot(0) + " " + charcoal);
            return;
        }
        // a hopper's view from the side of a tile that is not the controller: fuel in, nothing out, not through the doors
        BlockPos side = others.stream().filter(p -> !level.getBlockState(p).getValue(Grown.ALONG).equals(Grown.Place.FIRST)).findFirst().orElseThrow();
        IItemHandler east = level.getBlockEntity(side).getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.EAST).orElse(null);
        boolean doors = level.getBlockEntity(ctrl).getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).isPresent();
        if (east == null || doors) {
            h.fail("hoppers reach the slot from the sides, not through the doors");
            return;
        }
        ItemStack dirt = east.insertItem(0, new ItemStack(Items.DIRT), false), coal = east.insertItem(0, new ItemStack(Items.COAL, 5), false);
        if (!dirt.is(Items.DIRT) || !coal.isEmpty() || c.slot().getStackInSlot(0).getCount() != 35 || !east.extractItem(0, 1, false).isEmpty()) {
            h.fail("a hopper puts in coal (to the controller's slot), not dirt, and takes none out: " + c.slot().getStackInSlot(0));
            return;
        }
        // breaking the controller drops its fuel
        level.destroyBlock(ctrl, true);
        int dropped = level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(Items.COAL)).stream().mapToInt(e -> e.getItem().getCount()).sum();
        if (dropped != 35) {
            h.fail("the broken controller drops its 35 coal: " + dropped);
            return;
        }
        for (BlockPos p : box) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(colLow, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(colHigh, Blocks.AIR.defaultBlockState(), 3);
        level.getEntitiesOfClass(ItemEntity.class, area).forEach(e -> e.discard());
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_shift_click_onto_its_fuel_marks_it_to_be_saved(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(at, ModBlocks.MOBILE_FIREBOX.get().defaultBlockState(), 3);
        FireboxBlockEntity be = (FireboxBlockEntity) level.getBlockEntity(at);
        be.slot().setStackInSlot(0, new ItemStack(Items.COAL, 10));
        var player = h.makeMockPlayer();
        player.getInventory().setItem(9, new ItemStack(Items.COAL, 30));
        var menu = be.createMenu(0, player.getInventory(), player);
        var chunk = level.getChunkAt(at);
        chunk.setUnsaved(false);
        menu.quickMoveStack(player, 1); // the first slot of the main inventory, inventory slot 9
        if (be.slot().getStackInSlot(0).getCount() != 40 || !chunk.isUnsaved()) {
            h.fail("B323: 30 coal shift-clicked onto 10: 40, and the block marked to be saved: " + be.slot().getStackInSlot(0) + " " + chunk.isUnsaved());
            return;
        }
        chunk.setUnsaved(false);
        for (int i = 0; i < 36; i++) { // an inventory full but for 14 more coal
            player.getInventory().setItem(i, i == 9 ? new ItemStack(Items.COAL, 50) : new ItemStack(Items.DIRT, 64));
        }
        menu.quickMoveStack(player, 0); // back out: 14 go, 26 stay in the slot
        if (be.slot().getStackInSlot(0).getCount() != 26 || !chunk.isUnsaved()) {
            h.fail("B323: the fuel shift-clicked out, the block marked to be saved: " + be.slot().getStackInSlot(0) + " " + chunk.isUnsaved());
            return;
        }
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void aboard_it_feeds_the_bus_a_boiler_more_and_a_full_bus_holds_the_fire(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        for (int x = 3; x <= 14; x++) {
            for (int z = 8; z <= 12; z++) {
                h.setBlock(new BlockPos(x, 2, z), Blocks.OAK_PLANKS);
            }
        }
        // a lone Firebox at x 13 with a lava bucket; a 2 x 2 x 1 Boiler at x 4..5, z 9..10 with coal
        h.setBlock(new BlockPos(13, 3, 10), ModBlocks.MOBILE_FIREBOX.get());
        for (int x = 4; x <= 5; x++) {
            for (int z = 9; z <= 10; z++) {
                h.setBlock(new BlockPos(x, 3, z), ModBlocks.MOBILE_FIREBOX.get());
            }
        }
        ((FireboxBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(13, 3, 10)))).slot().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET));
        BlockPos boilerCtrl = FireboxBlock.controllerOf(level, h.absolutePos(new BlockPos(4, 3, 9)));
        ((FireboxBlockEntity) level.getBlockEntity(boilerCtrl)).slot().setStackInSlot(0, new ItemStack(Items.COAL, 8));
        BlockPos corePos = h.absolutePos(core);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Runnable gone = () -> {
                ValkyrienSkiesBridge.remove(h.getLevel(), id, true);
                Fuel.forget(id);
            };
            // a ship's block entities do not tick on the headless test server: the test ticks the Fireboxes itself
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
                ConstructCache.Entry e = ConstructCache.of(level, be);
                String fail = aboard(level, id, be, e);
                EnergyBus.set(be, 0);
                gone.run();
                if (!fail.isEmpty()) {
                    h.fail(fail);
                    return;
                }
                h.succeed();
            }, () -> {
                gone.run();
                h.fail("the construct never loaded");
            });
        });
    }

    private static String aboard(ServerLevel level, long id, MobileCoreBlockEntity be, ConstructCache.Entry e) {
        if (EnergyBus.machines(level, e) != 5 || !EnergyBus.shown(level, e, be)) {
            return "five Firebox tiles aboard are five machines, and the bus is shown: " + EnergyBus.machines(level, e);
        }
        EnergyBus.set(be, 0);
        tick(level, e, 1);
        List<FireboxBlockEntity> fbs = fireboxes(level, e);
        FireboxBlockEntity lone = fbs.stream().filter(f -> f.tiles() == 1).findFirst().orElse(null);
        FireboxBlockEntity boiler = fbs.stream().filter(f -> f.tiles() == 4).findFirst().orElse(null);
        if (fbs.size() != 2 || lone == null || boiler == null || lone.status() != FireboxBlockEntity.Status.BURNING || boiler.status() != FireboxBlockEntity.Status.BURNING) {
            return "aboard, a lone Firebox and a Boiler of 4 light: " + fbs.stream().map(f -> f.tiles() + ":" + f.status()).toList();
        }
        if (!lone.slot().getStackInSlot(0).is(Items.BUCKET) || boiler.slot().getStackInSlot(0).getCount() != 7) {
            return "the lava bucket left its bucket; the Boiler took one coal: " + lone.slot().getStackInSlot(0) + " " + boiler.slot().getStackInSlot(0);
        }
        int l0 = lone.burnLeft(), b0 = boiler.burnLeft();
        long c0 = EnergyBus.charge(be);
        tick(level, e, 20);
        int l1 = lone.burnLeft(), b1 = boiler.burnLeft();
        long c1 = EnergyBus.charge(be);
        if (l0 - l1 != 20 || b0 - b1 != 80 || c1 - c0 != 20 * (40 + 200)) {
            return "a second: the lone one counts down 20 and the Boiler 80, the bus takes 240 FE a tick: " + (l0 - l1) + " " + (b0 - b1) + " " + (c1 - c0);
        }
        // the bus full: both hold, nothing burnt, low heat
        EnergyBus.set(be, EnergyBus.capacity(be));
        tick(level, e, 1);
        int l2 = lone.burnLeft(), b2 = boiler.burnLeft();
        tick(level, e, 10);
        if (lone.status() != FireboxBlockEntity.Status.HOLDING || boiler.status() != FireboxBlockEntity.Status.HOLDING || lone.burnLeft() != l2
                || boiler.burnLeft() != b2 || EnergyBus.charge(be) != EnergyBus.capacity(be) || lone.getBlockState().getValue(FireboxBlock.HEAT) != 1) {
            return "a full bus holds the fire: " + lone.status() + " " + boiler.status() + " " + (lone.burnLeft() - l2) + " " + (boiler.burnLeft() - b2);
        }
        // room again: they burn on, hot after the first 5 seconds
        EnergyBus.set(be, 0);
        tick(level, e, FireboxBlockEntity.WARMING + 1);
        if (lone.status() != FireboxBlockEntity.Status.BURNING || lone.getBlockState().getValue(FireboxBlock.HEAT) != 2 || boiler.getBlockState().getValue(FireboxBlock.HEAT) != 2) {
            return "room in the bus: burning again, hot after 5 seconds: " + lone.status() + " " + lone.getBlockState().getValue(FireboxBlock.HEAT);
        }
        return "";
    }

    /** Ticks every Firebox tile aboard {@code n} times, as the server would. */
    private static void tick(ServerLevel level, ConstructCache.Entry e, int n) {
        for (int i = 0; i < n; i++) {
            for (long b : e.blocks()) {
                BlockPos p = BlockPos.of(b);
                if (level.getBlockEntity(p) instanceof FireboxBlockEntity f) {
                    FireboxBlockEntity.serverTick(level, p, level.getBlockState(p), f);
                }
            }
        }
    }

    /** The construct's Firebox controllers. */
    private static List<FireboxBlockEntity> fireboxes(ServerLevel level, ConstructCache.Entry e) {
        List<FireboxBlockEntity> out = new ArrayList<>();
        for (long b : e.blocks()) {
            BlockPos p = BlockPos.of(b);
            if (FireboxBlock.controller(level.getBlockState(p)) && level.getBlockEntity(p) instanceof FireboxBlockEntity f) {
                out.add(f);
            }
        }
        return out;
    }
}
