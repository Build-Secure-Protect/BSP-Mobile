package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;

import java.util.ArrayList;
import java.util.List;

/**
 * The jet engine family (D75 to D77): one block, 2 x 2 x 3 and 3 x 3 x 5. A multiblock is its controller (the block
 * placed) and filler blocks, one per other cell, each carrying a slice of the shell. The cells are listed in local
 * coordinates for a controller facing north (the exhaust north, the intake south toward the placer): x across, y up, z
 * toward the exhaust, so the engine extends away from whoever places it. Index 0 is the controller, the bottom corner of
 * the intake end for the Medium and the bottom middle for the Large. {@link Geometry} is what the renderer draws, in
 * pixels of that same local frame; tools/gen_jet_assets.py builds the shells from the same figures.
 */
public enum JetSize {
    SMALL("mobile_small_jet_t3", 1, 1, 1, 0, new Geometry(8, 8.5, 11.5, 6, 1.5, 8, 3, -0.02, 2.5, 0, 0, 0, 0)),
    MEDIUM("mobile_jet_engine_medium", 2, 2, 3, 0, new Geometry(16, 17, 6, 12.5, 2.5, 12, 6, -32.02, 5.5, 0, 0, 0, 0)),
    LARGE("mobile_jet_engine_large", 3, 3, 5, -1, new Geometry(8, 24, 5, 19.5, 4, 16, 9, -52, 9, -58, 9.5, 2, 12));

    /**
     * Pixels in the local frame: the bore's centre (cx, cy); the fan's z, radius, hub radius, blade count and the
     * spinner's length; the exhaust glow's z and radius; the counter-turning turbine wheel's z, radius, hub and blades
     * (none when its radius is 0).
     */
    public record Geometry(double cx, double cy, double fanZ, double fanR, double hubR, int blades, double spinner,
                           double glowZ, double glowR, double coreZ, double coreR, double coreHub, int coreBlades) {}

    public final String id;
    public final int width, height, length, xMin;
    public final Geometry geometry;
    private final List<BlockPos> offsets;

    JetSize(String id, int width, int height, int length, int xMin, Geometry geometry) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.length = length;
        this.xMin = xMin;
        this.geometry = geometry;
        List<BlockPos> list = new ArrayList<>();
        list.add(BlockPos.ZERO);
        for (int zi = 0; zi > -length; zi--) {
            for (int yi = 0; yi < height; yi++) {
                for (int xi = xMin; xi < xMin + width; xi++) {
                    if (xi != 0 || yi != 0 || zi != 0) {
                        list.add(new BlockPos(xi, yi, zi));
                    }
                }
            }
        }
        this.offsets = List.copyOf(list);
    }

    /** Every cell in local coordinates, the controller first. */
    public List<BlockPos> offsets() {
        return offsets;
    }

    public int blocks() {
        return offsets.size();
    }

    public boolean multiblock() {
        return offsets.size() > 1;
    }

    /**
     * How the local frame (exhaust north, up up) is turned to a facing, as a blockstate turns a model: {@code xRot}
     * first (90 points the exhaust down, 270 up), then {@code yRot} (clockwise seen from above). A vertical engine also
     * has a roll: the way its local up points (D97). The generator and the renderer use the same figures.
     */
    public record Orientation(int xRot, int yRot) {}

    public static Orientation orientation(Direction facing, Direction roll) {
        return switch (facing) {
            case DOWN -> new Orientation(90, yRot(roll));                  // local up points north before the turn
            case UP -> new Orientation(270, (yRot(roll) + 180) % 360);     // local up points south before the turn
            default -> new Orientation(0, yRot(facing));
        };
    }

    private static int yRot(Direction d) {
        return switch (d) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
    }

    private static Rotation rotationOf(int yRot) {
        return switch (yRot) {
            case 90 -> Rotation.CLOCKWISE_90;
            case 180 -> Rotation.CLOCKWISE_180;
            case 270 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** The world rotation that turns the local frame (facing north) to a horizontal facing. */
    public static Rotation rotation(Direction facing) {
        return rotationOf(yRot(facing));
    }

    /** A local offset turned to the facing and roll. */
    public static BlockPos rotate(BlockPos local, Direction facing, Direction roll) {
        Orientation o = orientation(facing, roll);
        int x = local.getX(), y = local.getY(), z = local.getZ();
        BlockPos p = switch (o.xRot()) {
            case 90 -> new BlockPos(x, z, -y);
            case 270 -> new BlockPos(x, -z, y);
            default -> local;
        };
        return p.rotate(rotationOf(o.yRot()));
    }

    public static BlockPos rotate(BlockPos local, Direction facing) {
        return rotate(local, facing, Direction.NORTH);
    }

    /** Where cell {@code index} of an engine whose controller stands at {@code controller} is, in the world. */
    public BlockPos cell(BlockPos controller, int index, Direction facing, Direction roll) {
        return controller.offset(rotate(offsets.get(index), facing, roll));
    }

    public BlockPos cell(BlockPos controller, int index, Direction facing) {
        return cell(controller, index, facing, Direction.NORTH);
    }

    /** The middle of the whole engine, where it pushes from, in block coordinates of the controller's level. */
    public double[] middle(BlockPos controller, Direction facing, Direction roll) {
        double x = 0, y = 0, z = 0;
        for (int i = 0; i < offsets.size(); i++) {
            BlockPos c = cell(controller, i, facing, roll);
            x += c.getX();
            y += c.getY();
            z += c.getZ();
        }
        int n = offsets.size();
        return new double[]{x / n + 0.5, y / n + 0.5, z / n + 0.5};
    }

    /** One engine's full thrust, newtons (D98): the config's kilonewtons. */
    public double thrust() {
        return 1000 * switch (this) {
            case SMALL -> MobileConfig.partsJetThrust();
            case MEDIUM -> MobileConfig.partsJetMediumThrust();
            case LARGE -> MobileConfig.partsJetLargeThrust();
        };
    }
}
