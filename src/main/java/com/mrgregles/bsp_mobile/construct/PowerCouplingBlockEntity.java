package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A Power Coupling's block, or one of a Heavy's four (MB-60e). Every block offers Forge's energy capability: its front
 * a store that only gives (from the bus, while it is above its reserve), its back and sides one that only takes (into
 * the bus). Each tick every block pushes out of its front into what stores FE there. The budget, each way a tick, and
 * the figures are the root's: the Power Coupling itself, or the Heavy's controller. A redstone signal on any of its
 * blocks switches it off; off an assembled construct it does nothing. Server side; nothing saved.
 */
public class PowerCouplingBlockEntity extends BlockEntity implements MenuProvider {
    /** The screen's figures: FE a tick in and out over the last second, the bus's fill (thousandths, -1 none),
     *  the state, heavy (1) or not, switched off by redstone (1), the most a tick. */
    public static final int D_IN = 0, D_OUT = 1, D_BUS = 2, D_STATE = 3, D_HEAVY = 4, D_OFF = 5, D_RATE = 6, DATA = 7;

    private long budgetTick = Long.MIN_VALUE, coreTick = -1000; // never MIN_VALUE for a difference (it overflows)
    private int inLeft, outLeft, clock;
    private long inSum, outSum;
    private double inRate, outRate;
    private boolean off;
    @Nullable
    private MobileCoreBlockEntity core;

