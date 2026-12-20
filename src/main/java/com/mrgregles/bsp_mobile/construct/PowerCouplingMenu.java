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
 * The Power Coupling's menu (MB-60e, D342 Look A): no slots, only {@link PowerCouplingBlockEntity}'s figures. Stays open
 * while the coupling's root is a coupling within reach.
 */
public class PowerCouplingMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final ContainerData data;

    public PowerCouplingMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), new SimpleContainerData(PowerCouplingBlockEntity.DATA));
    }

    public PowerCouplingMenu(int id, Inventory inv, BlockPos pos, ContainerData data) {
        super(ModMenus.POWER_COUPLING.get(), id);
        this.pos = pos.immutable();
        this.data = data;
        addDataSlots(data);
    }

    public int get(int i) {
        return data.get(i);
    }

    @Override
    public boolean stillValid(Player player) {
        if (player instanceof ServerPlayer sp) {
            return sp.level().isLoaded(pos) && sp.level().getBlockEntity(pos) instanceof PowerCouplingBlockEntity && Reach.within(sp, pos, Reach.TANK, true);
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
