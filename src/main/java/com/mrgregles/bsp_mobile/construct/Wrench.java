package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What the Engineer's Wrench does to a part (MB-19a, DR8, DR18, DR20; D112, D126 to D128): puts it on a dye channel
 * (the whole box for a grown part; the controller for a jet), cycles its look where the family has more than one (the
 * pontoon's cask and sponson), and from T2 points the Mobile Engine (its front, any of six ways, and a quarter turn
 * about it; the whole engine at once). Every action is checked here on the server: a wrench in hand, the part within
 * the wrench's reach, the tier for it. The pop-up (C8) shows {@link #view} and sends actions; sneak-use cycles the look.
 * STEER and REV wait for the propulsor rules (D127).
 */
public final class Wrench {
    public enum Action { CHANNEL, LOOK, FACE, TURN, STEER, REV }

    /** The tier from which a wrench points engines (D128). */
    public static final int TURN_TIER = 2;

    /**
     * What the pop-up shows for the part at {@code pos}: the block it acts on (a jet's controller), the part's name key,
     * its channel (0 to 15, {@link Channels#HELM}, or -1 for a passive part), its look's name key (null when it has one
     * look), and for a turnable part its facing and turn (null when it cannot turn); for a thrusting part, whether STEER
     * and REV are on ({@code thrusts} false: the part has neither, MB-20g).
     */
    public record View(BlockPos target, String name, int channel, @Nullable String look, @Nullable Direction facing, int turn,
                       boolean thrusts, boolean steer, boolean rev) {
        public View(BlockPos target, String name, int channel, @Nullable String look, @Nullable Direction facing, int turn) {
            this(target, name, channel, look, facing, turn, false, false, false);
        }

        /** The same view with the part's STEER and REV read from its state. */
        View switches(Level level, BlockState s) {
            return Steering.has(s) ? new View(target, name, channel, look, facing, turn, true, Steering.steer(level, target, s), Steering.rev(level, target, s)) : this;
        }

        public boolean passive() {
            return channel < 0;
        }
    }

    private Wrench() {}

