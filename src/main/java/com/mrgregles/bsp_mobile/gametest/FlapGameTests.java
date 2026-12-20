package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.Grown;
import com.mrgregles.bsp_mobile.construct.HelmTable;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.SurfaceBlock;
import com.mrgregles.bsp_mobile.construct.SurfaceEntity;
import com.mrgregles.bsp_mobile.construct.Surfaces;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * MB-40d: the Flap T1 (D264 to D270). In the maths: a flap lowered on its channel adds lift along the construct's up and
 * drag against the facing, by how far it is lowered, its tiles, the air's density and the airspeed squared, at its own
 * middle (behind the centre of mass it tips the nose down); nothing on the helm's channel, at standstill, flying
 * backward or under water. Its lowering follows its channel a step a tick, up to full in the swing time. In the world: a
 * dye puts the whole flap on a channel and a joining tile takes it; the part carries the channel, with its row, card,
 * recipe, and its lowering sent to the clients.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class FlapGameTests {
    private static final double K = 40;
    private static final int ORANGE = DyeColor.ORANGE.getId();

    private static Drive.Part flap(double z, int channel, double output) {
        return new Drive.Part(Drive.Kind.FLAP, 0, 0, z, 0, 0, 0, K, channel, false, false, output, 0L);
    }

    private static float[] lowered(int channel, float value) {
        float[] f = new float[16];
        f[channel] = value;
        return f;
    }

    private static Drive.Command command(List<Drive.Part> parts, float[] flaps, double rho, float[] water) {
        return new Drive.Command(parts, 10, 0, 0, 0, false, 0, -1, 10, rho, 64, Double.MAX_VALUE, Double.MAX_VALUE, 1, Drive.Tuning.DEFAULT,
                Drive.NO_CHANNELS, 0, Double.NaN, water, false).withSurfaces(new Drive.Deflection(0, 0, 0, 25, 30, flaps, 0.5));
    }

    /** The flap's own share of the forces, {fx, fy, fz, tx}: lowered so, less with every flap up. */
    private static double[] share(Drive.Part p, Drive.Body b, float[] flaps, double rho, float[] water) {
        Drive.Forces with = Drive.forces(b, command(List.of(p), flaps, rho, water)), up = Drive.forces(b, command(List.of(p), new float[16], rho, water));
        return new double[]{with.fx() - up.fx(), with.fy() - up.fy(), with.fz() - up.fz(), with.tx() - up.tx()};
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) <= 1e-6 * Math.max(1, Math.abs(b));
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_lowered_flap_adds_lift_and_drag_by_the_air_it_meets(GameTestHelper h) {
        Drive.Body still = Drive.Body.still(1000, 1000), north = still.moving(0, 0, -20);
        Drive.Part tail = flap(5, 2, 1);
        double lift = K * 400, drag = lift / 2;
        double[] s = share(tail, north, lowered(2, 1), 1, Drive.NO_WATER);
        if (!near(s[1], lift) || !near(s[2], drag) || !near(s[0], 0) || !near(s[3], -lift * 5)) {
            h.fail("fully lowered at 20 blocks a second, five blocks behind: 16 kN up, 8 kN back against the facing, the nose tipped down: "
                    + java.util.Arrays.toString(s));
            return;
        }
        if (!near(share(tail, north, lowered(2, 0.5F), 1, Drive.NO_WATER)[1], lift / 2) || !near(share(tail, north, lowered(2, 1), 0.5, Drive.NO_WATER)[1], lift / 2)
                || !near(share(flap(5, 2, 0.5), north, lowered(2, 1), 1, Drive.NO_WATER)[1], lift / 2)) {
            h.fail("half lowered, thin air or half its health: half the lift");
            return;
        }
        if (share(tail, north, lowered(3, 1), 1, Drive.NO_WATER)[1] != 0 || share(flap(5, -1, 1), north, lowered(2, 1), 1, Drive.NO_WATER)[1] != 0) {
            h.fail("a flap answers only its own channel; on the helm's it stays up (D265)");
            return;
        }
        if (share(tail, still, lowered(2, 1), 1, Drive.NO_WATER)[1] != 0 || share(tail, still.moving(0, 0, 20), lowered(2, 1), 1, Drive.NO_WATER)[1] != 0) {
            h.fail("nothing at standstill or flying backward");
            return;
        }
        Drive.Body low = north.atHeight(0);
        if (share(tail, low, lowered(2, 1), 1, new float[]{5F})[1] != 0) {
            h.fail("nothing under water");
            return;
        }
        Drive.Forces f = Drive.forces(north, command(List.of(tail), lowered(2, 0.6F), 1, Drive.NO_WATER));
        if (!near(f.throttles()[0], 0.6)) {
            h.fail("a flap's throttle is how far it is lowered: " + f.throttles()[0]);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_flap_lowers_with_its_channel_up_to_full_in_the_swing_time(GameTestHelper h) {
        long ship = -40_400_000L - h.getLevel().getGameTime(); // a construct no real one shares
        float[] channels = lowered(ORANGE, 1);
        float[] steps = new float[6];
        for (int i = 0; i < 6; i++) {
            steps[i] = Surfaces.lower(ship, channels, 1000 + i)[ORANGE];
        }
        if (!near(steps[0], 0.2) || !near(steps[3], 0.8) || steps[4] != 1 || steps[5] != 1 || Surfaces.lower(ship, channels, 1005)[ORANGE] != 1) {
            h.fail("from up to full in five ticks, a quarter second (D266), one step a tick however often asked: " + java.util.Arrays.toString(steps));
            return;
        }
        float half = Surfaces.lower(ship, lowered(ORANGE, 0.5F), 1006)[ORANGE];
        float other = Surfaces.lower(ship, lowered(ORANGE, 0.5F), 1007)[0];
        if (!near(half, 0.8) || other != 0) {
            h.fail("it follows the channel back down, and other channels stay up: " + half + " " + other);
            return;
        }
        Drive.Deflection d = Surfaces.of(0, 0, 0, lowered(ORANGE, 0.4F));
        if (!near(d.flap(ORANGE), 0.4) || d.flap(-1) != 0 || d.flap(16) != 0 || !near(d.flapDrag(), MobileConfig.partsFlapDrag() / MobileConfig.partsFlapLift())) {
            h.fail("the command carries each channel's lowering and the drag share; the helm's channel lowers nothing");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_dyed_flap_is_one_part_on_its_channel_with_its_row_card_and_recipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        if (ModBlocks.MOBILE_FLAP.get().defaultBlockState().getValue(SurfaceBlock.UPRIGHT)) {
            h.fail("a flap lies flat unless placed sneaking (D267)");
            return;
        }
        for (int x = 2; x <= 5; x++) {
            h.setBlock(new BlockPos(x, 1, 2), Blocks.OAK_PLANKS);
        }
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(new BlockPos(3, 2, 2), ModBlocks.MOBILE_FLAP.get().defaultBlockState().setValue(Grown.FACING, Direction.NORTH));
        BlockPos west = h.absolutePos(new BlockPos(3, 2, 2)), east = h.absolutePos(new BlockPos(4, 2, 2));
        Channels.dye(level, west, level.getBlockState(west), MockPlayers.serverPlayer(h, GameType.SURVIVAL), new ItemStack(Items.ORANGE_DYE));
        h.setBlock(new BlockPos(4, 2, 2), ModBlocks.MOBILE_FLAP.get().defaultBlockState().setValue(Grown.FACING, Direction.NORTH));
        if (!(level.getBlockEntity(west) instanceof SurfaceEntity we) || !(level.getBlockEntity(east) instanceof SurfaceEntity ee)
                || we.channel() != ORANGE || ee.channel() != ORANGE || we.saveWithoutMetadata().getInt("Channel") != ORANGE) {
            h.fail("a dye puts the flap on its channel, a tile joining takes it, and it is saved (D265)");
            return;
        }
        BlockPos rudder = h.absolutePos(new BlockPos(10, 2, 10));
        h.setBlock(new BlockPos(10, 2, 10), ModBlocks.MOBILE_RUDDER.get());
        if (ModBlocks.MOBILE_RUDDER.get().use(level.getBlockState(rudder), level, rudder, MockPlayers.serverPlayer(h, GameType.SURVIVAL),
                net.minecraft.world.InteractionHand.MAIN_HAND, null) != net.minecraft.world.InteractionResult.PASS) {
            h.fail("a rudder takes no dye: only flaps answer a channel");
            return;
        }
        Parts parts = CoreService.aboard(level, Gather.gather(level, h.absolutePos(core), 200)).parts();
        List<Drive.Part> found = parts.thrusters().stream().filter(p -> p.kind() == Drive.Kind.FLAP).toList();
        if (found.size() != 1 || found.get(0).channel() != ORANGE || found.get(0).force() != 2 * MobileConfig.partsFlapLift() || found.get(0).block() != west.asLong()
                || parts.hasLift()) {
            h.fail("two tiles, one flap on orange, its force its tiles' lift, held by the west tile, not a lifter for the helm: " + parts.thrusters());
            return;
        }
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        double[] throttles = new double[parts.thrusters().size()];
        throttles[parts.thrusters().indexOf(found.get(0))] = 0.7;
        List<HelmTable.Row> live = HelmTable.rows(level, be, parts, true, throttles, 0);
        if (live.size() != 1 || live.get(0).kind() != HelmTable.FLAP || live.get(0).output() != 70 || live.get(0).channel() != ORANGE) {
            h.fail("one Flap row, its lowering as output and its channel shown (D270): " + live);
            return;
        }
        PartCards.Card card = PartCards.of(ModBlocks.MOBILE_FLAP.get().asItem());
        if (card == null || !card.rule().equals("card.rule.flap") || card.stats().size() != 3 || Math.abs(card.stats().get(0).value() - 16) > 1e-9
                || Math.abs(card.stats().get(1).value() - 8) > 1e-9 || card.stats().get(2).value() != MobileConfig.flapDeflection()) {
            h.fail("the card: 16 kN lift and 8 kN drag a tile at 20 blocks a second, lowering 40 degrees: " + card);
            return;
        }
        var recipe = level.getRecipeManager().byKey(new ResourceLocation(BSPMobile.MODID, "mobile_flap_t1"));
        if (recipe.isEmpty() || recipe.get().getResultItem(level.registryAccess()).getCount() != 1
                || !new ResourceLocation(BSPMobile.MODID, "mobile_flap_t1").equals(ForgeRegistries.ITEMS.getKey(recipe.get().getResultItem(level.registryAccess()).getItem()))) {
            h.fail("a wing between two iron ingots, a piston above and redstone below, makes one flap (D269)");
            return;
        }
        Surfaces.sync(level, found, Surfaces.of(0, 0, 0, lowered(ORANGE, 0.6F)));
        if (we.deflection() != 0.6F) {
            h.fail("its lowering reaches its block entity for the clients: " + we.deflection());
            return;
        }
        h.succeed();
    }
}
