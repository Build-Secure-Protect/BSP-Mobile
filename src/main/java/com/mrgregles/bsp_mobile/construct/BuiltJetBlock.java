package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/**
 * The Built Jet, T3 (MB-20h, DS23, DS11, DR4; D152; a stand-in look until the hand-over: D142): jet tiles that join into
 * a box up to {@link #LENGTH} long and {@link #WIDE} across each way ({@code along} the length, {@code across}, {@code up};
 * DS21). It faces as a jet ({@code facing} the exhaust's side, {@code roll} its top for a vertical jet) and pushes the
 * other way. Each tile takes its stage from its place along the jet (DS23): 2 long, an intake and a turbine with a
 * Combustion Chamber installed ({@code chamber}, the item used on the jet); 3 long, intake, combustion, turbine; 4 and
 * more, a nozzle at the exhaust and more combustion. Each tile pushes {@code parts.builtJetThrust} and burns
 * {@code fuel.builtJetRate}; a jet 1 long, or 2 long without its chamber, pushes nothing. Its channel, STEER and REV
 * are the whole jet's. Breaking it gives its tiles back, and its chamber once.
 * <p>
 * The T4 (MB-30d, D216 to D221) is its own block, so a T3 tile never joins a T4 tile: each tile pushes and burns its own
 * figures ({@code parts.builtJetT4Thrust}, {@code fuel.builtJetT4Rate}), its caps are a block longer and wider, it is a
 * quarter tougher, and the same Combustion Chamber fits it.
 */
public class BuiltJetBlock extends Block implements EntityBlock, Grown.Tile, Steering.Switched {
    public enum Stage implements StringRepresentable {
        INTAKE, COMBUSTION, TURBINE, NOZZLE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    public static final BooleanProperty CHAMBER = BooleanProperty.create("chamber");
    /** The longest and the widest at T3. */
    public static final int LENGTH = 6, WIDE = 3;
    private final int tier;

    public BuiltJetBlock() {
        this(3);
    }

    /** A Built Jet of a tier: 3, or 4 (MB-30d). */
    public BuiltJetBlock(int tier) {
        super(Properties.of().mapColor(MapColor.METAL).strength(4.0F * (1 + 0.25F * (tier - 3)), 6.0F * (1 + 0.25F * (tier - 3))).sound(SoundType.METAL)
                .noOcclusion().requiresCorrectToolForDrops());
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(JetBlock.FACING, Direction.NORTH).setValue(JetBlock.ROLL, Direction.NORTH)
                .setValue(Grown.ALONG, Grown.Place.SINGLE).setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.UP, Grown.Place.SINGLE)
                .setValue(Grown.FORMED, true).setValue(STAGE, Stage.INTAKE).setValue(CHAMBER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(JetBlock.FACING, JetBlock.ROLL, Grown.ALONG, Grown.ACROSS, Grown.UP, Grown.FORMED, STAGE, CHAMBER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getNearestLookingDirection();
        Direction roll = facing.getAxis().isVertical() ? ctx.getHorizontalDirection() : Direction.NORTH;
        return defaultBlockState().setValue(JetBlock.FACING, facing).setValue(JetBlock.ROLL, roll);
    }

    /** The jet's top: up for a level jet, its roll for an upright one. */
    static Direction top(BlockState s) {
        Direction f = s.getValue(JetBlock.FACING);
        return f.getAxis().isVertical() ? s.getValue(JetBlock.ROLL) : Direction.UP;
    }

    /** Its frame: the front the exhaust's side (along's first), its bottom under its top, its left from the two. */
    @Override
    public Grown.Frame frame(BlockState state) {
        Direction f = state.getValue(JetBlock.FACING), up = top(state);
        var x = up.getNormal().cross(f.getNormal());
        Direction left = Direction.fromDelta(x.getX(), x.getY(), x.getZ());
        return new Grown.Frame(f, left == null ? f.getClockWise(Direction.Axis.Y) : left, up.getOpposite());
    }

    @Override
    public boolean joins(BlockState a, BlockState b) {
        return a.getValue(JetBlock.FACING) == b.getValue(JetBlock.FACING) && top(a) == top(b);
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        int more = tier - 3; // a block longer and wider a tier (D216)
        return axis == state.getValue(JetBlock.FACING).getAxis() ? LENGTH + more : WIDE + more;
    }

    /** Its tier: 3, or 4 (MB-30d). */
    public int tier() {
        return tier;
    }

    /** One tile's full thrust at its tier, newtons (D216). */
    public double tileThrust() {
        return tier >= 4 ? 1000 * MobileConfig.partsBuiltJetT4Thrust() : thrust();
    }

    /** One tile's burn at its tier, worth a second (D216). */
    public double rate() {
        return tier >= 4 ? MobileConfig.fuelBuiltJetT4Rate() : MobileConfig.fuelBuiltJetRate();
    }

    /** A tile's stage from its place: {@code fromIntake} 0 at the intake end of a jet {@code length} long. */
    public static Stage stage(int fromIntake, int length) {
        if (fromIntake == 0 || length < 2) {
            return Stage.INTAKE;
        }
        if (length <= 3) {
            return fromIntake == length - 1 ? Stage.TURBINE : Stage.COMBUSTION;
        }
        return fromIntake == length - 1 ? Stage.NOZZLE : fromIntake == length - 2 ? Stage.TURBINE : Stage.COMBUSTION;
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        int fromIntake = spot.alongSize() - 1 - spot.along();
        return state.setValue(Grown.ALONG, spot.alongPlace()).setValue(Grown.ACROSS, spot.acrossPlace()).setValue(Grown.UP, spot.upPlace())
                .setValue(Grown.FORMED, true).setValue(STAGE, stage(fromIntake, spot.alongSize()));
    }

    /**
     * The jet takes the channel and switches most of its tiles had. It holds a chamber when the tile the chamber sits in is
     * one of its tiles (B27): a jet split by a reform gives the chamber to one piece only, never to every piece that had a
     * chambered tile. Two chambered jets joined into one give the second chamber back as an item. A save from before the
     * seat was kept (chambered tiles with no seat and none marked as carrying one) seats it in the jet as it stands.
     */
    @Override
    public void joined(Level level, List<BlockPos> cells) {
        PartChannelEntity.agree(level, cells);
        Steering.agree(level, cells);
        List<BlockPos> seats = new java.util.ArrayList<>();
        boolean carried = false, legacy = false;
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (!s.is(this)) {
                continue;
            }
            byte mark = level.getBlockEntity(p) instanceof PartChannelEntity.BuiltJet be ? be.chamber() : PartChannelEntity.BuiltJet.NONE;
            if (mark == PartChannelEntity.BuiltJet.SEAT) {
                seats.add(p);
            } else if (mark == PartChannelEntity.BuiltJet.CARRIES) {
                carried = true;
            } else if (s.getValue(CHAMBER)) {
                legacy = true;
            }
        }
        if (seats.size() > 1 && !level.isClientSide) {
            seats.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
            for (BlockPos extra : seats.subList(1, seats.size())) {
                if (level.getBlockEntity(extra) instanceof PartChannelEntity.BuiltJet be) {
                    be.setChamber(PartChannelEntity.BuiltJet.NONE);
                }
                Block.popResource(level, extra, new ItemStack(com.mrgregles.bsp_mobile.registry.ModBlocks.MOBILE_COMBUSTION_CHAMBER.get()));
            }
        }
        setChamber(level, cells, !seats.isEmpty() || (legacy && !carried));
    }

