package com.mrgregles.bsp_mobile.construct;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Engineer's Wrench, one item per tier (MB-19a, DS54, D112, D128): use it on a part to open the pop-up (C8) that
 * sets its channel, its look and, from T2, which way an engine points; sneak-use cycles the look. Its reach grows with
 * its tier. It remembers the channel it last set (for the screen pixel on its texture from T3).
 */
public class EngineersWrenchItem extends Item {
    private final int tier;

    public EngineersWrenchItem(int tier, Properties props) {
        super(props.stacksTo(1));
        this.tier = tier;
    }

    public int tier() {
        return tier;
    }

    /** How far the part may be, blocks from the eye: 5 at T1, a block more each tier (D128). */
    public double reach() {
        return 4 + tier;
    }

    /** The channel the wrench last set, or -1. */
    public static int lastChannel(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains("Channel") ? stack.getTag().getInt("Channel") : -1;
    }

    static void remember(ItemStack stack, int channel) {
        stack.getOrCreateTag().putInt("Channel", channel);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        if (player == null || Wrench.view(level, pos) == null) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            // sneak-use: the next look (DR8)
            if (player instanceof ServerPlayer sp) {
                Component why = Wrench.apply(sp, pos, Wrench.Action.LOOK, 0);
                if (why != null) {
                    sp.displayClientMessage(why, true);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.mrgregles.bsp_mobile.client.WrenchScreen.open(pos, tier));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Used on nothing (or on a block that is not a part): the build overlay for the nearest construct, on or off (D137). */
    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            return net.minecraft.world.InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer sp && level instanceof net.minecraft.server.level.ServerLevel sl) {
            BuildOverlay.toggleNearest(sl, sp);
        }
        return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.bsp_mobile.mobile_engineers_wrench.tooltip", tier, (int) reach()).withStyle(ChatFormatting.GRAY));
        if (tier >= Wrench.TURN_TIER) {
            lines.add(Component.translatable("item.bsp_mobile.mobile_engineers_wrench.turns").withStyle(ChatFormatting.GRAY));
        }
    }
}
