package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Dual Throttle (MB-50d, D294 to D299; DR19, DS44): two levers in one half-height block, each its own throttle with
 * its own channel, level, HOLD and target (D296: never a bank, never linked), kept in {@link DualThrottleBlockEntity}.
 * By hand (D295) its top is split down the middle: the left lever (toward the facing's counter-clockwise side, as a
 * bank's left) and the right. The front of a half steps that lever up a tenth, the back down; sneak and right-click a half
 * switches its HOLD; a dye on a half sets its channel; a side opens the two-fader screen. Tiers 1 to 4 (D298) differ
 * only in look and toughness (D292).
 *
 * <p>Mirrored (MB-50h, D306): a mirror swaps left and right, but {@link #mirror} cannot reach the levers' settings in the
 * block entity, so it flips {@link #MIRRORED} instead and the block entity reads each lever from the other side's slot
 * while it is set ({@link DualThrottleBlockEntity}). A turn leaves it alone; two mirrors cancel; a placed block and an
 * old save read false.
 */
public class DualThrottleBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** True when the block was mirrored an odd number of times: its left lever's settings are kept in the right slot. */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty MIRRORED =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("mirrored");
    public static final int LEFT = 0, RIGHT = 1;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);
    private final int tier;

    public DualThrottleBlock(int tier) {
        super(Properties.of().mapColor(MapColor.METAL).strength(ThrottleBlock.hardness(tier), ThrottleBlock.resistance(tier)).sound(SoundType.METAL)
                .noOcclusion().requiresCorrectToolForDrops());
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MIRRORED, false));
    }

    public int tier() {
        return tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MIRRORED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Which lever a point on the block is over: the left half (toward the facing's counter-clockwise side) or the right. */
    public static int leverAt(Direction facing, BlockPos pos, Vec3 hit) {
        Direction right = facing.getClockWise();
        double across = (hit.x - pos.getX() - 0.5) * right.getStepX() + (hit.z - pos.getZ() - 0.5) * right.getStepZ();
        return across >= 0 ? RIGHT : LEFT;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int ch = Channels.ofDye(player.getItemInHand(hand));
        boolean side = hit.getDirection() != Direction.UP;
        if (level.isClientSide) {
            if (side && ch < 0 && !player.isShiftKeyDown()) {
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                        () -> () -> com.mrgregles.bsp_mobile.client.ThrottleBankScreen.openDual(pos));
            }
            return InteractionResult.SUCCESS;
        }
        if (side && ch < 0 && !player.isShiftKeyDown()) {
            return InteractionResult.CONSUME;
        }
        if (Channels.lockedOut(level, pos, player) || !(level.getBlockEntity(pos) instanceof DualThrottleBlockEntity be)) {
            return InteractionResult.CONSUME; // only those the lock admits move it (D159)
        }
        int lever = leverAt(state.getValue(FACING), pos, hit.getLocation());
        if (ch >= 0) {
            act(level, pos, lever, ThrottleBlock.Action.CHANNEL, ch);
        } else if (player.isShiftKeyDown()) {
            act(level, pos, lever, ThrottleBlock.Action.HOLD, be.hold(lever) ? 0 : 1);
        } else {
            // the front of the half opens that lever a step, the back closes it (touching it takes it off HOLD)
            Direction f = state.getValue(FACING);
            double along = (hit.getLocation().x - pos.getX() - 0.5) * f.getStepX() + (hit.getLocation().z - pos.getZ() - 0.5) * f.getStepZ();
            act(level, pos, lever, ThrottleBlock.Action.LEVEL, be.level(lever) + (along >= 0 ? 1 : -1));
        }
        player.displayClientMessage(describe(be, lever), true);
        return InteractionResult.CONSUME;
    }

    /**
     * Does what the screen or a hand asks of one lever, as {@link ThrottleBlock#act} does for a single throttle: the
     * channel (0 to 15), the level (0 to 10, off HOLD), HOLD on (holding the height the construct has now) or off, or
     * the target moved by up to {@link ThrottleBlock#TARGET_STEP_MAX} blocks while holding. False when it is not a Dual Throttle.
     */
    public static boolean act(Level level, BlockPos pos, int lever, ThrottleBlock.Action action, int value) {
        if (!(level.getBlockState(pos).getBlock() instanceof DualThrottleBlock) || !(level.getBlockEntity(pos) instanceof DualThrottleBlockEntity be)) {
            return false;
        }
        int beforeLevel = be.level(lever);
        boolean beforeHold = be.hold(lever);
        switch (action) {
            case CHANNEL -> be.setChannel(lever, value);
            case LEVEL -> be.setLevel(lever, value);
            case HOLD -> be.setHold(lever, value != 0, Channels.heightAt(level, pos));
            case TARGET -> {
                if (be.hold(lever)) {
                    int step = Math.max(-ThrottleBlock.TARGET_STEP_MAX, Math.min(ThrottleBlock.TARGET_STEP_MAX, value));
                    be.setHoldY(lever, Math.max(level.getMinBuildHeight(), Math.min(level.getMaxBuildHeight(), be.holdY(lever) + step)));
                }
            }
        }
        if (be.level(lever) != beforeLevel || be.hold(lever) != beforeHold) {
            com.mrgregles.bsp_mobile.registry.ModSounds.play(level, pos, "control.lever", 0.5f, 0.8f + be.level(lever) * 0.04f);
        }
        return true;
    }

    static Component describe(DualThrottleBlockEntity be, int lever) {
        Component ch = Channels.name(be.channel(lever));
        if (be.hold(lever)) {
            return Component.translatable("message.bsp_mobile.throttle.hold", ch, (int) Math.floor(be.holdY(lever)));
        }
        return Component.translatable("message.bsp_mobile.throttle.level", ch, be.level(lever) * 10);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** A mirror swaps the levers' sides: the facing follows the mirror and {@link #MIRRORED} flips (D306). */
    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return state.rotate(mirror.getRotation(state.getValue(FACING))).setValue(MIRRORED, !state.getValue(MIRRORED));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DualThrottleBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlocks.MOBILE_DUAL_THROTTLE_ENTITY.get(), DualThrottleBlockEntity::serverTick);
    }
}
