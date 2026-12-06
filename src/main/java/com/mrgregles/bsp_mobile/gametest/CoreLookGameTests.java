package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlock;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * MB-50g (DR19, DS45): the Mobile Core's look follows its block entity. Its {@code tier} (1 to 5) shows the tier it has
 * bought and {@code locked} whether it is locked, within a second of either changing, kept in its block entity
 * unchanged; an old save's core without them reads as tier 1, unlocked, and takes its real look on its first check.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class CoreLookGameTests {
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 400)
    public void the_core_shows_its_tier_and_lock(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(pos, ModBlocks.MOBILE_CORE.get().defaultBlockState(), 3);
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(pos);
        BlockState fresh = level.getBlockState(pos);
        if (fresh.getValue(MobileCoreBlock.TIER) != 1 || fresh.getValue(MobileCoreBlock.LOCKED)) {
            h.fail("a new core shows tier 1, unlocked: " + fresh);
            return;
        }
        be.setTier(3);
        be.lock(UUID.randomUUID(), "someone");
        Waits.afterTicking(h, 1, () -> Waits.pollThen(h, 100,
                () -> level.getBlockState(pos).getValue(MobileCoreBlock.TIER) == 3 && level.getBlockState(pos).getValue(MobileCoreBlock.LOCKED), () -> {
                    if (level.getBlockEntity(pos) != be || be.tier() != 3 || !be.locked()) {
                        h.fail("the look changes and the core's own data stays as it was");
                        return;
                    }
                    be.unlock();
                    be.setTier(5);
                    Waits.pollThen(h, 100, () -> level.getBlockState(pos).getValue(MobileCoreBlock.TIER) == 5 && !level.getBlockState(pos).getValue(MobileCoreBlock.LOCKED),
                            h::succeed, () -> h.fail("tier 5, unlocked, within a second: " + level.getBlockState(pos)));
                }, () -> h.fail("tier 3 and locked show within a second: " + level.getBlockState(pos))));
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void an_old_core_reads_as_tier_one_unlocked_and_any_tier_fits(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        CompoundTag saved = new CompoundTag();
        saved.putString("Name", BSPMobile.MODID + ":mobile_core");
        BlockState read = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), saved);
        if (!read.is(ModBlocks.MOBILE_CORE.get()) || read.getValue(MobileCoreBlock.TIER) != 1 || read.getValue(MobileCoreBlock.LOCKED)) {
            h.fail("an old core (no properties) reads as tier 1, unlocked: " + read);
            return;
        }
        BlockPos pos = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(pos, ModBlocks.MOBILE_CORE.get().defaultBlockState(), 3);
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(pos);
        be.setTier(9); // past the top tier: the look never goes past five
        MobileCoreBlock.showState(level, pos, be, true);
        if (level.getBlockState(pos).getValue(MobileCoreBlock.TIER) != 5) {
            h.fail("a tier past five shows as five: " + level.getBlockState(pos));
            return;
        }
        h.succeed();
    }
}
