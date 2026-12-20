package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * What a Mobile Core remembers: the construct's name (D18), its tier (D4), its owner, the id of the Valkyrien Skies
 * ship it became when assembled (0 while not assembled), whether a Mobile Core Lock binds it to its owner (D27 to
 * D31), and the steal running on it, if one is. Name and tier travel on the dropped item (the loot table copies them)
 * and come back when it is placed again; the lock drops as its own item.
 */
public class MobileCoreBlockEntity extends BlockEntity {
    public static final int NAME_MAX = 32;
    private String name = "";
    private int tier = 1;
    @Nullable
    private UUID owner;
    private String ownerName = "";
    private long shipId;
    private boolean locked;
    // the steal in progress (D31): none while thief is null
    @Nullable
    private UUID thief;
    private String thiefName = "";
    private int stealTotal, stealLeft, stealGrace;
    private boolean stealOutside;
    // the flight plan (D63): waypoints in world coordinates, the cruise height above the ground, the next waypoint
    private final java.util.List<BlockPos> waypoints = new java.util.ArrayList<>();
    private int cruise;
    private int planNext;
    private boolean planRunning;
    private int pulseTicks;
    /** The energy bus's charge, FE (MB-60b, D320, D321): saved with the core, never put on its item, so it is lost when the core breaks. */
    private long busCharge;
    // what the core's own ticker knows about the construct (never saved): the parts and rules aboard, the helms, the region
    @Nullable
    private Parts aboardParts;
    private ConstructRules aboardRules = ConstructRules.FREE;
    private int helmsAboard;
    private boolean aboardClosed;
    private int aboardRefresh;
    private boolean coreDriving;
    /**
     * True once the construct's engines and jets have had their facings since the physics pass (D113, MB-16e): a new
     * core starts so, and a core saved without the mark (an older world or blueprint) is checked once by
     * {@link Refacing} at the construct's first gather.
     */
    private boolean faced = true;

