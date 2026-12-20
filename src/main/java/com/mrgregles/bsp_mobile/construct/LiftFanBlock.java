package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/**
 * The Lift Fan, T3 (MB-20j, DS24, DS32 C Armoured, DR4; D154; a stand-in look until the hand-over: D142): tiles that join
 * into a panel up to {@link #CAP} by {@link #CAP} ({@code along}, {@code across}) and 1 or 2 thick ({@code up}), blowing
 * out of its {@code facing} (placed looking the way it blows: down for lift) and pushing the other way. Fans are as big as
 * the panel's short side, repeated along its long side; the tiles inside a fan's circle are {@code fan}, the rest (corners,
 * spare rows) housing plates (DS24). Each fan tile pushes {@code parts.liftFanThrust}, half as much again at 2 thick (one
 * deeper fan per square, DS24), and burns as a jet's tile. The flight computer shares its lift out as a jet's. Its channel
 * is the whole panel's.
 * <p>
 * The T4 (MB-30f, D227 to D230) is its own block, so a T3 tile never joins a T4 tile: its fan tiles push
 * {@code parts.liftFanT4Thrust} (half as much again at 2 thick) and burn as a Built Jet T4 tile; its panel grows to a
 * block more each way (still 1 or 2 thick); it is a quarter tougher.
 */
public class LiftFanBlock extends Block implements EntityBlock, Grown.Tile {
    public static final BooleanProperty FAN = BooleanProperty.create("fan");
    public static final int CAP = 5, THICK = 2;
    /** A 2-thick panel's fans push this much more. */
    public static final double DEEP = 1.5;

    private final int tier;

    public LiftFanBlock() {
        this(3);
    }

    /** A Lift Fan of a tier: 3, or 4 (MB-30f). */
    public LiftFanBlock(int tier) {
        super(Properties.of().mapColor(MapColor.METAL).strength(4.0F * (1 + 0.25F * (tier - 3)), 6.0F * (1 + 0.25F * (tier - 3))).sound(SoundType.METAL)
                .noOcclusion().requiresCorrectToolForDrops());
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(JetBlock.FACING, Direction.DOWN).setValue(JetBlock.ROLL, Direction.NORTH)
                .setValue(Grown.ALONG, Grown.Place.SINGLE).setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.UP, Grown.Place.SINGLE)
                .setValue(Grown.FORMED, true).setValue(FAN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(JetBlock.FACING, JetBlock.ROLL, Grown.ALONG, Grown.ACROSS, Grown.UP, Grown.FORMED, FAN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getNearestLookingDirection();
        Direction roll = facing.getAxis().isVertical() ? ctx.getHorizontalDirection() : Direction.NORTH;
        return defaultBlockState().setValue(JetBlock.FACING, facing).setValue(JetBlock.ROLL, roll);
    }

    /** Its frame: the panel's two ways (front its roll, or up for a wall fan) and its thickness toward the blowing side. */
    @Override
    public Grown.Frame frame(BlockState state) {
        Direction f = state.getValue(JetBlock.FACING);
        Direction front = f.getAxis().isVertical() ? state.getValue(JetBlock.ROLL) : Direction.UP;
        var x = f.getNormal().cross(front.getNormal());
        Direction left = Direction.fromDelta(x.getX(), x.getY(), x.getZ());
        return new Grown.Frame(front, left == null ? front.getClockWise(Direction.Axis.Y) : left, f);
    }

    @Override
    public boolean joins(BlockState a, BlockState b) {
        return a.getValue(JetBlock.FACING) == b.getValue(JetBlock.FACING) && frame(a).front() == frame(b).front();
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        return axis == state.getValue(JetBlock.FACING).getAxis() ? THICK : CAP + tier - 3; // a block wider each way a tier, never thicker (D227)
    }

    /** Its tier: 3, or 4 (MB-30f). */
    public int tier() {
        return tier;
    }

    /** One fan tile's thrust on a 1-thick panel at its tier, newtons (D227). */
    public double fanThrust() {
        return 1000 * (tier >= 4 ? MobileConfig.partsLiftFanT4Thrust() : MobileConfig.partsLiftFanThrust());
    }

    /** One fan column's burn on a 1-thick panel at its tier, worth a second: a Built Jet tile's of its tier (D227). */
    public double rate() {
        return tier >= 4 ? MobileConfig.fuelBuiltJetT4Rate() : MobileConfig.fuelBuiltJetRate();
    }

    /** True when a tile at ({@code a}, {@code b}) of a panel {@code along} by {@code across} lies inside a fan's circle. */
    public static boolean fan(int a, int b, int along, int across) {
        int s = Math.min(along, across), longSide = Math.max(along, across);
        int li = along >= across ? a : b, si = along >= across ? b : a;
        if (li / s >= longSide / s) {
            return false; // a spare row past the last whole square: a housing plate
        }
        double u = li % s + 0.5 - s / 2.0, v = si + 0.5 - s / 2.0, r = s / 2.0;
        return u * u + v * v <= r * r;
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        return state.setValue(Grown.ALONG, spot.alongPlace()).setValue(Grown.ACROSS, spot.acrossPlace()).setValue(Grown.UP, spot.upPlace())
                .setValue(Grown.FORMED, true).setValue(FAN, fan(spot.along(), spot.across(), spot.alongSize(), spot.acrossSize()));
    }

    @Override
    public void joined(Level level, List<BlockPos> cells) {
        PartChannelEntity.agree(level, cells);
    }

    /** One fan tile's thrust (newtons) on the blowing layer: half as much again when the panel is 2 thick. */
    public static double thrust(BlockState state) {
        boolean deep = state.getValue(Grown.UP) == Grown.Place.FIRST;
        double tile = state.getBlock() instanceof LiftFanBlock fan ? fan.fanThrust() : 1000 * MobileConfig.partsLiftFanThrust(); // its tier's (MB-30f)
        return tile * (deep ? DEEP : 1);
    }

    /** True for a tile that pushes: a fan tile on the blowing layer (the deeper layer's tile carries the column's push). */
    public static boolean pushes(BlockState state) {
        Grown.Place up = state.getValue(Grown.UP);
        return state.getValue(FAN) && (up == Grown.Place.SINGLE || up == Grown.Place.FIRST);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Channels.dye(level, pos, state, player, player.getItemInHand(hand));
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
        return state.setValue(JetBlock.FACING, rotation.rotate(state.getValue(JetBlock.FACING))).setValue(JetBlock.ROLL, rotation.rotate(state.getValue(JetBlock.ROLL)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return state.setValue(JetBlock.FACING, mirror.mirror(state.getValue(JetBlock.FACING))).setValue(JetBlock.ROLL, mirror.mirror(state.getValue(JetBlock.ROLL)))
                .setValue(Grown.ACROSS, state.getValue(Grown.ACROSS).flipped());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PartChannelEntity.LiftFan(pos, state);
    }
}
