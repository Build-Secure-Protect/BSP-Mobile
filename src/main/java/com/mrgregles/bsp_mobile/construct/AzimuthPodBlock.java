package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Azimuth Pod (MB-30i: D405 to D412; DS30's T4 variant; a stand-in look until the hand-over: D142): this
 * controller, the pod, hangs below its mount, an {@link AzimuthPodPartBlock} filler, a fixed 1×1×2 (D409). Its facing is
 * horizontal, its blades toward the placer. A and D swing its push up to {@link Drive#POD_DEGREES} the way that turns the
 * construct, at once, back to straight with the key let go (D407); the helm's own turn stays (D408). A Mobile Engine
 * touching the mount, or the pod but in front of its blades, turns it (D406), full with {@link #NEEDS} tiles, each
 * burning more than the plain rate so its push per fuel is the Large's (D405). It pushes by how deep the pod lies in the
 * water and has the Small Marine Propeller's clear space, none beyond itself. Its look (Cast Bronze or Scimitar) is the
 * pod's block entity, switched with the wrench from either block (D410). Either block broken breaks the whole, dropping
 * one. T4, a quarter tougher than the Ducted (D412).
 */
public class AzimuthPodBlock extends MarinePropellerBlock {
    public static final int NEEDS = 4;
    private static final VoxelShape SHAPE = Block.box(2, 2, 2, 14, 14, 14);

    public AzimuthPodBlock() {
        super(false, 4, Properties.of().mapColor(MapColor.SNOW).strength(3.0F * 1.25F * 1.25F, 6.0F * 1.25F * 1.25F).sound(SoundType.METAL).noOcclusion()
                .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    }

    @Override
    public double thrust() {
        return 1000 * MobileConfig.partsMarineAzimuthThrust();
    }

    @Override
    public int needs() {
        return NEEDS;
    }

    @Override
    public int disc() {
        return 1;
    }

    /** Its engine's burn a tile against the plain rate: its thrust a tile over the Large's thrust a tile (D405). */
    @Override
    public double burn() {
        double perTile = MobileConfig.partsMarineLargeThrust() / ModBlocks.MOBILE_MARINE_PROPELLER_LARGE.get().needs();
        return perTile <= 0 ? 1 : thrust() / (1000 * perTile * needs());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    /** Horizontal, its blades toward the placer (D409); the item puts it a block below where the player aims ({@link Item}). */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = facing(defaultBlockState(), ctx.getHorizontalDirection().getOpposite(), Direction.NORTH);
        return fits(ctx.getLevel(), ctx.getClickedPos(), state) ? state : null;
    }

    /** True when the mount's cell, above the pod, is free. */
    public boolean fits(LevelReader level, BlockPos pod, BlockState state) {
        BlockPos m = pod.above();
        return FillerCells.free(level, m); // nobody standing there either (MB-30l)
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        fill(level, pos, state);
    }

    private static void fill(Level level, BlockPos pod, BlockState state) {
        level.setBlock(pod.above(), ModBlocks.MOBILE_AZIMUTH_POD_PART.get().state(state.getValue(FACING)), Block.UPDATE_ALL);
    }

    /** Sets a whole Azimuth Pod down, the pod at {@code pod}, when it fits; for tests and commands. */
    public static boolean place(Level level, BlockPos pod, Direction facing) {
        AzimuthPodBlock block = ModBlocks.MOBILE_AZIMUTH_POD.get();
        BlockState state = facing(block.defaultBlockState(), facing.getAxis().isHorizontal() ? facing : Direction.NORTH, Direction.NORTH);
        if (!level.getBlockState(pod).canBeReplaced() || !block.fits(level, pod, state)) {
            return false;
        }
        level.setBlock(pod, state, Block.UPDATE_ALL);
        fill(level, pod, state);
        return true;
    }

    /** True when its mount stands above it. */
    public static boolean whole(LevelReader level, BlockPos pod) {
        return level.getBlockState(pod.above()).is(ModBlocks.MOBILE_AZIMUTH_POD_PART.get());
    }

    /** The mount went: if it really is gone, the pod breaks and drops its item once (as the Ducted). */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!whole(level, pos)) {
            level.destroyBlock(pos, WholeBreak.drops(level, pos)); // by damage's roll when damage broke a filler (B326, B30)
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level.getBlockState(pos.above()).is(ModBlocks.MOBILE_AZIMUTH_POD_PART.get())) {
            level.removeBlock(pos.above(), false);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /**
     * The Mobile Engine tile that turns it (D406): the block behind the pod first, else any touching the pod but from in
     * front of its blades, else any touching the mount.
     */
    @Nullable
    static BlockPos podDriver(BlockGetter level, BlockPos pod, BlockState state) {
        Direction f = state.getValue(FACING);
        BlockPos behind = pod.relative(f.getOpposite());
        if (level.getBlockState(behind).getBlock() instanceof EngineBlock) {
            return behind;
        }
        for (Direction d : Direction.values()) {
            if (d != f && level.getBlockState(pod.relative(d)).getBlock() instanceof EngineBlock) {
                return pod.relative(d);
            }
        }
        BlockPos mount = pod.above();
        for (Direction d : Direction.values()) {
            if (d != Direction.DOWN && level.getBlockState(mount.relative(d)).getBlock() instanceof EngineBlock) {
                return mount.relative(d);
            }
        }
        return null;
    }

    /** The pod's item: aimed at a block, it puts the mount where a block would go and the pod below it (D409). */
    public static class Item extends PartBlock.PartBlockItem {
        public Item(Block block, net.minecraft.world.item.Item.Properties props) {
            super(block, "mobile_azimuth_pod", props);
        }

        /**
         * Moves the placing a block down before anything else reads it: Valkyrien Skies' placing mixin reads the state from
         * the context {@code place} was given, so a context changed in {@code updatePlacementContext} would not reach it.
         */
        @Override
        public InteractionResult place(BlockPlaceContext ctx) {
            if (!ctx.canPlace()) {
                return InteractionResult.FAIL;
            }
            BlockPos pod = ctx.getClickedPos().below();
            if (ctx.getLevel().isOutsideBuildHeight(pod)) {
                return InteractionResult.FAIL;
            }
            BlockPlaceContext below = BlockPlaceContext.at(ctx, pod, ctx.getClickedFace());
            if (!below.getClickedPos().equals(pod) || !below.canPlace()) {
                return InteractionResult.FAIL; // the cell below taken (D409), deep snow included: never a cell further off (B205)
            }
            return super.place(below);
        }
    }
}
