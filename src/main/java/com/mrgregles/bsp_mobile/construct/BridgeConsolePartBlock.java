package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.PacketDistributor;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * A Bridge Console's desk (MB-50f, D302 to D305): slice 1 the left desk, slice 2 the right, looking the way the console
 * faces. The left desk opens this construct's core screen as if at the core, the right desk Damage Control for this
 * construct, both by their own lock rules (anyone reads; only those the lock admits act). A player who opened the core
 * screen from a desk may work it from within {@link #REACH} of that desk while it stands on the same construct as the
 * core ({@link #reachesCore}, asked by {@link CoreService#canReach}). Dropping nothing itself: the console drops its item.
 */
public class BridgeConsolePartBlock extends Block {
    public static final IntegerProperty SLICE = IntegerProperty.create("slice", 1, 2);
    public static final int LEFT = 1, RIGHT = 2;
    /** How far from the desk its core screen may be worked: the core's own reach and a block. */
    public static final double REACH = 9.0;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);
    /** The desk each player last opened a core screen from (forgotten when they open one at the core). */
    private static final Map<UUID, BlockPos> OPENED = new ConcurrentHashMap<>();
    private final Supplier<? extends BridgeConsoleBlock> controller;

    public BridgeConsolePartBlock(int tier, Supplier<? extends BridgeConsoleBlock> controller) {
        super(Properties.of().mapColor(MapColor.METAL).strength(HelmBlock.hardness(tier), HelmBlock.resistance(tier)).sound(SoundType.METAL).noOcclusion()
                .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK).noLootTable());
        this.controller = controller;
        registerDefaultState(stateDefinition.any().setValue(HelmBlock.FACING, Direction.NORTH).setValue(HelmBlock.LIVE, false).setValue(SLICE, LEFT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HelmBlock.FACING, HelmBlock.LIVE, SLICE);
    }

    public BlockState state(Direction facing, int slice, boolean live) {
        return defaultBlockState().setValue(HelmBlock.FACING, facing).setValue(SLICE, slice).setValue(HelmBlock.LIVE, live);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    /** Where this desk's middle (the helm) stands. */
    public static BlockPos controllerPos(BlockPos pos, BlockState state) {
        Direction facing = state.getValue(HelmBlock.FACING);
        return pos.relative(state.getValue(SLICE) == LEFT ? facing.getClockWise() : facing.getCounterClockWise());
    }

    private boolean controllerAt(Level level, BlockPos ctrl) {
        return level.getBlockState(ctrl).is(controller.get());
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(SLICE) == RIGHT) {
            if (RateLimit.CONSOLE.allow(sp, server.getGameTime())) {
                var view = DamageConsole.view(server, pos, true);
                if (view.isEmpty()) {
                    sp.displayClientMessage(Component.translatable("message.bsp_mobile.console.not_aboard"), true);
                } else {
                    MobileNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), view.get());
                }
            }
            return InteractionResult.CONSUME;
        }
        Optional<BlockPos> core = coreOf(server, pos);
        if (core.isEmpty()) {
            sp.displayClientMessage(Component.translatable("message.bsp_mobile.console.not_aboard"), true);
        } else if (RateLimit.CORE_VIEW.allow(sp, server.getGameTime())) {
            remember(sp, pos);
            CoreService.open(sp, server, core.get());
        }
        return InteractionResult.CONSUME;
    }

    /** The core of the construct a block stands on, or nothing when it is not aboard one. */
    static Optional<BlockPos> coreOf(ServerLevel level, BlockPos pos) {
        return ValkyrienSkiesBridge.constructAt(level, pos).flatMap(c -> ConstructCache.coreFor(level, c.id())).map(be -> be.getBlockPos());
    }

    /** Notes the left desk a player opened the core screen from. */
    public static void remember(ServerPlayer player, BlockPos desk) {
        OPENED.put(player.getUUID(), desk.immutable());
    }

    /** The server stopped (B16). */
    public static void clear() {
        OPENED.clear();
    }

    public static void forget(ServerPlayer player) {
        OPENED.remove(player.getUUID());
    }

    /**
     * True when the player opened a core screen from a left desk that still stands, is within {@link #REACH} of the
     * player's feet, and is aboard the same construct as the core at {@code corePos} (D302). Asks no chunk that is not loaded.
     */
    public static boolean reachesCore(ServerPlayer player, ServerLevel level, BlockPos corePos) {
        BlockPos desk = OPENED.get(player.getUUID());
        if (desk == null || !level.isLoaded(desk) || !level.isLoaded(corePos) || !Reach.within(player, desk, REACH, false)) {
            return false;
        }
        BlockState s = level.getBlockState(desk);
        if (!(s.getBlock() instanceof BridgeConsolePartBlock) || s.getValue(SLICE) != LEFT) {
            return false;
        }
        Optional<ValkyrienSkiesBridge.Construct> a = ValkyrienSkiesBridge.constructAt(level, desk), b = ValkyrienSkiesBridge.constructAt(level, corePos);
        return a.isPresent() && b.isPresent() && a.get().id() == b.get().id();
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
            BlockPos ctrl = controllerPos(pos, state);
            if (controllerAt(level, ctrl)) {
                level.removeBlock(ctrl, false);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            BlockPos ctrl = controllerPos(pos, state);
            if (controllerAt(level, ctrl)) {
                level.scheduleTick(ctrl, level.getBlockState(ctrl).getBlock(), 1);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(controller.get());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HelmBlock.FACING, rotation.rotate(state.getValue(HelmBlock.FACING)));
    }

    /** A mirror swaps left and right: the desk keeps pointing at its middle and the console stays whole. */
    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return state.setValue(HelmBlock.FACING, mirror.mirror(state.getValue(HelmBlock.FACING))).setValue(SLICE, LEFT + RIGHT - state.getValue(SLICE));
    }
}
