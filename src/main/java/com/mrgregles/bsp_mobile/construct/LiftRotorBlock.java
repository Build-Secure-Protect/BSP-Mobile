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
 * shares it out as lift. Its channel is on the controller, as a jet's. T3. The Coaxial waits (D150).
 */
public class LiftRotorBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.FACING, ROLL = DirectionProperty.create("roll", Direction.Plane.HORIZONTAL);
    public static final int DISC = 5, NEEDS = 4;

    public LiftRotorBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(5.0F, 6.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(ROLL, Direction.NORTH).setValue(Channels.PART_CHANNEL, Channels.HELM));
    }

    /** Full thrust at sea level, newtons. */
    public static double thrust() {
        return 1000 * MobileConfig.partsLiftRotorThrust();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ROLL, Channels.PART_CHANNEL);
    }

    /** The base's two edges from the controller: {@code a} then {@code b}, square to the facing. */
    static Direction[] edges(Direction facing, Direction roll) {
        if (facing.getAxis().isVertical()) {
            return new Direction[]{roll, roll.getClockWise()};
        }
        return new Direction[]{Direction.UP, facing.getClockWise()};
    }

    /** The base's cells: the controller (slice 0), then a, b, and the far corner (slices 1 to 3). */
    public static List<BlockPos> base(BlockPos controller, Direction facing, Direction roll) {
        Direction[] e = edges(facing, roll);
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
            if (level.isOutsideBuildHeight(cells.get(i)) || !level.getBlockState(cells.get(i)).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        placeFillers(level, pos, state.getValue(FACING), state.getValue(ROLL));
    }

    public static void placeFillers(Level level, BlockPos controller, Direction facing, Direction roll) {
        List<BlockPos> cells = base(controller, facing, roll);
        for (int i = 1; i < cells.size(); i++) {
            level.setBlock(cells.get(i), ModBlocks.MOBILE_LIFT_ROTOR_PART.get().state(facing, roll, i), Block.UPDATE_ALL);
        }
    }

    /** Sets a whole rotor down when it fits; for tests and commands. */
    public static boolean place(Level level, BlockPos controller, Direction facing, Direction roll) {
        LiftRotorBlock block = ModBlocks.MOBILE_LIFT_ROTOR.get();
        Direction r = roll.getAxis().isHorizontal() ? roll : Direction.NORTH;
        if (!block.fits(level, controller, facing, r)) {
            return false;
        }
        level.setBlock(controller, block.defaultBlockState().setValue(FACING, facing).setValue(ROLL, r), Block.UPDATE_ALL);
        placeFillers(level, controller, facing, r);
        return true;
    }

    /** True when every filler stands where it should. */
    public static boolean whole(LevelReader level, BlockPos controller, BlockState state) {
        List<BlockPos> cells = base(controller, state.getValue(FACING), state.getValue(ROLL));
        for (int i = 1; i < cells.size(); i++) {
            if (!level.getBlockState(cells.get(i)).is(ModBlocks.MOBILE_LIFT_ROTOR_PART.get())) {
                return false;
            }
        }
        return true;
    }

    /** A filler went: if the base really misses a cell, the rotor breaks and drops its item once (as a jet, MB-16a). */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!whole(level, pos, state)) {
            level.destroyBlock(pos, true);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            List<BlockPos> cells = base(pos, state.getValue(FACING), state.getValue(ROLL));
            for (int i = 1; i < cells.size(); i++) {
                if (level.getBlockState(cells.get(i)).is(ModBlocks.MOBILE_LIFT_ROTOR_PART.get())) {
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

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(ROLL, mirror.mirror(state.getValue(ROLL)));
    }

    /** The engine tiles that turn it: the first engine touching any cell of the base, whole. */
    public static List<BlockPos> engine(Level level, BlockPos controller, BlockState state) {
        for (BlockPos c : base(controller, state.getValue(FACING), state.getValue(ROLL))) {
            for (Direction d : Direction.values()) {
                BlockPos n = c.relative(d);
                if (level.getBlockState(n).getBlock() instanceof EngineBlock) {
                    return Grown.box(level, n);
                }
            }
        }
        return List.of();
    }

    /** The cells it sweeps: the mast's (the 2×2 over the base) and the disc's one above, round, centred on the base's middle. */
    public static List<BlockPos> sweep(BlockPos controller, Direction facing, Direction roll) {
        Direction[] e = edges(facing, roll);
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos c : base(controller, facing, roll)) {
            out.add(c.relative(facing));
        }
        BlockPos plane = controller.relative(facing, 2);
        double r = DISC / 2.0;
        for (int i = -2; i <= 3; i++) {
            for (int j = -2; j <= 3; j++) {
                double di = i - 0.5, dj = j - 0.5;
                if (di * di + dj * dj <= r * r) {
                    out.add(plane.relative(e[0], i).relative(e[1], j));
                }
            }
        }
        return out;
    }

    /** True when the mast and disc are clear: air or what a placement would replace. */
    public static boolean clear(BlockGetter level, BlockPos controller, BlockState state) {
        // the engine turning it does not count (D163)
        java.util.Set<BlockPos> own = level instanceof Level l ? new java.util.HashSet<>(engine(l, controller, state)) : java.util.Set.of();
        for (BlockPos c : sweep(controller, state.getValue(FACING), state.getValue(ROLL))) {
            BlockState s = level.getBlockState(c);
            if (!s.isAir() && !s.canBeReplaced() && !own.contains(c)) {
                return false;
            }
        }
        return true;
    }

    /** Its share of full thrust: 0 blocked or with no engine, else the engine's tiles against {@link #NEEDS} (at most 1). */
    public static double share(Level level, BlockPos controller, BlockState state) {
        List<BlockPos> engine = engine(level, controller, state);
        if (engine.isEmpty() || !clear(level, controller, state)) {
            return 0;
        }
        return Math.min(1, (double) engine.size() / NEEDS);
    }

    /** The middle of the base, where the mast stands: shipyard coordinates. */
    public static double[] middle(BlockPos controller, Direction facing, Direction roll) {
        double x = 0, y = 0, z = 0;
        for (BlockPos c : base(controller, facing, roll)) {
            x += c.getX() + 0.5;
            y += c.getY() + 0.5;
            z += c.getZ() + 0.5;
        }
        return new double[]{x / 4, y / 4, z / 4};
    }
}
