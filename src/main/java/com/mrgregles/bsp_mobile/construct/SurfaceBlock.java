package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * A control surface, T1 (MB-40a, MB-40b; D116: a block per job): it swings with the helm's keys and turns the
 * construct by the air it meets ({@link Surfaces}). Its {@link Job} says which keys and which axis: the Rudder turns
 * left and right with A and D (D240 to D248), the Elevator pitches the nose with space and V (D249 to D256), the
 * Aileron banks it with A and D (D257 to D263), the Flap lowers with its dye channel for lift and drag (D264 to D270,
 * its channel in every tile's {@link SurfaceEntity}, the same across its box). Tiles join
 * along the hinge line up to {@link #HINGE} and up to {@link #DEEP} deep (DR19's id list). {@code facing} points toward
 * the trailing edge, the way its placer looked. A rudder stands {@code upright} (the hinge line vertical) and an
 * elevator lies flat (the hinge line across); placed sneaking, each takes the other stance and keeps its job (D245,
 * D253). Its own frame: {@code along} the hinge line (from the bottom, or from the left when flat), {@code across} the
 * depth ({@code first} the trailing edge, {@code last} the hinge). Every tile keeps a {@link SurfaceEntity}; the box's
 * controller carries the swing for the clients (D244).
 *
 * <p>The T2 to T4 of each job (MB-40j, D379 to D382) are its own blocks ({@link #tier(Job, int)}): by Stream L's tier
 * rule (D278) half the T1's force again a tier, a hinge line one block longer a tier, a quarter more health a tier; the
 * same swing, lowering and bank. Tiles join only tiles of their own block, so the tiers never join.
 */
public class SurfaceBlock extends PartBlock implements EntityBlock, Grown.Tile {
    /** What a surface does: its part kind, whether it stands by default, and its force a tile from the config. */
    public enum Job {
        RUDDER(Drive.Kind.RUDDER, true), ELEVATOR(Drive.Kind.ELEVATOR, false), AILERON(Drive.Kind.AILERON, false), FLAP(Drive.Kind.FLAP, false);

        public final Drive.Kind kind;
        public final boolean upright;

        Job(Drive.Kind kind, boolean upright) {
            this.kind = kind;
            this.upright = upright;
        }

        /** One T1 tile's force at full swing, newtons for each (block a second) squared of airspeed at sea level (D246, D254). */
        public double force() {
            return force(1);
        }

        /** One tile's force at full swing at a tier (D379); a flap's is its lift, its drag riding the command as one share of it (D268). */
        public double force(int tier) {
            return switch (this) {
                case RUDDER -> switch (tier) {
                    case 4 -> MobileConfig.partsRudderT4Force();
                    case 3 -> MobileConfig.partsRudderT3Force();
                    case 2 -> MobileConfig.partsRudderT2Force();
                    default -> MobileConfig.partsRudderForce();
                };
                case ELEVATOR -> switch (tier) {
                    case 4 -> MobileConfig.partsElevatorT4Force();
                    case 3 -> MobileConfig.partsElevatorT3Force();
                    case 2 -> MobileConfig.partsElevatorT2Force();
                    default -> MobileConfig.partsElevatorForce();
                };
                case AILERON -> switch (tier) {
                    case 4 -> MobileConfig.partsAileronT4Force();
                    case 3 -> MobileConfig.partsAileronT3Force();
                    case 2 -> MobileConfig.partsAileronT2Force();
                    default -> MobileConfig.partsAileronForce();
                };
                case FLAP -> switch (tier) {
                    case 4 -> MobileConfig.partsFlapT4Lift();
                    case 3 -> MobileConfig.partsFlapT3Lift();
                    case 2 -> MobileConfig.partsFlapT2Lift();
                    default -> MobileConfig.partsFlapLift();
                };
            };
        }
    }

    public static final BooleanProperty UPRIGHT = WingBlock.UPRIGHT;
    /** T1's caps: the hinge line's length and the depth (D246). */
    public static final int HINGE = 3, DEEP = 2;
    private static final VoxelShape FLAT = Block.box(0, 6, 0, 16, 10, 16), ALONG_X = Block.box(0, 0, 6, 16, 16, 10), ALONG_Z = Block.box(6, 0, 0, 10, 16, 16);

    private final Job job;
    private final int tier;

    public SurfaceBlock(Job job) {
        super(Kind.SURFACE);
        this.job = job;
        this.tier = 1;
        defaults();
    }

    private SurfaceBlock(Job job, int tier, Properties properties) {
        super(Kind.SURFACE, properties);
        this.job = job;
        this.tier = tier;
        defaults();
    }

    /** A job's T2, T3 or T4: a quarter more health a tier than the T1's 50 (D379: hardness 4.25, 5.5, 6.75). */
    public static SurfaceBlock tier(Job job, int tier) {
        float hardness = 3.0F + 1.25F * (tier - 1), resistance = 6.0F + 1.5F * (tier - 1);
        return new SurfaceBlock(job, tier, Properties.of().mapColor(net.minecraft.world.level.material.MapColor.METAL).strength(hardness, resistance)
                .sound(net.minecraft.world.level.block.SoundType.METAL).requiresCorrectToolForDrops());
    }

    private void defaults() {
        registerDefaultState(stateDefinition.any().setValue(Grown.FACING, Direction.NORTH).setValue(UPRIGHT, job.upright)
                .setValue(Grown.ALONG, Grown.Place.SINGLE).setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.FORMED, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Grown.FACING, UPRIGHT, Grown.ALONG, Grown.ACROSS, Grown.FORMED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        boolean sneaking = ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown();
        return defaultBlockState().setValue(Grown.FACING, ctx.getHorizontalDirection()).setValue(UPRIGHT, job.upright != sneaking);
    }

    public Job job() {
        return job;
    }

    public int tier() {
        return tier;
    }

    /** The hinge line's longest, by tier (D246 at T1; D379: one block more a tier). */
    public int hinge() {
        return HINGE + tier - 1;
    }

    /** A flap takes a channel from a dye, the whole box at once (D265); the other surfaces follow the helm. */
    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
                                                     net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        return job == Job.FLAP ? Channels.dye(level, pos, state, player, player.getItemInHand(hand)) : net.minecraft.world.InteractionResult.PASS;
    }

    /** A flap's box agrees on one channel when it forms (as a balloon's). */
    @Override
    public void joined(Level level, List<BlockPos> cells) {
        if (job == Job.FLAP) {
            PartChannelEntity.agree(level, cells);
        }
    }

    /** One tile's force at full swing, newtons for each (block a second) squared of airspeed at sea level. */
    public double forcePerTile() {
        return job.force(tier);
    }

    /** The box's controller (DR19): its {@code first} (or {@code single}) tile along and across; the first cell if none is. */
    public static BlockPos controller(Level level, List<BlockPos> cells) {
        for (BlockPos q : cells) {
            BlockState s = level.getBlockState(q);
            if (s.getBlock() instanceof SurfaceBlock && start(s.getValue(Grown.ALONG)) && start(s.getValue(Grown.ACROSS))) {
                return q;
            }
        }
        return cells.get(0);
    }

    private static boolean start(Grown.Place p) {
        return p == Grown.Place.SINGLE || p == Grown.Place.FIRST;
    }

    /** Tiles join only with the same facing and the same stance: one hinge line, one trailing edge. */
    @Override
    public boolean joins(BlockState a, BlockState b) {
        return a.getValue(UPRIGHT) == b.getValue(UPRIGHT) && a.getValue(Grown.FACING) == b.getValue(Grown.FACING);
    }

    /** Its facing decides its shape: a box keeps its tiles' facing. */
    @Override
    public boolean turns(BlockState state) {
        return false;
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        if (axis == facing.getAxis()) {
            return DEEP;
        }
        boolean upright = state.getValue(UPRIGHT);
        if (axis == Direction.Axis.Y) {
            return upright ? hinge() : 1; // flat: one tile thick
        }
        return upright ? 1 : hinge(); // upright: one tile thick across its plane
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        Grown.Place hinge = state.getValue(UPRIGHT) ? spot.upPlace() : spot.acrossPlace();
        return state.setValue(Grown.ALONG, hinge).setValue(Grown.ACROSS, spot.alongPlace()).setValue(Grown.FORMED, true);
    }

    /** The rudder's own frame: the depth (across) from the trailing edge, the hinge line (along) from the bottom, or from the left when flat. */
    @Override
    public net.minecraft.world.level.block.state.properties.EnumProperty<Grown.Place> placeToward(BlockState state, Direction toward) {
        Direction f = state.getValue(Grown.FACING);
        if (toward == f) {
            return Grown.ACROSS;
        }
        if (state.getValue(UPRIGHT) ? toward == Direction.DOWN : toward == f.getCounterClockWise()) {
            return Grown.ALONG;
        }
        return null;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!state.getValue(UPRIGHT)) {
            return FLAT;
        }
        return state.getValue(Grown.FACING).getAxis() == Direction.Axis.Z ? ALONG_Z : ALONG_X;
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
        // a flat rudder's hinge line runs left to right, so a mirror reads it from the other end
        BlockState s = state.setValue(Grown.FACING, mirror.mirror(state.getValue(Grown.FACING)));
        return state.getValue(UPRIGHT) ? s : s.setValue(Grown.ALONG, state.getValue(Grown.ALONG).flipped());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SurfaceEntity(pos, state);
    }
}
