package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Air Propeller (MB-20b, DS28; D110, DR9; a stand-in look until the hand-over: D142): a hub block that sweeps a
 * disc ({@link #disc} blocks across: Light 3, Heavy 5) in the plane square to its {@code facing}. It pulls the
 * construct the way it faces (its spinner points away from the block it was placed on). A Mobile Engine it touches turns
 * it (the one behind it first); that engine pushes nothing of its own and burns for the propeller instead. Its thrust is
 * full with an engine of {@link #needs} tiles or more, and less with a smaller one; less again in thin air. It does not
 * turn without an engine, or while any block of its construct stands in its disc (DR9). Its channel is in its
 * blockstate, set with a dye or the Engineer's Wrench, as a jet's.
 * <p>
 * Tiers (MB-30a, D169, D200): the T2 pushes its own config figure (×1.5 the T1's by default) with the same engine, and
 * that engine burns its tile rate times {@link #burn} (the T2's thrust over the T1's), so the push per fuel holds; it is
 * a quarter tougher. {@code roll} (D203) is the way the part's top points when it faces up or down (the placer's
 * horizontal facing), north otherwise; it changes no push and is there for the blades' turn in the looks.
 */
public class AirPropellerBlock extends Block {
    public static final DirectionProperty FACING = DirectionalBlock.FACING;
    public static final DirectionProperty ROLL = DirectionProperty.create("roll", Direction.Plane.HORIZONTAL);
    private final boolean heavy;
    private final int tier;

    public AirPropellerBlock(boolean heavy) {
        this(heavy, 1);
    }

    public AirPropellerBlock(boolean heavy, int tier) {
        this(heavy, tier, Properties.of().mapColor(MapColor.METAL).strength(3.0F * tough(tier), 6.0F * tough(tier)).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops());
    }

    /** With its own properties: a family whose first tier is above T1 sets its own toughness (the Ducted Marine Propeller, MB-30h). */
    protected AirPropellerBlock(boolean heavy, int tier, Properties properties) {
        super(properties);
        this.heavy = heavy;
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ROLL, Direction.NORTH).setValue(Channels.PART_CHANNEL, Channels.HELM)
                .setValue(Steering.STEER, false).setValue(Steering.REV, false));
    }

    /** Health and strength rise by a quarter a tier (D169). */
    private static float tough(int tier) {
        return 1 + 0.25F * (tier - 1);
    }

    public boolean heavy() {
        return heavy;
    }

    /** Its tier: 1, or 2 for the T2 Air Propellers (MB-30a). */
    public int tier() {
        return tier;
    }

    /** The drive's kind for it (the Marine Propeller is the water's). */
    public Drive.Kind kind() {
        return Drive.Kind.PROPELLER;
    }

    /** The disc's width in blocks. */
    public int disc() {
        return heavy ? 5 : 3;
    }

    /** The engine tiles it takes for full thrust. */
    public int needs() {
        return heavy ? 2 : 1;
    }

    /** Full thrust at sea level, newtons. */
    public double thrust() {
        if (tier >= 2) {
            return 1000 * (heavy ? MobileConfig.partsPropellerHeavyT2Thrust() : MobileConfig.partsPropellerLightT2Thrust());
        }
        return 1000 * (heavy ? MobileConfig.partsPropellerHeavyThrust() : MobileConfig.partsPropellerLightThrust());
    }

    /**
     * What its engine burns a tile, against a tile's plain rate (D200): 1 at T1; above, its thrust over the T1's of its
     * size, so the push per fuel stays the T1's (D169).
     */
    public double burn() {
        if (tier < 2) {
            return 1;
        }
        double t1 = heavy ? MobileConfig.partsPropellerHeavyThrust() : MobileConfig.partsPropellerLightThrust();
        return t1 <= 0 ? 1 : thrust() / (1000 * t1);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ROLL, Channels.PART_CHANNEL, Steering.STEER, Steering.REV);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return facing(defaultBlockState(), ctx.getClickedFace(), ctx.getHorizontalDirection());
    }

    /** The state facing {@code facing}, its roll {@code roll} when it faces up or down, else north (D203). */
    public static BlockState facing(BlockState state, Direction facing, Direction roll) {
        return state.setValue(FACING, facing).setValue(ROLL, facing.getAxis().isVertical() && roll.getAxis().isHorizontal() ? roll : Direction.NORTH);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Channels.dye(level, pos, state, player, player.getItemInHand(hand));
    }

    private static final VoxelShape[] SHAPES = new VoxelShape[2];

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int i = heavy ? 1 : 0;
        if (SHAPES[i] == null) {
            SHAPES[i] = heavy ? Block.box(2, 2, 2, 14, 14, 14) : Block.box(3, 3, 3, 13, 13, 13);
        }
        return SHAPES[i];
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return facing(state, rotation.rotate(state.getValue(FACING)), rotation.rotate(state.getValue(ROLL)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return facing(state, mirror.mirror(state.getValue(FACING)), mirror.mirror(state.getValue(ROLL)));
    }

    /** The Mobile Engine tile that turns the propeller at {@code pos}: the block behind it, else any other it touches but its front. */
    @Nullable
    public static BlockPos driver(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof DuctedMarinePropellerBlock) {
            return DuctedMarinePropellerBlock.ringDriver(level, pos, state); // an engine touching any block of its ring (D400)
        }
        if (state.getBlock() instanceof AzimuthPodBlock) {
            return AzimuthPodBlock.podDriver(level, pos, state); // an engine touching the mount, or the pod but its front (D406)
        }
        Direction f = state.getValue(FACING);
        BlockPos behind = pos.relative(f.getOpposite());
        if (level.getBlockState(behind).getBlock() instanceof EngineBlock) {
            return behind;
        }
        for (Direction d : Direction.values()) {
            if (d != f && d != f.getOpposite() && level.getBlockState(pos.relative(d)).getBlock() instanceof EngineBlock) {
                return pos.relative(d);
            }
        }
        return null;
    }

    /** The engine tiles turning it (the driver's whole engine), or none. */
    public static List<BlockPos> engine(Level level, BlockPos pos, BlockState state) {
        BlockPos d = driver(level, pos, state);
        return d == null ? List.of() : Grown.box(level, d);
    }

    /** The cells its disc sweeps besides its hub: a round disc of its width, square to its facing. */
    public List<BlockPos> sweep(BlockPos pos, Direction facing) {
        int r = (disc() - 1) / 2;
        Direction a = facing.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
        Direction b = facing.getAxis() == Direction.Axis.Y ? Direction.EAST : facing.getClockWise();
        List<BlockPos> out = new ArrayList<>();
        for (int i = -r; i <= r; i++) {
            for (int j = -r; j <= r; j++) {
                if ((i != 0 || j != 0) && i * i + j * j <= r * r + r) {
                    out.add(pos.relative(a, i).relative(b, j));
                }
            }
        }
        return out;
    }

    /**
     * True when nothing stands in its disc (DR9): every swept cell is air or something a placement would replace. The
     * engine turning it does not count (D163): an engine beside the hub sits in a 3- or 5-wide disc's ring.
     */
    public boolean clear(BlockGetter level, BlockPos pos, BlockState state) {
        java.util.Set<BlockPos> own = level instanceof Level l ? new java.util.HashSet<>(engine(l, pos, state)) : java.util.Set.of();
        for (BlockPos c : sweep(pos, state.getValue(FACING))) {
            BlockState s = level.getBlockState(c);
            if (!s.isAir() && !s.canBeReplaced() && !own.contains(c)) {
                return false;
            }
        }
        return true;
    }

    /** Its share of full thrust here: 0 without an engine or with its disc blocked, else the engine's tiles against what it needs (at most 1). */
    public double share(Level level, BlockPos pos, BlockState state) {
        List<BlockPos> engine = engine(level, pos, state);
        if (engine.isEmpty() || !clear(level, pos, state)) {
            return 0;
        }
        return Math.min(1, (double) engine.size() / needs());
    }
}
