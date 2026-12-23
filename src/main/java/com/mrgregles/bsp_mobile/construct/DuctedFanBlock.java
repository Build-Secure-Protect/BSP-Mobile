package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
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
 * The Ducted Fan (MB-30j: D413 to D420; DS12 and DS33's T4 variant; a stand-in look until the hand-over: D142): the Lift
 * Rotor's T4, a fixed 5×5×1 square to its facing, this hub (the controller) in the middle and 24
 * {@link DuctedFanPartBlock} fillers round it (D415). It lifts along its facing as the Lift Rotor, so facing up the
 * flight computer shares it out and on a side face it pushes that way (D414), thinning with the air. Its blades turn
 * inside its duct, so nothing beyond its own blocks need be clear (D416). A Mobile Engine touching any of its 25 blocks,
 * but from its lifting side, turns it (D417), full with {@link #NEEDS} tiles, each at the plain rate, so its lift per
 * fuel is the rotor's (D413). Any block broken breaks the whole, dropping one. T4, a quarter tougher than the rotor (D419).
 */
public class DuctedFanBlock extends LiftRotorBlock {
    public static final int NEEDS = 6;
    /** The fillers' cells, slices 1 to 24, as steps along the fan's two edges from the hub. */
    static final int[][] SQUARE;

    static {
        List<int[]> out = new ArrayList<>();
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                if (i != 0 || j != 0) {
                    out.add(new int[]{i, j});
                }
            }
        }
        SQUARE = out.toArray(new int[0][]);
    }

    public DuctedFanBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(5.0F * 1.25F, 6.0F * 1.25F).sound(SoundType.METAL).noOcclusion()
                .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    }

    @Override
    public double lift() {
        return 1000 * MobileConfig.partsDuctedFanThrust();
    }

    @Override
    public int needs() {
        return NEEDS;
    }

    /** The 24 fillers' cells round the hub, slice 1 first. */
    public static List<BlockPos> square(BlockPos hub, Direction facing, Direction roll) {
        Direction[] e = edges(facing, roll);
        List<BlockPos> out = new ArrayList<>();
        for (int[] o : SQUARE) {
            out.add(hub.relative(e[0], o[0]).relative(e[1], o[1]));
        }
        return out;
    }

    /** The hub, then its 24 fillers. */
    @Override
    public List<BlockPos> cells(BlockPos controller, BlockState state) {
        return cells(controller, state.getValue(FACING), state.getValue(ROLL));
    }

    /** The hub, then its 24 fillers, for a facing and roll. */
    public List<BlockPos> cells(BlockPos controller, Direction facing, Direction roll) {
        List<BlockPos> out = new ArrayList<>();
        out.add(controller);
        out.addAll(square(controller, facing, roll));
        return out;
    }

    /** It lifts from its hub. */
    @Override
    public double[] centre(BlockPos controller, BlockState state) {
        return new double[]{controller.getX() + 0.5, controller.getY() + 0.5, controller.getZ() + 0.5};
    }

    /** Nothing beyond its own blocks: the duct holds its blades (D416). */
    @Override
    public List<BlockPos> swept(BlockPos controller, BlockState state) {
        return List.of();
    }

    /** Its fillers carry their mirrored slices (B206), so the hub keeps {@link #FLIP} false: the fan has no handedness. */
    @Override
    public BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return super.mirror(state, mirror).setValue(FLIP, false);
    }

    /** The engine tile that turns it (D417): the block behind the hub first, else any touching one of its 25 blocks but from its lifting side. */
    @Nullable
    @Override
    public BlockPos driver(BlockGetter level, BlockPos controller, BlockState state) {
        Direction f = state.getValue(FACING);
        BlockPos behind = controller.relative(f.getOpposite());
        if (level.getBlockState(behind).getBlock() instanceof EngineBlock) {
            return behind;
        }
        for (BlockPos c : cells(controller, f, state.getValue(ROLL))) {
            for (Direction d : Direction.values()) {
                if (d != f && level.getBlockState(c.relative(d)).getBlock() instanceof EngineBlock) {
                    return c.relative(d);
                }
            }
        }
        return null;
    }

    /** True when its 24 fillers' cells are free. */
    @Override
    public boolean fits(LevelReader level, BlockPos controller, Direction facing, Direction roll) {
        for (BlockPos c : square(controller, facing, roll)) {
            if (!FillerCells.free(level, c)) { // nobody standing there either (MB-30l)
                return false;
            }
        }
        return true;
    }

    @Override
    public void fill(Level level, BlockPos controller, Direction facing, Direction roll) {
        List<BlockPos> cells = square(controller, facing, roll);
        for (int i = 0; i < cells.size(); i++) {
            level.setBlock(cells.get(i), ModBlocks.MOBILE_DUCTED_FAN_PART.get().state(facing, roll, i + 1), Block.UPDATE_ALL);
        }
    }

    /** Sets a whole Ducted Fan down when it fits; for tests and commands. */
    public static boolean place(Level level, BlockPos hub, Direction facing, Direction roll) {
        return ModBlocks.MOBILE_DUCTED_FAN.get().set(level, hub, facing, roll);
    }

    /** True when every filler stands where it should. */
    public static boolean whole(LevelReader level, BlockPos hub, BlockState state) {
        for (BlockPos c : square(hub, state.getValue(FACING), state.getValue(ROLL))) {
            if (!level.getBlockState(c).is(ModBlocks.MOBILE_DUCTED_FAN_PART.get())) {
                return false;
            }
        }
        return true;
    }

    /** A filler went: if the square really misses one, the fan breaks and drops its item once (as the Lift Rotor). */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!whole(level, pos, state)) {
            level.destroyBlock(pos, WholeBreak.drops(level, pos)); // by damage's roll when damage broke a filler (B326, B30)
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            for (BlockPos c : square(pos, state.getValue(FACING), state.getValue(ROLL))) {
                if (level.getBlockState(c).is(ModBlocks.MOBILE_DUCTED_FAN_PART.get())) {
                    level.removeBlock(c, false);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
