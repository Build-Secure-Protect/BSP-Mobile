package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.HelmTable;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.ShipsRudderBlock;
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
 * MB-40e: the Ship's Rudder (D271 to D277). In the maths: each tile pushes sideways by how deep it lies in the water and
 * the speed through it squared, turning the construct the way A or D ask, the other way astern; the water does not thin
 * with height; nothing out of the water or standing still; it fades as the construct turns. In the world: tiles stack
 * up to three with one facing; each tile is a part, the box one row, with its card, recipe and swing.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class ShipsRudderGameTests {
    private static final double K = 1000;

    private static Drive.Part tile(double z) {
        return new Drive.Part(Drive.Kind.SHIPS_RUDDER, 0, 0, z, 0, 0, 0, K, -1, false, false, 1, 0L);
    }

    private static Drive.Command command(Drive.Part p, double swing, double rho, float[] water) {
        return new Drive.Command(List.of(p), 10, 0, swing, 0, false, 0, -1, 10, rho, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, Drive.Tuning.DEFAULT,
                Drive.NO_CHANNELS, 0, Double.NaN, water, false).withSurfaces(new Drive.Deflection(swing, 0, 0, 25));
    }

    /** The tile's own share of the yaw torque: swung, less the same keys with it at the centre. */
    private static double yaw(Drive.Part p, Drive.Body b, double swing, double rho, float[] water) {
        return Drive.forces(b, command(p, swing, rho, water)).ty() - Drive.forces(b, command(p, swing, rho, water).withSurfaces(new Drive.Deflection(0, 0, 0, 25))).ty();
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) <= 1e-6 * Math.max(1, Math.abs(b));
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_ships_rudder_turns_the_construct_by_the_water_it_meets(GameTestHelper h) {
        Drive.Body still = Drive.Body.still(1000, 1000).atHeight(0), ahead = still.moving(0, 0, -5);
        Drive.Part stern = tile(5);
        float[] under = {5F}, half = {0F}, dry = {Float.NaN};
        double full = K * 5 * 5 * 5; // 25 kN at 5 blocks a second, five blocks aft
        if (!near(yaw(stern, ahead, 1, 1, under), full) || !near(yaw(stern, ahead, -1, 1, under), -full)) {
            h.fail("wholly under at 5 blocks a second: A turns the helm's way by 25 kN on a 5-block arm, D the other: " + yaw(stern, ahead, 1, 1, under));
            return;
        }
        if (!near(yaw(stern, ahead, 1, 1, half), full / 2) || yaw(stern, ahead, 1, 1, dry) != 0 || yaw(stern, ahead, 1, 1, Drive.NO_WATER) != 0) {
            h.fail("half under, half the push; out of the water nothing");
            return;
        }
        if (!near(yaw(stern, ahead, 1, 0.3, under), full)) {
            h.fail("the water does not thin with the air: " + yaw(stern, ahead, 1, 0.3, under));
            return;
        }
        if (yaw(stern, still, 1, 1, under) != 0 || !near(yaw(stern, still.moving(0, 0, 5), 1, 1, under), -full)) {
            h.fail("nothing standing still; astern it turns the other way");
            return;
        }
        double limit = Math.toRadians(25) * 5 / 5;
        if (!near(yaw(stern, ahead.spinning(0, limit / 2, 0), 1, 1, under), full / 2) || yaw(stern, ahead.spinning(0, limit * 1.2, 0), 1, 1, under) != 0) {
            h.fail("it fades as the construct turns its way and stops at its limit");
            return;
        }
        if (!near(Drive.forces(ahead, command(stern, -0.4, 1, under)).throttles()[0], -0.4)) {
            h.fail("a ship's rudder's throttle is its swing");
            return;
        }
        h.succeed();
    }

    private static BlockState rudder(Direction facing) {
        return ModBlocks.MOBILE_SHIPS_RUDDER.get().defaultBlockState().setValue(Grown.FACING, facing);
    }

    private static int box(GameTestHelper h, int x, int y, int z) {
        return Grown.box(h.getLevel(), h.absolutePos(new BlockPos(x, y, z))).size();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void ships_rudder_tiles_stack_into_one_with_its_parts_row_card_and_recipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int y = 2; y <= 5; y++) {
            h.setBlock(new BlockPos(10, y, 10), rudder(Direction.NORTH));
        }
        int low = box(h, 10, 2, 10), high = box(h, 10, 5, 10);
        if (low != ShipsRudderBlock.TALL || high != 1 || h.getBlockState(new BlockPos(10, 2, 10)).getValue(Grown.UP) != Grown.Place.FIRST
                || h.getBlockState(new BlockPos(10, 4, 10)).getValue(Grown.UP) != Grown.Place.LAST) {
            h.fail("three stack into one rudder, from the bottom up; a fourth starts another: " + low + " " + high);
            return;
        }
        h.setBlock(new BlockPos(14, 2, 14), rudder(Direction.NORTH));
        h.setBlock(new BlockPos(14, 3, 14), rudder(Direction.SOUTH));
        if (box(h, 14, 2, 14) != 1 || box(h, 14, 3, 14) != 1) {
            h.fail("tiles facing different ways never stack");
            return;
        }
        for (int x = 2; x <= 4; x++) {
            h.setBlock(new BlockPos(x, 1, 2), Blocks.OAK_PLANKS);
        }
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(3, 2, 2), rudder(Direction.NORTH));
        h.setBlock(new BlockPos(3, 3, 2), rudder(Direction.NORTH));
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        List<Drive.Part> found = parts.thrusters().stream().filter(p -> p.kind() == Drive.Kind.SHIPS_RUDDER).toList();
        BlockPos foot = h.absolutePos(new BlockPos(3, 2, 2));
        if (found.size() != 2 || found.stream().anyMatch(p -> p.force() != MobileConfig.partsShipsRudderForce() || p.channel() != -1)
                || found.stream().noneMatch(p -> p.block() == foot.asLong() && p.y() == foot.getY() + 0.5) || parts.hasLift()) {
            h.fail("a part a tile, each at its own place with its own force, following the helm: " + found);
            return;
        }
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        double[] throttles = new double[parts.thrusters().size()];
        for (Drive.Part p : found) {
            throttles[parts.thrusters().indexOf(p)] = 0.5;
        }
        List<HelmTable.Row> live = HelmTable.rows(level, be, parts, true, throttles, 0);
        if (live.size() != 1 || live.get(0).kind() != HelmTable.SHIPS_RUDDER || live.get(0).output() != 50) {
            h.fail("one row for the whole rudder, its swing as its output (D276): " + live);
            return;
        }
        PartCards.Card card = PartCards.of(ModBlocks.MOBILE_SHIPS_RUDDER.get().asItem());
        if (card == null || !card.rule().equals("card.rule.ships_rudder") || Math.abs(card.stats().get(0).value() - 25) > 1e-9
                || card.sizes().size() != 3 || card.sizes().get(2).tiles() != 3) {
            h.fail("the card: 25 kN a tile at 5 blocks a second, one to three tall: " + card);
            return;
        }
        var recipe = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_ships_rudder"));
        if (recipe.isEmpty() || recipe.get().getResultItem(level.registryAccess()).getCount() != 1
                || !new ResourceLocation(BSPMobile.MODID, "mobile_ships_rudder").equals(ForgeRegistries.ITEMS.getKey(recipe.get().getResultItem(level.registryAccess()).getItem()))) {
            h.fail("spruce planks beside iron, copper and iron make one ship's rudder (D275)");
            return;
        }
        Surfaces.sync(level, found, Surfaces.of(0.3, 0, 0));
        for (Drive.Part p : found) {
            if (!(level.getBlockEntity(BlockPos.of(p.block())) instanceof SurfaceEntity e) || e.deflection() != 0.3F) {
                h.fail("each tile gets the rudder's swing");
                return;
            }
        }
        h.succeed();
    }
}
