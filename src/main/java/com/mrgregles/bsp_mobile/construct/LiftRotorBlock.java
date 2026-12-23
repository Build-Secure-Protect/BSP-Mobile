package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Lift Rotor (MB-20e, DS33 Heavy Lift; D110, DR9, DS12; a stand-in look until the hand-over: D142): a fixed 2×2×1
 * base, this controller and three {@link LiftRotorPartBlock} fillers (the jets' pattern, MB-14a), facing up as a rule
 * (the face it was placed on; {@code roll} turns the base about it). Its mast stands over the base's middle and its four
 * blades sweep a disc {@link #DISC} across one block above the mast: the mast's cells and the disc must be clear of the
 * construct (DR9). A Mobile Engine touching the base turns it (pushing nothing of its own); full thrust takes an engine
 * of {@link #NEEDS} tiles, less in proportion. It lifts along its facing, thinning with the air, so the flight computer
 * shares it out as lift. Its channel is on the controller, as a jet's. T3. Its figures, heads and fillers are read from
 * the block, so the {@link CoaxialLiftRotorBlock} (MB-30g) shares its rules.
 */
public class LiftRotorBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.FACING, ROLL = DirectionProperty.create("roll", Direction.Plane.HORIZONTAL);
    /**
     * The base's handedness (MB-30k, B206's last gap): its second edge runs the other way. A mirrored paste flips a base
     * built from a corner, which no choice of slice can undo; it toggles this. Placed rotors and old saves have it false.
     */
    public static final BooleanProperty FLIP = BooleanProperty.create("flip");
    public static final int DISC = 5, NEEDS = 4;

    public LiftRotorBlock() {
        this(Properties.of().mapColor(MapColor.METAL).strength(5.0F, 6.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    }

    /** With its own properties: a later tier sets its own toughness (the Ducted Fan, MB-30j). */
    protected LiftRotorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(ROLL, Direction.NORTH).setValue(Channels.PART_CHANNEL, Channels.HELM).setValue(FLIP, false));
    }

    /** Full thrust at sea level, newtons. */
    public static double thrust() {
        return 1000 * MobileConfig.partsLiftRotorThrust();
    }

    /** This rotor's full thrust at sea level, newtons. */
    public double lift() {
        return thrust();
    }

    /** The engine tiles that turn it at full thrust. */
    public int needs() {
        return NEEDS;
    }

    /** Its heads, each sweeping a disc one block above the last. */
    public int heads() {
        return 1;
    }

    /** Its base's filler. */
    public LiftRotorPartBlock part() {
        return ModBlocks.MOBILE_LIFT_ROTOR_PART.get();
    }

    /** True when a state's base runs the other way (a mirrored paste: {@link #FLIP}). */
    public static boolean flipped(BlockState state) {
        return state.hasProperty(FLIP) && state.getValue(FLIP);
    }

    /** All its blocks, the controller first: the 2×2 base here, the Ducted Fan's 5×5 (MB-30j). */
    public List<BlockPos> cells(BlockPos controller, BlockState state) {
        return base(controller, state.getValue(FACING), state.getValue(ROLL), flipped(state));
    }

    /** Where it lifts from, shipyard coordinates: the middle of the base here. */
    public double[] centre(BlockPos controller, BlockState state) {
        return middle(controller, state.getValue(FACING), state.getValue(ROLL), flipped(state));
    }

    /** The cells that must stay clear: the mast and its discs here; none for the Ducted Fan (D416). */
    public List<BlockPos> swept(BlockPos controller, BlockState state) {
        return sweep(controller, state.getValue(FACING), state.getValue(ROLL), heads(), flipped(state));
    }

    /** The Mobile Engine tile that turns it: here the first touching any cell of the base. */
    @Nullable
    public BlockPos driver(BlockGetter level, BlockPos controller, BlockState state) {
        for (BlockPos c : cells(controller, state)) {
            for (Direction d : Direction.values()) {
                BlockPos n = c.relative(d);
                if (level.getBlockState(n).getBlock() instanceof EngineBlock) {
                    return n;
                }
            }
        }
        return null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ROLL, Channels.PART_CHANNEL, FLIP);
    }

    /** The base's two edges from the controller: {@code a} then {@code b}, square to the facing. */
    static Direction[] edges(Direction facing, Direction roll) {
        if (facing.getAxis().isVertical()) {
            return new Direction[]{roll, roll.getClockWise()};
        }
        return new Direction[]{Direction.UP, facing.getClockWise()};
    }

    /** The edges of a base of either handedness: flipped, the second edge runs the other way (MB-30k). */
    static Direction[] edges(Direction facing, Direction roll, boolean flip) {
        Direction[] e = edges(facing, roll);
        return flip ? new Direction[]{e[0], e[1].getOpposite()} : e;
    }

    /** The base's cells: the controller (slice 0), then a, b, and the far corner (slices 1 to 3). */
    public static List<BlockPos> base(BlockPos controller, Direction facing, Direction roll) {
        return base(controller, facing, roll, false);
    }

    /** The base's cells, of either handedness (MB-30k). */
    public static List<BlockPos> base(BlockPos controller, Direction facing, Direction roll, boolean flip) {
        Direction[] e = edges(facing, roll, flip);
        return List.of(controller, controller.relative(e[0]), controller.relative(e[1]), controller.relative(e[0]).relative(e[1]));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getClickedFace();
        Direction roll = ctx.getHorizontalDirection();
        return fits(ctx.getLevel(), ctx.getClickedPos(), facing, roll) ? defaultBlockState().setValue(FACING, facing).setValue(ROLL, roll) : null;
    }

    /** True when the base's other cells are free. */
    public boolean fits(LevelReader level, BlockPos controller, Direction facing, Direction roll) {
        List<BlockPos> cells = base(controller, facing, roll);
        for (int i = 1; i < cells.size(); i++) {
            if (!FillerCells.free(level, cells.get(i))) { // nobody standing there either (MB-30l)
                return false;
            }
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        fill(level, pos, state.getValue(FACING), state.getValue(ROLL));
    }

    public static void placeFillers(Level level, BlockPos controller, Direction facing, Direction roll) {
        ModBlocks.MOBILE_LIFT_ROTOR.get().fill(level, controller, facing, roll);
    }

    /** Sets this rotor's fillers round its controller. */
    public void fill(Level level, BlockPos controller, Direction facing, Direction roll) {
        List<BlockPos> cells = base(controller, facing, roll);
        for (int i = 1; i < cells.size(); i++) {
            level.setBlock(cells.get(i), part().state(facing, roll, i), Block.UPDATE_ALL);
        }
    }

    /** Sets a whole Lift Rotor down when it fits; for tests and commands. */
    public static boolean place(Level level, BlockPos controller, Direction facing, Direction roll) {
        return ModBlocks.MOBILE_LIFT_ROTOR.get().set(level, controller, facing, roll);
    }

    /** Sets a whole rotor of this block down when it fits; for tests and commands. */
    public boolean set(Level level, BlockPos controller, Direction facing, Direction roll) {
        Direction r = roll.getAxis().isHorizontal() ? roll : Direction.NORTH;
        if (!fits(level, controller, facing, r)) {
            return false;
        }
        level.setBlock(controller, defaultBlockState().setValue(FACING, facing).setValue(ROLL, r), Block.UPDATE_ALL);
        fill(level, controller, facing, r);
        return true;
    }

    /** True when every filler stands where it should. */
    public static boolean whole(LevelReader level, BlockPos controller, BlockState state) {
        if (state.getBlock() instanceof DuctedFanBlock) {
            return DuctedFanBlock.whole(level, controller, state); // its own 24 fillers, not a rotor's base (MB-30j)
        }
        List<BlockPos> cells = base(controller, state.getValue(FACING), state.getValue(ROLL), flipped(state));
        Block part = ((LiftRotorBlock) state.getBlock()).part();
        for (int i = 1; i < cells.size(); i++) {
            if (!level.getBlockState(cells.get(i)).is(part)) {
                return false;
            }
        }
        return true;
    }

    /** A filler went: if the base really misses a cell, the rotor breaks and drops its item once (as a jet, MB-16a). */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!whole(level, pos, state)) {
            level.destroyBlock(pos, WholeBreak.drops(level, pos)); // by damage's roll when damage broke a filler (B326, B30)
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            List<BlockPos> cells = base(pos, state.getValue(FACING), state.getValue(ROLL), flipped(state));
            for (int i = 1; i < cells.size(); i++) {
                if (level.getBlockState(cells.get(i)).is(part())) {
                    level.removeBlock(cells.get(i), false);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Channels.dye(level, pos, state, player, player.getItemInHand(hand));
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING))).setValue(ROLL, rotation.rotate(state.getValue(ROLL)));
    }

    /** A mirror turns the base's handedness, so {@link #FLIP} toggles with it (MB-30k); a turn keeps it. */
    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(ROLL, mirror.mirror(state.getValue(ROLL))).setValue(FLIP, !flipped(state));
    }

    /** The engine tiles that turn it: its {@link #driver}'s engine, whole. */
    public static List<BlockPos> engine(Level level, BlockPos controller, BlockState state) {
        BlockPos d = ((LiftRotorBlock) state.getBlock()).driver(level, controller, state);
        return d == null ? List.of() : Grown.box(level, d);
    }

    /** The cells a Lift Rotor sweeps: the mast's (the 2×2 over the base) and the disc's one above, round, centred on the base's middle. */
    public static List<BlockPos> sweep(BlockPos controller, Direction facing, Direction roll) {
        return sweep(controller, facing, roll, 1);
    }

    /** The cells a rotor of so many heads sweeps: the mast's, then a round disc for each head, the first one above the mast (D233). */
    public static List<BlockPos> sweep(BlockPos controller, Direction facing, Direction roll, int heads) {
        return sweep(controller, facing, roll, heads, false);
    }

    /** The same, for a base of either handedness (MB-30k). */
    public static List<BlockPos> sweep(BlockPos controller, Direction facing, Direction roll, int heads, boolean flip) {
        Direction[] e = edges(facing, roll, flip);
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos c : base(controller, facing, roll, flip)) {
            out.add(c.relative(facing));
        }
        double r = DISC / 2.0;
        for (int h = 0; h < heads; h++) {
            BlockPos plane = controller.relative(facing, 2 + h);
            for (int i = -2; i <= 3; i++) {
                for (int j = -2; j <= 3; j++) {
                    double di = i - 0.5, dj = j - 0.5;
                    if (di * di + dj * dj <= r * r) {
                        out.add(plane.relative(e[0], i).relative(e[1], j));
                    }
                }
            }
        }
        return out;
    }

    /** True when the mast and disc are clear: air or what a placement would replace. */
    public static boolean clear(BlockGetter level, BlockPos controller, BlockState state) {
        // the engine turning it does not count (D163)
        java.util.Set<BlockPos> own = level instanceof Level l ? new java.util.HashSet<>(engine(l, controller, state)) : java.util.Set.of();
        for (BlockPos c : ((LiftRotorBlock) state.getBlock()).swept(controller, state)) {
            BlockState s = level.getBlockState(c);
            if (!s.isAir() && !s.canBeReplaced() && !own.contains(c)) {
                return false;
            }
        }
        return true;
    }

    /** Its share of full thrust: 0 blocked or with no engine, else the engine's tiles against its {@link #needs()} (at most 1). */
    public static double share(Level level, BlockPos controller, BlockState state) {
        List<BlockPos> engine = engine(level, controller, state);
        if (engine.isEmpty() || !clear(level, controller, state)) {
            return 0;
        }
        return Math.min(1, (double) engine.size() / ((LiftRotorBlock) state.getBlock()).needs());
    }

    /** The middle of the base, where the mast stands: shipyard coordinates. */
    public static double[] middle(BlockPos controller, Direction facing, Direction roll) {
        return middle(controller, facing, roll, false);
    }

    /** The same, for a base of either handedness (MB-30k). */
    public static double[] middle(BlockPos controller, Direction facing, Direction roll, boolean flip) {
        double x = 0, y = 0, z = 0;
        for (BlockPos c : base(controller, facing, roll, flip)) {
            x += c.getX() + 0.5;
            y += c.getY() + 0.5;
            z += c.getZ() + 0.5;
        }
        return new double[]{x / 4, y / 4, z / 4};
    }
}
