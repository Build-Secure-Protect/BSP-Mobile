package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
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
 * The Firebox, T1 (MB-60c; D323, D329 to D333): a cast-iron stove that burns furnace fuel into the construct's energy
 * bus, 40 FE a tick a lit tile ({@code firebox.output}) for the fuel's furnace burn time. A lone tile is the Firebox;
 * tiles on a 2 x 2 base up to {@link #CAP_UP} tall join into the Boiler Firebox ({@link Grown}), which shares one fuel
 * slot (its controller's) and gets a quarter more FE from the same fuel ({@code firebox.boilerBonus}). A one-tile column
 * does not join: its tiles stay lone Fireboxes. It faces its placer (the doors); fuel goes in by hand through its screen,
 * or by hoppers and item pipes on any side but the doors. It burns only on an assembled construct whose bus has room,
 * and holds its fire while the bus is full (D330). {@code heat}: 0 cold, 1 low, 2 hot, 3 roaring (D331).
 */
public class FireboxBlock extends BaseEntityBlock implements Grown.Tile, EnergyBus.Machine {
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 3);
    /** The base is one tile or 2 x 2 (D323); the Boiler grows up to three tall (D121, T1). */
    public static final int CAP_BASE = 2, CAP_UP = 3;

    public FireboxBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.5F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .lightLevel(s -> s.getValue(HEAT) >= 2 ? 11 : s.getValue(HEAT) == 1 ? 5 : 0));
        registerDefaultState(stateDefinition.any().setValue(Grown.FACING, Direction.NORTH).setValue(Grown.ALONG, Grown.Place.SINGLE)
                .setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.UP, Grown.Place.SINGLE).setValue(Grown.FORMED, true).setValue(HEAT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Grown.FACING, Grown.ALONG, Grown.ACROSS, Grown.UP, Grown.FORMED, HEAT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(Grown.FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        return axis == Direction.Axis.Y ? CAP_UP : CAP_BASE;
    }

    @Override
    public boolean squareBase() {
        return true;
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        if (spot.alongSize() == 1 && spot.acrossSize() == 1 && spot.upSize() > 1) {
            // a one-tile column is no Boiler: its tiles stay lone Fireboxes
            return state.setValue(Grown.ALONG, Grown.Place.SINGLE).setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.UP, Grown.Place.SINGLE)
                    .setValue(Grown.FORMED, false);
        }
        return state.setValue(Grown.ALONG, spot.alongPlace()).setValue(Grown.ACROSS, spot.acrossPlace()).setValue(Grown.UP, spot.upPlace())
                .setValue(Grown.FORMED, true);
    }

    /** True for the tile that holds the box's fuel and burns for it: the front, left, bottom tile (a lone tile is its own). */
    public static boolean controller(BlockState s) {
        return s.getBlock() instanceof FireboxBlock && first(s.getValue(Grown.ALONG)) && first(s.getValue(Grown.ACROSS)) && first(s.getValue(Grown.UP));
    }

    private static boolean first(Grown.Place p) {
        return p == Grown.Place.SINGLE || p == Grown.Place.FIRST;
    }

    /** The controller of the box that holds {@code pos} ({@code pos} itself for a lone tile). */
    public static BlockPos controllerOf(Level level, BlockPos pos) {
        for (BlockPos p : Grown.box(level, pos)) {
            if (controller(level.getBlockState(p))) {
                return p;
            }
        }
        return pos;
    }

    /** After a box forms: the other tiles' fuel and fire go to the controller; what its slot cannot take drops. */
    @Override
    public void joined(Level level, List<BlockPos> cells) {
        if (level.isClientSide || cells.size() < 2) {
            return;
        }
        BlockPos ctrl = cells.stream().filter(p -> controller(level.getBlockState(p))).findFirst().orElse(null);
        if (ctrl == null || !(level.getBlockEntity(ctrl) instanceof FireboxBlockEntity c)) {
            return;
        }
        for (BlockPos p : cells) {
            if (!p.equals(ctrl) && !controller(level.getBlockState(p)) && level.getBlockEntity(p) instanceof FireboxBlockEntity other) {
                other.giveTo(c, level, p);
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
        if (gone && !level.isClientSide && level.getBlockEntity(pos) instanceof FireboxBlockEntity be) {
            Containers.dropContents(level, pos, be.contents()); // the fuel in this tile's slot
        }
        super.onRemove(state, level, pos, newState, moving);
        if (gone) {
            Grown.reformAround(level, this, pos); // D122: what is left joins again
        }
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && held.getItem() instanceof BlockItem) {
            return InteractionResult.PASS; // sneaking with a block: place it against the stove
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            BlockPos at = controllerOf(level, pos);
            if (Channels.lockedOut(level, at, sp)) {
                return InteractionResult.CONSUME; // only those the lock admits feed it or take its fuel (D176)
            }
            if (level.getBlockEntity(at) instanceof FireboxBlockEntity be) {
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
        return new FireboxBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlocks.MOBILE_FIREBOX_ENTITY.get(), FireboxBlockEntity::serverTick);
    }
}
