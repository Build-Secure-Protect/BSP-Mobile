package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * The Mobile Wing, T1 (MB-7; grown since MB-17d, DS36, D120 to D123): lift from speed through the engine's
 * aerodynamics. Wings side by side join into one wing up to {@link #CAP} tiles each way (D121). Its leading edge is
 * {@code facing}, the way its placer looked. Placed sneaking it stands {@code upright}, a fin: its span vertical, its
 * lift across instead of up; fins and flat wings never join. DR19's id list gives a wing its own frame: {@code along}
 * is the span (from the left, or the bottom for a fin), {@code across} the chord ({@code first} the nose). A flat wing
 * is a bottom half-slab; a fin a half-thick plate standing on the chord.
 * <p>
 * The Wing T2 to T4 (MB-40i, D373 to D378) are the same family as their own blocks ({@link #tier(int)}): Stream L's tier
 * rule (D278) gives each tier half the T1's lift power again, its drag rising with it, a cap one block longer each way
 * and a quarter more health; the camber stays (D374). Each wing goes to the engine with its own figures
 * ({@link #spec}). Tiles join only tiles of their own block, so the tiers never join.
 */
public class WingBlock extends PartBlock implements Grown.Tile {
    public static final BooleanProperty UPRIGHT = BooleanProperty.create("upright");
    /** The longest side at T1 (D121). */
    public static final int CAP = 3;
    private static final VoxelShape FLAT = Block.box(0, 0, 0, 16, 8, 16), FIN_X = Block.box(0, 0, 0, 8, 16, 16), FIN_Z = Block.box(0, 0, 0, 16, 16, 8);

    private final int tier;

    public WingBlock() {
        super(Kind.WING);
        this.tier = 1;
        defaults();
    }

    private WingBlock(int tier, Properties properties) {
        super(Kind.WING, properties);
        this.tier = tier;
        defaults();
    }

    /** The Wing T2, T3 or T4: a quarter more health a tier than the T1's 50 (D373: hardness 4.25, 5.5, 6.75). */
    public static WingBlock tier(int tier) {
        float hardness = 3.0F + 1.25F * (tier - 1), resistance = 6.0F + 1.5F * (tier - 1);
        return new WingBlock(tier, Properties.of().mapColor(net.minecraft.world.level.material.MapColor.METAL).strength(hardness, resistance)
                .sound(net.minecraft.world.level.block.SoundType.METAL).requiresCorrectToolForDrops());
    }

    public int tier() {
        return tier;
    }

    /** The longest side, by tier (D121 at T1; D278: one block more a tier). */
    public int cap() {
        return CAP + tier - 1;
    }

    private static int tierOf(BlockState state) {
        return state.getBlock() instanceof WingBlock w ? w.tier : 1;
    }

    /** A tile's lift power for the engine's aerodynamics, by its tier (D373). */
    public static double lift(BlockState state) {
        return switch (tierOf(state)) {
            case 4 -> com.mrgregles.bsp_mobile.MobileConfig.partsWingT4Lift();
            case 3 -> com.mrgregles.bsp_mobile.MobileConfig.partsWingT3Lift();
            case 2 -> com.mrgregles.bsp_mobile.MobileConfig.partsWingT2Lift();
            default -> com.mrgregles.bsp_mobile.MobileConfig.partsWingLift();
        };
    }

    /** A tile's drag power, by its tier (D373: rising with its lift). */
    public static double drag(BlockState state) {
        return switch (tierOf(state)) {
            case 4 -> com.mrgregles.bsp_mobile.MobileConfig.partsWingT4Drag();
            case 3 -> com.mrgregles.bsp_mobile.MobileConfig.partsWingT3Drag();
            case 2 -> com.mrgregles.bsp_mobile.MobileConfig.partsWingT2Drag();
            default -> com.mrgregles.bsp_mobile.MobileConfig.partsWingDrag();
        };
    }

    /**
     * What the engine is given for this tile: the way it lifts, its tier's lift and drag, and {@code camber} (radians)
     * for a flat wing, none for a fin (MB-15c, MB-17d; the same camber at every tier, D374).
     */
    public static com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.WingSpec spec(BlockState state, double camber) {
        Direction n = normal(state);
        return new com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.WingSpec(n, lift(state), drag(state), n == Direction.UP ? camber : 0.0);
    }

    private void defaults() {
        registerDefaultState(stateDefinition.any().setValue(Grown.FACING, Direction.NORTH).setValue(UPRIGHT, false)
                .setValue(Grown.ALONG, Grown.Place.SINGLE).setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.FORMED, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Grown.FACING, UPRIGHT, Grown.ALONG, Grown.ACROSS, Grown.FORMED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        boolean fin = ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown();
        return defaultBlockState().setValue(Grown.FACING, ctx.getHorizontalDirection()).setValue(UPRIGHT, fin);
    }

    @Override
    public boolean joins(BlockState a, BlockState b) {
        // fins join only in one plane (facing either way along it); flat wings whatever their facing (MB-22c)
        return a.getValue(UPRIGHT) == b.getValue(UPRIGHT) && (!a.getValue(UPRIGHT) || a.getValue(Grown.FACING).getAxis() == b.getValue(Grown.FACING).getAxis());
    }

    /** A fin is thin across its plane: its box keeps its tiles' facing (MB-22c). A flat wing grows the same either way. */
    @Override
    public boolean turns(BlockState state) {
        return !state.getValue(UPRIGHT);
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        if (!state.getValue(UPRIGHT)) {
            return axis == Direction.Axis.Y ? 1 : cap(); // a flat wing is one tile thick
        }
        return axis == facing.getClockWise().getAxis() ? 1 : cap(); // a fin is one tile thick across its plane
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        Grown.Place span = state.getValue(UPRIGHT) ? spot.upPlace() : spot.acrossPlace();
        return state.setValue(Grown.ALONG, span).setValue(Grown.ACROSS, spot.alongPlace()).setValue(Grown.FORMED, true);
    }

    /** The wing's own frame: the chord (across) from the nose, the span (along) from the left, or from the bottom for a fin. */
    @Override
    public net.minecraft.world.level.block.state.properties.EnumProperty<Grown.Place> placeToward(BlockState state, Direction toward) {
        Direction f = state.getValue(Grown.FACING);
        if (toward == f) {
            return Grown.ACROSS;
        }
        boolean fin = state.getValue(UPRIGHT);
        if (fin ? toward == Direction.DOWN : toward == f.getCounterClockWise()) {
            return Grown.ALONG;
        }
        return null;
    }

    /** Which way the wing lifts in its construct's frame: up for a flat wing, square to a fin's plane. */
    public static Direction normal(BlockState state) {
        return state.getBlock() instanceof WingBlock && state.getValue(UPRIGHT) ? state.getValue(Grown.FACING).getClockWise() : Direction.UP;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!state.getValue(UPRIGHT)) {
            return FLAT;
        }
        // the slab model turned up on its edge: the west half for a fin running north and south, the north half for east and west
        Direction f = state.getValue(Grown.FACING);
        return f.getAxis() == Direction.Axis.Z ? FIN_X : FIN_Z;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this)) {
            Grown.reform(level, this, List.of(pos));
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        boolean gone = !state.is(newState.getBlock());
        super.onRemove(state, level, pos, newState, moving);
        if (gone) {
            Grown.reformAround(level, this, pos);
        }
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(Grown.FACING, rotation.rotate(state.getValue(Grown.FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        // the span of a flat wing runs left to right, so a mirror reads it from the other end
        BlockState s = state.setValue(Grown.FACING, mirror.mirror(state.getValue(Grown.FACING)));
        return state.getValue(UPRIGHT) ? s : s.setValue(Grown.ALONG, state.getValue(Grown.ALONG).flipped());
    }
}
