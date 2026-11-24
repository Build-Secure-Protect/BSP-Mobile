package com.mrgregles.bsp_mobile.construct;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * The Mobile Structural Frame (MB-15g, D90; Look A of tools/preview/reinforcement_concepts.html): a block of iron
 * lattice that counts ten times a plank's strength toward what speed a construct can take.
 */
public class FrameBlock extends Block {
    public FrameBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(5.0F, 9.0F).sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops());
    }
}
