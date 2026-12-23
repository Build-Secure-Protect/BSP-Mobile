package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A tank tile's fluid (MB-15h): one fuel the config lists, {@code fuel.tankCapacity} millibuckets a tile (T2 to T4 more,
 * {@link FuelTankBlock#capacity}, MB-60g). Each tile
 * keeps its own share, so nothing is lost when boxes join or split (MB-17b); buckets and pipes see the whole box as one
 * tank through any tile ({@link BoxHandler}), filling it from the bottom and emptying it from the top.
 */
public class FuelTankBlockEntity extends BlockEntity {
    private final FluidTank tank = new FluidTank(MobileConfig.fuelTankCapacity(), f -> Fuel.worth(f.getFluid()) > 0) {
        @Override
        protected void onContentsChanged() {
            changed();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            int n = super.fill(resource, action);
            if (action.execute()) {
                filled += n;
            }
            return n;
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            FluidStack out = super.drain(maxDrain, action);
            if (action.execute()) {
                drained += out.getAmount();
            }
            return out;
        }
    };
    /** Millibuckets ever put in and taken out of this tile since it loaded, for the tank's screen's rates (MB-19g). */
    private long filled, drained;
    private final LazyOptional<IFluidHandler> handler = LazyOptional.of(() -> new BoxHandler(this));

    public FuelTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_FUEL_TANK_ENTITY.get(), pos, state);
        tank.setCapacity(FuelTankBlock.capacity(state));
    }

    public FluidTank tank() {
        return tank;
    }

    /** The fuel's worth in it: millibuckets times the fluid's worth a millibucket. */
    public double energy() {
        FluidStack f = tank.getFluid();
        return f.isEmpty() ? 0 : f.getAmount() * Fuel.worth(f.getFluid());
    }

    /** Burns {@code energy} worth of its fuel; returns how much it had to give. */
    public double burn(double energy) {
        FluidStack f = tank.getFluid();
        double worth = f.isEmpty() ? 0 : Fuel.worth(f.getFluid());
        if (worth <= 0 || energy <= 0) {
            paid = 0;
            return 0;
        }
        // a tank gives whole millibuckets; what one gave past the bill is kept for the next, not lost (B21)
        double fromPaid = Math.min(paid, energy);
        paid -= fromPaid;
        double left = energy - fromPaid;
        if (left <= 1e-9) {
            return fromPaid;
        }
        int mb = (int) Math.min(f.getAmount(), Math.ceil(left / worth - 1e-9));
        tank.drain(mb, IFluidHandler.FluidAction.EXECUTE);
        double got = mb * worth, used = Math.min(got, left);
        paid += got - used;
        return fromPaid + used;
    }

    /** Worth already taken from the tank and not yet used by a bill (B21); not saved, at most a millibucket's worth. */
    private double paid;

    /**
     * The whole box as the tank's screen sees it (MB-19g): its fuel's id ("" when empty), millibuckets in it and its
     * room, the fuel's worth a millibucket, and the millibuckets put in and taken out since its tiles loaded.
     */
    public record Summary(String fluid, int amount, int capacity, double worth, long filled, long drained, int tiles) {}

    public Summary summary() {
        String id = "";
        int amount = 0, capacity = 0;
        double worth = 0;
        long in = 0, out = 0;
        java.util.List<FuelTankBlockEntity> box = box();
        for (FuelTankBlockEntity t : box) {
            FluidStack f = t.tank.getFluid();
            if (id.isEmpty() && !f.isEmpty()) {
                var key = net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(f.getFluid());
                id = key == null ? "" : key.toString();
                worth = Fuel.worth(f.getFluid());
            }
            amount += t.tank.getFluidAmount();
            capacity += t.tank.getCapacity();
            in += t.filled;
            out += t.drained;
        }
        return new Summary(id, amount, capacity, worth, in, out, box.size());
    }

    void changed() {
        setChanged(); // the level reaches the client by the state sync (MB-17a), not blockstate
    }

    /** The tiles of this tile's box, bottom layer first (just this one off a level). */
    java.util.List<FuelTankBlockEntity> box() {
        if (level == null) {
            return java.util.List.of(this);
        }
        java.util.List<FuelTankBlockEntity> out = new java.util.ArrayList<>();
        for (BlockPos p : Grown.box(level, worldPosition)) {
            if (level.getBlockEntity(p) instanceof FuelTankBlockEntity t) {
                out.add(t);
            }
        }
        return out.isEmpty() ? java.util.List.of(this) : out;
    }

    /** The whole box as one tank: its fuel the first a tile holds; fills from the bottom, empties from the top. */
    public static final class BoxHandler implements IFluidHandler {
        private final FuelTankBlockEntity tile;

        BoxHandler(FuelTankBlockEntity tile) {
            this.tile = tile;
        }

        private static FluidStack fuel(java.util.List<FuelTankBlockEntity> box) {
            for (FuelTankBlockEntity t : box) {
                if (!t.tank.getFluid().isEmpty()) {
                    return t.tank.getFluid();
                }
            }
            return FluidStack.EMPTY;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int i) {
            java.util.List<FuelTankBlockEntity> box = tile.box();
            FluidStack f = fuel(box);
            if (f.isEmpty()) {
                return FluidStack.EMPTY;
            }
            int total = 0;
            for (FuelTankBlockEntity t : box) {
                if (t.tank.getFluid().isFluidEqual(f)) {
                    total += t.tank.getFluidAmount();
                }
            }
            return new FluidStack(f, total);
        }

        @Override
        public int getTankCapacity(int i) {
            return tile.box().size() * tile.tank.getCapacity();
        }

        @Override
        public boolean isFluidValid(int i, @NotNull FluidStack stack) {
            return tile.tank.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            java.util.List<FuelTankBlockEntity> box = tile.box();
            FluidStack f = fuel(box);
            if (resource.isEmpty() || (!f.isEmpty() && !f.isFluidEqual(resource))) {
                return 0;
            }
            int done = 0;
            for (FuelTankBlockEntity t : box) {
                if (done >= resource.getAmount()) {
                    break;
                }
                done += Math.max(0, t.tank.fill(new FluidStack(resource, resource.getAmount() - done), action)); // never a tile's negative (B327)
            }
            return done;
        }

        @Override
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            java.util.List<FuelTankBlockEntity> box = tile.box();
            FluidStack f = fuel(box);
            if (resource.isEmpty() || f.isEmpty() || !f.isFluidEqual(resource)) {
                return FluidStack.EMPTY;
            }
            return drain(box, f, resource.getAmount(), action);
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            java.util.List<FuelTankBlockEntity> box = tile.box();
            FluidStack f = fuel(box);
            return f.isEmpty() ? FluidStack.EMPTY : drain(box, f, maxDrain, action);
        }

        private static FluidStack drain(java.util.List<FuelTankBlockEntity> box, FluidStack f, int amount, FluidAction action) {
            int done = 0;
            for (int k = box.size() - 1; k >= 0 && done < amount; k--) {
                FuelTankBlockEntity t = box.get(k);
                if (t.tank.getFluid().isFluidEqual(f)) {
                    done += t.tank.drain(amount - done, action).getAmount();
                }
            }
            return done == 0 ? FluidStack.EMPTY : new FluidStack(f, done);
        }
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.FLUID_HANDLER ? handler.cast() : super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        handler.invalidate();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Tank", tank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        tank.readFromNBT(tag.getCompound("Tank"));
        if (tank.getFluidAmount() > tank.getCapacity()) {
            tank.getFluid().setAmount(tank.getCapacity()); // B327: a capacity lowered in the config since it was saved
        }
    }
}