    /** The back and sides: takes FE into the bus. */
    private final IEnergyStorage in = new Side(true);
    /** The front: gives FE from the bus. */
    private final IEnergyStorage out = new Side(false);
    private LazyOptional<IEnergyStorage> inCap = LazyOptional.of(() -> in), outCap = LazyOptional.of(() -> out);

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            PowerCouplingBlockEntity r = root();
            return switch (i) {
                case D_IN -> (int) Math.min(Short.MAX_VALUE, Math.round(r.inRate));
                case D_OUT -> (int) Math.min(Short.MAX_VALUE, Math.round(r.outRate));
                case D_BUS -> r.core() == null ? -1 : (int) Math.round(EnergyBus.fill(r.core()) * 1000);
                case D_STATE -> getBlockState().hasProperty(PowerCouplingBlock.STATE) ? getBlockState().getValue(PowerCouplingBlock.STATE).ordinal() : 0;
                case D_HEAVY -> r.heavy() ? 1 : 0;
                case D_OFF -> r.switchedOff() ? 1 : 0;
                case D_RATE -> (int) Math.min(Short.MAX_VALUE, r.rate());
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

    public PowerCouplingBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_POWER_COUPLING_ENTITY.get(), pos, state);
    }

    /** True for a Heavy's block (controller or filler). */
    public boolean heavy() {
        return !(getBlockState().getBlock() instanceof PowerCouplingBlock);
    }

    /** The most it moves each way a tick. */
    public int rate() {
        return MobileConfig.couplingRate(heavy());
    }

    /** The block that keeps the budget and the figures: this one, or the Heavy's controller. */
    public PowerCouplingBlockEntity root() {
        BlockState s = getBlockState();
        if (level != null && s.getBlock() instanceof HeavyPowerCouplingPartBlock
                && level.getBlockEntity(HeavyPowerCouplingPartBlock.controllerPos(worldPosition, s)) instanceof PowerCouplingBlockEntity c) {
            return c;
        }
        return this;
    }

    /** The cells whose redstone and state belong to this root. */
    private List<BlockPos> cells() {
        BlockState s = getBlockState();
        return s.getBlock() instanceof HeavyPowerCouplingBlock ? HeavyPowerCouplingBlock.cells(worldPosition, s.getValue(PowerCouplingBlock.FACING)) : List.of(worldPosition);
    }

    /** The root's budget and switch for this tick, renewed once a tick. */
    private void renew() {
        if (level == null || level.getGameTime() == budgetTick) {
            return;
        }
        budgetTick = level.getGameTime();
        inLeft = rate();
        outLeft = rate();
        boolean signal = false;
        for (BlockPos p : cells()) {
            signal |= level.isLoaded(p) && level.hasNeighborSignal(p);
        }
        off = signal;
    }

    boolean switchedOff() {
        renew();
        return off;
    }

    /** The root's core, looked up again once a second. */
    @Nullable
    MobileCoreBlockEntity core() {
        if (level == null) {
            return null;
        }
        if (level.getGameTime() - coreTick >= 20 || (core != null && core.isRemoved())) {
            coreTick = level.getGameTime();
            core = findCore(level, worldPosition);
        }
        return core;
    }

    /** Takes up to {@code max} FE into the bus (the back and sides). */
    public int receive(int max, boolean simulate) {
        PowerCouplingBlockEntity r = root();
        r.renew();
        MobileCoreBlockEntity c = r.core();
        if (r.off || c == null || max <= 0) {
            return 0;
        }
        int took = (int) EnergyBus.offer(c, Math.min(max, r.inLeft), simulate);
        if (!simulate) {
            r.inLeft -= took;
            r.inSum += took;
        }
        return took;
    }

    /** Gives up to {@code max} FE from the bus (the front), never below its reserve. */
    public int give(int max, boolean simulate) {
        PowerCouplingBlockEntity r = root();
        r.renew();
        MobileCoreBlockEntity c = r.core();
        if (r.off || c == null || max <= 0) {
            return 0;
        }
        long above = EnergyBus.charge(c) - (long) Math.ceil(EnergyBus.capacity(c) * MobileConfig.couplingReserve());
        int n = (int) Math.max(0, Math.min(Math.min(max, r.outLeft), above));
        int gave = (int) EnergyBus.take(c, n, simulate);
        if (!simulate) {
            r.outLeft -= gave;
            r.outSum += gave;
        }
        return gave;
    }

    /** Pushes what it may give into {@code target}; returns the FE moved. Another coupling's taking side is skipped (the same bus). */
    public int pushTo(@Nullable IEnergyStorage target) {
        if (target == null || !target.canReceive() || target instanceof Side) {
            return 0;
        }
        int may = give(Integer.MAX_VALUE, true);
        if (may <= 0) {
            return 0;
        }
        int taken = target.receiveEnergy(may, false);
        return give(taken, false);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PowerCouplingBlockEntity be) {
        be.tick(level, pos, state);
    }

    void tick(Level level, BlockPos pos, BlockState state) {
        // every block pushes out of its own front
        Direction front = state.getValue(PowerCouplingBlock.FACING);
        BlockEntity there = level.isLoaded(pos.relative(front)) ? level.getBlockEntity(pos.relative(front)) : null;
        if (there != null) {
            there.getCapability(ForgeCapabilities.ENERGY, front.getOpposite()).ifPresent(this::pushTo);
        }
        if (root() != this) {
            return;
        }
        // the root: the figures and the state once a second
        if (++clock % 20 == 0) {
            inRate = inSum / 20.0;
            outRate = outSum / 20.0;
            inSum = 0;
            outSum = 0;
            MobileCoreBlockEntity c = core();
            PowerCouplingBlock.Flow f = switchedOff() || c == null ? PowerCouplingBlock.Flow.NONE
                    : inRate + outRate > 0 ? PowerCouplingBlock.Flow.FLOWING
                    : EnergyBus.charge(c) >= EnergyBus.capacity(c) ? PowerCouplingBlock.Flow.FULL : PowerCouplingBlock.Flow.NONE;
            if (state.getValue(PowerCouplingBlock.STATE) != f) {
                for (BlockPos p : cells()) {
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(PowerCouplingBlock.STATE) && s.getValue(PowerCouplingBlock.STATE) != f) {
                        level.setBlock(p, s.setValue(PowerCouplingBlock.STATE, f), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** FE a tick in and out over the last second (the root's). */
    public double inRate() {
        return root().inRate;
    }

    public double outRate() {
        return root().outRate;
    }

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
        if (cap == ForgeCapabilities.ENERGY) {
            return side != null && side == getBlockState().getValue(PowerCouplingBlock.FACING) ? outCap.cast() : inCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        inCap.invalidate();
        outCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        inCap = LazyOptional.of(() -> in);
        outCap = LazyOptional.of(() -> out);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new PowerCouplingMenu(id, inv, worldPosition, data);
    }

    /** One face's store: taking (back and sides) or giving (front). */
    private final class Side implements IEnergyStorage {
        private final boolean takes;

        Side(boolean takes) {
            this.takes = takes;
        }

        @Override
        public int receiveEnergy(int max, boolean simulate) {
            return takes ? receive(max, simulate) : 0;
        }

        @Override
        public int extractEnergy(int max, boolean simulate) {
            return takes ? 0 : give(max, simulate);
        }

        @Override
        public int getEnergyStored() {
            MobileCoreBlockEntity c = root().core();
            return c == null ? 0 : (int) Math.min(Integer.MAX_VALUE, EnergyBus.charge(c));
        }

        @Override
        public int getMaxEnergyStored() {
            MobileCoreBlockEntity c = root().core();
            return c == null ? 0 : (int) Math.min(Integer.MAX_VALUE, EnergyBus.capacity(c));
        }

        @Override
        public boolean canExtract() {
            return !takes;
        }

        @Override
        public boolean canReceive() {
            return takes;
        }
    }
}
