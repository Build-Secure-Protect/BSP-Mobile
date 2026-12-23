package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A Firebox tile (MB-60c). Every tile keeps a fuel slot, but only the controller's is used: a box joining moves the
 * others' fuel into it ({@link FireboxBlock#joined}). The controller burns for the box: it lights a piece when the bus
 * has room for a tick's output, gives the bus {@link #output} every tick while lit and counts the piece down by the
 * box's tiles a tick (so a Boiler of n tiles burns n pieces in a piece's furnace time, for a quarter more FE each), and
 * holds while the bus is full. Off an assembled construct it does not light. Hoppers and pipes reach the controller's
 * slot through any tile's sides but the doors: fuel goes in, and only what is not fuel (a lava bucket's empty bucket)
 * comes out. Server ticks.
 */
public class FireboxBlockEntity extends BlockEntity implements MenuProvider {
    /** What the box is doing, for the screen. */
    public enum Status { COLD, BURNING, HOLDING, NO_BUS }

    /** The screen's figures, in order (sent as the menu's data, each a short). */
    public static final int D_SECONDS = 0, D_SHARE = 1, D_OUTPUT = 2, D_HEAT = 3, D_BUS = 4, D_STATUS = 5, D_TILES = 6, DATA = 7;
    /** The first 5 seconds lit read low; 30 seconds lit with the bus under half read roaring (D331). */
    public static final int WARMING = 100, ROARING = 600;