    /** The pop-up's view of the part at {@code pos}, or null when the wrench has nothing to do with the block. */
    @Nullable
    public static View view(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        BlockPos target = pos;
        if (s.getBlock() instanceof JetPartBlock part) {
            target = part.controllerPos(pos, s);
            s = level.getBlockState(target);
        }
        if (s.getBlock() instanceof LiftRotorPartBlock) {
            target = LiftRotorPartBlock.controllerPos(pos, s);
            s = level.getBlockState(target);
        }
        if (s.getBlock() instanceof DuctedMarinePropellerPartBlock) {
            target = DuctedMarinePropellerPartBlock.controllerPos(pos, s); // a Ducted Marine Propeller's ring block: its hub (MB-30h, D401)
            s = level.getBlockState(target);
        }
        if (s.getBlock() instanceof DuctedFanPartBlock) {
            target = DuctedFanPartBlock.controllerPos(pos, s); // a Ducted Fan's filler: its hub (MB-30j, D415)
            s = level.getBlockState(target);
        }
        if (s.getBlock() instanceof AzimuthPodPartBlock) {
            target = AzimuthPodPartBlock.controllerPos(pos); // an Azimuth Pod's mount: its pod (MB-30i, D410)
            s = level.getBlockState(target);
        }
        String name = s.getBlock().getDescriptionId();
        if (s.getBlock() instanceof EngineBlock) {
            return new View(target, name, channelOf(level, target, s), null, s.getValue(EngineBlock.FACING), s.getValue(EngineBlock.TURN)).switches(level, s);
        }
        if (s.getBlock() instanceof MarinePropellerBlock && level.getBlockEntity(target) instanceof MarinePropellerBlock.Entity e) {
            // a marine propeller: its channel, and Cast Bronze or Scimitar as its look (MB-20d, DS30); before the Air Propeller, whose subclass it is
            return new View(target, name, channelOf(level, target, s), "look.bsp_mobile." + e.style().getSerializedName(), null, 0).switches(level, s);
        }
        if (s.getBlock() instanceof RigidCellBlock) {
            // a rigid cell: its channel, as a balloon's (MB-40g)
            return new View(target, name, channelOf(level, target, s), null, null, 0).switches(level, s);
        }
        if (s.getBlock() instanceof JetBlock || s.getBlock() instanceof BalloonBlock || s.getBlock() instanceof AirPropellerBlock
                || s.getBlock() instanceof LiftRotorBlock || s.getBlock() instanceof BuiltJetBlock
                || s.getBlock() instanceof LiftFanBlock) {
            return new View(target, name, channelOf(level, target, s), null, null, 0).switches(level, s);
        }
        if (s.getBlock() instanceof PaddlewheelBlock) {
            // a paddlewheel: its channel, and the paddle box as its look (MB-20c)
            return new View(target, name, channelOf(level, target, s), "look.bsp_mobile." + (s.getValue(PaddlewheelBlock.BOXED) ? "boxed" : "open_wheel"), null, 0).switches(level, s);
        }
        if (s.getBlock() instanceof PontoonBlock) {
            return new View(target, name, -1, "look.bsp_mobile." + s.getValue(PontoonBlock.STYLE).getSerializedName(), null, 0).switches(level, s);
        }
        if (s.hasProperty(DriveCoupling.MODE)) {
            // a Drive or Gearbox Coupling (MB-60f, D352): IN and OUT are its looks, kept on its root
            target = DriveCoupling.root(level, pos);
            s = level.getBlockState(target);
            return new View(target, s.getBlock().getDescriptionId(), -1, "look.bsp_mobile.mode_" + s.getValue(DriveCoupling.MODE).getSerializedName(), null, 0);
        }
        if (s.getBlock() instanceof SurfaceBlock surface && surface.job() == SurfaceBlock.Job.FLAP) {
            return new View(target, name, channelOf(level, target, s), null, null, 0).switches(level, s); // a flap's channel (MB-40d, D270)
        }
        if (s.getBlock() instanceof PartBlock || s.getBlock() instanceof FuelTankBlock || s.getBlock() instanceof WheelBlock) {
            return new View(target, name, -1, null, null, 0).switches(level, s);
        }
        return null;
    }

    private static int channelOf(Level level, BlockPos pos, BlockState s) {
        int c = Channels.of(level, pos, s);
        return c < 0 ? Channels.HELM : c;
    }

