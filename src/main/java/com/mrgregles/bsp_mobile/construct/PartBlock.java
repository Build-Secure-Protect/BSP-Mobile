package com.mrgregles.bsp_mobile.construct;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A part (D52): a block that does something for the construct it stands in, counted by number anywhere aboard.
 * Engines add thrust, floaters buoyancy, balloons lift, wings lift from speed (the engine's aerodynamics). Plain
 * blocks otherwise; the wing is a bottom half-slab. The jet engines are {@link JetBlock}s, counted by size.
 */
public class PartBlock extends Block {
    public enum Kind { ENGINE, FLOATER, BALLOON, WING, SURFACE }

    private static final VoxelShape SLAB = Block.box(0, 0, 0, 16, 8, 16);
    private final Kind kind;

    public PartBlock(Kind kind) {
        this(kind, kind == Kind.BALLOON
                ? Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.8F).sound(SoundType.WOOL)
                : Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops());
    }

    /** A part with its own properties (a higher tier's toughness, MB-40f). */
    protected PartBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        if (stateDefinition.any().hasProperty(Channels.PART_CHANNEL)) {
            registerDefaultState(stateDefinition.any().setValue(Channels.PART_CHANNEL, Channels.HELM));
        }
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Channels.PART_CHANNEL);
    }

    /** Engines and balloons take a channel from a dye (MB-15b, D85). */
    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
                                                     net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (kind != Kind.ENGINE && kind != Kind.BALLOON) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        return Channels.dye(level, pos, state, player, player.getItemInHand(hand));
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return kind == Kind.WING ? SLAB : Shapes.block();
    }

    /** The part as an item, with its tooltip. */
    public static class PartBlockItem extends BlockItem {
        private final String key;

        public PartBlockItem(Block block, String name, Properties props) {
            super(block, props);
            this.key = "item.bsp_mobile." + name + ".tooltip";
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, level, lines, flag);
            lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
        }
    }
}
