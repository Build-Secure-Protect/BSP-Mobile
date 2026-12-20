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
 * The Drive Coupling's menu (MB-60f, D349 Look A): no slots, the coupling's figures only (filled by Create's side, which
 * opens it). Stays open while the coupling's root is within reach.
 */
public class DriveCouplingMenu extends AbstractContainerMenu {
    /** The figures: the mode (0 IN, 1 OUT), the fastest port's RPM, the stress in SU (used IN, given OUT), FE a tick
     *  (positive in, negative drawn), the bus's fill (thousandths, -1 none), the state, the ports, Create present (1). */
    public static final int D_MODE = 0, D_RPM = 1, D_SU = 2, D_FE = 3, D_BUS = 4, D_STATE = 5, D_PORTS = 6, D_CREATE = 7, DATA = 8;
    private final BlockPos pos;
    private final ContainerData data;

    public DriveCouplingMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), new SimpleContainerData(DATA));
    }

    public DriveCouplingMenu(int id, Inventory inv, BlockPos pos, ContainerData data) {
        super(ModMenus.DRIVE_COUPLING.get(), id);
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
            return sp.level().isLoaded(pos) && sp.level().getBlockState(pos).hasProperty(DriveCoupling.MODE) && Reach.within(sp, pos, Reach.TANK, true);
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
