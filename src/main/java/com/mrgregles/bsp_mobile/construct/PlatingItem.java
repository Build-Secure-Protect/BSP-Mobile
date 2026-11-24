package com.mrgregles.bsp_mobile.construct;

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
 * Mobile Hull Plating (MB-15g, D90; Look A of tools/preview/reinforcement_concepts.html): right-click any block aboard
 * a construct to fit a plate over it, a riveted iron rim with the block showing through. A plated block has twice its
 * health and three times its strength; one plate a block; it is lost with the block.
 */
public class PlatingItem extends Item {
    public PlatingItem(Properties props) {
        super(props);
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
        if (core.isEmpty() || level.getBlockState(pos).isAir()) {
            player.displayClientMessage(Component.translatable("message.bsp_mobile.plating.not_aboard"), true);
            return InteractionResult.FAIL;
        }
        if (!core.get().plated().add(core.get().key(pos))) {
            player.displayClientMessage(Component.translatable("message.bsp_mobile.plating.already"), true);
            return InteractionResult.FAIL;
        }
        core.get().setChanged();
        Health.CHANGED.add(core.get().shipId());
        ConstructCache.markDirty(core.get().shipId());
        if (!player.getAbilities().instabuild) {
            ctx.getItemInHand().shrink(1);
        }
        level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.4f, 1.4f);
        player.displayClientMessage(Component.translatable("message.bsp_mobile.plating.fitted"), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.bsp_mobile.mobile_hull_plating.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
