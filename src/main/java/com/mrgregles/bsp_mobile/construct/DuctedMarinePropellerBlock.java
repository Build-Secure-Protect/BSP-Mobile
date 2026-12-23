package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Ducted Marine Propeller (MB-30h: D238, D239, D400 to D404; DS30's T3 variant; a stand-in look until
 * the hand-over: D142): a Large Marine Propeller's hub, this controller, inside a fixed 3×3 ring of eight
 * {@link DuctedMarinePropellerPartBlock} fillers square to its facing. Its blades turn inside its own ring, so it needs no
 * clear disc beyond it (D239); a Mobile Engine touching any of its nine blocks turns it (D400), full with {@link #NEEDS}
 * tiles, each burning the plain rate, so its push per fuel is the Large's (D238). It pushes by how deep its hub lies in
 * the water, as every marine propeller. Its look (Cast Bronze or Scimitar) is the hub's block entity, switched with the
 * wrench from any block of the ring (D401). A ring block broken breaks the whole, dropping one. T3, a quarter tougher than
 * the Large (D403).
 */
public class DuctedMarinePropellerBlock extends MarinePropellerBlock {
    public static final int NEEDS = 3;
    /** The ring's cells, slices 1 to 8, as steps along the ring's two edges from the hub. */
    static final int[][] RING = {{-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}};

    public DuctedMarinePropellerBlock() {
        super(true, 3, Properties.of().mapColor(MapColor.METAL).strength(3.0F * 1.25F, 6.0F * 1.25F).sound(SoundType.METAL).noOcclusion()
                .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    }

    @Override
    public double thrust() {
        return 1000 * MobileConfig.partsMarineDuctedThrust();
    }

    @Override
    public int needs() {
        return NEEDS;
    }

    @Override
    public int disc() {
        return 3;
    }

    /** Its engine burns the plain rate a tile (D238). */
    @Override
    public double burn() {
        return 1;
    }

    /** Nothing beyond its own ring: the duct holds its blades (D239). */
    @Override
    public List<BlockPos> sweep(BlockPos pos, Direction facing) {
        return List.of();
    }

    /** The ring's two edges: up and the facing's clockwise side, or the roll and its clockwise side when it faces up or down. */
    static Direction[] edges(Direction facing, Direction roll) {
        if (facing.getAxis().isVertical()) {
            return new Direction[]{roll, roll.getClockWise()};
        }
        return new Direction[]{Direction.UP, facing.getClockWise()};
    }

    /** The ring's eight cells round the hub, slice 1 first. */
    public static List<BlockPos> ring(BlockPos hub, Direction facing, Direction roll) {
        Direction[] e = edges(facing, roll);
        List<BlockPos> out = new ArrayList<>();
        for (int[] o : RING) {
            out.add(hub.relative(e[0], o[0]).relative(e[1], o[1]));
        }
        return out;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = super.getStateForPlacement(ctx);
        return state != null && fits(ctx.getLevel(), ctx.getClickedPos(), state) ? state : null;
    }

    /** True when the ring's eight cells are free. */
    public boolean fits(LevelReader level, BlockPos hub, BlockState state) {
        for (BlockPos c : ring(hub, state.getValue(FACING), state.getValue(ROLL))) {
            if (!FillerCells.free(level, c)) { // nobody standing there either (MB-30l)
                return false;
            }
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        fill(level, pos, state);
    }

    private static void fill(Level level, BlockPos hub, BlockState state) {
        List<BlockPos> cells = ring(hub, state.getValue(FACING), state.getValue(ROLL));
        for (int i = 0; i < cells.size(); i++) {
            level.setBlock(cells.get(i), ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_PART.get().state(state.getValue(FACING), state.getValue(ROLL), i + 1), Block.UPDATE_ALL);
        }
    }

    /** Sets a whole Ducted Marine Propeller down when it fits; for tests and commands. */
    public static boolean place(Level level, BlockPos hub, Direction facing, Direction roll) {
        DuctedMarinePropellerBlock block = ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED.get();
        BlockState state = facing(block.defaultBlockState(), facing, roll);
        if (!block.fits(level, hub, state)) {
            return false;
        }
        level.setBlock(hub, state, Block.UPDATE_ALL);
        fill(level, hub, state);
        return true;
    }

    /** True when every ring block stands where it should. */
    public static boolean whole(LevelReader level, BlockPos hub, BlockState state) {
        for (BlockPos c : ring(hub, state.getValue(FACING), state.getValue(ROLL))) {
            if (!level.getBlockState(c).is(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_PART.get())) {
                return false;
            }
        }
        return true;
    }

    /** A ring block went: if the ring really misses one, the propeller breaks and drops its item once (as the Lift Rotor). */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!whole(level, pos, state)) {
            level.destroyBlock(pos, WholeBreak.drops(level, pos)); // by damage's roll when damage broke a filler (B326, B30)
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            for (BlockPos c : ring(pos, state.getValue(FACING), state.getValue(ROLL))) {
                if (level.getBlockState(c).is(ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED_PART.get())) {
                    level.removeBlock(c, false);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** The Mobile Engine tile that turns it: the block behind the hub first, else any touching one of its nine blocks, from any side (D400; B204). */
    @Nullable
    static BlockPos ringDriver(BlockGetter level, BlockPos hub, BlockState state) {
        Direction f = state.getValue(FACING);
        BlockPos behind = hub.relative(f.getOpposite());
        if (level.getBlockState(behind).getBlock() instanceof EngineBlock) {
            return behind;
        }
        List<BlockPos> cells = new ArrayList<>();
        cells.add(hub);
        cells.addAll(ring(hub, f, state.getValue(ROLL)));
        for (BlockPos c : cells) {
            for (Direction d : Direction.values()) {
                if (level.getBlockState(c.relative(d)).getBlock() instanceof EngineBlock) {
                    return c.relative(d);
                }
            }
        }
        return null;
    }
}
