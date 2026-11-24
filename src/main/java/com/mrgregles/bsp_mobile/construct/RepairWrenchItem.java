package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * The Mobile Repair Wrench (MB-15f, D91; Look A of tools/preview/repair_concepts.html): right-click a damaged block
 * aboard a construct to give it back {@code damage.repairPerUse} points for one use; sneak to read its health.
 */
public class RepairWrenchItem extends Item {
    public RepairWrenchItem(Properties props) {
        super(props.durability(250));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        if (!(level instanceof ServerLevel server) || player == null) {
            return InteractionResult.SUCCESS;
        }
        Optional<ValkyrienSkiesBridge.Construct> c = ValkyrienSkiesBridge.constructAt(level, pos);
        Optional<MobileCoreBlockEntity> core = c.flatMap(k -> ConstructCache.coreFor(server, k.id()));
        if (core.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.bsp_mobile.repair.not_aboard"), true);
            return InteractionResult.FAIL;
        }
        double before = Health.fraction(server, core.get(), pos);
        int full = (int) Math.min(9999, Health.maxAt(server, core.get(), pos));
        if (player.isShiftKeyDown() || before >= 1) {
            player.displayClientMessage(Component.translatable("message.bsp_mobile.repair.health", (int) Math.round(before * full), full), true);
            return InteractionResult.CONSUME;
        }
        double after = Health.heal(server, core.get(), pos, (float) MobileConfig.damageRepairPerUse());
        ctx.getItemInHand().hurtAndBreak(1, player, p -> p.broadcastBreakEvent(ctx.getHand()));
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4f, 1.6f);
        player.displayClientMessage(Component.translatable("message.bsp_mobile.repair.done", (int) Math.round(after * full), full), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.bsp_mobile.mobile_repair_wrench.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
