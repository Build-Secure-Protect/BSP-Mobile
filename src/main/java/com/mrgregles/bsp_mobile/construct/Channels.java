package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.List;

/**
 * The sixteen channels (MB-15b, D85): one per dye colour. A part dyed a colour runs at its channel's power instead of
 * the helm's keys; a Throttle or a Channel Receiver anywhere aboard sets that power. A part's channel is a blockstate
 * property, 16 for the helm's (undyed); a grown part's is kept by its tiles' block entities ({@link Holder}, DR19's
 * id list), the same for the whole box. Right-clicking a part with a dye puts it on that channel, with the same dye
 * again gives it back to the helm; the dye is not used up.
 */
public final class Channels {
    /** A part's channel: 0 to 15 the dye colours, {@link #HELM} the helm's. */
    public static final int HELM = 16;
    public static final IntegerProperty PART_CHANNEL = IntegerProperty.create("channel", 0, HELM);
    /** A control block's channel: always a colour. */
    public static final IntegerProperty CONTROL_CHANNEL = IntegerProperty.create("channel", 0, 15);

    private Channels() {}

    /** A block entity that keeps its part's channel (0 to 15, or {@link #HELM}), for grown parts (MB-17c). */
    public interface Holder {
        int channel();

        void setChannel(int channel);
    }

    /** The channel a held stack chooses, or -1 when it is not a dye. */
    public static int ofDye(ItemStack stack) {
        return stack.getItem() instanceof DyeItem dye ? dye.getDyeColor().getId() : -1;
    }

    /** The channel's colour as RGB, for the tint and the messages. */
    public static int colour(int channel) {
        return channel < 0 || channel > 15 ? 0xFFFFFF : DyeColor.byId(channel).getTextColor();
    }

    public static Component name(int channel) {
        return channel < 0 || channel > 15 ? Component.translatable("channel.bsp_mobile.helm")
                : Component.translatable("color.minecraft." + DyeColor.byId(channel).getName());
    }

    /** A part's channel for the drive maths, from its block entity when it keeps one: -1 for the helm's. */
    public static int of(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        if (level != null && pos != null && level.getBlockEntity(pos) instanceof Holder h) {
            return h.channel() >= HELM || h.channel() < 0 ? -1 : h.channel();
        }
        return of(state);
    }

    /** A part's channel for the drive maths: -1 for the helm's. */
    public static int of(BlockState state) {
        if (!state.hasProperty(PART_CHANNEL)) {
            return -1;
        }
        int c = state.getValue(PART_CHANNEL);
        return c >= HELM ? -1 : c;
    }

    /**
     * Right-click on a part at {@code pos} (its state {@code state}) holding {@code stack}: a dye puts the part on its
     * channel, or back on the helm's when it is already on it. PASS when the stack is not a dye.
     */
    public static InteractionResult dye(Level level, BlockPos pos, BlockState state, Player player, ItemStack stack) {
        int ch = ofDye(stack);
        if (ch >= 0 && level.getBlockEntity(pos) instanceof Holder held) {
            // a grown part: the whole box takes the channel (MB-17c)
            if (lockedOut(level, pos, player)) {
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (!level.isClientSide) {
                int now = held.channel() == ch ? HELM : ch;
                for (BlockPos p : Grown.box(level, pos)) {
                    if (level.getBlockEntity(p) instanceof Holder h) {
                        h.setChannel(now);
                    }
                }
                ConstructCache.markDirtyAt(level, pos); // only block entities changed: no neighbour hears it (MB-22c)
                player.displayClientMessage(now == HELM ? Component.translatable("message.bsp_mobile.channel.helm")
                        : Component.translatable("message.bsp_mobile.channel.set", name(now)), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (ch < 0 || !state.hasProperty(PART_CHANNEL)) {
            return InteractionResult.PASS;
        }
        if (lockedOut(level, pos, player)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            int now = state.getValue(PART_CHANNEL) == ch ? HELM : ch;
            level.setBlock(pos, state.setValue(PART_CHANNEL, now), 3);
            player.displayClientMessage(now == HELM ? Component.translatable("message.bsp_mobile.channel.helm")
                    : Component.translatable("message.bsp_mobile.channel.set", name(now)), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * The channels' state this tick (D85, D86): each channel's power (0 to 1; the strongest source wins), the channels
     * a HOLD throttle has handed to the flight computer, and the height they hold (NaN when none; the lowest when several).
     */
    public record Bus(float[] values, int holdMask, double holdY) {
        public static final Bus NONE = new Bus(new float[16], 0, Double.NaN);
    }

    /** Reads the control blocks aboard (their positions from the cache) into the bus. */
    public static Bus read(ServerLevel level, List<BlockPos> controls) {
        if (controls.isEmpty()) {
            return Bus.NONE;
        }
        float[] values = new float[16];
        int hold = 0;
        double holdY = Double.NaN;
        for (BlockPos p : controls) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof ThrottleBlock) {
                int ch = s.getValue(CONTROL_CHANNEL);
                if (s.getValue(ThrottleBlock.HOLD) && level.getBlockEntity(p) instanceof ThrottleBlockEntity be) {
                    hold |= 1 << ch;
                    holdY = Double.isNaN(holdY) ? be.holdY() : Math.min(holdY, be.holdY());
                } else {
                    values[ch] = Math.max(values[ch], s.getValue(ThrottleBlock.LEVEL) / 10f);
                }
            } else if (s.getBlock() instanceof DualThrottleBlock && level.getBlockEntity(p) instanceof DualThrottleBlockEntity dual) {
                for (int lever = 0; lever < 2; lever++) { // two throttles in one block (MB-50d)
                    int ch = dual.channel(lever);
                    if (dual.hold(lever)) {
                        hold |= 1 << ch;
                        holdY = Double.isNaN(holdY) ? dual.holdY(lever) : Math.min(holdY, dual.holdY(lever));
                    } else {
                        values[ch] = Math.max(values[ch], dual.level(lever) / 10f);
                    }
                }
            } else if (s.getBlock() instanceof ChannelBlock) {
                int ch = s.getValue(CONTROL_CHANNEL);
                values[ch] = Math.max(values[ch], s.getValue(ChannelBlock.POWER) / 15f);
            }
        }
        return new Bus(values, hold, holdY);
    }

    /** The construct's height where this block stands (its own height when it is not aboard one). */
    static double heightAt(Level level, BlockPos pos) {
        return ValkyrienSkiesBridge.constructAt(level, pos).map(c -> c.positionInWorld().y).orElse((double) pos.getY());
    }

    /**
     * True (and the player told) when a part at {@code pos} stands aboard a construct locked against the player (D159):
     * dyes, the throttle's top and a valve by hand refuse them. Always false on the client, which leaves it to the server.
     */
    public static boolean lockedOut(Level level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
        if (level instanceof net.minecraft.server.level.ServerLevel server && player instanceof net.minecraft.server.level.ServerPlayer sp
                && !Access.mayWork(server, pos, sp)) {
            sp.displayClientMessage(Component.translatable("message.bsp_mobile.locked_part"), true);
            return true;
        }
        return false;
    }
}
