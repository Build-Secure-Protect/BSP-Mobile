package com.mrgregles.bsp_mobile.compat.create;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.DriveCoupling;
import com.mrgregles.bsp_mobile.construct.DriveCouplingMenu;
import com.mrgregles.bsp_mobile.construct.EnergyBus;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A Drive Coupling's port, or one of a Gearbox Coupling's eight blocks, as a Create kinetic block entity (MB-60f; D326,
 * D350, D351). IN: it puts 4 SU a RPM on the shaft and gives the bus 1 FE a tick for every 2 RPM (nothing under 32 RPM,
 * nothing while the network is overstressed). OUT: while the bus is above the couplings' reserve it turns the shaft at
 * 64 RPM with 1,024 SU of capacity and draws 40 FE a tick; below it, it lets the shaft go. Only the four front blocks of
 * a Gearbox carry a port; the rest take no part. The mode lives in the blockstate (the wrench's look), read each tick.
 * The root (the Drive Coupling, or the Gearbox's controller) sums its ports for the screen and sets their {@code state}
 * once a second. Server side.
 */
public class CreateDriveCouplingBlockEntity extends GeneratingKineticBlockEntity implements MenuProvider {
    private boolean running;
    @Nullable
    private DriveCoupling.Mode last;
    private int clock, fe;
    private long coreTick = -1000;
    @Nullable
    private MobileCoreBlockEntity core;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return figure(i);
        }

        @Override
        public void set(int i, int value) {}

        @Override
        public int getCount() {
            return DriveCouplingMenu.DATA;
        }
    };

    public CreateDriveCouplingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    /** Whether OUT is turning its shaft is kept with the speed Create saves, so a load does not restart it (B328). */
    @Override
    protected void write(net.minecraft.nbt.CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.putBoolean("Running", running);
    }

    @Override
    protected void read(net.minecraft.nbt.CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        running = tag.getBoolean("Running");
    }

    /** True when this block carries a shaft port. */
    private boolean port() {
        BlockState s = getBlockState();
        return !s.hasProperty(DriveCoupling.SLICE) || DriveCoupling.front(s.getValue(DriveCoupling.SLICE));
    }

    private DriveCoupling.Mode mode() {
        BlockState s = getBlockState();
        return s.hasProperty(DriveCoupling.MODE) ? s.getValue(DriveCoupling.MODE) : DriveCoupling.Mode.IN;
    }

    @Override
    public float getGeneratedSpeed() {
        return mode() == DriveCoupling.Mode.OUT && running && port() ? MobileConfig.driveOutRpm() : 0;
    }

    @Override
    public float calculateStressApplied() {
        float v = mode() == DriveCoupling.Mode.IN && port() ? (float) MobileConfig.driveSuPerRpm() : 0;
        lastStressApplied = v;
        return v;
    }

    @Override
    public float calculateAddedStressCapacity() {
        float v = mode() == DriveCoupling.Mode.OUT && port() ? (float) MobileConfig.driveOutCapacity() / MobileConfig.driveOutRpm() : 0;
        lastCapacityProvided = v;
        return v;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        DriveCoupling.Mode m = mode();
        if (last == null) {
            last = m; // loaded: its mode is no flip (B328: read as one, an OUT coupling let its shaft go and took it again on every load)
        }
        if (m != last) {
            // the wrench flipped it: let the shaft go or take it, and tell the network the new stress
            last = m;
            running = false;
            updateGeneratedRotation();
            if (hasNetwork()) {
                getOrCreateNetwork().updateStressFor(this, calculateStressApplied());
                getOrCreateNetwork().updateCapacityFor(this, calculateAddedStressCapacity());
            }
        }
        MobileCoreBlockEntity c = core();
        fe = 0;
        if (port() && c != null) {
            if (m == DriveCoupling.Mode.IN) {
                int want = isOverStressed() ? 0 : DriveCoupling.feIn(getSpeed());
                fe = (int) EnergyBus.offer(c, want, false);
            } else {
                int draw = MobileConfig.driveOutDraw();
                long above = EnergyBus.charge(c) - (long) Math.ceil(EnergyBus.capacity(c) * MobileConfig.couplingReserve());
                boolean can = above >= draw;
                if (can != running) {
                    running = can;
                    updateGeneratedRotation();
                }
                if (running) {
                    fe = -(int) EnergyBus.take(c, draw, false);
                }
            }
        } else if (running) {
            running = false;
            updateGeneratedRotation();
        }
        if (root() == this && ++clock % 20 == 0) {
            float rpm = Math.abs(maxSpeed());
            DriveCoupling.Turn t = rpm <= 0 ? DriveCoupling.Turn.NONE
                    : m == DriveCoupling.Mode.IN && DriveCoupling.slow(rpm) ? DriveCoupling.Turn.SLOW : DriveCoupling.Turn.TURNING;
            DriveCoupling.setState(level, worldPosition, t);
        }
    }

    /** The coupling's root: the Gearbox's controller, or this block. */
    private CreateDriveCouplingBlockEntity root() {
        if (level != null && getBlockState().hasProperty(DriveCoupling.SLICE)) {
            BlockPos r = DriveCoupling.root(level, worldPosition);
            if (level.getBlockEntity(r) instanceof CreateDriveCouplingBlockEntity c) {
                return c;
            }
        }
        return this;
    }

    /** This coupling's port block entities (the root's view). */
    private List<CreateDriveCouplingBlockEntity> ports() {
        if (level == null) {
            return List.of(this);
        }
        List<CreateDriveCouplingBlockEntity> out = new java.util.ArrayList<>();
        for (BlockPos p : DriveCoupling.blocks(level, root().worldPosition)) {
            if (level.getBlockEntity(p) instanceof CreateDriveCouplingBlockEntity c && c.port()) {
                out.add(c);
            }
        }
        return out;
    }

    private float maxSpeed() {
        float best = 0;
        for (CreateDriveCouplingBlockEntity c : ports()) {
            best = Math.max(best, Math.abs(c.getSpeed()));
        }
        return best;
    }

    /** The screen's figures, from the root's ports. */
    private int figure(int i) {
        CreateDriveCouplingBlockEntity r = root();
        List<CreateDriveCouplingBlockEntity> ports = r.ports();
        MobileCoreBlockEntity c = r.core();
        return switch (i) {
            case DriveCouplingMenu.D_MODE -> r.mode().ordinal();
            case DriveCouplingMenu.D_RPM -> Math.round(r.maxSpeed());
            case DriveCouplingMenu.D_SU -> {
                double su = 0;
                for (CreateDriveCouplingBlockEntity p : ports) {
                    su += p.mode() == DriveCoupling.Mode.IN ? DriveCoupling.stressIn(p.getSpeed()) : (p.running ? MobileConfig.driveOutCapacity() : 0);
                }
                yield (int) Math.min(Short.MAX_VALUE, Math.round(su));
            }
            case DriveCouplingMenu.D_FE -> {
                int sum = 0;
                for (CreateDriveCouplingBlockEntity p : ports) {
                    sum += p.fe;
                }
                yield Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sum));
            }
            case DriveCouplingMenu.D_BUS -> c == null ? -1 : (int) Math.round(EnergyBus.fill(c) * 1000);
            case DriveCouplingMenu.D_STATE -> r.getBlockState().hasProperty(DriveCoupling.STATE) ? r.getBlockState().getValue(DriveCoupling.STATE).ordinal() : 0;
            case DriveCouplingMenu.D_PORTS -> ports.size();
            case DriveCouplingMenu.D_CREATE -> 1;
            default -> 0;
        };
    }

    @Nullable
    private MobileCoreBlockEntity core() {
        if (level == null) {
            return null;
        }
        if (level.getGameTime() - coreTick >= 20 || (core != null && core.isRemoved())) {
            coreTick = level.getGameTime();
            core = level instanceof ServerLevel server
                    ? ValkyrienSkiesBridge.constructAt(level, worldPosition)
                    .flatMap(k -> ConstructCache.coreFor(server, k.id()).filter(be -> be.shipId() == k.id() && !be.isRemoved())).orElse(null)
                    : null;
        }
        return core;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new DriveCouplingMenu(id, inv, root().worldPosition, data);
    }

    /** Opens the coupling's screen on its root. */
    static void open(Level level, BlockPos pos, Player player) {
        if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp && level.getBlockEntity(pos) instanceof CreateDriveCouplingBlockEntity be) {
            CreateDriveCouplingBlockEntity r = be.root();
            BlockPos at = r.worldPosition;
            net.minecraftforge.network.NetworkHooks.openScreen(sp, r, buf -> buf.writeBlockPos(at));
        }
    }
}
