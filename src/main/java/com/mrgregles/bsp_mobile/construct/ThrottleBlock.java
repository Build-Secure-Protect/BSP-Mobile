package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Mobile Throttle (MB-15b, D85, D86; Look A of tools/preview/controls_concepts.html): a half-height quadrant whose
 * handle sets one channel's power in ten steps, from anywhere aboard. Right-click the front half of its top to open it
 * a step, the back half to close it a step; right-click with a dye to choose its channel; sneak and right-click to
 * switch HOLD, which hands the channel's lifters to the flight computer to hold the height the construct had then (the
 * handle shows what they run at, the lamp gold, red while the lift falls short).
 */
public class ThrottleBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 10);
    public static final BooleanProperty HOLD = BooleanProperty.create("hold");
    public static final BooleanProperty SHORT = BooleanProperty.create("short");
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);

    public ThrottleBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LEVEL, 0).setValue(HOLD, false).setValue(SHORT, false)
                .setValue(Channels.CONTROL_CHANNEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LEVEL, HOLD, SHORT, Channels.CONTROL_CHANNEL);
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

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        int ch = Channels.ofDye(stack);
        boolean side = hit.getDirection() != Direction.UP;
        if (level.isClientSide) {
            if (side && ch < 0 && !player.isShiftKeyDown()) {
                // a side of the throttle opens its screen (MB-19b, D129); the top keeps its quick steps
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                        () -> () -> com.mrgregles.bsp_mobile.client.ThrottleScreen.open(pos));
            }
            return InteractionResult.SUCCESS;
        }
        if (side && ch < 0 && !player.isShiftKeyDown()) {
            return InteractionResult.CONSUME;
        }
        if (Channels.lockedOut(level, pos, player)) {
            return InteractionResult.CONSUME; // only those the lock admits move it (D159)
        }
        BlockState next;
        if (ch >= 0) {
            next = state.setValue(Channels.CONTROL_CHANNEL, ch);
        } else if (player.isShiftKeyDown()) {
            boolean hold = !state.getValue(HOLD);
            if (hold && level.getBlockEntity(pos) instanceof ThrottleBlockEntity be) {
                be.setHoldY(Channels.heightAt(level, pos));
            }
            next = state.setValue(HOLD, hold).setValue(SHORT, false);
        } else {
            // the front half of the top opens it a step, the back half closes it (touching the handle takes it off HOLD)
            Direction f = state.getValue(FACING);
            double along = (hit.getLocation().x - pos.getX() - 0.5) * f.getStepX() + (hit.getLocation().z - pos.getZ() - 0.5) * f.getStepZ();
            int lvl = Math.max(0, Math.min(10, state.getValue(LEVEL) + (along >= 0 ? 1 : -1)));
            next = state.setValue(LEVEL, lvl).setValue(HOLD, false).setValue(SHORT, false);
        }
        level.setBlock(pos, next, 3);
        lever(level, pos, state, next);
        player.displayClientMessage(describe(level, pos, next), true);
        return InteractionResult.CONSUME;
    }

    /** What the Throttle screen can ask (MB-19b, DS51). */
    public enum Action { CHANNEL, LEVEL, HOLD, TARGET }

    /** The most the target height moves in one ask, blocks. */
    public static final int TARGET_STEP_MAX = 10;

    /**
     * Does what the Throttle screen asks: the channel (0 to 15), the handle (0 to 10; it takes the throttle off HOLD,
     * as the handle does), HOLD on (holding the height the construct has now) or off, or the target height moved by
     * up to {@link #TARGET_STEP_MAX} blocks (within the world's height; only while holding). False when it is not a throttle.
     */
    public static boolean act(Level level, BlockPos pos, Action action, int value) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof ThrottleBlock)) {
            return false;
        }
        BlockState next = switch (action) {
            case CHANNEL -> s.setValue(Channels.CONTROL_CHANNEL, Math.max(0, Math.min(15, value)));
            case LEVEL -> s.setValue(LEVEL, Math.max(0, Math.min(10, value))).setValue(HOLD, false).setValue(SHORT, false);
            case HOLD -> {
                boolean hold = value != 0;
                if (hold && !s.getValue(HOLD) && level.getBlockEntity(pos) instanceof ThrottleBlockEntity be) {
                    be.setHoldY(Channels.heightAt(level, pos));
                }
                yield s.setValue(HOLD, hold).setValue(SHORT, false);
            }
            case TARGET -> {
                if (s.getValue(HOLD) && level.getBlockEntity(pos) instanceof ThrottleBlockEntity be) {
                    int step = Math.max(-TARGET_STEP_MAX, Math.min(TARGET_STEP_MAX, value));
                    be.setHoldY(Math.max(level.getMinBuildHeight(), Math.min(level.getMaxBuildHeight(), be.holdY() + step)));
                }
                yield s;
            }
        };
        if (next != s) {
            level.setBlock(pos, next, 3);
            lever(level, pos, s, next);
        }
        return true;
    }

    /** True when the handle moved between two states (its level or HOLD), so its lever clacks (MB-21b); a channel alone does not. */
    public static boolean moves(BlockState before, BlockState after) {
        return before.getValue(LEVEL) != after.getValue(LEVEL) || before.getValue(HOLD) != after.getValue(HOLD);
    }

    private static void lever(Level level, BlockPos pos, BlockState before, BlockState after) {
        if (moves(before, after)) {
            com.mrgregles.bsp_mobile.registry.ModSounds.play(level, pos, "control.lever", 0.5f, 0.8f + after.getValue(LEVEL) * 0.04f);
        }
    }

    static Component describe(Level level, BlockPos pos, BlockState s) {
        Component ch = Channels.name(s.getValue(Channels.CONTROL_CHANNEL));
        if (s.getValue(HOLD)) {
            double y = level.getBlockEntity(pos) instanceof ThrottleBlockEntity be ? be.holdY() : pos.getY();
            return Component.translatable("message.bsp_mobile.throttle.hold", ch, (int) Math.floor(y));
        }
        return Component.translatable("message.bsp_mobile.throttle.level", ch, s.getValue(LEVEL) * 10);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThrottleBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlocks.MOBILE_THROTTLE_ENTITY.get(), ThrottleBlockEntity::serverTick);
    }
}
