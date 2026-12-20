package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The part tooltip cards' figures (MB-19h, C9, DS53 Look B Card; D141): for each part, its tier, the rule line (what
 * drives it), one figure per row with the best of its kind across every tier to fill its bar against, and the sizes it
 * grows to from one tile to its tier's cap with its main figure at each. Every figure from the live config (on a client
 * in a world, the server's). Common code: the client draws it ({@code client/PartCardRenderer}), the tests read it.
 */
public final class PartCards {
    /** A row: a lang key for its label, the value, a lang key for its unit (with %s), and the best of its kind across tiers. */
    public record Stat(String label, double value, String unit, double best) {
        public double share() {
            return best <= 0 ? 0 : Math.max(0, Math.min(1, value / best));
        }
    }

    /** A size it grows to: its tiles along x, y and z, its main figure at that size, and a lang key naming it (a jet's size) or null. */
    public record Size(int x, int y, int z, double value, @Nullable String name) {
        public int tiles() {
            return x * y * z;
        }
    }

    public record Card(int tier, String rule, List<Stat> stats, List<Size> sizes, String sizeUnit) {}

    /** The airspeed a control surface's card quotes its force at, blocks a second (D248). */
    public static final double CARD_SPEED = 20;
    /** The speed through the water a ship's rudder's card quotes its force at, blocks a second (D276). */
    public static final double WATER_SPEED = 5;

    private PartCards() {}

