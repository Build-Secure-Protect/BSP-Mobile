package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.HelmBlock;
import com.mrgregles.bsp_mobile.construct.HelmBlockEntity;
import com.mrgregles.bsp_mobile.construct.HelmService;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * MB-50e (D119, D289, D300, D301): the T2 to T4 helms. Each is a helm with the T1's block entity and a quarter more
 * hardness and blast resistance a tier, crafted from the helm below ringed by eight; every helm's {@code live} follows
 * its construct (off when not aboard or parked, on while assembled and not parked); an old save's helm without
 * {@code live} loads with it off.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class HelmTierGameTests {
    private static final List<java.util.function.Supplier<? extends Block>> TIERS = List.of(ModBlocks.MOBILE_HELM, ModBlocks.MOBILE_HELM_T2,
            ModBlocks.MOBILE_HELM_T3, ModBlocks.MOBILE_HELM_T4);

    @GameTest(template = SetupGameTests.EMPTY)
    public void each_helm_tier_is_tougher_and_crafted_from_the_one_below(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        float[] hard = {3f, 3.75f, 4.5f, 5.25f}, blast = {6f, 7.5f, 9f, 10.5f};
        for (int t = 1; t <= 4; t++) {
            Block b = TIERS.get(t - 1).get();
            BlockPos p = h.absolutePos(new BlockPos(3 + 2 * t, 2, 6));
            level.setBlock(p, b.defaultBlockState(), 3);
            if (((HelmBlock) b).tier() != t || b.defaultDestroyTime() != hard[t - 1] || b.getExplosionResistance() != blast[t - 1]
                    || !(level.getBlockEntity(p) instanceof HelmBlockEntity) || level.getBlockState(p).getValue(HelmBlock.LIVE)) {
                h.fail("a T" + t + " helm: hardness " + hard[t - 1] + ", blast " + blast[t - 1] + ", the helm's block entity, not live when set down: "
                        + b.defaultDestroyTime() + " " + b.getExplosionResistance());
                return;
            }
            if (t == 1) {
                continue;
            }
            Optional<? extends Recipe<?>> r = level.getRecipeManager().byKey(ResourceLocation.tryParse(BSPMobile.MODID + ":mobile_helm_t" + t));
            ItemStack below = new ItemStack(TIERS.get(t - 2).get());
            if (r.isEmpty() || r.get().getResultItem(level.registryAccess()).getItem() != b.asItem() || r.get().getResultItem(level.registryAccess()).getCount() != 1
                    || r.get().getIngredients().stream().filter(i -> !i.isEmpty()).count() != 9 || r.get().getIngredients().stream().filter(i -> i.test(below)).count() != 1) {
                h.fail("a T" + t + " helm is the T" + (t - 1) + " ringed by eight, making one (D291)");
                return;
            }
        }
        // an old save's helm state has no live: it reads as off
        CompoundTag saved = new CompoundTag();
        saved.putString("Name", BSPMobile.MODID + ":mobile_helm_t1");
        CompoundTag props = new CompoundTag();
        props.putString("facing", "east");
        saved.put("Properties", props);
        BlockState read = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), saved);
        if (!read.is(ModBlocks.MOBILE_HELM.get()) || read.getValue(HelmBlock.LIVE) || read.getValue(HelmBlock.FACING) != Direction.EAST) {
            h.fail("an old helm loads facing as it was, not live: " + read);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 400)
    public void a_helm_not_aboard_is_not_live(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos p = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(p, ModBlocks.MOBILE_HELM_T3.get().defaultBlockState().setValue(HelmBlock.LIVE, true), 3);
        Waits.afterTicking(h, 1, () -> Waits.pollThen(h, 200, () -> !level.getBlockState(p).getValue(HelmBlock.LIVE), h::succeed,
                () -> h.fail("a helm on no construct goes dark within a second or two")));
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 2400)
    public void a_helm_is_live_while_its_construct_is_not_parked(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos core = new BlockPos(5, 3, 5);
        h.setBlock(core, ModBlocks.MOBILE_CORE.get());
        h.setBlock(core.below(), Blocks.STONE_BRICKS);
        h.setBlock(core.east(), ModBlocks.MOBILE_HELM_T2.get().defaultBlockState());
        h.setBlock(core.east().below(), Blocks.STONE_BRICKS);
        BlockPos corePos = h.absolutePos(core);
        AtomicReference<BlockPos> helm = new AtomicReference<>();
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome a = CoreService.assemble(level, corePos);
            if (!a.ok()) {
                h.fail("assembly refused: " + a.reason());
                return;
            }
            long id = a.shipId();
            Runnable cleanUp = () -> ValkyrienSkiesBridge.remove(level, id, true);
            Waits.pollThen(h, 600, () -> {
                Optional<ValkyrienSkiesBridge.Construct> c = ValkyrienSkiesBridge.construct(level.getServer(), id);
                if (c.isEmpty() || c.get().shipyardMin() == null || c.get().shipyardMax() == null) {
                    return false;
                }
                for (BlockPos q : BlockPos.betweenClosed(c.get().shipyardMin(), c.get().shipyardMax())) {
                    if (level.getBlockState(q).getBlock() instanceof HelmBlock) {
                        helm.set(q.immutable());
                        return true;
                    }
                }
                return false;
            }, () -> {
                // blocks aboard do not tick on the headless server: step the helm's own tick as its ticker would
                java.util.function.BooleanSupplier live = () -> {
                    if (level.getBlockEntity(helm.get()) instanceof HelmBlockEntity be) {
                        HelmService.tick(level, be);
                    }
                    return level.getBlockState(helm.get()).getValue(HelmBlock.LIVE);
                };
                ValkyrienSkiesBridge.setParked(level, id, true);
                Waits.pollThen(h, 200, () -> !live.getAsBoolean(), () -> {
                    ValkyrienSkiesBridge.setParked(level, id, false);
                    Waits.pollThen(h, 200, live, () -> {
                        ValkyrienSkiesBridge.setParked(level, id, true);
                        Waits.pollThen(h, 200, () -> !live.getAsBoolean(), () -> {
                            cleanUp.run();
                            h.succeed();
                        }, () -> {
                            cleanUp.run();
                            h.fail("parked again, the helm goes dark");
                        });
                    }, () -> {
                        String seen = "aboard " + ValkyrienSkiesBridge.constructAt(level, helm.get()).map(c -> "parked=" + c.parked()).orElse("none")
                                + ", the ship " + ValkyrienSkiesBridge.construct(level.getServer(), id).map(c -> "parked=" + c.parked()).orElse("gone")
                                + ", the helm " + level.getBlockState(helm.get());
                        cleanUp.run();
                        h.fail("let go, the construct's helm lights within a second or two: " + seen);
                    });
                }, () -> {
                    cleanUp.run();
                    h.fail("parked, the helm is dark");
                });
            }, () -> {
                cleanUp.run();
                h.fail("the construct never formed with its helm aboard");
            });
        });
    }
}
