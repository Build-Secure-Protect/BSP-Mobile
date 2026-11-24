package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.HelmBlock;
import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import com.mrgregles.bsp_mobile.construct.ThrottleBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * MB-22h (D165): the helm, the throttle and the fuel line under their T1 ids. An old stack of each loads as the T1 item;
 * each old block set down (as an old world or structure holds it) becomes the T1 block on its first tick with every
 * property it had (the helm's facing; the throttle's facing, handle, HOLD and channel, and its block entity's hold
 * height; the line's joined sides).
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class RenamesGameTests {
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void the_helm_throttle_and_fuel_line_become_their_t1_blocks_keeping_what_they_had(GameTestHelper h) {
        for (String[] r : new String[][]{{"mobile_helm", "mobile_helm_t1"}, {"mobile_throttle", "mobile_throttle_t1"}, {"mobile_fuel_line", "mobile_fuel_line_t1"}}) {
            CompoundTag stack = new CompoundTag();
            stack.putString("id", BSPMobile.MODID + ":" + r[0]);
            stack.putByte("Count", (byte) 2);
            ItemStack loaded = ItemStack.of(stack);
            if (loaded.isEmpty() || !net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(loaded.getItem()).getPath().equals(r[1])) {
                h.fail("an old " + r[0] + " stack loads as " + r[1] + ": " + loaded);
                return;
            }
        }
        ServerLevel level = h.getLevel();
        BlockPos helm = h.absolutePos(new BlockPos(4, 2, 4)), throttle = h.absolutePos(new BlockPos(8, 2, 4)), line = h.absolutePos(new BlockPos(12, 2, 4));
        level.setBlock(helm, ModBlocks.RENAMED_HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.EAST), 3);
        BlockState oldThrottle = ModBlocks.RENAMED_THROTTLE.get().defaultBlockState().setValue(ThrottleBlock.FACING, Direction.SOUTH)
                .setValue(ThrottleBlock.LEVEL, 7).setValue(ThrottleBlock.HOLD, true).setValue(Channels.CONTROL_CHANNEL, 3);
        level.setBlock(throttle, oldThrottle, 3);
        ((ThrottleBlockEntity) level.getBlockEntity(throttle)).setHoldY(97);
        level.setBlock(line, ModBlocks.RENAMED_FUEL_LINE.get().defaultBlockState().setValue(PipeBlock.NORTH, true).setValue(PipeBlock.UP, true), 2);
        Waits.afterTicking(h, 1, () -> Waits.pollThen(h, 40,
                () -> level.getBlockState(helm).is(ModBlocks.MOBILE_HELM.get()) && level.getBlockState(throttle).is(ModBlocks.MOBILE_THROTTLE.get())
                        && level.getBlockState(line).is(ModBlocks.MOBILE_FUEL_LINE.get()),
                () -> {
                    BlockState t = level.getBlockState(throttle), l = level.getBlockState(line);
                    if (level.getBlockState(helm).getValue(HelmBlock.FACING) != Direction.EAST) {
                        h.fail("the helm keeps its facing");
                        return;
                    }
                    if (t.getValue(ThrottleBlock.FACING) != Direction.SOUTH || t.getValue(ThrottleBlock.LEVEL) != 7 || !t.getValue(ThrottleBlock.HOLD)
                            || t.getValue(Channels.CONTROL_CHANNEL) != 3 || !(level.getBlockEntity(throttle) instanceof ThrottleBlockEntity be) || be.holdY() != 97) {
                        h.fail("the throttle keeps its facing, handle, HOLD, channel and hold height: " + t);
                        return;
                    }
                    if (!l.getValue(PipeBlock.NORTH) || !l.getValue(PipeBlock.UP)) {
                        h.fail("the line keeps the sides it had (until its neighbours say otherwise): " + l);
                        return;
                    }
                    h.succeed();
                },
                () -> h.fail("each becomes its T1 block on its first tick: " + level.getBlockState(helm) + " " + level.getBlockState(throttle) + " " + level.getBlockState(line))));
    }
}
