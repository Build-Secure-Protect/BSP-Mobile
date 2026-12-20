package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * The Combustor's menu (MB-60d, D334 Look A): no slots, only {@link CombustorBlockEntity}'s figures, so the screen needs
 * no packet of its own. Stays open while the controller is a Combustor within reach.
 */
public class CombustorMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final ContainerData data;

    public CombustorMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), new SimpleContainerData(CombustorBlockEntity.DATA));
    }

    public CombustorMenu(int id, Inventory inv, BlockPos pos, ContainerData data) {
        super(ModMenus.COMBUSTOR.get(), id);
        this.pos = pos.immutable();
        this.data = data;
        addDataSlots(data);
    }

    public BlockPos pos() {
        return pos;
    }

    public int get(int i) {
        return data.get(i);
    }

    @Override
    public boolean stillValid(Player player) {
        if (player instanceof ServerPlayer sp) {
            return sp.level().isLoaded(pos) && sp.level().getBlockState(pos).getBlock() instanceof CombustorBlock && Reach.within(sp, pos, Reach.TANK, true);
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