    /** The wrench in the player's hands (the main hand first), or empty. */
    public static ItemStack held(net.minecraft.world.entity.player.Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = player.getItemInHand(hand);
            if (s.getItem() instanceof EngineersWrenchItem) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Does an action for a player; null when done, else the message saying why not. */
    @Nullable
    public static Component apply(ServerPlayer player, BlockPos pos, Action action, int value) {
        ItemStack wrench = held(player);
        if (!(wrench.getItem() instanceof EngineersWrenchItem item)) {
            return Component.translatable("message.bsp_mobile.wrench.no_wrench");
        }
        Level level = player.level();
        if (!level.isLoaded(pos)) {
            return Component.translatable("message.bsp_mobile.wrench.too_far");
        }
        // far beyond the wrench's reach (and any multiblock's span) before anything of the part is read: reading it could
        // touch the next chunk (B14)
        if (player.position().add(0, player.getEyeHeight(), 0).distanceTo(ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(pos))) > item.reach() + 8) {
            return Component.translatable("message.bsp_mobile.wrench.too_far");
        }
        View v = view(level, pos);
        if (v == null) {
            return Component.translatable("message.bsp_mobile.wrench.not_a_part");
        }
        Vec3 where = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(v.target()));
        if (player.position().add(0, player.getEyeHeight(), 0).distanceTo(where) > item.reach() + 0.5) {
            return Component.translatable("message.bsp_mobile.wrench.too_far");
        }
        if (level instanceof net.minecraft.server.level.ServerLevel server && !Access.mayWork(server, v.target(), player)) {
            return Component.translatable("message.bsp_mobile.locked_part"); // only those the lock admits (D159)
        }
        switch (action) {
            case CHANNEL -> {
                if (v.passive()) {
                    return Component.translatable("message.bsp_mobile.wrench.passive");
                }
                int ch = Math.max(0, Math.min(Channels.HELM, value));
                setChannel(level, v.target(), ch);
                EngineersWrenchItem.remember(wrench, ch);
            }
            case LOOK -> {
                if (v.look() == null) {
                    return Component.translatable("message.bsp_mobile.wrench.one_look");
                }
                BlockState s = level.getBlockState(v.target());
                if (s.getBlock() instanceof PontoonBlock p) {
                    PontoonBlock.Style next = PontoonBlock.Style.values()[(s.getValue(PontoonBlock.STYLE).ordinal() + 1) % PontoonBlock.Style.values().length];
                    p.setStyle(level, Grown.box(level, v.target()), next);
                } else if (level.getBlockEntity(v.target()) instanceof MarinePropellerBlock.Entity e) {
                    e.setStyle(MarinePropellerBlock.Style.values()[(e.style().ordinal() + 1) % MarinePropellerBlock.Style.values().length]);
                } else if (s.getBlock() instanceof PaddlewheelBlock) {
                    PaddlewheelBlock.setBoxed(level, Grown.box(level, v.target()), !s.getValue(PaddlewheelBlock.BOXED));
                } else if (s.hasProperty(DriveCoupling.MODE)) {
                    DriveCoupling.flip(level, v.target()); // the Drive Couplings: IN and OUT (MB-60f, D352)
                }
            }
            case STEER, REV -> {
                if (!v.thrusts()) {
                    return Component.translatable("message.bsp_mobile.wrench.no_steer");
                }
                boolean on = action == Action.STEER ? !v.steer() : !v.rev();
                Steering.set(level, v.target(), action == Action.STEER ? Steering.STEER : Steering.REV, on);
            }
            case FACE, TURN -> {
                if (v.facing() == null) {
                    return Component.translatable("message.bsp_mobile.wrench.cannot_turn");
                }
                if (item.tier() < TURN_TIER) {
                    return Component.translatable("message.bsp_mobile.wrench.tier", TURN_TIER);
                }
                Direction facing = action == Action.FACE ? Direction.from3DDataValue(Math.floorMod(value, 6)) : v.facing();
                int turn = action == Action.TURN ? (v.turn() + 1) & 3 : 0;
                point(level, v.target(), facing, turn);
            }
        }
        ConstructCache.markDirtyAt(level, v.target()); // a live construct flies the part as it now is (MB-22c)
        return null;
    }

    /** Puts the part at {@code pos} on a channel: the whole box of a grown part, else the block itself. */
    static void setChannel(Level level, BlockPos pos, int ch) {
        if (level.getBlockEntity(pos) instanceof Channels.Holder) {
            for (BlockPos p : Grown.box(level, pos)) {
                if (level.getBlockEntity(p) instanceof Channels.Holder h) {
                    h.setChannel(ch);
                }
            }
            return;
        }
        BlockState s = level.getBlockState(pos);
        if (s.hasProperty(Channels.PART_CHANNEL) && s.getValue(Channels.PART_CHANNEL) != ch) {
            level.setBlock(pos, s.setValue(Channels.PART_CHANNEL, ch), Block.UPDATE_ALL);
        }
    }

    /** Points a whole engine a new way: every tile turned, then the tiles join as they now match. */
    static void point(Level level, BlockPos pos, Direction facing, int turn) {
        BlockState first = level.getBlockState(pos);
        if (!(first.getBlock() instanceof EngineBlock engine)) {
            return;
        }
        List<BlockPos> cells = Grown.box(level, pos);
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (s.is(engine)) {
                level.setBlock(p, s.setValue(EngineBlock.FACING, facing).setValue(EngineBlock.TURN, turn & 3)
                        .setValue(Grown.ALONG, Grown.Place.SINGLE).setValue(Grown.ACROSS, Grown.Place.SINGLE), Block.UPDATE_ALL);
            }
        }
        Grown.reform(level, engine, cells);
    }
}
