package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.BspCore;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.Access;
import com.mrgregles.bsp_mobile.construct.Channels;
import com.mrgregles.bsp_mobile.construct.ConstructRules;
import com.mrgregles.bsp_mobile.construct.FuelValveBlock;
import com.mrgregles.bsp_mobile.construct.HelmService;
import com.mrgregles.bsp_mobile.construct.PartChannelEntity;
import com.mrgregles.bsp_mobile.construct.RateLimit;
import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import com.mrgregles.bsp_mobile.construct.Wrench;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.LockService;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.UUID;

/** MB-3: the Mobile Core Lock (binding, who is admitted, unlocking, the steal and its failure) and the totem's caps. */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class LockGameTests {
    private static final BlockPos CORE = new BlockPos(10, 2, 10);
    private static final int TIMEOUT = 600;

    private static MobileCoreBlockEntity core(GameTestHelper h) {
        h.setBlock(CORE, ModBlocks.MOBILE_CORE.get());
        return (MobileCoreBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(CORE));
    }

    /** A survival player standing {@code away} blocks from the core. */
    private static ServerPlayer player(GameTestHelper h, double away) {
        ServerPlayer p = MockPlayers.serverPlayer(h, GameType.SURVIVAL);
        p.setPos(h.absoluteVec(new Vec3(10.5 + away, 2, 10.5)));
        return p;
    }

    /** Right-clicks the core with a lock in hand, as a player does. */
    private static boolean lockWith(GameTestHelper h, ServerPlayer p) {
        BlockPos pos = h.absolutePos(CORE);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MOBILE_CORE_LOCK.get()));
        ModBlocks.MOBILE_CORE.get().use(h.getLevel().getBlockState(pos), h.getLevel(), pos, p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return h.getLevel().getBlockEntity(pos) instanceof MobileCoreBlockEntity be && be.locked();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_lock_binds_the_core_to_the_player_and_is_used_up(GameTestHelper h) {
        MobileCoreBlockEntity be = core(h);
        ServerPlayer owner = player(h, 1);
        if (!lockWith(h, owner)) {
            h.fail("the core did not lock");
            return;
        }
        if (!owner.getUUID().equals(be.owner()) || !owner.getMainHandItem().isEmpty()) {
            h.fail("the lock must bind the core to the player and be used up: owner " + be.owner() + ", hand " + owner.getMainHandItem());
            return;
        }
        if (lockWith(h, owner)) {
            // a second lock is refused and not consumed
            if (owner.getMainHandItem().isEmpty()) {
                h.fail("a second lock on a locked core must not be used up");
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_locked_core_refuses_strangers_and_admits_its_owner(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(CORE);
        MobileCoreBlockEntity be = core(h);
        h.setBlock(CORE.below(), Blocks.OAK_PLANKS);
        ServerPlayer owner = player(h, 1), stranger = player(h, 1);
        lockWith(h, owner);
        BspCore.giveCoins(stranger, 1000);
        for (String what : new String[]{"assemble", "rename", "upgrade"}) {
            CoreService.Outcome out = switch (what) {
                case "assemble" -> CoreService.assemble(level, pos, stranger);
                case "rename" -> CoreService.rename(level, pos, "Taken", stranger);
                default -> CoreService.upgrade(level, pos, stranger);
            };
            if (out.ok() || !out.reason().equals("locked")) {
                h.fail(what + " by a stranger must be refused as locked: " + out);
                return;
            }
        }
        if (be.isAssembled() || be.name().equals("Taken") || be.tier() != 1) {
            h.fail("a refusal must change nothing");
            return;
        }
        if (!CoreService.rename(level, pos, "Harbour Lantern", owner).ok() || !be.name().equals("Harbour Lantern")) {
            h.fail("the owner must be admitted");
            return;
        }
        float strangerMining = ModBlocks.MOBILE_CORE.get().getDestroyProgress(level.getBlockState(pos), stranger, level, pos);
        float ownerMining = ModBlocks.MOBILE_CORE.get().getDestroyProgress(level.getBlockState(pos), owner, level, pos);
        if (strangerMining != 0f || ownerMining <= 0f) {
            h.fail("a stranger must not be able to mine a locked core (" + strangerMining + "), the owner must (" + ownerMining + ")");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void unlocking_gives_the_lock_back_and_strangers_cannot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(CORE);
        MobileCoreBlockEntity be = core(h);
        ServerPlayer owner = player(h, 1), stranger = player(h, 1);
        lockWith(h, owner);
        CoreService.Outcome out = LockService.unlock(level, pos, stranger);
        if (out.ok() || !out.reason().equals("locked") || !be.locked()) {
            h.fail("a stranger must not unlock: " + out);
            return;
        }
        out = LockService.unlock(level, pos, owner);
        if (!out.ok() || be.locked()) {
            h.fail("the owner must unlock: " + out);
            return;
        }
        if (owner.getInventory().countItem(ModBlocks.MOBILE_CORE_LOCK.get()) != 1) {
            h.fail("the lock must be back in the owner's inventory");
            return;
        }
        out = LockService.unlock(level, pos, owner);
        if (out.ok() || !out.reason().equals("not_locked")) {
            h.fail("unlocking an unlocked core must be refused: " + out);
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_steal_refuses_the_far_the_admitted_and_a_second_thief(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(CORE);
        MobileCoreBlockEntity be = core(h);
        ServerPlayer owner = player(h, 1), near = player(h, 1.5), far = player(h, 10), second = player(h, 1.5);
        CoreService.Outcome out = LockService.startSteal(level, pos, near);
        if (out.ok() || !out.reason().equals("not_locked")) {
            h.fail("an unlocked core cannot be stolen: " + out);
            return;
        }
        lockWith(h, owner);
        out = LockService.startSteal(level, pos, far);
        if (out.ok() || !out.reason().equals("far")) {
            h.fail("a thief ten blocks away must be refused as far: " + out);
            return;
        }
        out = LockService.startSteal(level, pos, owner);
        if (out.ok() || !out.reason().equals("yours")) {
            h.fail("the owner cannot steal their own core: " + out);
            return;
        }
        out = LockService.startSteal(level, pos, near);
        if (!out.ok() || !be.stealRunning() || !near.getUUID().equals(be.thief()) || be.stealTotal() != MobileConfig.lockStealTicks()) {
            h.fail("the steal must start for a near stranger with the configured length: " + out + ", total " + be.stealTotal());
            return;
        }
        out = LockService.startSteal(level, pos, second);
        if (out.ok() || !out.reason().equals("stealing")) {
            h.fail("one steal at a time: " + out);
            return;
        }
        out = LockService.unlock(level, pos, owner);
        if (out.ok() || !out.reason().equals("stealing")) {
            h.fail("the owner cannot unlock during a steal: " + out);
            return;
        }
        be.endSteal();
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void a_steal_ends_with_the_thief_owning_the_core(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(CORE);
        MobileCoreBlockEntity be = core(h);
        ServerPlayer owner = player(h, 1), thief = player(h, 1.5);
        lockWith(h, owner);
        level.addNewPlayer(thief); // the steal's ticker looks the thief up in the level
        UUID ownerId = owner.getUUID();
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome out = LockService.startSteal(level, pos, thief);
            if (!out.ok()) {
                drop(level, thief);
                h.fail("the steal did not start: " + out);
                return;
            }
            be.setStealTicks(40, MobileConfig.lockGraceTicks());
            Waits.pollThen(h, TIMEOUT, () -> !be.stealRunning(), () -> {
                drop(level, thief);
                if (!thief.getUUID().equals(be.owner()) || ownerId.equals(be.owner()) || !be.locked()) {
                    h.fail("after the steal the thief must own the core and the lock must stay on: owner " + be.owner() + ", locked " + be.locked());
                    return;
                }
                if (!admitted(level, be, thief) || admitted(level, be, owner)) {
                    h.fail("the lock must now admit the thief and refuse the old owner");
                    return;
                }
                h.succeed();
            }, () -> {
                drop(level, thief);
                h.fail("the steal never ended: " + be.stealLeft() + " ticks left, outside " + be.stealOutside());
            });
        });
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void a_steal_fails_when_the_thief_stays_away(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(CORE);
        MobileCoreBlockEntity be = core(h);
        ServerPlayer owner = player(h, 1), thief = player(h, 1.5);
        lockWith(h, owner);
        level.addNewPlayer(thief);
        UUID ownerId = owner.getUUID();
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome out = LockService.startSteal(level, pos, thief);
            if (!out.ok()) {
                drop(level, thief);
                h.fail("the steal did not start: " + out);
                return;
            }
            thief.setPos(h.absoluteVec(new Vec3(10.5 + 30, 2, 10.5))); // out of the radius for good
            be.setStealTicks(6000, 20); // one second of grace
            Waits.pollThen(h, TIMEOUT, () -> !be.stealRunning(), () -> {
                drop(level, thief);
                if (!ownerId.equals(be.owner()) || !be.locked()) {
                    h.fail("a failed steal must leave the owner and the lock: owner " + be.owner() + ", locked " + be.locked());
                    return;
                }
                h.succeed();
            }, () -> {
                drop(level, thief);
                h.fail("the steal never failed: " + be.stealLeft() + " ticks left, grace " + be.stealGrace() + ", outside " + be.stealOutside());
            });
        });
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void a_totem_aboard_caps_the_construct(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        core(h);
        h.setBlock(CORE.east(), Blocks.OAK_PLANKS);
        if (ConstructRules.of(0).capped() || !ConstructRules.of(1).capped()) {
            h.fail("a construct is capped exactly when a totem is aboard");
            return;
        }
        ConstructRules capped = ConstructRules.of(1);
        if (capped.maxSpeed() != MobileConfig.totemMaxSpeed() || capped.maxHeight() != MobileConfig.totemMaxHeight()) {
            h.fail("the caps must be the config's: " + capped);
            return;
        }
        Gather.Result before = Gather.gather(level, h.absolutePos(CORE), 200);
        if (CoreService.aboard(level, before).totems() != 0) {
            h.fail("no totem yet");
            return;
        }
        Block totem = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("bsp_core", "shatter_totem"));
        if (totem == null || totem == Blocks.AIR) {
            h.fail("BSP-Core's Shatter Totem block is not registered");
            return;
        }
        h.setBlock(CORE.west(), totem);
        try {
            Gather.Result with = Gather.gather(level, h.absolutePos(CORE), 200);
            CoreService.Aboard aboard = CoreService.aboard(level, with);
            if (aboard.totems() != 1 || !aboard.rules().capped()) {
                h.fail("a placed totem touching the core must be counted aboard and cap the construct: " + aboard);
                return;
            }
        } finally {
            h.setBlock(CORE.west(), Blocks.AIR);
        }
        h.succeed();
    }

    /** M-R2: a friend on the owner's placed totem works the locked core; taken off the list they are refused again. */
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_locked_core_admits_the_owners_totem_friends(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MobileCoreBlockEntity be = core(h);
        ServerPlayer owner = player(h, 1), friend = player(h, 1), stranger = player(h, 1);
        lockWith(h, owner);
        BlockPos at = CORE.offset(4, 0, 0);
        h.setBlock(at, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("bsp_core", "shatter_totem")));
        if (!(level.getBlockEntity(h.absolutePos(at)) instanceof com.mrgregles.bsp_core.totem.ShatterTotemBlockEntity totem)) {
            h.fail("no totem was placed");
            return;
        }
        String wrong = "";
        try {
            totem.setOwner(new com.mrgregles.bsp_core.totem.TotemOwner(owner.getUUID(), "mb_owner"));
            if (admitted(level, be, friend)) {
                wrong = "nobody is on the list yet";
            }
            totem.addAccess(friend.getUUID(), "mb_friend");
            if (wrong.isEmpty() && (!admitted(level, be, friend) || admitted(level, be, stranger))) {
                wrong = "the lock must admit the friend (" + admitted(level, be, friend) + ") and still refuse a stranger";
            }
            totem.removeAccess(0);
            if (wrong.isEmpty() && admitted(level, be, friend)) {
                wrong = "taken off the list, the friend must be refused";
            }
        } finally {
            totem.setOwner(null); // so it is not sent back to its made-up owner
            h.setBlock(at, Blocks.AIR);
        }
        if (wrong.isEmpty()) {
            h.succeed();
        } else {
            h.fail(wrong);
        }
    }

    private static boolean admitted(ServerLevel level, MobileCoreBlockEntity be, ServerPlayer p) {
        return com.mrgregles.bsp_mobile.construct.Access.admitted(level, be, p);
    }

    private static void drop(ServerLevel level, ServerPlayer p) {
        level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    /** Right-clicks a block at {@code pos} with whatever the player holds, on its top. */
    private static void click(ServerLevel level, BlockPos pos, ServerPlayer p) {
        level.getBlockState(pos).use(level, p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, -0.2), Direction.UP, pos, false));
    }

    private static int lockItems(ServerLevel level, BlockPos around) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(3)).stream().filter(e -> e.getItem().is(ModBlocks.MOBILE_CORE_LOCK.get()))
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * MB-22b (D159, D160): aboard a locked construct only those its lock admits work its parts. A stranger's throttle
     * step, dye on the engine, valve turn and wrench are each refused and change nothing; the owner's go through; the
     * helm's rule stands a stranger up and keeps the owner. Assembling a locked core leaves no lock behind (D161).
     */
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void a_locked_construct_lets_only_those_it_admits_work_its_parts(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(CORE);
        core(h);
        h.setBlock(CORE.west(), ModBlocks.MOBILE_ENGINE.get());
        h.setBlock(CORE.east(), ModBlocks.MOBILE_THROTTLE.get());
        h.setBlock(CORE.north(), ModBlocks.MOBILE_FUEL_VALVE.get());
        ServerPlayer owner = player(h, 1), stranger = player(h, 1);
        if (!lockWith(h, owner)) {
            h.fail("the core locks");
            return;
        }
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome out = CoreService.assemble(level, pos, owner);
            if (!out.ok()) {
                h.fail("the owner assembles: " + out.reason());
                return;
            }
            long id = out.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                String fail = worked(level, id, owner, stranger, pos);
                ValkyrienSkiesBridge.remove(level, id, true);
                if (!fail.isEmpty()) {
                    h.fail(fail);
                    return;
                }
                h.succeed();
            }, () -> {
                com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge.remove(h.getLevel(), id, true); // nothing left behind (MB-22g)
                h.fail("the construct never loaded");
            });
        });
    }

    private static String worked(ServerLevel level, long id, ServerPlayer owner, ServerPlayer stranger, BlockPos oldCore) {
        if (lockItems(level, oldCore) != 0) {
            return "assembling a locked core leaves no lock behind";
        }
        MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
        BlockPos engine = be.getBlockPos().west(), throttle = be.getBlockPos().east(), valve = be.getBlockPos().north();
        Vec3 near = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(engine));
        stranger.setPos(near.x, near.y - 1, near.z);
        owner.setPos(near.x, near.y - 1, near.z);
        if (Access.mayWork(level, engine, stranger) || !Access.mayWork(level, engine, owner)) {
            return "the lock refuses the stranger and admits the owner";
        }
        // the throttle's top, a step up
        int before = level.getBlockState(throttle).getValue(ThrottleBlock.LEVEL);
        stranger.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(level, throttle, stranger);
        if (level.getBlockState(throttle).getValue(ThrottleBlock.LEVEL) != before) {
            return "a stranger cannot move a locked construct's throttle";
        }
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(level, throttle, owner);
        if (level.getBlockState(throttle).getValue(ThrottleBlock.LEVEL) == before) {
            return "the owner moves the throttle";
        }
        // dye on the engine
        int channel = ((PartChannelEntity) level.getBlockEntity(engine)).channel();
        stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_DYE));
        click(level, engine, stranger);
        if (((PartChannelEntity) level.getBlockEntity(engine)).channel() != channel) {
            return "a stranger cannot dye a locked construct's engine";
        }
        // the valve by hand
        boolean open = level.getBlockState(valve).getValue(FuelValveBlock.OPEN);
        click(level, valve, stranger);
        stranger.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(level, valve, stranger);
        if (level.getBlockState(valve).getValue(FuelValveBlock.OPEN) != open) {
            return "a stranger cannot turn a locked construct's valve";
        }
        // the Engineer's Wrench
        stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ENGINEERS_WRENCHES.get(1).get()));
        if (Wrench.apply(stranger, engine, Wrench.Action.CHANNEL, 3) == null || ((PartChannelEntity) level.getBlockEntity(engine)).channel() != channel) {
            return "a stranger's wrench is refused on a locked construct";
        }
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ENGINEERS_WRENCHES.get(1).get()));
        com.mrgregles.bsp_mobile.construct.ConstructCache.forget(id); // a clean slate: nothing marks it but what follows
        Component why = Wrench.apply(owner, engine, Wrench.Action.CHANNEL, 3);
        if (why != null || ((PartChannelEntity) level.getBlockEntity(engine)).channel() != 3) {
            return "the owner's wrench works: " + (why == null ? "" : why.getString());
        }
        if (!com.mrgregles.bsp_mobile.construct.ConstructCache.isDirty(id)) {
            return "a part's channel set by the wrench marks the construct to be gathered again (MB-22c)";
        }
        if (!HelmService.lockedOut(level, id, stranger) || HelmService.lockedOut(level, id, owner)) {
            return "the helm stands up a driver the lock refuses and keeps the owner (D160)";
        }
        return "";
    }

    /**
     * MB-24c (D176): the lock covers the construct's fuel. A stranger cannot open a locked construct's Firebox (no
     * screen opens) and the Firebox's screen is not valid for them, while it is for the owner; a stranger's lava bucket
     * neither fills nor empties a tank aboard, while the owner's fills it.
     */
    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1400)
    public void a_locked_construct_keeps_its_fuel_from_strangers(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(CORE);
        core(h);
        h.setBlock(CORE.south(), ModBlocks.MOBILE_FIREBOX.get());
        h.setBlock(CORE.west(), ModBlocks.MOBILE_FUEL_TANK.get());
        ServerPlayer owner = player(h, 1), stranger = player(h, 1);
        if (!lockWith(h, owner)) {
            h.fail("the core locks");
            return;
        }
        Waits.afterTicking(h, 1, () -> {
            CoreService.Outcome out = CoreService.assemble(level, pos, owner);
            if (!out.ok()) {
                h.fail("the owner assembles: " + out.reason());
                return;
            }
            long id = out.shipId();
            Waits.pollThen(h, 600, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                String fail = fuelKept(level, id, owner, stranger);
                ValkyrienSkiesBridge.remove(level, id, true);
                if (!fail.isEmpty()) {
                    h.fail(fail);
                    return;
                }
                h.succeed();
            }, () -> {
                ValkyrienSkiesBridge.remove(h.getLevel(), id, true);
                h.fail("the construct never loaded");
            });
        });
    }

    private static String fuelKept(ServerLevel level, long id, ServerPlayer owner, ServerPlayer stranger) {
        MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElseThrow();
        BlockPos firebox = be.getBlockPos().south(), tank = be.getBlockPos().west();
        Vec3 near = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(be.getBlockPos()));
        stranger.setPos(near.x, near.y - 1, near.z);
        owner.setPos(near.x, near.y - 1, near.z);
        stranger.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(level, firebox, stranger);
        if (stranger.containerMenu != stranger.inventoryMenu) {
            return "a stranger opens no Firebox screen on a locked construct: " + stranger.containerMenu;
        }
        var menu = new com.mrgregles.bsp_mobile.construct.FireboxMenu(1, stranger.getInventory(), firebox, new net.minecraftforge.items.ItemStackHandler(1),
                new net.minecraft.world.inventory.SimpleContainerData(com.mrgregles.bsp_mobile.construct.FireboxBlockEntity.DATA));
        if (menu.stillValid(stranger) || !menu.stillValid(owner)) {
            return "a Firebox screen stays valid for the owner and not for a stranger (it closes when the core is locked)";
        }
        var fuel = ((com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity) level.getBlockEntity(tank)).tank();
        stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        click(level, tank, stranger);
        if (fuel.getFluidAmount() != 0 || !stranger.getMainHandItem().is(Items.LAVA_BUCKET)) {
            return "a stranger's lava bucket does not fill a locked construct's tank: " + fuel.getFluidAmount();
        }
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        click(level, tank, owner);
        if (fuel.getFluidAmount() != 1000) {
            return "the owner's lava bucket fills it: " + fuel.getFluidAmount();
        }
        stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        click(level, tank, stranger);
        if (fuel.getFluidAmount() != 1000 || !stranger.getMainHandItem().is(Items.BUCKET)) {
            return "a stranger's empty bucket takes nothing from it: " + fuel.getFluidAmount();
        }
        return "";
    }

    /**
     * MB-22b (D161): a locked core that is not on a construct is never broken by a blast, while an unlocked one beside
     * the same blast is; broken any other way (here set to air as a machine or an admin would), it leaves its lock.
     */
    @GameTest(template = SetupGameTests.EMPTY)
    public void a_locked_loose_core_survives_blasts_and_leaves_its_lock_when_broken(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos locked = h.absolutePos(CORE);
        core(h);
        if (!lockWith(h, player(h, 1))) {
            h.fail("the core locks");
            return;
        }
        BlockPos loose = h.absolutePos(new BlockPos(16, 2, 16)); // well inside the test's area: the blast stays in it
        level.setBlock(loose, ModBlocks.MOBILE_CORE.get().defaultBlockState(), 3);
        level.explode(null, locked.getX() + 1.5, locked.getY() + 0.5, locked.getZ() + 0.5, 4f, Level.ExplosionInteraction.TNT);
        level.explode(null, loose.getX() + 1.5, loose.getY() + 0.5, loose.getZ() + 0.5, 4f, Level.ExplosionInteraction.TNT);
        boolean lockedStands = level.getBlockState(locked).is(ModBlocks.MOBILE_CORE.get()), looseStands = level.getBlockState(loose).is(ModBlocks.MOBILE_CORE.get());
        level.getEntitiesOfClass(ItemEntity.class, new AABB(loose).inflate(10)).forEach(Entity::discard);
        if (!lockedStands || looseStands) {
            h.fail("the same blast breaks an unlocked core (" + !looseStands + ") but never a locked one (" + lockedStands + ")");
            return;
        }
        level.destroyBlock(locked, false);
        int locks = lockItems(level, locked);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(locked).inflate(10)).forEach(Entity::discard);
        if (locks != 1) {
            h.fail("a locked core broken without drops leaves its lock once: " + locks);
            return;
        }
        h.succeed();
    }

    /** MB-22b (audit B1, B5): the rate limits let a player ask so often and no more, and start afresh if the clock goes back. */
    @GameTest(template = SetupGameTests.EMPTY)
    public void costly_asks_are_rate_limited_per_player(GameTestHelper h) {
        RateLimit gap = new RateLimit(10, 1), burst = new RateLimit(1, 6);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        if (!gap.allow(a, 100) || gap.allow(a, 105) || !gap.allow(b, 105) || !gap.allow(a, 110) || !gap.allow(a, 50)) {
            h.fail("one ask every 10 ticks a player, others unaffected, a clock gone back starts afresh");
            return;
        }
        for (int i = 0; i < 6; i++) {
            if (!burst.allow(a, 200)) {
                h.fail("six asks in a tick go through");
                return;
            }
        }
        if (burst.allow(a, 200) || !burst.allow(a, 201)) {
            h.fail("the seventh in the same tick is refused, the next tick is fresh");
            return;
        }
        h.succeed();
    }
}
