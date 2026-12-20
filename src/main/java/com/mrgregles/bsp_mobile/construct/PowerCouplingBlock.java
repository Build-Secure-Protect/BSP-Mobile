package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * The Power Coupling (MB-60e; D325, D342 to D348): a switchgear cabinet that trades FE between the construct's energy
 * bus and other mods' cables and machines through Forge's own energy capability. Its back and sides take FE in (up to
 * {@code coupling.rate}, 1,000 a tick); its front gives FE out, pushing into what stores FE there, while the bus is above
 * a quarter full ({@code coupling.reserve}). A redstone signal switches it off both ways. {@code state}: none, flowing,
 * full (the bus takes no more). It works only aboard an assembled construct; Valkyrien Skies keeps a ship's blocks apart
 * from the world's, so it trades with what is aboard (or a wireless network).
 */
public class PowerCouplingBlock extends BaseEntityBlock implements EnergyBus.Machine {
    public enum Flow implements StringRepresentable {
        NONE, FLOWING, FULL;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Flow> STATE = EnumProperty.create("state", Flow.class);

    public PowerCouplingBlock() {
        super(props());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATE, Flow.NONE));
    }

    static Properties props() {
        return Properties.of().mapColor(MapColor.METAL).strength(3.5F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .lightLevel(s -> s.getValue(STATE) == Flow.NONE ? 0 : 4);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STATE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return open(level, pos, player, hand);
    }

    /** Opens the coupling's screen on its controller (sneaking with a block places it against the cabinet). */
    static InteractionResult open(Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (player.isShiftKeyDown() && player.getItemInHand(hand).getItem() instanceof BlockItem) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof PowerCouplingBlockEntity be) {
            PowerCouplingBlockEntity root = be.root();
            BlockPos at = root.getBlockPos();
            NetworkHooks.openScreen(sp, root, buf -> buf.writeBlockPos(at));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerCouplingBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlocks.MOBILE_POWER_COUPLING_ENTITY.get(), PowerCouplingBlockEntity::serverTick);
    }
}
