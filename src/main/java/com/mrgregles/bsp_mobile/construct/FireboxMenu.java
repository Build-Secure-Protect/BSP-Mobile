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
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

/**
 * The Firebox's menu (MB-60c, D329 Look B): the box's fuel slot and the player's inventory, with the figures of
 * {@link FireboxBlockEntity}'s data. Positions are in the screen's 256 wide frame: the slot inside the flow line's FUEL
 * box, the inventory under the 132 tall panel. Stays open while the controller is a Firebox within reach.
 */
public class FireboxMenu extends AbstractContainerMenu {
    /** The fuel slot's item corner, and the inventory's top-left item corner. */
    public static final int SLOT_X = 32, SLOT_Y = 41, INV_X = 48, INV_Y = 147;
    private final BlockPos pos;
    private final ContainerData data;

    /** The client's, from the server's opening packet (the controller's position). */
    public FireboxMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), new ItemStackHandler(1), new SimpleContainerData(FireboxBlockEntity.DATA));
    }

    public FireboxMenu(int id, Inventory inv, BlockPos pos, IItemHandler fuel, ContainerData data) {
        super(ModMenus.FIREBOX.get(), id);
        this.pos = pos.immutable();
        this.data = data;
        addSlot(new SlotItemHandler(fuel, 0, SLOT_X, SLOT_Y) {
            // B323: a shift-click grows or shrinks the handler's own stack in place and only calls this, which Forge's
            // slot leaves empty; setting it again tells the handler, so the block entity is saved
            @Override
            public void setChanged() {
                super.setChanged();
                if (getItemHandler() instanceof net.minecraftforge.items.IItemHandlerModifiable m) {
                    m.setStackInSlot(0, m.getStackInSlot(0));
                }
            }
        });
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, c + r * 9 + 9, INV_X + c * 18, INV_Y + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, INV_X + c * 18, INV_Y + 3 * 18 + 4));
        }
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
            return sp.level().isLoaded(pos) && sp.level().getBlockState(pos).getBlock() instanceof FireboxBlock && Reach.within(sp, pos, Reach.TANK, true)
                    && (!(sp.level() instanceof net.minecraft.server.level.ServerLevel server) || Access.mayWork(server, pos, sp)); // locked while open: it closes (D176)
        }
        return true;
    }

    /** Shift-click: fuel from the inventory into the slot, and the slot's contents back to the inventory. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot from = slots.get(index);
        if (!from.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = from.getItem(), before = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!FireboxBlockEntity.fuel(stack) || !moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            from.setByPlayer(ItemStack.EMPTY);
        } else {
            from.setChanged();
        }
        return before;
    }
}
