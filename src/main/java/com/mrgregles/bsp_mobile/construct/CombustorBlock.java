package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Combustor, T2 and T3 (MB-60d; D324, D334 to D341): a finned column that burns tank fuel into the construct's
 * energy bus. Fuel reaches it as it reaches engines: any cell touching a Fuel Line or a tank joins that network. A cell
 * burns up to 20 worth a second at T2 (30 at T3) for 100 FE a worth ({@code combustor.*}): 100 FE a tick at T2, 150 at
 * T3, a quarter better than an engine burning the fuel itself. Cells side by side across its front join into a
 * Combustion Bank, up to {@link #cap} long ({@link Grown}, across only); a T2 cell never joins a T3 one. Each second it
 * burns only what the bus has room for, so it throttles as the bus fills, down to its pilot when it is full (D338).
 * {@code burn}: 0 off, 1 pilot, 2 burning, 3 at its most.
 */
public class CombustorBlock extends BaseEntityBlock implements Grown.Tile, EnergyBus.Machine {
    public static final IntegerProperty BURN = IntegerProperty.create("burn", 0, 3);
    private final int tier;

    public CombustorBlock(int tier) {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.5F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .lightLevel(s -> s.getValue(BURN) >= 2 ? 7 : s.getValue(BURN) == 1 ? 3 : 0));
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(Grown.FACING, Direction.NORTH).setValue(Grown.ACROSS, Grown.Place.SINGLE)
                .setValue(Grown.FORMED, true).setValue(BURN, 0));
    }

    public int tier() {
        return tier;
    }

    /** The longest bank: 5 cells at T2, 7 at T3 (D121, D336). */
    public int cap() {
        return tier >= 3 ? 7 : 5;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Grown.FACING, Grown.ACROSS, Grown.FORMED, BURN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(Grown.FACING, ctx.getHorizontalDirection().getOpposite());
    }

    /** A bank grows across its front only. */
    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        return axis == facing.getCounterClockWise().getAxis() ? cap() : 1;
    }

    @Override
    public boolean turns(BlockState state) {
        return false; // its facing decides which way it grows
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        return state.setValue(Grown.ACROSS, spot.acrossPlace()).setValue(Grown.FORMED, true);
    }

    /** True for the cell that burns for the bank: its left end (a lone cell is its own). */
    public static boolean controller(BlockState s) {
        return s.getBlock() instanceof CombustorBlock && (s.getValue(Grown.ACROSS) == Grown.Place.SINGLE || s.getValue(Grown.ACROSS) == Grown.Place.FIRST);
    }

    /** The controller of the bank that holds {@code pos}. */
    public static BlockPos controllerOf(Level level, BlockPos pos) {
        for (BlockPos p : Grown.box(level, pos)) {
            if (controller(level.getBlockState(p))) {
                return p;
            }
        }
        return pos;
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
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown() && player.getItemInHand(hand).getItem() instanceof BlockItem) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            BlockPos at = controllerOf(level, pos);
            if (level.getBlockEntity(at) instanceof CombustorBlockEntity be) {
                NetworkHooks.openScreen(sp, be, buf -> buf.writeBlockPos(at));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
        return state.setValue(Grown.FACING, mirror.mirror(state.getValue(Grown.FACING))).setValue(Grown.ACROSS, state.getValue(Grown.ACROSS).flipped());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CombustorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlocks.MOBILE_COMBUSTOR_ENTITY.get(), CombustorBlockEntity::serverTick);
    }
}