    private final ItemStackHandler slot = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int index, @NotNull ItemStack stack) {
            return fuel(stack);
        }

        @Override
        protected void onContentsChanged(int index) {
            setChanged();
        }
    };
    /** What hoppers and pipes see: fuel in, and out only what is not fuel. */
    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int index) {
            return fuelSlot().getStackInSlot(index);
        }

        @Override
        public @NotNull ItemStack insertItem(int index, @NotNull ItemStack stack, boolean simulate) {
            return fuelSlot().insertItem(index, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int index, int amount, boolean simulate) {
            ItemStackHandler s = fuelSlot();
            return fuel(s.getStackInSlot(index)) ? ItemStack.EMPTY : s.extractItem(index, amount, simulate);
        }

        @Override
        public int getSlotLimit(int index) {
            return 64;
        }

        @Override
        public boolean isItemValid(int index, @NotNull ItemStack stack) {
            return fuel(stack);
        }
    };
    private LazyOptional<IItemHandler> automated = LazyOptional.of(() -> automation);
    /** What is left of the piece in the fire, in tile-ticks; the piece's whole. */
    private int burn, burnTotal;
    /** Ticks lit without a break (for the heat). */
    private int lit;
    private int tiles = 1, refresh;
    private Status status = Status.COLD;
    /** The game time it last burnt a tick, for its sound (MB-60j; -1 never; saved, so a reload does not cut its sputter). */
    private long lastBurnt = -1;
    @Nullable
    private MobileCoreBlockEntity core;
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case D_SECONDS -> Math.min(Short.MAX_VALUE, burn / Math.max(1, tiles) / 20);
                case D_SHARE -> burnTotal <= 0 ? 0 : (int) Math.min(1000, 1000L * burn / burnTotal);
                case D_OUTPUT -> status == Status.BURNING ? (int) Math.min(Short.MAX_VALUE, output(tiles)) : 0;
                case D_HEAT -> getBlockState().hasProperty(FireboxBlock.HEAT) ? getBlockState().getValue(FireboxBlock.HEAT) : 0;
                case D_BUS -> core == null ? -1 : (int) Math.round(EnergyBus.fill(core) * 1000);
                case D_STATUS -> status.ordinal();
                case D_TILES -> tiles;
                default -> 0;
            };
        }

        @Override
        public void set(int i, int value) {}

        @Override
        public int getCount() {
            return DATA;
        }
    };

    public FireboxBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_FIREBOX_ENTITY.get(), pos, state);
    }

    /** True for what a furnace burns. */
    public static boolean fuel(ItemStack stack) {
        return !stack.isEmpty() && ForgeHooks.getBurnTime(stack, RecipeType.SMELTING) > 0;
    }

    /** What a box of {@code tiles} gives the bus a tick while lit: 40 FE a tile, a Boiler a quarter more. */
    public static long output(int tiles) {
        double per = MobileConfig.fireboxOutput() * (tiles > 1 ? 1 + MobileConfig.fireboxBoilerBonus() : 1);
        return Math.round(tiles * per);
    }

    /** This tile's own slot (the screen and the tests; the box burns from its controller's). */
    public ItemStackHandler slot() {
        return slot;
    }

    /** The slot of the box's controller, which hoppers and pipes fill through any tile. */
    private ItemStackHandler fuelSlot() {
        if (level != null && !FireboxBlock.controller(getBlockState())) {
            BlockPos at = FireboxBlock.controllerOf(level, worldPosition);
            if (!at.equals(worldPosition) && level.getBlockEntity(at) instanceof FireboxBlockEntity c) {
                return c.slot;
            }
        }
        return slot;
    }

    public NonNullList<ItemStack> contents() {
        NonNullList<ItemStack> out = NonNullList.withSize(1, ItemStack.EMPTY);
        out.set(0, slot.getStackInSlot(0).copy());
        return out;
    }

    public Status status() {
        return status;
    }

    /** The game time it last burnt a tick (-1 never). */
    public long lastBurnt() {
        return lastBurnt;
    }

    public int burnLeft() {
        return burn;
    }

    public int tiles() {
        return tiles;
    }

    public ContainerData data() {
        return data;
    }

    /** Moves this tile's fuel and fire to the box's controller; what its slot cannot take drops here. */
    void giveTo(FireboxBlockEntity c, Level level, BlockPos here) {
        ItemStack mine = slot.getStackInSlot(0);
        if (!mine.isEmpty()) {
            slot.setStackInSlot(0, ItemStack.EMPTY);
            ItemStack left = c.slot.insertItem(0, mine, false);
            if (!left.isEmpty()) {
                Block.popResource(level, here, left);
            }
        }
        if (burn > 0) {
            c.burn += burn;
            c.burnTotal = Math.max(c.burnTotal, c.burn);
            burn = 0;
            burnTotal = 0;
        }
        setChanged();
        c.setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FireboxBlockEntity be) {
        be.tick(level, pos, state);
    }

    private void tick(Level level, BlockPos pos, BlockState state) {
        if (!FireboxBlock.controller(state)) {
            status = Status.COLD;
            return; // the controller burns for the box
        }
        if (refresh-- <= 0 || (core != null && core.isRemoved())) {
            refresh = 20;
            tiles = Math.max(1, Grown.box(level, pos).size());
            core = findCore(level, pos);
        }
        long out = output(tiles);
        if (core == null) {
            status = Status.NO_BUS;
            lit = 0;
        } else {
            boolean room = EnergyBus.offer(core, out, true) >= out;
            if (burn <= 0 && room) {
                light(level, pos);
            }
            if (burn > 0 && room) {
                EnergyBus.offer(core, out, false);
                burn = Math.max(0, burn - tiles);
                lit++;
                status = Status.BURNING;
                lastBurnt = level.getGameTime();
                setChanged();
            } else {
                status = burn > 0 || fuel(slot.getStackInSlot(0)) ? Status.HOLDING : Status.COLD;
                lit = 0;
            }
        }
        heat(level, pos, state);
    }

    /** Takes the next piece from the slot into the fire; a lava bucket leaves its bucket. */
    private void light(Level level, BlockPos pos) {
        ItemStack s = slot.getStackInSlot(0);
        if (!fuel(s)) {
            return;
        }
        int time = ForgeHooks.getBurnTime(s, RecipeType.SMELTING);
        ItemStack rest = s.getCraftingRemainingItem();
        slot.extractItem(0, 1, false);
        if (!rest.isEmpty()) {
            if (slot.getStackInSlot(0).isEmpty()) {
                slot.setStackInSlot(0, rest);
            } else {
                Block.popResource(level, pos, rest);
            }
        }
        burn = time;
        burnTotal = time;
    }

    /** The heat for what the box is doing (D331), set on every tile with flag 2 when it changes. */
    private void heat(Level level, BlockPos pos, BlockState state) {
        int h = switch (status) {
            case COLD, NO_BUS -> 0;
            case HOLDING -> 1;
            case BURNING -> lit < WARMING ? 1 : lit >= ROARING && core != null && EnergyBus.fill(core) < 0.5 ? 3 : 2;
        };
        if (state.getValue(FireboxBlock.HEAT) != h) {
            for (BlockPos p : Grown.box(level, pos)) {
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof FireboxBlock && s.getValue(FireboxBlock.HEAT) != h) {
                    level.setBlock(p, s.setValue(FireboxBlock.HEAT, h), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** The core of the assembled construct this tile is aboard, or null. */
    @Nullable
    private static MobileCoreBlockEntity findCore(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        return ValkyrienSkiesBridge.constructAt(level, pos)
                .flatMap(c -> ConstructCache.coreFor(server, c.id()).filter(be -> be.shipId() == c.id() && !be.isRemoved()))
                .orElse(null);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER && (side == null || side != getBlockState().getValue(Grown.FACING))) {
            return automated.cast(); // not through the doors
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        automated.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        automated = LazyOptional.of(() -> automation);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Slot", slot.serializeNBT());
        tag.putInt("Burn", burn);
        tag.putInt("BurnTotal", burnTotal);
        tag.putInt("Lit", lit);
        tag.putLong("LastBurnt", lastBurnt);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Slot")) {
            slot.deserializeNBT(tag.getCompound("Slot"));
        }
        burn = Math.max(0, tag.getInt("Burn"));
        burnTotal = Math.max(burn, tag.getInt("BurnTotal"));
        lit = tag.getInt("Lit");
        lastBurnt = tag.contains("LastBurnt") ? tag.getLong("LastBurnt") : -1;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.bsp_mobile.mobile_firebox");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new FireboxMenu(id, inv, worldPosition, slot, data);
    }
}
