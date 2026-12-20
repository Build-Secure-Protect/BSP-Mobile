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
            double burn = jet.rate(); // by size and tier (MB-30c)
            List<Size> jets = new ArrayList<>();
            for (JetSize s : JetSize.values()) {
                if (jet.tier() >= 4 && s != jet.size()) {
                    continue; // the T4 comes in its own size only (B203)
                }
                double kn = (s == jet.size() ? jet.thrust() : s.thrust()) / 1000; // its own row at its tier's thrust (B203)
                jets.add(new Size(1, 1, s.blocks(), kn, "card.jet." + s.name().toLowerCase(java.util.Locale.ROOT)));
            }
            return new Card(jet.tier(), "card.rule.channel", List.of( // the jet's tier, not 1 (B201, D215)
                    new Stat("card.thrust", jet.thrust() / 1000, "card.unit.kn", bestJet),
                    new Stat("card.burns", burn, "card.unit.worth_s", bestJetBurn)), jets, "card.unit.kn");
        }
        if (b instanceof BuiltJetBlock built) {
            // its tier's figures (MB-30d); the bars against the best tier's
            double kn = built.tileThrust() / 1000, best = Math.max(MobileConfig.partsBuiltJetThrust(), MobileConfig.partsBuiltJetT4Thrust());
            double bestBurn = Math.max(MobileConfig.fuelBuiltJetRate(), MobileConfig.fuelBuiltJetT4Rate());
            return new Card(built.tier(), "card.rule.built_jet", List.of(
                    new Stat("card.thrust", kn, "card.unit.kn_tile", best),
                    new Stat("card.burns", built.rate(), "card.unit.worth_s_tile", bestBurn)),
                    sizes((Grown.Tile) b, b, kn), "card.unit.kn");
        }
        if (b instanceof LiftFanBlock fan) {
            // its tier's figures, the bars against the best tier's (MB-30f)
            double kn = fan.fanThrust() / 1000, best = Math.max(MobileConfig.partsLiftFanThrust(), MobileConfig.partsLiftFanT4Thrust()) * LiftFanBlock.DEEP;
            return new Card(fan.tier(), "card.rule.lift_fan", List.of(
                    new Stat("card.thrust", kn, "card.unit.kn_fan_tile", best),
                    new Stat("card.deep", kn * LiftFanBlock.DEEP, "card.unit.kn_fan_tile", best)), sizes((Grown.Tile) b, b, kn), "card.unit.kn");
        }
        if (b instanceof VectoringNozzleBlock nozzle) {
            // its tier (MB-30e)
            return new Card(nozzle.tier(), "card.rule.vectoring", List.of(new Stat("card.swing", Drive.VECTOR_DEGREES, "card.unit.degrees", Drive.VECTOR_DEGREES)), List.of(), "card.unit.degrees");
        }
        if (b instanceof GyroBlock gyro) {
            double best = Math.max(Math.max(MobileConfig.partsGyro(), MobileConfig.partsGyroMedium()), Math.max(MobileConfig.partsGyroLarge(), MobileConfig.partsGyroCmg()));
            return new Card(gyro.tier(), "card.rule.gyro", List.of(new Stat("card.steadying", gyro.steadying() / 1000, "card.unit.knm", best),
                    new Stat("card.size", gyro.size(), "card.unit.cube", 3)), List.of(), "card.unit.knm");
        }
        if (b instanceof LiftRotorBlock rotor) {
            double kn = rotor.lift() / 1000;
            // the bars against the strongest rotor, the Coaxial (MB-30g) or the Ducted Fan (MB-30j, T4)
            double best = Math.max(Math.max(MobileConfig.partsLiftRotorThrust(), MobileConfig.partsLiftRotorCoaxialThrust()), MobileConfig.partsDuctedFanThrust());
            return new Card(rotor instanceof DuctedFanBlock ? 4 : 3, "card.rule.rotor", List.of(
                    new Stat("card.thrust", kn, "card.unit.kn", best),
                    new Stat("card.disc", LiftRotorBlock.DISC, "card.unit.blocks_across", LiftRotorBlock.DISC),
                    new Stat("card.engine", rotor.needs(), "card.unit.tiles", Math.max(CoaxialLiftRotorBlock.NEEDS, DuctedFanBlock.NEEDS))), List.of(), "card.unit.kn");
        }
        if (b instanceof MarinePropellerBlock marine) {
            // the family starts at T2; the Ducted is T3 (MB-30h), the Azimuth Pod T4 with its swing (MB-30i), and the bars count them
            double best = Math.max(Math.max(Math.max(MobileConfig.partsMarineThrust(), MobileConfig.partsMarineLargeThrust()), MobileConfig.partsMarineDuctedThrust()),
                    MobileConfig.partsMarineAzimuthThrust());
            List<Stat> stats = new java.util.ArrayList<>(List.of(
                    new Stat("card.thrust", marine.thrust() / 1000, "card.unit.kn", best),
                    new Stat("card.disc", marine.disc(), "card.unit.blocks_across", 3),
                    new Stat("card.engine", marine.needs(), "card.unit.tiles", AzimuthPodBlock.NEEDS)));
            if (marine instanceof AzimuthPodBlock) {
                stats.add(new Stat("card.swing", Drive.POD_DEGREES, "card.unit.degrees", Drive.POD_DEGREES));
            }
            return new Card(Math.max(2, marine.tier()), marine instanceof AzimuthPodBlock ? "card.rule.azimuth" : "card.rule.marine", List.copyOf(stats), List.of(), "card.unit.kn");
        }
        if (b instanceof AirPropellerBlock prop) {
            double best = Math.max(Math.max(MobileConfig.partsPropellerLightThrust(), MobileConfig.partsPropellerHeavyThrust()),
                    Math.max(Math.max(MobileConfig.partsPropellerLightT2Thrust(), MobileConfig.partsPropellerHeavyT2Thrust()),
                            MobileConfig.partsPropellerContraThrust())); // the T2s too (MB-30a), the Contra (MB-30b)
            return new Card(prop.tier(), "card.rule.propeller", List.of(
                    new Stat("card.thrust", prop.thrust() / 1000, "card.unit.kn", best),
                    new Stat("card.disc", prop.disc(), "card.unit.blocks_across", 5),
                    new Stat("card.engine", prop.needs(), "card.unit.tiles", 3)), List.of(), "card.unit.kn"); // the Contra's 3 (MB-30b)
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
        if (b instanceof FuelTankBlock tank) {
            // T1 to T4 (MB-60g, D356): its capacity a tile against the T4's, its drums up to its tier's side
            double mb = MobileConfig.fuelTankCapacity(tank.tier()), best = MobileConfig.fuelTankCapacity(4);
            return new Card(tank.tier(), "card.rule.tank", List.of(new Stat("card.holds", mb, "card.unit.mb_tile", best)), sizes(tank, b, mb), "card.unit.mb");
        }
        if (b instanceof PressureSphereBlock) {
            // the Pressure Sphere (MB-60i, D358): T4, its whole capacity, one size
            double mb = MobileConfig.fuelSphereCapacity();
            return new Card(4, "card.rule.sphere", List.of(new Stat("card.holds", mb, "card.unit.mb", mb)), List.of(new Size(3, 3, 3, mb, null)), "card.unit.mb");
        }
        if (b == ModBlocks.MOBILE_FIREBOX.get()) {
            // the Firebox (MB-60c): FE a tick into the bus; the Boiler (2 x 2 x N) a quarter more a tile
            double one = FireboxBlockEntity.output(1), boiler = FireboxBlockEntity.output(4) / 4.0;
            List<Size> sizes = new java.util.ArrayList<>(List.of(new Size(1, 1, 1, one, null)));
            for (int up = 1; up <= FireboxBlock.CAP_UP; up++) {
                sizes.add(new Size(2, up, 2, FireboxBlockEntity.output(4 * up), null));
            }
            return new Card(1, "card.rule.firebox", List.of(
                    new Stat("card.output", one, "card.unit.fe_t_tile", boiler),
                    new Stat("card.output_boiler", boiler, "card.unit.fe_t_tile", boiler)), sizes, "card.unit.fe_t");
        }
        if (b instanceof CombustorBlock comb) {
            // the Combustors (MB-60d): FE a tick a cell at its most, and what it burns; a bank of cells up to its cap
            double fe = CombustorBlockEntity.cellOutput(comb.tier()), best = CombustorBlockEntity.cellOutput(3);
            double rate = MobileConfig.combustorRate(comb.tier());
            List<Size> sizes = new java.util.ArrayList<>();
            for (int n = 1; n <= comb.cap(); n++) {
                sizes.add(new Size(n, 1, 1, n * fe, null));
            }
            return new Card(comb.tier(), "card.rule.combustor", List.of(
                    new Stat("card.output", fe, "card.unit.fe_t_tile", best),
                    new Stat("card.burns", rate, "card.unit.worth_s_tile", MobileConfig.combustorRate(3))), sizes, "card.unit.fe_t");
        }
        if (b == ModBlocks.MOBILE_POWER_COUPLING.get() || b == ModBlocks.MOBILE_HEAVY_POWER_COUPLING.get()) {
            // the Power Couplings (MB-60e): FE a tick each way
            boolean heavy = b == ModBlocks.MOBILE_HEAVY_POWER_COUPLING.get();
            return new Card(1, "card.rule.coupling", List.of(new Stat("card.moves", MobileConfig.couplingRate(heavy), "card.unit.fe_t_each_way",
                    MobileConfig.couplingRate(true))), List.of(), "card.unit.fe_t");
        }
        if (b == ModBlocks.MOBILE_DRIVE_COUPLING.get() || b == ModBlocks.MOBILE_GEARBOX_COUPLING.get()) {
            // the Drive Couplings (MB-60f): a port's FE in at 256 RPM, its OUT draw; a Gearbox has four ports
            int ports = b == ModBlocks.MOBILE_GEARBOX_COUPLING.get() ? 4 : 1;
            double in = DriveCoupling.feIn(256) * ports, draw = MobileConfig.driveOutDraw() * ports;
            return new Card(1, ModBlocks.CREATE ? "card.rule.drive" : "card.rule.needs_create", List.of(
                    new Stat("card.drive_in", in, "card.unit.fe_t_256", DriveCoupling.feIn(256) * 4.0),
                    new Stat("card.drive_out", draw, "card.unit.fe_t", MobileConfig.driveOutDraw() * 4.0)), List.of(), "card.unit.fe_t");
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
