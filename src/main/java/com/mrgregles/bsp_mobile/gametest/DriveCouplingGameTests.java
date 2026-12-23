package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.DriveCoupling;
import com.mrgregles.bsp_mobile.construct.EnergyBus;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Wrench;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-60f: the Drive Couplings (D326, D349 to D355), as the dev runs have them: without Create (D350). D326's figures:
 * 1 FE a tick for every 2 RPM from 32 RPM (16 at 32, 128 at 256, nothing at 31), 4 SU a RPM; slow means turning under
 * 32. Without Create the blocks register, place and take the wrench's IN and OUT as their look, are no bus machines,
 * their card says they need Create, and their recipes are not there. The Gearbox is a 2 × 2 × 2 block: it does not fit
 * where a block is in the way, stands as eight blocks whose fillers find their controller, carries ports on its front
 * four only, flips its mode on all eight from any of them, and breaks as one with one item back.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class DriveCouplingGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void the_figures_and_without_create_the_card_and_no_recipes(GameTestHelper h) {
        if (DriveCoupling.feIn(256) != 128 || DriveCoupling.feIn(32) != 16 || DriveCoupling.feIn(31) != 0 || DriveCoupling.feIn(-64) != 32
                || DriveCoupling.stressIn(256) != 4096 || !DriveCoupling.slow(16) || DriveCoupling.slow(0) || DriveCoupling.slow(40)) {
            h.fail("1 FE a tick for every 2 RPM from 32, 16 SU a RPM (B325), slow under 32: " + DriveCoupling.feIn(256) + " " + DriveCoupling.stressIn(256));
            return;
        }
        // B325: IN costs more SU for each FE than OUT gives for each FE it draws, so OUT turning IN loses, at any speed
        double outPerFe = (double) com.mrgregles.bsp_mobile.MobileConfig.driveOutCapacity() / com.mrgregles.bsp_mobile.MobileConfig.driveOutDraw();
        for (int rpm = 32; rpm <= 256; rpm += 8) {
            if (DriveCoupling.stressIn(rpm) / DriveCoupling.feIn(rpm) <= outPerFe) {
                h.fail("B325: at " + rpm + " RPM IN costs " + DriveCoupling.stressIn(rpm) / DriveCoupling.feIn(rpm) + " SU an FE, OUT gives " + outPerFe);
                return;
            }
        }
        // the plain runs have no Create; the opt-in run with Create (MB-60k) has it: each checks its own side
        if (ModBlocks.CREATE != (ModBlocks.MOBILE_DRIVE_COUPLING_ENTITY != null)) {
            h.fail("a kinetic block-entity type with Create, none without: " + ModBlocks.CREATE);
            return;
        }
        PartCards.Card card = PartCards.of(ModBlocks.MOBILE_DRIVE_COUPLING_ITEM.get());
        if (card == null || !card.rule().equals(ModBlocks.CREATE ? "card.rule.drive" : "card.rule.needs_create") || card.stats().get(0).value() != 128
                || PartCards.of(ModBlocks.MOBILE_GEARBOX_COUPLING_ITEM.get()).stats().get(0).value() != 512) {
            h.fail("without Create the card says it needs Create; 128 FE a tick at 256 RPM, a Gearbox 512");
            return;
        }
        var recipes = h.getLevel().getRecipeManager();
        if (recipes.byKey(new ResourceLocation(BSPMobile.MODID, "mobile_drive_coupling")).isPresent() != ModBlocks.CREATE
                || recipes.byKey(new ResourceLocation(BSPMobile.MODID, "mobile_gearbox_coupling")).isPresent() != ModBlocks.CREATE) {
            h.fail("their recipes need Create: there with it, not without");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void without_create_a_drive_coupling_places_and_takes_the_wrenchs_mode(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlock(at, ModBlocks.MOBILE_DRIVE_COUPLING.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
        if (level.getBlockState(at).getValue(DriveCoupling.MODE) != DriveCoupling.Mode.IN || (level.getBlockState(at).getBlock() instanceof EnergyBus.Machine) != ModBlocks.CREATE) {
            h.fail("it places, IN, and is a bus machine only with Create");
            return;
        }
        Wrench.View v = Wrench.view(level, at);
        if (v == null || !"look.bsp_mobile.mode_in".equals(v.look())) {
            h.fail("the wrench sees IN as its look: " + (v == null ? null : v.look()));
            return;
        }
        if (DriveCoupling.flip(level, at) != DriveCoupling.Mode.OUT || level.getBlockState(at).getValue(DriveCoupling.MODE) != DriveCoupling.Mode.OUT
                || !"look.bsp_mobile.mode_out".equals(Wrench.view(level, at).look())) {
            h.fail("the wrench's look turns it OUT");
            return;
        }
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 200)
    public void the_gearbox_stands_as_eight_flips_as_one_and_breaks_as_one(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        List<BlockPos> cells = DriveCoupling.cells(at, Direction.NORTH);
        level.setBlock(cells.get(7), Blocks.STONE.defaultBlockState(), 3);
        if (DriveCoupling.fits(level, at, Direction.NORTH)) {
            h.fail("a block where its back top right would go: it does not fit");
            return;
        }
        level.setBlock(cells.get(7), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, ModBlocks.MOBILE_GEARBOX_COUPLING.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 3);
        DriveCoupling.placeFillers(level, at, Direction.NORTH, ModBlocks.MOBILE_GEARBOX_COUPLING_PART.get(), DriveCoupling.Mode.IN);
        if (!DriveCoupling.whole(level, at, Direction.NORTH, ModBlocks.MOBILE_GEARBOX_COUPLING_PART.get())) {
            h.fail("eight blocks stand");
            return;
        }
        for (int i = 1; i < 8; i++) {
            var s = level.getBlockState(cells.get(i));
            if (s.getValue(DriveCoupling.SLICE) != i || !DriveCoupling.controllerPos(cells.get(i), Direction.NORTH, i).equals(at)
                    || !DriveCoupling.root(level, cells.get(i)).equals(at) || DriveCoupling.front(i) != (i < 4)) {
                h.fail("filler " + i + " finds its controller; ports on the front four only");
                return;
            }
        }
        // the back's top right sits behind the front's: right of the controller, above, one back
        if (!cells.get(7).equals(at.relative(Direction.WEST).above().relative(Direction.SOUTH))) {
            h.fail("seen from the front (facing north), right is west and behind is south");
            return;
        }
        DriveCoupling.flip(level, cells.get(6));
        if (cells.stream().anyMatch(p -> level.getBlockState(p).getValue(DriveCoupling.MODE) != DriveCoupling.Mode.OUT)) {
            h.fail("the wrench on any block flips all eight");
            return;
        }
        level.destroyBlock(cells.get(5), true);
        AABB area = new AABB(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(10, 8, 10)));
        Waits.afterTicking(h, 5, () -> {
            int items = level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(ModBlocks.MOBILE_GEARBOX_COUPLING_ITEM.get()))
                    .stream().mapToInt(e -> e.getItem().getCount()).sum();
            boolean gone = cells.stream().allMatch(p -> level.getBlockState(p).isAir());
            level.getEntitiesOfClass(ItemEntity.class, area).forEach(e -> e.discard());
            if (!gone || items != 1) {
                h.fail("a broken filler breaks the whole Gearbox, one item back: " + gone + " " + items);
                return;
            }
            h.succeed();
        });
    }
}