    static void setChamber(Level level, List<BlockPos> cells, boolean on) {
        setChamber(level, cells, on, 2 | 16);
    }

    /**
     * Sets the chamber on a jet's tiles; {@code flags} 3 tells the neighbours (the construct then gathers again). On, the
     * chamber's seat stays where it is, or goes to the jet's lowest tile when it has none yet; every other tile carries it
     * (B27). Off, no tile holds it.
     */
    public static void setChamber(Level level, List<BlockPos> cells, boolean on, int flags) {
        BlockPos seat = null;
        if (on) {
            for (BlockPos p : cells) {
                if (level.getBlockEntity(p) instanceof PartChannelEntity.BuiltJet be && be.chamber() == PartChannelEntity.BuiltJet.SEAT) {
                    seat = p;
                    break;
                }
            }
            if (seat == null) {
                seat = cells.stream().filter(p -> level.getBlockState(p).getBlock() instanceof BuiltJetBlock)
                        .min(java.util.Comparator.comparingLong(BlockPos::asLong)).orElse(null);
            }
        }
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof BuiltJetBlock)) {
                continue;
            }
            if (s.getValue(CHAMBER) != on) {
                level.setBlock(p, s.setValue(CHAMBER, on), flags);
            }
            if (level.getBlockEntity(p) instanceof PartChannelEntity.BuiltJet be) {
                be.setChamber(!on ? PartChannelEntity.BuiltJet.NONE : p.equals(seat) ? PartChannelEntity.BuiltJet.SEAT : PartChannelEntity.BuiltJet.CARRIES);
            }
        }
    }

    /** The jet's length along its facing (the box's tiles that way). */
    public static int length(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        Direction.Axis a = s.getValue(JetBlock.FACING).getAxis();
        List<BlockPos> box = Grown.box(level, pos);
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (BlockPos p : box) {
            int v = p.get(a);
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        return hi - lo + 1;
    }

    /** True when the jet the tile belongs to pushes: 3 long or more, or 2 long with its chamber. */
    public static boolean works(Level level, BlockPos pos, BlockState state) {
        int length = length(level, pos);
        return length >= 3 || (length == 2 && state.getValue(CHAMBER));
    }

    /** One T3 tile's full thrust, newtons ({@link #tileThrust} for a tile of any tier). */
    public static double thrust() {
        return 1000 * MobileConfig.partsBuiltJetThrust();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Channels.dye(level, pos, state, player, player.getItemInHand(hand));
    }

    /** Broken with drops: the jet's chamber comes back once, and the rest of the jet no longer holds it. */
    @Override
    public void spawnAfterBreak(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool, boolean xp) {
        super.spawnAfterBreak(state, level, pos, tool, xp);
        if (state.getValue(CHAMBER)) {
            Block.popResource(level, pos, new ItemStack(com.mrgregles.bsp_mobile.registry.ModBlocks.MOBILE_COMBUSTION_CHAMBER.get()));
            for (Direction d : Direction.values()) {
                BlockPos n = pos.relative(d);
                if (level.getBlockState(n).is(this) && level.getBlockState(n).getValue(CHAMBER)) {
                    setChamber(level, Grown.box(level, n), false);
                }
            }
            if (level.getBlockState(pos).is(this)) {
                setChamber(level, Grown.box(level, pos), false);
            }
        }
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
            if (state.getValue(CHAMBER) && !level.isClientSide) {
                // the chamber leaves with the tile, however it went (MB-22a): what is left of the jet holds none, so a break
                // that drops nothing cannot leave two chambered halves; spawnAfterBreak gives the item back when drops apply
                for (Direction d : Direction.values()) {
                    BlockPos n = pos.relative(d);
                    if (level.getBlockState(n).is(this)) {
                        setChamber(level, Grown.box(level, n), false);
                    }
                }
            }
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
        return new PartChannelEntity.BuiltJet(pos, state);
    }
}
