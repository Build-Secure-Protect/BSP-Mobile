package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A Combustor cell (MB-60d). The bank's controller (its left end) works once a second: it finds the fuel network its
 * cells touch (the construct's networks from the last gather), asks the bus how much room it has, burns at most its
 * cells' rate and no more than that room's worth from the network's tanks, and gives the bus the FE. Off an assembled
 * construct it does nothing. The figures it keeps are for the screen. Server ticks; nothing saved (it works from the
 * tanks and the bus).
 */
public class CombustorBlockEntity extends BlockEntity implements MenuProvider {
    /** What the bank is doing, for the screen and its {@code burn}. */
    public enum Status { DRY, NO_BUS, PILOT, BURNING, FULL }

    /** The screen's figures, in order (each a short): worth burnt a second and its most (tenths), FE a tick, burn,
     *  the bus's fill (thousandths, -1 none), status, cells, the fuel's registry number (-1 none), its worth (tenths), tier,
     *  and the FE a millibucket of it gives here. */
    public static final int D_BURNT = 0, D_MOST = 1, D_OUTPUT = 2, D_BURN = 3, D_BUS = 4, D_STATUS = 5, D_CELLS = 6, D_FLUID = 7, D_WORTH = 8,
            D_TIER = 9, D_FE_MB = 10, DATA = 11;

    private int clock, cells = 1, fluid = -1;
    private double burnt, worth;
    private Status status = Status.DRY;
    /** The game time it last burnt fuel, for its sound (MB-60j; -1 never; saved, so a reload does not cut its sputter). */
    private long lastBurnt = -1;
    @Nullable
    private MobileCoreBlockEntity core;
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case D_BURNT -> (int) Math.min(Short.MAX_VALUE, Math.round(burnt * 10));
                case D_MOST -> (int) Math.min(Short.MAX_VALUE, Math.round(most() * 10));
                case D_OUTPUT -> (int) Math.min(Short.MAX_VALUE, Math.round(burnt * MobileConfig.combustorFePerWorth() / 20));
                case D_BURN -> getBlockState().hasProperty(CombustorBlock.BURN) ? getBlockState().getValue(CombustorBlock.BURN) : 0;
                case D_BUS -> core == null ? -1 : (int) Math.round(EnergyBus.fill(core) * 1000);
                case D_STATUS -> status.ordinal();
                case D_CELLS -> cells;
                case D_FLUID -> fluid;
                case D_WORTH -> (int) Math.min(Short.MAX_VALUE, Math.round(worth * 10));
                case D_TIER -> tier();
                case D_FE_MB -> (int) Math.min(Short.MAX_VALUE, Math.round(worth * MobileConfig.combustorFePerWorth()));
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

    public CombustorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_COMBUSTOR_ENTITY.get(), pos, state);
    }

    private int tier() {
        return getBlockState().getBlock() instanceof CombustorBlock c ? c.tier() : 2;
    }

    /** The most the bank burns a second (worth): its cells times a cell's rate. */
    public double most() {
        return cells * MobileConfig.combustorRate(tier());
    }

    /** What a cell of {@code tier} gives the bus a tick at its most (FE). */
    public static double cellOutput(int tier) {
        return MobileConfig.combustorRate(tier) * MobileConfig.combustorFePerWorth() / 20;
    }

    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("LastBurnt", lastBurnt);
    }

    @Override
    public void load(net.minecraft.nbt.CompoundTag tag) {
        super.load(tag);
        lastBurnt = tag.contains("LastBurnt") ? tag.getLong("LastBurnt") : -1;
    }

    /** The game time it last burnt fuel (-1 never). */
    public long lastBurnt() {
        return lastBurnt;
    }

    public Status status() {
        return status;
    }

    /** Worth burnt in the last second. */
    public double burnt() {
        return burnt;
    }

    public int cells() {
        return cells;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CombustorBlockEntity be) {
        if (!CombustorBlock.controller(state)) {
            be.status = Status.DRY;
            return; // the bank's left end burns for it
        }
        if (be.clock++ % 20 == 0) {
            be.second(level, pos, state);
        }
    }

    /** One second's work. */
    private void second(Level level, BlockPos pos, BlockState state) {
        List<BlockPos> bank = Grown.box(level, pos);
        cells = Math.max(1, bank.size());
        core = findCore(level, pos);
        burnt = 0;
        List<FuelTankBlockEntity> tanks = List.of();
        if (core != null && level instanceof ServerLevel server) {
            Optional<ConstructCache.Entry> e = ConstructCache.forShip(server, core.shipId());
            if (e.isPresent()) {
                tanks = tanks(level, e.get().fuel(), bank);
            }
        }
        fluid = -1;
        worth = 0;
        for (FuelTankBlockEntity t : tanks) {
            if (!t.tank().getFluid().isEmpty()) {
                Fluid f = t.tank().getFluid().getFluid();
                fluid = BuiltInRegistries.FLUID.getId(f);
                worth = Fuel.worth(f);
                break;
            }
        }
        if (core == null) {
            status = Status.NO_BUS;
        } else if (fluid < 0 || worth <= 0) {
            status = Status.DRY;
        } else {
            double perWorth = MobileConfig.combustorFePerWorth();
            double room = EnergyBus.capacity(core) - EnergyBus.charge(core);
            double want = perWorth <= 0 ? 0 : Math.min(most(), room / perWorth);
            if (want <= 0) {
                status = Status.PILOT;
            } else {
                double left = want;
                for (FuelTankBlockEntity t : tanks) {
                    if (left <= 0) {
                        break;
                    }
                    // whole millibuckets only, never past what is wanted (B322: a tank burns whole millibuckets, so asking
                    // it for part of one burnt the whole and the FE past the bus's room, or the cells' most, was lost)
                    double w = t.tank().getFluid().isEmpty() ? 0 : Fuel.worth(t.tank().getFluid().getFluid());
                    double ask = w <= 0 ? 0 : Math.floor(left / w + 1e-9) * w;
                    if (ask <= 0) {
                        continue;
                    }
                    double got = t.burn(ask);
                    burnt += got;
                    left -= got;
                }
                EnergyBus.offer(core, (long) Math.floor(burnt * perWorth), false);
                // less room than a millibucket's worth: the pilot waits (the tanks are not dry)
                status = burnt <= 0 ? Status.PILOT : burnt >= most() - 1e-9 ? Status.FULL : Status.BURNING;
                if (burnt > 0) {
                    lastBurnt = level.getGameTime();
                    setChanged();
                }
            }
        }
        int b = switch (status) {
            case DRY, NO_BUS -> 0;
            case PILOT -> 1;
            case BURNING -> 2;
            case FULL -> 3;
        };
        if (state.getValue(CombustorBlock.BURN) != b) {
            for (BlockPos p : bank) {
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof CombustorBlock && s.getValue(CombustorBlock.BURN) != b) {
                    level.setBlock(p, s.setValue(CombustorBlock.BURN, b), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** The tanks of the fuel network the bank's cells touch (the first found), as engines find theirs (D337). */
    static List<FuelTankBlockEntity> tanks(Level level, Fuel.Networks nets, List<BlockPos> bank) {
        Set<Long> near = new HashSet<>();
        for (BlockPos c : bank) {
            for (Direction d : Direction.values()) {
                near.add(c.relative(d).asLong());
            }
        }
        for (int k = 0; k < nets.tanks().size(); k++) {
            boolean touches = false;
            for (long t : nets.tanks().get(k)) {
                touches |= near.contains(t);
            }
            if (!touches && k < nets.lines().size()) {
                for (long l : nets.lines().get(k)) {
                    touches |= near.contains(l);
                }
            }
            if (touches) {
                List<FuelTankBlockEntity> out = new ArrayList<>();
                for (long t : nets.tanks().get(k)) {
                    if (level.getBlockEntity(BlockPos.of(t)) instanceof FuelTankBlockEntity tank) {
                        out.add(tank);
                    }
                }
                return out;
            }
        }
        return List.of();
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
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new CombustorMenu(id, inv, worldPosition, data);
    }
}