    /** The card for an item, or null when it is not a part with a card. */
    @Nullable
    public static Card of(Item item) {
        if (!(item instanceof BlockItem bi)) {
            return null;
        }
        Block b = bi.getBlock();
        double bestJet = JetSize.LARGE.thrust() / 1000, bestJetBurn = MobileConfig.fuelJetLargeRate();
        if (b == ModBlocks.MOBILE_ENGINE.get()) {
            double kn = MobileConfig.partsEngineThrust();
            return new Card(1, "card.rule.channel", List.of(
                    new Stat("card.thrust", kn, "card.unit.kn_tile", kn),
                    new Stat("card.burns", MobileConfig.fuelEngineRate(), "card.unit.worth_s", MobileConfig.fuelEngineRate())),
                    sizes((Grown.Tile) b, b, kn), "card.unit.kn");
        }
        if (b instanceof JetBlock jet) {
            JetSize size = jet.size();
            double burn = switch (size) {
                case SMALL -> MobileConfig.fuelJetRate();
                case MEDIUM -> MobileConfig.fuelJetMediumRate();
                case LARGE -> MobileConfig.fuelJetLargeRate();
            };
            List<Size> jets = new ArrayList<>();
            for (JetSize s : JetSize.values()) {
                jets.add(new Size(1, 1, s.blocks(), s.thrust() / 1000, "card.jet." + s.name().toLowerCase(java.util.Locale.ROOT)));
            }
            return new Card(1, "card.rule.channel", List.of(
                    new Stat("card.thrust", size.thrust() / 1000, "card.unit.kn", bestJet),
                    new Stat("card.burns", burn, "card.unit.worth_s", bestJetBurn)), jets, "card.unit.kn");
        }
        if (b instanceof BuiltJetBlock) {
            double kn = MobileConfig.partsBuiltJetThrust();
            return new Card(3, "card.rule.built_jet", List.of(
                    new Stat("card.thrust", kn, "card.unit.kn_tile", kn),
                    new Stat("card.burns", MobileConfig.fuelBuiltJetRate(), "card.unit.worth_s_tile", MobileConfig.fuelBuiltJetRate())),
                    sizes((Grown.Tile) b, b, kn), "card.unit.kn");
        }
        if (b instanceof LiftFanBlock) {
            double kn = MobileConfig.partsLiftFanThrust();
            return new Card(3, "card.rule.lift_fan", List.of(
                    new Stat("card.thrust", kn, "card.unit.kn_fan_tile", kn * LiftFanBlock.DEEP),
                    new Stat("card.deep", kn * LiftFanBlock.DEEP, "card.unit.kn_fan_tile", kn * LiftFanBlock.DEEP)), sizes((Grown.Tile) b, b, kn), "card.unit.kn");
        }
        if (b instanceof VectoringNozzleBlock) {
            return new Card(3, "card.rule.vectoring", List.of(new Stat("card.swing", Drive.VECTOR_DEGREES, "card.unit.degrees", Drive.VECTOR_DEGREES)), List.of(), "card.unit.degrees");
        }
        if (b instanceof GyroBlock gyro) {
            double best = Math.max(Math.max(MobileConfig.partsGyro(), MobileConfig.partsGyroMedium()), Math.max(MobileConfig.partsGyroLarge(), MobileConfig.partsGyroCmg()));
            return new Card(gyro.tier(), "card.rule.gyro", List.of(new Stat("card.steadying", gyro.steadying() / 1000, "card.unit.knm", best),
                    new Stat("card.size", gyro.size(), "card.unit.cube", 3)), List.of(), "card.unit.knm");
        }
        if (b instanceof LiftRotorBlock) {
            double kn = MobileConfig.partsLiftRotorThrust();
            return new Card(3, "card.rule.rotor", List.of(
                    new Stat("card.thrust", kn, "card.unit.kn", kn),
                    new Stat("card.disc", LiftRotorBlock.DISC, "card.unit.blocks_across", LiftRotorBlock.DISC),
                    new Stat("card.engine", LiftRotorBlock.NEEDS, "card.unit.tiles", LiftRotorBlock.NEEDS)), List.of(), "card.unit.kn");
        }
        if (b instanceof MarinePropellerBlock marine) {
            double best = Math.max(MobileConfig.partsMarineThrust(), MobileConfig.partsMarineLargeThrust());
            return new Card(2, "card.rule.marine", List.of(
                    new Stat("card.thrust", marine.thrust() / 1000, "card.unit.kn", best),
                    new Stat("card.disc", marine.disc(), "card.unit.blocks_across", 3),
                    new Stat("card.engine", marine.needs(), "card.unit.tiles", 2)), List.of(), "card.unit.kn");
        }
        if (b instanceof AirPropellerBlock prop) {
            double light = MobileConfig.partsPropellerLightThrust(), heavy = MobileConfig.partsPropellerHeavyThrust();
            return new Card(1, "card.rule.propeller", List.of(
                    new Stat("card.thrust", prop.thrust() / 1000, "card.unit.kn", Math.max(light, heavy)),
                    new Stat("card.disc", prop.disc(), "card.unit.blocks_across", 5),
                    new Stat("card.engine", prop.needs(), "card.unit.tiles", 2)), List.of(), "card.unit.kn");
        }
        if (b instanceof PaddlewheelBlock wheel) {
            double best = Math.max(MobileConfig.partsPaddlewheelSmallThrust(), MobileConfig.partsPaddlewheelLargeThrust());
            double kn = wheel.thrust() / 1000;
            return new Card(1, "card.rule.paddlewheel", List.of(
                    new Stat("card.thrust", kn, "card.unit.kn_tile", best),
                    new Stat("card.disc", 2 * wheel.radius() + 1, "card.unit.blocks_across", 5),
                    new Stat("card.engine", wheel.needs(), "card.unit.tiles_tile", 2)), sizes(wheel, b, kn), "card.unit.kn");
        }
        if (b == ModBlocks.MOBILE_BALLOON.get()) {
            double kn = MobileConfig.partsBalloonLift();
            return new Card(1, "card.rule.balloon", List.of(new Stat("card.lift", kn, "card.unit.kn_tile", kn)), sizes((Grown.Tile) b, b, kn), "card.unit.kn");
        }
        if (b == ModBlocks.MOBILE_BALLOON_T2.get()) { // MB-40f, D363
            double kn = MobileConfig.partsBalloonT2Lift();
            return new Card(2, "card.rule.balloon", List.of(new Stat("card.lift", kn, "card.unit.kn_tile", kn)), sizes((Grown.Tile) b, b, kn), "card.unit.kn");
        }
        if (b instanceof RigidCellBlock cell) { // MB-40g, D368
            double kn = cell.liftPerTile();
            return new Card(cell.tier(), "card.rule.rigid_cell", List.of(new Stat("card.lift", kn, "card.unit.kn_tile", kn)), sizes(cell, b, kn), "card.unit.kn");
        }
        if (b instanceof PontoonBlock pontoon && pontoon.tier() >= 2) { // MB-40h, D372
            double kn = PontoonBlock.lift(b.defaultBlockState());
            return new Card(pontoon.tier(), "card.rule.pontoon", List.of(new Stat("card.buoyancy", kn, "card.unit.kn_tile", kn)), sizes(pontoon, b, kn), "card.unit.kn");
        }
        if (b == ModBlocks.MOBILE_FLOATER.get()) {
            double kn = MobileConfig.partsFloaterLift();
            return new Card(1, "card.rule.pontoon", List.of(new Stat("card.buoyancy", kn, "card.unit.kn_tile", kn)), sizes((Grown.Tile) b, b, kn), "card.unit.kn");
        }
        if (b instanceof WingBlock wing && wing.tier() >= 2) { // MB-40i, D378
            double lift = WingBlock.lift(b.defaultBlockState()), drag = WingBlock.drag(b.defaultBlockState());
            return new Card(wing.tier(), "card.rule.wing", List.of(
                    new Stat("card.lift", lift, "card.unit.power_tile", lift),
                    new Stat("card.drag", drag, "card.unit.power_tile", drag)), sizes(wing, b, lift), "card.unit.power");
        }
        if (b == ModBlocks.MOBILE_WING.get()) {
            double lift = MobileConfig.partsWingLift(), drag = MobileConfig.partsWingDrag();
            return new Card(1, "card.rule.wing", List.of(
                    new Stat("card.lift", lift, "card.unit.power_tile", lift),
                    new Stat("card.drag", drag, "card.unit.power_tile", drag)), sizes((Grown.Tile) b, b, lift), "card.unit.power");
        }
        if (b instanceof ShipsRudderBlock tile) {
            // a ship's rudder (MB-40e, D276): its side force a tile fully under at 5 blocks a second, and its swing
            double kn = ShipsRudderBlock.forcePerTile() * WATER_SPEED * WATER_SPEED / 1000;
            return new Card(1, "card.rule.ships_rudder", List.of(
                    new Stat("card.water_force", kn, "card.unit.kn_tile_5", kn),
                    new Stat("card.swing", MobileConfig.surfaceDeflection(), "card.unit.degrees", MobileConfig.surfaceDeflection())),
                    sizes(tile, b, kn), "card.unit.kn");
        }
        if (b instanceof SurfaceBlock surface && surface.job() == SurfaceBlock.Job.FLAP) {
            // a flap (MB-40d, D270): its lift and drag a tile fully lowered at 20 blocks a second, sea level, and how far it lowers
            // its drag the T1's share of its lift at every tier (D379)
            double t1 = MobileConfig.partsFlapLift(), share = t1 > 0 ? MobileConfig.partsFlapDrag() / t1 : 0;
            double lift = surface.forcePerTile() * CARD_SPEED * CARD_SPEED / 1000, drag = lift * share;
            return new Card(surface.tier(), "card.rule.flap", List.of(
                    new Stat("card.lift", lift, "card.unit.kn_tile_20", lift),
                    new Stat("card.drag", drag, "card.unit.kn_tile_20", lift),
                    new Stat("card.swing", MobileConfig.flapDeflection(), "card.unit.degrees", MobileConfig.flapDeflection())),
                    sizes((Grown.Tile) b, b, lift), "card.unit.kn");
        }
        if (b instanceof SurfaceBlock surface) {
            // a control surface (MB-40a, D248; MB-40b, D256): its force a tile at full swing at 20 blocks a second, sea level, and its swing
            double kn = surface.forcePerTile() * CARD_SPEED * CARD_SPEED / 1000;
            String job = surface.job().name().toLowerCase(java.util.Locale.ROOT);
            String force = switch (surface.job()) {
                case RUDDER -> "card.side_force";
                case ELEVATOR -> "card.pitch_force";
                case AILERON -> "card.roll_force";
                case FLAP -> "card.lift";
            };
            return new Card(surface.tier(), "card.rule." + job, List.of(
                    new Stat(force, kn, "card.unit.kn_tile_20", kn),
                    new Stat("card.swing", MobileConfig.surfaceDeflection(), "card.unit.degrees", MobileConfig.surfaceDeflection())),
                    sizes((Grown.Tile) b, b, kn), "card.unit.kn");
        }
        if (b == ModBlocks.MOBILE_FUEL_TANK.get()) {
            double mb = MobileConfig.fuelTankCapacity();
            return new Card(1, "card.rule.tank", List.of(new Stat("card.holds", mb, "card.unit.mb_tile", mb)), sizes((Grown.Tile) b, b, mb), "card.unit.mb");
        }
        if (b == ModBlocks.MOBILE_WHEEL.get() || b == ModBlocks.MOBILE_TRACK.get()) {
            boolean track = b == ModBlocks.MOBILE_TRACK.get();
            double best = Math.max(MobileConfig.partsWheelDrive(), MobileConfig.partsTrackDrive());
            return new Card(1, "card.rule.wheel", List.of(new Stat("card.drive", track ? MobileConfig.partsTrackDrive() : MobileConfig.partsWheelDrive(),
                    "card.unit.kn", best)), List.of(), "card.unit.kn");
        }
        return null;
    }

    /** The sizes a grown part reaches, one tile to its cap: each axis as far as the tile allows, a step at a time. */
    static List<Size> sizes(Grown.Tile tile, Block block, double perTile) {
        var state = block.defaultBlockState();
        int lx = tile.limit(Direction.Axis.X, Direction.NORTH, state), ly = tile.limit(Direction.Axis.Y, Direction.NORTH, state),
                lz = tile.limit(Direction.Axis.Z, Direction.NORTH, state);
        int most = Math.max(lx, Math.max(ly, lz));
        List<Size> out = new ArrayList<>();
        for (int n = 1; n <= most; n++) {
            Size s = new Size(Math.min(n, lx), Math.min(n, ly), Math.min(n, lz), 0, null);
            out.add(new Size(s.x(), s.y(), s.z(), perTile * s.tiles(), null));
        }
        return out;
    }
}