    public MobileCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MOBILE_CORE_ENTITY.get(), pos, state);
    }

    public String name() {
        return name;
    }

    public int tier() {
        return tier;
    }

    /** The energy bus's charge, FE ({@link EnergyBus} keeps it within the tier's size). */
    public long busCharge() {
        return busCharge;
    }

    /** Sets the bus's charge; saved, not sent to clients (the HUD and the HELM tab carry it), so no block update. */
    void setBusCharge(long fe) {
        if (fe != busCharge) {
            busCharge = Math.max(0, fe);
            setChanged();
        }
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    /** False for a core saved before the physics pass's facings, until {@link Refacing} has looked at its construct (D113). */
    public boolean faced() {
        return faced;
    }

    public void markFaced() {
        if (!faced) {
            faced = true;
            setChanged();
        }
    }

    public long shipId() {
        return shipId;
    }

    public boolean isAssembled() {
        return shipId != 0;
    }

    public boolean locked() {
        return locked;
    }

    public void setName(String name) {
        this.name = name.length() > NAME_MAX ? name.substring(0, NAME_MAX) : name;
        changed();
    }

    public void setTier(int tier) {
        this.tier = Tiers.clamp(tier);
        changed();
    }

    public void setOwner(@Nullable UUID owner, String ownerName) {
        this.owner = owner;
        this.ownerName = ownerName;
        changed();
    }

    public void setShipId(long shipId) {
        this.shipId = shipId;
        changed();
    }

    /** Binds the core to {@code owner} (D29): they become its owner and the core is locked. */
    public void lock(UUID owner, String ownerName) {
        this.owner = owner;
        this.ownerName = ownerName;
        this.locked = true;
        changed();
    }

    public void unlock() {
        this.locked = false;
        endSteal();
    }

    // ------------------------------------------------------------------ the steal

    public boolean stealRunning() {
        return thief != null;
    }

    @Nullable
    public UUID thief() {
        return thief;
    }

    public String thiefName() {
        return thiefName;
    }

    public int stealTotal() {
        return stealTotal;
    }

    public int stealLeft() {
        return stealLeft;
    }

    public int stealGrace() {
        return stealGrace;
    }

    public boolean stealOutside() {
        return stealOutside;
    }

    public void startSteal(UUID thief, String thiefName, int totalTicks, int graceTicks) {
        this.thief = thief;
        this.thiefName = thiefName;
        this.stealTotal = Math.max(1, totalTicks);
        this.stealLeft = this.stealTotal;
        this.stealGrace = graceTicks;
        this.stealOutside = false;
        changed();
    }

    /** One tick of the steal: the time left and the grace left outside the radius. Saved, not broadcast (the screen polls). */
    public void stealTick(int left, int grace, boolean outside) {
        this.stealLeft = left;
        this.stealGrace = grace;
        this.stealOutside = outside;
        setChanged();
    }

    /** Shortens a running steal (admin tools and tests). */
    public void setStealTicks(int left, int grace) {
        if (thief != null) {
            this.stealLeft = Math.max(1, left);
            this.stealGrace = grace;
            setChanged();
        }
    }

    public void endSteal() {
        this.thief = null;
        this.thiefName = "";
        this.stealTotal = this.stealLeft = this.stealGrace = 0;
        this.stealOutside = false;
        changed();
    }

    // ------------------------------------------------------------------ the plan

    public java.util.List<BlockPos> waypoints() {
        return java.util.Collections.unmodifiableList(waypoints);
    }

    public int cruise() {
        return cruise;
    }

    public int planNext() {
        return planNext;
    }

    public boolean planRunning() {
        return planRunning;
    }

    public void addWaypoint(BlockPos pos) {
        waypoints.add(pos.immutable());
        changed();
    }

    public void removeLastWaypoint() {
        if (!waypoints.isEmpty()) {
            waypoints.remove(waypoints.size() - 1);
            if (planNext > waypoints.size()) {
                planNext = waypoints.size();
            }
            changed();
        }
    }

    public void setCruise(int cruise) {
        this.cruise = cruise;
        changed();
    }

    public void setPlanRunning(boolean running, int next) {
        this.planRunning = running;
        this.planNext = next;
        changed();
    }

    @Nullable
    Parts aboardParts() {
        return aboardParts;
    }

    ConstructRules aboardRules() {
        return aboardRules;
    }

    public int helmsAboard() {
        return helmsAboard;
    }

    boolean aboardClosed() {
        return aboardClosed;
    }

    void setAboard(Parts parts, ConstructRules rules, int helms, boolean closed) {
        this.aboardParts = parts;
        this.aboardRules = rules;
        this.helmsAboard = helms;
        this.aboardClosed = closed;
    }

    /** True once every {@code every} ticks: the core's slow checks (the gather, the helms) run then. */
    boolean aboardRefreshDue(int every) {
        if (--aboardRefresh <= 0) {
            aboardRefresh = every;
            return true;
        }
        return false;
    }

    boolean coreDriving() {
        return coreDriving;
    }

    void setCoreDriving(boolean driving) {
        this.coreDriving = driving;
    }

    /** The redstone pulse on arrival (D66): 15 for {@code ticks}. */
    public void pulse(int ticks) {
        this.pulseTicks = ticks;
        if (level != null) {
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    public int signal() {
        return pulseTicks > 0 ? 15 : 0;
    }

    void tickPulse() {
        if (pulseTicks > 0 && --pulseTicks == 0 && level != null) {
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Name", name);
        tag.putInt("Tier", tier);
        tag.putBoolean("Faced", faced);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putLong("Ship", shipId);
        tag.putBoolean("Locked", locked);
        tag.putLong("Bus", busCharge);
        if (thief != null) {
            tag.putUUID("Thief", thief);
            tag.putString("ThiefName", thiefName);
            tag.putInt("StealTotal", stealTotal);
            tag.putInt("StealLeft", stealLeft);
            tag.putInt("StealGrace", stealGrace);
            tag.putBoolean("StealOutside", stealOutside);
        }
        long[] wps = new long[waypoints.size()];
        for (int i = 0; i < wps.length; i++) {
            wps[i] = waypoints.get(i).asLong();
        }
        tag.putLongArray("Plan", wps);
        tag.putInt("Cruise", cruise);
        tag.putInt("PlanNext", planNext);
        tag.putBoolean("PlanRunning", planRunning);
        if (!lost.isEmpty()) {
            CompoundTag h = new CompoundTag();
            long[] at = new long[lost.size()];
            int[] hp = new int[lost.size()];
            int i = 0;
            for (var e : lost.long2FloatEntrySet()) {
                at[i] = e.getLongKey();
                hp[i++] = Float.floatToIntBits(e.getFloatValue());
            }
            h.putLongArray("At", at);
            h.putInt("Keys", 2); // positions from the core (MB-16b)
            h.putIntArray("Lost", hp);
            tag.put("Health", h);
        }
        if (!plated.isEmpty()) {
            tag.putLongArray("Plated", plated.toLongArray());
            tag.putInt("PlatedKeys", 2);
        }
    }

    /**
     * The health its construct's blocks have lost (MB-15f): the block's position from the core, packed, to points lost;
     * only damaged blocks. Keyed from the core so a release and a new assembly carry it over (MB-16b).
     */
    private final it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap lost = new it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap();

    public it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap healthLost() {
        return lost;
    }

    /** The blocks fitted with Hull Plating (MB-15g): their positions from the core, packed. */
    private final it.unimi.dsi.fastutil.longs.LongOpenHashSet plated = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

    public it.unimi.dsi.fastutil.longs.LongOpenHashSet plated() {
        return plated;
    }

    /** A block's key in the health map and the plating: its position from the core, packed. */
    public long key(BlockPos p) {
        return p.subtract(worldPosition).asLong();
    }

    /** The block a key stands for, where the core is now. */
    public BlockPos at(long key) {
        return worldPosition.offset(BlockPos.of(key));
    }

    /**
     * After a release (the core now here, the blocks moved and turned): every key re-made through where its block
     * went; a block that did not move is forgotten (MB-16b).
     */
    public void remap(java.util.Map<BlockPos, BlockPos> moved, BlockPos oldCore) {
        it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap was = new it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap(lost);
        it.unimi.dsi.fastutil.longs.LongOpenHashSet wasPlated = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(plated);
        lost.clear();
        plated.clear();
        for (var e : was.long2FloatEntrySet()) {
            BlockPos to = moved.get(oldCore.offset(BlockPos.of(e.getLongKey())));
            if (to != null) {
                lost.put(key(to), e.getFloatValue());
            }
        }
        for (long k : wasPlated) {
            BlockPos to = moved.get(oldCore.offset(BlockPos.of(k)));
            if (to != null) {
                plated.add(key(to));
            }
        }
        setChanged();
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        name = tag.getString("Name");
        tier = tag.contains("Tier") ? Tiers.clamp(tag.getInt("Tier")) : 1;
        faced = tag.getBoolean("Faced");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        shipId = tag.getLong("Ship");
        locked = tag.getBoolean("Locked");
        busCharge = Math.max(0, tag.getLong("Bus"));
        thief = tag.hasUUID("Thief") ? tag.getUUID("Thief") : null;
        thiefName = tag.getString("ThiefName");
        stealTotal = tag.getInt("StealTotal");
        stealLeft = tag.getInt("StealLeft");
        stealGrace = tag.getInt("StealGrace");
        stealOutside = tag.getBoolean("StealOutside");
        waypoints.clear();
        for (long l : tag.getLongArray("Plan")) {
            waypoints.add(BlockPos.of(l));
        }
        cruise = tag.getInt("Cruise");
        planNext = tag.getInt("PlanNext");
        planRunning = tag.getBoolean("PlanRunning");
        plated.clear();
        boolean platedAbsolute = !tag.contains("PlatedKeys");
        for (long l : tag.getLongArray("Plated")) {
            plated.add(platedAbsolute ? key(BlockPos.of(l)) : l);
        }
        lost.clear();
        if (tag.contains("Health")) {
            CompoundTag h = tag.getCompound("Health");
            long[] at = h.getLongArray("At");
            int[] hp = h.getIntArray("Lost");
            boolean absolute = h.getInt("Keys") < 2; // saved before the keys were made relative to the core
            for (int i = 0; i < Math.min(at.length, hp.length); i++) {
                lost.put(absolute ? key(BlockPos.of(at[i])) : at[i], Float.intBitsToFloat(hp[i]));
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = saveWithoutMetadata();
        tag.remove("Health"); // the clients get health as bands, only near the construct (MB-15f)
        tag.remove("Plated"); // and the plating with them (MB-15g)
        tag.remove("Bus"); // the bus's charge changes every second: the HUD and the HELM tab carry it (MB-60b)
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
