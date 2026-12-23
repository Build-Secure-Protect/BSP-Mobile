package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.AirPropellerBlock;
import com.mrgregles.bsp_mobile.construct.BridgeConsoleBlock;
import com.mrgregles.bsp_mobile.construct.DriveCoupling;
import com.mrgregles.bsp_mobile.construct.DuctedFanBlock;
import com.mrgregles.bsp_mobile.construct.DuctedMarinePropellerBlock;
import com.mrgregles.bsp_mobile.construct.FillerCells;
import com.mrgregles.bsp_mobile.construct.GyroBlock;
import com.mrgregles.bsp_mobile.construct.HeavyPowerCouplingBlock;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.JetSize;
import com.mrgregles.bsp_mobile.construct.LiftRotorBlock;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PressureSphere;
import com.mrgregles.bsp_mobile.construct.Refacing;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.function.Predicate;

/**
 * MB-30l: a multiblock is not set down where a player or mob stands in one of its filler cells, as the game refuses a
 * single block; a dropped item does not stop it (a player stops building as a mob does: the tests' mock player is not in the
 * level, so pigs stand in). Every family that sets fillers asks {@link FillerCells}: the Lift Rotor,
 * the Coaxial, the Ducted Fan, the Ducted Marine Propeller, the Azimuth Pod's mount, the Medium and Large jets, the
 * gyros, the Heavy Power Coupling, the Drive Coupling's Gearbox, the Pressure Sphere and the Bridge Console. The Lift
 * Rotor's item, aimed with a pig in a filler cell, places nothing and keeps the item. An old save's jet is stood on its
 * nozzle even with a pig in one of its new cells (B207): that converts a save once, nobody is placing a block.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class FillerCellsGameTests {
    /** A still pig standing in {@code cell}. */
    private static Pig pig(ServerLevel level, BlockPos cell) {
        Pig pig = EntityType.PIG.create(level);
        pig.setNoAi(true);
        pig.moveTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5, 0, 0);
        level.addFreshEntity(pig);
        return pig;
    }

    /** Fits with the cell empty, not with a pig in it, and again once the pig is gone; the fault, or null. */
    private static String check(ServerLevel level, String name, BlockPos cell, Predicate<ServerLevel> fits) {
        if (!fits.test(level)) {
            return name + " fits on open ground";
        }
        Pig pig = pig(level, cell);
        boolean with = fits.test(level);
        pig.discard();
        if (with) {
            return name + " is refused with a pig in a filler cell " + cell;
        }
        if (!fits.test(level)) {
            return name + " fits again once the pig has gone";
        }
        return null;
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void every_family_is_refused_where_a_mob_stands_in_a_filler_cell(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(10, 3, 10));
        String[] faults = {
                check(level, "the Lift Rotor", LiftRotorBlock.base(at, Direction.UP, Direction.NORTH).get(3),
                        l -> ModBlocks.MOBILE_LIFT_ROTOR.get().fits(l, at, Direction.UP, Direction.NORTH)),
                check(level, "the Coaxial", LiftRotorBlock.base(at, Direction.UP, Direction.NORTH).get(1),
                        l -> ModBlocks.MOBILE_LIFT_ROTOR_COAXIAL.get().fits(l, at, Direction.UP, Direction.NORTH)),
                check(level, "the Ducted Fan", DuctedFanBlock.square(at, Direction.UP, Direction.NORTH).get(23),
                        l -> ModBlocks.MOBILE_DUCTED_FAN.get().fits(l, at, Direction.UP, Direction.NORTH)),
                check(level, "the Ducted Marine Propeller", DuctedMarinePropellerBlock.ring(at, Direction.NORTH, Direction.NORTH).get(1),
                        l -> ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED.get().fits(l, at,
                                AirPropellerBlock.facing(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED.get().defaultBlockState(), Direction.NORTH, Direction.NORTH))),
                check(level, "the Azimuth Pod's mount", at.above(),
                        l -> ModBlocks.MOBILE_AZIMUTH_POD.get().fits(l, at, ModBlocks.MOBILE_AZIMUTH_POD.get().defaultBlockState())),
                check(level, "the Medium jet", JetSize.MEDIUM.cell(at, JetSize.MEDIUM.blocks() - 1, Direction.NORTH, Direction.NORTH),
                        l -> ModBlocks.jet(JetSize.MEDIUM).fits(l, at, Direction.NORTH, Direction.NORTH)),
                check(level, "the Large jet", JetSize.LARGE.cell(at, JetSize.LARGE.blocks() - 1, Direction.NORTH, Direction.NORTH),
                        l -> ModBlocks.jet(JetSize.LARGE).fits(l, at, Direction.NORTH, Direction.NORTH)),
                check(level, "the Medium Gyro", GyroBlock.cells(at, Direction.NORTH, ModBlocks.MOBILE_GYRO_MEDIUM.get().size()).get(7),
                        l -> ModBlocks.MOBILE_GYRO_MEDIUM.get().fits(l, at, Direction.NORTH)),
                check(level, "the Large Gyro", GyroBlock.cells(at, Direction.NORTH, ModBlocks.MOBILE_GYRO_LARGE.get().size()).get(13),
                        l -> ModBlocks.MOBILE_GYRO_LARGE.get().fits(l, at, Direction.NORTH)),
                check(level, "the Heavy Power Coupling", HeavyPowerCouplingBlock.cells(at, Direction.NORTH).get(1),
                        l -> HeavyPowerCouplingBlock.fits(l, at, Direction.NORTH)),
                check(level, "the Drive Coupling's Gearbox", DriveCoupling.cells(at, Direction.NORTH).get(1),
                        l -> DriveCoupling.fits(l, at, Direction.NORTH)),
                check(level, "the Pressure Sphere", PressureSphere.cells(at).get(PressureSphere.CELLS - 1),
                        l -> PressureSphere.fits(l, at)),
                check(level, "the Bridge Console", BridgeConsoleBlock.cells(at, Direction.NORTH).get(2),
                        l -> ModBlocks.MOBILE_BRIDGE_CONSOLE_T3.get().fits(l, at, Direction.NORTH)),
        };
        for (String f : faults) {
            if (f != null) {
                h.fail(f);
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_player_blocks_as_a_mob_does_and_a_dropped_item_does_not(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // the test's mock player is not in the level, so the pigs stand in for people: a player stops building as any mob does
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        if (!player.blocksBuilding) {
            h.fail("a player stops a block being placed, as a mob does");
            return;
        }
        BlockPos cell = h.absolutePos(new BlockPos(6, 3, 6));
        Pig pig = pig(level, cell);
        boolean blocked = !FillerCells.free(level, cell) && !FillerCells.unobstructed(level, cell);
        pig.discard();
        if (!blocked) {
            h.fail("a mob standing in the cell stops a filler");
            return;
        }
        BlockPos other = h.absolutePos(new BlockPos(14, 3, 6));
        ItemEntity item = new ItemEntity(level, other.getX() + 0.5, other.getY(), other.getZ() + 0.5, new ItemStack(Items.STICK));
        level.addFreshEntity(item);
        boolean free = FillerCells.free(level, other);
        item.discard();
        if (!free) {
            h.fail("a dropped item does not stop a filler");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void an_old_jet_stands_up_with_a_mob_in_its_new_cells(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = h.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(core, ModBlocks.MOBILE_CORE.get().defaultBlockState(), 3);
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(core);
        net.minecraft.nbt.CompoundTag tag = be.saveWithoutMetadata();
        tag.remove("Faced"); // as a core saved before the pass loads
        be.load(tag);
        BlockPos jet = h.absolutePos(new BlockPos(12, 6, 12));
        JetBlock.place(level, jet, Direction.NORTH, JetSize.MEDIUM); // lying, as an old save has it
        BlockPos newCell = null;
        for (int i = 1; i < JetSize.MEDIUM.blocks() && newCell == null; i++) {
            BlockPos c = JetSize.MEDIUM.cell(jet, i, Direction.DOWN, Direction.NORTH);
            if (level.getBlockState(c).isAir()) {
                newCell = c;
            }
        }
        if (newCell == null) {
            h.fail("standing up, the Medium takes a cell it did not have");
            return;
        }
        Pig pig = pig(level, newCell);
        Refacing.Result r = Refacing.apply(level, be, java.util.List.of(core, jet));
        pig.discard();
        net.minecraft.world.level.block.state.BlockState s = level.getBlockState(jet);
        if (r.jets() != 1 || r.unfitted() != 0 || !(s.getBlock() instanceof JetBlock) || s.getValue(JetBlock.FACING) != Direction.DOWN || !be.faced()) {
            h.fail("B207: a pig in one of its new cells does not leave an old jet lying for good: " + r + " " + s);
            return;
        }
        level.setBlock(jet, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(core, Blocks.AIR.defaultBlockState(), 3);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_lift_rotor_is_not_placed_over_a_mob(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var player = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        BlockPos stand = h.absolutePos(new BlockPos(2, 1, 2));
        player.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        player.setYRot(180); // looking north: the rotor's roll
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MOBILE_LIFT_ROTOR_ITEM.get(), 2));
        BlockPos floor = h.absolutePos(new BlockPos(10, 1, 10)), ctrl = floor.above();
        level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
        Pig pig = pig(level, LiftRotorBlock.base(ctrl, Direction.UP, Direction.NORTH).get(3));
        player.getItemInHand(InteractionHand.MAIN_HAND).useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false)));
        boolean placed = level.getBlockState(ctrl).is(ModBlocks.MOBILE_LIFT_ROTOR.get());
        pig.discard();
        if (placed || player.getItemInHand(InteractionHand.MAIN_HAND).getCount() != 2) {
            h.fail("with a pig in a filler cell the rotor is not placed and the item is kept");
            return;
        }
        player.getItemInHand(InteractionHand.MAIN_HAND).useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false)));
        if (!level.getBlockState(ctrl).is(ModBlocks.MOBILE_LIFT_ROTOR.get()) || !LiftRotorBlock.whole(level, ctrl, level.getBlockState(ctrl))) {
            h.fail("with the pig gone it is placed whole: " + level.getBlockState(ctrl));
            return;
        }
        level.setBlock(ctrl, Blocks.AIR.defaultBlockState(), 3);
        h.succeed();
    }
}
