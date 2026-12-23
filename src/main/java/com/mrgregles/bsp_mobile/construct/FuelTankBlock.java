package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/**
 * The Mobile Fuel Tank, T1 (MB-15h, D92; grown since MB-17b, D120 to D124): a drum holding eight buckets of one fuel
 * a tile, filled and emptied with buckets or any mod's pipes. Tanks side by side join into one drum on a square base,
 * up to {@link #CAP} tiles each way (D121), as {@link Grown} lays out; the whole drum fills from the bottom and empties
 * from the top through any of its tiles. It faces its placer (the sight glass's side), and {@code window} marks the
 * glass's column: the front, in the middle across. Joined to engines and jets through Fuel Lines (or touching them), it
 * feeds them. Its level and fuel reach the client by the state sync, not blockstate.
 * <p>
 * T2 to T4 (MB-60g, D356) are the same drum: each tier holds more a tile ({@code fuel.tankTierCapacity}), grows a side
 * longer ({@link #cap(int)}: 3, 4, 5, 6) and is harder, so it has more health (50, 65, 80, 100). Tiers never join one
 * another: {@link Grown} joins only the same block. Leaking and bursting are the T1's.
 */
public class FuelTankBlock extends BaseEntityBlock implements Grown.Tile, FuelStore {
    public static final BooleanProperty WINDOW = BooleanProperty.create("window");
    /** The longest side at T1 (D121). */
    public static final int CAP = 3;
    /** Hardness by tier, for health 20 plus 10 a point (D356): 50, 65, 80, 100. */
    private static final float[] HARDNESS = {3.0F, 4.5F, 6.0F, 8.0F};
    private final int tier;

    public FuelTankBlock() {
        this(1);
    }

    public FuelTankBlock(int tier) {
        super(Properties.of().mapColor(MapColor.METAL).strength(HARDNESS[Math.max(1, Math.min(4, tier)) - 1], 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops());
        this.tier = Math.max(1, Math.min(4, tier));
        registerDefaultState(stateDefinition.any().setValue(Grown.FACING, Direction.NORTH).setValue(Grown.ALONG, Grown.Place.SINGLE)
                .setValue(Grown.ACROSS, Grown.Place.SINGLE).setValue(Grown.UP, Grown.Place.SINGLE).setValue(Grown.FORMED, true).setValue(WINDOW, true));
    }

    public int tier() {
        return tier;
    }

    /** The longest side of a drum at {@code tier} (D121, D356): 3 at T1, one more a tier. */
    public static int cap(int tier) {
        return CAP + Math.max(0, Math.min(4, tier) - 1);
    }

    /** A tile's capacity, millibuckets, by the tank block it is (the Pressure Sphere's whole, MB-60i; T1 for anything else, as the old id). */
    public static int capacity(BlockState state) {
        if (state.getBlock() instanceof PressureSphereBlock) {
            return com.mrgregles.bsp_mobile.MobileConfig.fuelSphereCapacity();
        }
        return com.mrgregles.bsp_mobile.MobileConfig.fuelTankCapacity(state.getBlock() instanceof FuelTankBlock t ? t.tier : 1);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Grown.FACING, Grown.ALONG, Grown.ACROSS, Grown.UP, Grown.FORMED, WINDOW);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(Grown.FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public int limit(Direction.Axis axis, Direction facing, BlockState state) {
        return cap(tier);
    }

    @Override
    public boolean squareBase() {
        return true;
    }

    @Override
    public BlockState shaped(BlockState state, Grown.Spot spot) {
        return state.setValue(Grown.ALONG, spot.alongPlace()).setValue(Grown.ACROSS, spot.acrossPlace()).setValue(Grown.UP, spot.upPlace())
                .setValue(Grown.FORMED, true).setValue(WINDOW, spot.along() == 0 && spot.across() == (spot.acrossSize() - 1) / 2);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this)) {
            Grown.reform(level, this, java.util.List.of(pos));
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        boolean gone = !state.is(newState.getBlock());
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
        // a bucket or other container aboard a locked construct: only those the lock admits fill or empty it (D176); the
        // screen stays open to anyone (D159), and pipes and hoppers are unchanged
        if (net.minecraftforge.fluids.FluidUtil.getFluidHandler(player.getItemInHand(hand)).isPresent() && Channels.lockedOut(level, pos, player)) {
            return InteractionResult.CONSUME;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        // an empty hand: the tank's screen (MB-19g, DS50; D140); a block in hand still places against it
        if (!player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()) {
            if (level.isClientSide) {
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                        () -> () -> com.mrgregles.bsp_mobile.client.TankScreen.open(pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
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
        // a mirror swaps left and right, so the place across reads from the other side
        return state.setValue(Grown.FACING, mirror.mirror(state.getValue(Grown.FACING))).setValue(Grown.ACROSS, state.getValue(Grown.ACROSS).flipped());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FuelTankBlockEntity(pos, state);
    }
}
