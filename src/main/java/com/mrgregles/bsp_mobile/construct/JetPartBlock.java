package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.HitResult;

/**
 * One cell of a multiblock jet engine other than its controller (D77 to D79). Its facing and slice say where the
 * controller stands and which slice of the shell its model draws. It drops nothing itself: breaking it breaks the
 * controller, whose loot table drops the engine's item once, and the controller takes the other fillers with it.
 */
public abstract class JetPartBlock extends Block {
    public static final DirectionProperty FACING = JetBlock.FACING, ROLL = JetBlock.ROLL;
    private final JetSize size;

    protected JetPartBlock(JetSize size) {
        super(Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion()
                .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK).noLootTable());
        this.size = size;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ROLL, Direction.NORTH).setValue(slice(), 1));
    }

    /** The slice property: one per size, since the range is the size's filler count (set before the constructor runs). */
    public abstract IntegerProperty slice();

    public JetSize size() {
        return size;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ROLL, slice());
    }

    public BlockState state(Direction facing, Direction roll, int index) {
        return defaultBlockState().setValue(FACING, facing).setValue(ROLL, roll).setValue(slice(), index);
    }

    /** Where this filler's controller stands. */
    public BlockPos controllerPos(BlockPos pos, BlockState state) {
        return pos.subtract(JetSize.rotate(size.offsets().get(state.getValue(slice())), state.getValue(FACING), state.getValue(ROLL)));
    }

    private boolean controllerAt(Level level, BlockPos ctrl) {
        return level.getBlockState(ctrl).getBlock() instanceof JetBlock jet && jet.size() == size;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
            // a creative player, or one without the tool the engine needs, gets no drop: the controller goes quietly
            // and takes every filler with it (C12)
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
            // mined, blown up or knocked off: the controller checks its engine next tick and, if a cell is really
            // gone, breaks it and drops its item once (D78). Not at once: Valkyrien Skies moves an engine by setting
            // its blocks to air, and an engine moved whole must not drop a second item (MB-16a)
            BlockPos ctrl = controllerPos(pos, state);
            if (controllerAt(level, ctrl)) {
                level.scheduleTick(ctrl, level.getBlockState(ctrl).getBlock(), 1);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /**
     * Blown up: the engine drops what its controller's loot gives to this blast, with the blast's decay (most of a
     * creeper's take survives, little of a big blast's), then goes quietly (C12). The filler itself drops nothing.
     */
    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            BlockPos ctrl = controllerPos(pos, state);
            if (controllerAt(level, ctrl)) {
                BlockState cs = level.getBlockState(ctrl);
                net.minecraft.world.level.storage.loot.LootParams.Builder loot = new net.minecraft.world.level.storage.loot.LootParams.Builder(server)
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.atCenterOf(ctrl))
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, ItemStack.EMPTY)
                        .withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY, level.getBlockEntity(ctrl))
                        .withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, explosion.getDirectSourceEntity());
                if (decays(explosion)) {
                    loot.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.EXPLOSION_RADIUS, DamageEvents.radiusOf(explosion));
                }
                cs.getDrops(loot).forEach(stack -> Block.popResource(level, ctrl, stack));
                level.removeBlock(ctrl, false);
            }
        }
        super.onBlockExploded(state, level, pos, explosion);
    }

    /** True when the blast drops blocks with decay (the game's private field, by its SRG name); true when it cannot be read. */
    static boolean decays(net.minecraft.world.level.Explosion explosion) {
        try {
            Object b = net.minecraftforge.fml.util.ObfuscationReflectionHelper.getPrivateValue(net.minecraft.world.level.Explosion.class, explosion, "f_46010_");
            return b != net.minecraft.world.level.Explosion.BlockInteraction.DESTROY && b != net.minecraft.world.level.Explosion.BlockInteraction.KEEP;
        } catch (RuntimeException e) {
            return true;
        }
    }

    /** A dye on any block of the engine puts the whole engine on a channel (MB-15b): the controller's. */
    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                                     net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        BlockPos ctrl = controllerPos(pos, state);
        if (!controllerAt(level, ctrl)) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        return Channels.dye(level, ctrl, level.getBlockState(ctrl), player, player.getItemInHand(hand));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(ModBlocks.jetItem(size));
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING))).setValue(ROLL, rotation.rotate(state.getValue(ROLL)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** The Medium's fillers: eleven slices. */
    public static class Medium extends JetPartBlock {
        public static final IntegerProperty SLICE = IntegerProperty.create("slice", 1, JetSize.MEDIUM.blocks() - 1);

        public Medium() {
            super(JetSize.MEDIUM);
        }

        @Override
        public IntegerProperty slice() {
            return SLICE;
        }
    }

    /** The Large's fillers: forty-four slices. */
    public static class Large extends JetPartBlock {
        public static final IntegerProperty SLICE = IntegerProperty.create("slice", 1, JetSize.LARGE.blocks() - 1);

        public Large() {
            super(JetSize.LARGE);
        }

        @Override
        public IntegerProperty slice() {
            return SLICE;
        }
    }
}
