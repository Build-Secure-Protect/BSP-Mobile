package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.HelmBlock;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.JetSize;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Refacing;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-16e, D113: engines and jets built before the physics pass. A core saved without the mark is checked once; an old
 * construct's engines turn to push along its helm's heading and its jets stand to blow downward (a Medium formed again
 * where it fits, left lying where it does not); a construct built since is only marked; the first gather of an
 * assembled construct does it.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class RefacingGameTests {
    /** Loads the core's own save with the mark taken out, as a core saved before MB-16e loads. */
    private static void unmark(MobileCoreBlockEntity be) {
        CompoundTag tag = be.saveWithoutMetadata();
        tag.remove("Faced");
        be.load(tag);
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 800)
    public void old_engines_turn_to_the_heading_and_old_jets_stand_to_blow_down(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        MobileCoreBlockEntity be = (MobileCoreBlockEntity) level.getBlockEntity(h.absolutePos(core));
        if (be == null || !be.faced()) {
            h.fail("a new core starts marked");
            return;
        }
        unmark(be);
        if (be.faced()) {
            h.fail("a core saved without the mark loads unmarked");
            return;
        }
        BlockPos helm = new BlockPos(2, 2, 4), engine = new BlockPos(3, 2, 2), small = new BlockPos(4, 2, 2);
        h.setBlock(helm, ModBlocks.MOBILE_HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.EAST));
        h.setBlock(engine, ModBlocks.MOBILE_ENGINE.get().defaultBlockState()); // north, as an old engine loads
        h.setBlock(small, ModBlocks.jet(JetSize.SMALL).defaultBlockState().setValue(JetBlock.FACING, Direction.WEST));
        BlockPos room = h.absolutePos(new BlockPos(10, 6, 10)), blocked = h.absolutePos(new BlockPos(16, 3, 10));
        JetBlock.place(level, room, Direction.NORTH, JetSize.MEDIUM);
        JetBlock.place(level, blocked, Direction.SOUTH, JetSize.MEDIUM);
        h.setBlock(new BlockPos(16, 2, 10), Blocks.STONE); // under the blocked one: no room to stand
        List<BlockPos> blocks = List.of(h.absolutePos(core), h.absolutePos(helm), h.absolutePos(engine), h.absolutePos(small), room, blocked);
        Refacing.Result r = Refacing.apply(level, be, blocks);
        BlockState e = h.getBlockState(engine), s = h.getBlockState(small), m = level.getBlockState(room), b = level.getBlockState(blocked);
        if (r.engines() != 1 || r.jets() != 2 || r.unfitted() != 1 || !be.faced()) {
            h.fail("one engine and two jets turned, one jet left lying, the core marked: " + r + " " + be.faced());
            return;
        }
        if (e.getValue(EngineBlock.FACING) != Direction.WEST) {
            h.fail("the engine blows west, so it pushes east with the helm: " + e);
            return;
        }
        if (s.getValue(JetBlock.FACING) != Direction.DOWN || s.getValue(JetBlock.ROLL) != Direction.WEST) {
            h.fail("the Small jet blows down, its top the way its exhaust pointed: " + s);
            return;
        }
        if (m.getValue(JetBlock.FACING) != Direction.DOWN || m.getValue(JetBlock.ROLL) != Direction.NORTH || !((JetBlock) m.getBlock()).whole(level, room, m)
                || !level.getBlockState(room.north(2)).isAir() || !level.getBlockState(room.above()).isAir()) {
            h.fail("the Medium with room stands whole on its nozzle, its old cells cleared: " + m);
            return;
        }
        if (b.getValue(JetBlock.FACING) != Direction.SOUTH || !((JetBlock) b.getBlock()).whole(level, blocked, b)) {
            h.fail("the Medium with no room is left lying, whole: " + b);
            return;
        }
        // a construct built since the pass: an engine facing anything but north, so nothing is turned
        BlockPos newer = new BlockPos(2, 2, 14);
        h.setBlock(newer, ModBlocks.MOBILE_ENGINE.get().defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));
        unmark(be);
        Refacing.Result none = Refacing.apply(level, be, List.of(h.absolutePos(core), h.absolutePos(helm), h.absolutePos(engine), h.absolutePos(newer)));
        if (none.changed() || h.getBlockState(newer).getValue(EngineBlock.FACING) != Direction.SOUTH || !be.faced()
                || !be.saveWithoutMetadata().getBoolean("Faced")) {
            h.fail("a newer construct is only marked, and the mark is saved: " + none);
            return;
        }
        Waits.afterTicking(h, 3, () -> {
            BlockState later = level.getBlockState(room);
            AABB box = new AABB(room).inflate(8);
            // only the jets' own items: a neighbouring test's blast may scatter its planks this far (MB-22d)
            java.util.function.Predicate<ItemEntity> jetItem = i -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(i.getItem().getItem()).getPath().contains("jet");
            long items = level.getEntitiesOfClass(ItemEntity.class, box).stream().filter(jetItem).count();
            // since MB-20k the stood Medium then re-forms as a Built Jet, still blowing down
            boolean standing = (later.getBlock() instanceof JetBlock || later.getBlock() instanceof com.mrgregles.bsp_mobile.construct.BuiltJetBlock)
                    && later.getValue(JetBlock.FACING) == Direction.DOWN;
            if (!standing || items != 0) {
                h.fail("the stood Medium stays standing (now a Built Jet) and nothing drops: " + later + ", items " + items + " "
                        + level.getEntitiesOfClass(ItemEntity.class, box).stream().filter(jetItem).map(i -> i.getItem() + " at " + i.blockPosition()).toList());
                return;
            }
            h.succeed();
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void the_first_gather_of_an_old_construct_turns_its_engines(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(10, 3, 10);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(core.south(), ModBlocks.MOBILE_HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.EAST));
        h.setBlock(core.west(), ModBlocks.MOBILE_ENGINE.get().defaultBlockState());
        BlockPos corePos = h.absolutePos(core);
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
                BlockPos engine = be.getBlockPos().west();
                unmark(be);
                ConstructCache.forget(id);
                ConstructCache.of(level, be);
                BlockState after = level.getBlockState(engine);
                ValkyrienSkiesBridge.remove(level, id, true);
                if (!(after.getBlock() instanceof EngineBlock) || after.getValue(EngineBlock.FACING) != Direction.WEST || !be.faced()) {
                    h.fail("the first gather turns the old engine to push east with the helm and marks the core: " + after + " " + be.faced());
                    return;
                }
                h.succeed();
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the construct never loaded");
            });
        });
    }
}
