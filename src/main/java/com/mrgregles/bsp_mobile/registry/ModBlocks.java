package com.mrgregles.bsp_mobile.registry;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlock;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.MobileCoreItem;
import com.mrgregles.bsp_mobile.construct.HelmBlock;
import com.mrgregles.bsp_mobile.construct.HelmBlockEntity;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.JetBlockEntity;
import com.mrgregles.bsp_mobile.construct.JetPartBlock;
import com.mrgregles.bsp_mobile.construct.JetSize;
import com.mrgregles.bsp_mobile.construct.LockItem;
import com.mrgregles.bsp_mobile.construct.PartBlock;
import com.mrgregles.bsp_mobile.construct.PartItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The mod's blocks, items and block entities. */
public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, BSPMobile.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, BSPMobile.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, BSPMobile.MODID);

    public static final RegistryObject<MobileCoreBlock> MOBILE_CORE = BLOCKS.register("mobile_core", MobileCoreBlock::new);
    public static final RegistryObject<Item> MOBILE_CORE_ITEM = ITEMS.register("mobile_core", () -> new MobileCoreItem(MOBILE_CORE.get(), new Item.Properties()));
    // the three parts the core is crafted from (D22, D25); recipes in data/bsp_mobile/recipes from tools/gen_recipes.py
    public static final RegistryObject<Item> MOBILE_CORE_PROCESSOR = ITEMS.register("mobile_core_processor", () -> new PartItem(new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_CORE_GPS = ITEMS.register("mobile_core_gps", () -> new PartItem(new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_CORE_GYROSCOPE = ITEMS.register("mobile_core_gyroscope", () -> new PartItem(new Item.Properties()));
    // the Mobile Core Lock (D27 to D31): binds a core to its owner; recipe from tools/gen_recipes.py
    public static final RegistryObject<Item> MOBILE_CORE_LOCK = ITEMS.register("mobile_core_lock", () -> new LockItem(new Item.Properties().stacksTo(16)));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<MobileCoreBlockEntity>> MOBILE_CORE_ENTITY = BLOCK_ENTITIES.register("mobile_core",
            () -> BlockEntityType.Builder.of(MobileCoreBlockEntity::new, MOBILE_CORE.get()).build(null));

    // the Mobile Helm (D36 to D43): drives the construct it stands on
    public static final RegistryObject<HelmBlock> MOBILE_HELM = BLOCKS.register("mobile_helm_t1", HelmBlock::new);
    /** The helm under its old id (MB-22h, D165): a stand-in that becomes the T1 helm on its first tick. */
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.Renamed.Helm> RENAMED_HELM = BLOCKS.register("mobile_helm",
            () -> new com.mrgregles.bsp_mobile.construct.Renamed.Helm(MOBILE_HELM));
    public static final RegistryObject<Item> MOBILE_HELM_ITEM = ITEMS.register("mobile_helm_t1", () -> new HelmBlock.HelmItem(MOBILE_HELM.get(), new Item.Properties()));
    // the block entity keeps its id, so old saves' helms load their data
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<HelmBlockEntity>> MOBILE_HELM_ENTITY = BLOCK_ENTITIES.register("mobile_helm",
            () -> BlockEntityType.Builder.of(HelmBlockEntity::new, MOBILE_HELM.get(), RENAMED_HELM.get(),
                    ModBlocks.MOBILE_HELM_T2.get(), ModBlocks.MOBILE_HELM_T3.get(), ModBlocks.MOBILE_HELM_T4.get(),
                    ModBlocks.MOBILE_BRIDGE_CONSOLE_T3.get(), ModBlocks.MOBILE_BRIDGE_CONSOLE_T4.get()).build(null)); // the tiers and consoles declared below
    // the T2 to T4 helms (MB-50e, D119, D289, D300, D301): the T1's controls, tougher blocks; stand-in looks (D142)
    public static final RegistryObject<HelmBlock> MOBILE_HELM_T2 = BLOCKS.register("mobile_helm_t2", () -> new HelmBlock(2));
    public static final RegistryObject<HelmBlock> MOBILE_HELM_T3 = BLOCKS.register("mobile_helm_t3", () -> new HelmBlock(3));
    public static final RegistryObject<HelmBlock> MOBILE_HELM_T4 = BLOCKS.register("mobile_helm_t4", () -> new HelmBlock(4));
    public static final RegistryObject<Item> MOBILE_HELM_T2_ITEM = ITEMS.register("mobile_helm_t2", () -> new HelmBlock.HelmItem(MOBILE_HELM_T2.get(), new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_HELM_T3_ITEM = ITEMS.register("mobile_helm_t3", () -> new HelmBlock.HelmItem(MOBILE_HELM_T3.get(), new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_HELM_T4_ITEM = ITEMS.register("mobile_helm_t4", () -> new HelmBlock.HelmItem(MOBILE_HELM_T4.get(), new Item.Properties()));
    // the Bridge Console T3 and T4 (MB-50f, D302 to D305): that tier's helm in the middle, a desk either side; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.BridgeConsoleBlock> MOBILE_BRIDGE_CONSOLE_T3 = BLOCKS.register("mobile_bridge_console_t3",
            () -> new com.mrgregles.bsp_mobile.construct.BridgeConsoleBlock(3, ModBlocks.MOBILE_BRIDGE_CONSOLE_T3_PART));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.BridgeConsolePartBlock> MOBILE_BRIDGE_CONSOLE_T3_PART = BLOCKS.register("mobile_bridge_console_t3_part",
            () -> new com.mrgregles.bsp_mobile.construct.BridgeConsolePartBlock(3, ModBlocks.MOBILE_BRIDGE_CONSOLE_T3));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.BridgeConsoleBlock> MOBILE_BRIDGE_CONSOLE_T4 = BLOCKS.register("mobile_bridge_console_t4",
            () -> new com.mrgregles.bsp_mobile.construct.BridgeConsoleBlock(4, ModBlocks.MOBILE_BRIDGE_CONSOLE_T4_PART));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.BridgeConsolePartBlock> MOBILE_BRIDGE_CONSOLE_T4_PART = BLOCKS.register("mobile_bridge_console_t4_part",
            () -> new com.mrgregles.bsp_mobile.construct.BridgeConsolePartBlock(4, ModBlocks.MOBILE_BRIDGE_CONSOLE_T4));
    public static final RegistryObject<Item> MOBILE_BRIDGE_CONSOLE_T3_ITEM = ITEMS.register("mobile_bridge_console_t3",
            () -> new HelmBlock.HelmItem(MOBILE_BRIDGE_CONSOLE_T3.get(), new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_BRIDGE_CONSOLE_T4_ITEM = ITEMS.register("mobile_bridge_console_t4",
            () -> new HelmBlock.HelmItem(MOBILE_BRIDGE_CONSOLE_T4.get(), new Item.Properties()));

    // the parts (D52): counted aboard by number (the list first: the fields below fill it)
    private static final java.util.List<RegistryObject<Item>> PART_ITEMS = new java.util.ArrayList<>();
    public static final RegistryObject<PartBlock> MOBILE_ENGINE = part("mobile_engine", com.mrgregles.bsp_mobile.construct.EngineBlock::new);
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.PartChannelEntity.Engine>> MOBILE_ENGINE_ENTITY = BLOCK_ENTITIES.register("mobile_engine",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.PartChannelEntity.Engine::new, MOBILE_ENGINE.get()).build(null));
    // the T1 pontoon grows to fit (MB-17e), once the Mobile Floater, "mobile_floater" (see Renames)
    public static final RegistryObject<PartBlock> MOBILE_FLOATER = part("mobile_pontoon_t1", com.mrgregles.bsp_mobile.construct.PontoonBlock::new);
    /** The floater under its old id: becomes the T1 pontoon when set down or loaded (MB-17e). */
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.RenamedBlock> RENAMED_FLOATER = BLOCKS.register("mobile_floater",
            () -> new com.mrgregles.bsp_mobile.construct.RenamedBlock(MOBILE_FLOATER, net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GRAY).strength(3.0F, 6.0F)));
    // the T1 balloon grows to fit (MB-17c), once "mobile_balloon" (see Renames)
    public static final RegistryObject<PartBlock> MOBILE_BALLOON = part("mobile_balloon_t1", com.mrgregles.bsp_mobile.construct.BalloonBlock::new);
    /** The Balloon T2 (MB-40f, D360 to D363): its own block, never joining a T1 tile. */
    public static final RegistryObject<PartBlock> MOBILE_BALLOON_T2 = part("mobile_balloon_t2", com.mrgregles.bsp_mobile.construct.BalloonBlock::t2);
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.BalloonBlockEntity>> MOBILE_BALLOON_ENTITY = BLOCK_ENTITIES.register("mobile_balloon",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.BalloonBlockEntity::new, MOBILE_BALLOON.get(), MOBILE_BALLOON_T2.get()).build(null));
    /** The balloon under its old id: becomes the T1 balloon when set down or loaded (MB-17c). */
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.RenamedBlock> RENAMED_BALLOON = BLOCKS.register("mobile_balloon",
            () -> new com.mrgregles.bsp_mobile.construct.RenamedBlock(MOBILE_BALLOON, net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE).strength(0.8F).sound(net.minecraft.world.level.block.SoundType.WOOL)));
    // the T1 wing grows to fit (MB-17d), once "mobile_wing" (see Renames)
    public static final RegistryObject<PartBlock> MOBILE_WING = part("mobile_wing_t1", com.mrgregles.bsp_mobile.construct.WingBlock::new);
    /** The wing under its old id: becomes the T1 wing when set down or loaded (MB-17d). */
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.RenamedBlock> RENAMED_WING = BLOCKS.register("mobile_wing",
            () -> new com.mrgregles.bsp_mobile.construct.RenamedBlock(MOBILE_WING, net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.COLOR_GRAY).strength(3.0F, 6.0F).noOcclusion()));
    // the control surfaces (MB-40a, MB-40b; D116, D240 to D256): each grows along its hinge line; every tile keeps the swing,
    // one block-entity type for every surface
    public static final RegistryObject<PartBlock> MOBILE_RUDDER = part("mobile_rudder_t1", com.mrgregles.bsp_mobile.construct.RudderBlock::new);
    public static final RegistryObject<PartBlock> MOBILE_ELEVATOR = part("mobile_elevator_t1", com.mrgregles.bsp_mobile.construct.ElevatorBlock::new);
    public static final RegistryObject<PartBlock> MOBILE_AILERON = part("mobile_aileron_t1", com.mrgregles.bsp_mobile.construct.AileronBlock::new);
    public static final RegistryObject<PartBlock> MOBILE_FLAP = part("mobile_flap_t1", com.mrgregles.bsp_mobile.construct.FlapBlock::new);
    public static final RegistryObject<PartBlock> MOBILE_SHIPS_RUDDER = part("mobile_ships_rudder", com.mrgregles.bsp_mobile.construct.ShipsRudderBlock::new);
    /** The control surfaces T2 to T4 (MB-40j, D379 to D382): their own blocks, never joining another tier. */
    public static final RegistryObject<PartBlock> MOBILE_RUDDER_T2 = surface("mobile_rudder_t2", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.RUDDER, 2);
    public static final RegistryObject<PartBlock> MOBILE_RUDDER_T3 = surface("mobile_rudder_t3", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.RUDDER, 3);
    public static final RegistryObject<PartBlock> MOBILE_RUDDER_T4 = surface("mobile_rudder_t4", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.RUDDER, 4);
    public static final RegistryObject<PartBlock> MOBILE_ELEVATOR_T2 = surface("mobile_elevator_t2", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.ELEVATOR, 2);
    public static final RegistryObject<PartBlock> MOBILE_ELEVATOR_T3 = surface("mobile_elevator_t3", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.ELEVATOR, 3);
    public static final RegistryObject<PartBlock> MOBILE_ELEVATOR_T4 = surface("mobile_elevator_t4", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.ELEVATOR, 4);
    public static final RegistryObject<PartBlock> MOBILE_AILERON_T2 = surface("mobile_aileron_t2", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.AILERON, 2);
    public static final RegistryObject<PartBlock> MOBILE_AILERON_T3 = surface("mobile_aileron_t3", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.AILERON, 3);
    public static final RegistryObject<PartBlock> MOBILE_AILERON_T4 = surface("mobile_aileron_t4", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.AILERON, 4);
    public static final RegistryObject<PartBlock> MOBILE_FLAP_T2 = surface("mobile_flap_t2", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.FLAP, 2);
    public static final RegistryObject<PartBlock> MOBILE_FLAP_T3 = surface("mobile_flap_t3", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.FLAP, 3);
    public static final RegistryObject<PartBlock> MOBILE_FLAP_T4 = surface("mobile_flap_t4", com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job.FLAP, 4);
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.SurfaceEntity>> MOBILE_SURFACE_ENTITY = BLOCK_ENTITIES.register("mobile_control_surface",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.SurfaceEntity::new, MOBILE_RUDDER.get(), MOBILE_ELEVATOR.get(), MOBILE_AILERON.get(), MOBILE_FLAP.get(), MOBILE_SHIPS_RUDDER.get(),
                    MOBILE_RUDDER_T2.get(), MOBILE_RUDDER_T3.get(), MOBILE_RUDDER_T4.get(), MOBILE_ELEVATOR_T2.get(), MOBILE_ELEVATOR_T3.get(), MOBILE_ELEVATOR_T4.get(),
                    MOBILE_AILERON_T2.get(), MOBILE_AILERON_T3.get(), MOBILE_AILERON_T4.get(), MOBILE_FLAP_T2.get(), MOBILE_FLAP_T3.get(), MOBILE_FLAP_T4.get()).build(null));
    /** The Rigid Cell T2 and T3 (MB-40g, D364 to D368), with their own block-entity type for the envelope's channel. */
    public static final RegistryObject<PartBlock> MOBILE_RIGID_CELL_T2 = part("mobile_rigid_cell_t2", () -> new com.mrgregles.bsp_mobile.construct.RigidCellBlock(2));
    public static final RegistryObject<PartBlock> MOBILE_RIGID_CELL_T3 = part("mobile_rigid_cell_t3", () -> new com.mrgregles.bsp_mobile.construct.RigidCellBlock(3));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.RigidCellBlock.Entity>> MOBILE_RIGID_CELL_ENTITY = BLOCK_ENTITIES.register("mobile_rigid_cell",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.RigidCellBlock.Entity::new, MOBILE_RIGID_CELL_T2.get(), MOBILE_RIGID_CELL_T3.get()).build(null));
    /** The Pontoon T2 and T3 (MB-40h, D369 to D372): their own blocks, never joining another tier. */
    public static final RegistryObject<PartBlock> MOBILE_PONTOON_T2 = part("mobile_pontoon_t2", () -> com.mrgregles.bsp_mobile.construct.PontoonBlock.tier(2));
    public static final RegistryObject<PartBlock> MOBILE_PONTOON_T3 = part("mobile_pontoon_t3", () -> com.mrgregles.bsp_mobile.construct.PontoonBlock.tier(3));
    /** The Wing T2 to T4 (MB-40i, D373 to D378): their own blocks, never joining another tier. */
    public static final RegistryObject<PartBlock> MOBILE_WING_T2 = part("mobile_wing_t2", () -> com.mrgregles.bsp_mobile.construct.WingBlock.tier(2));
    public static final RegistryObject<PartBlock> MOBILE_WING_T3 = part("mobile_wing_t3", () -> com.mrgregles.bsp_mobile.construct.WingBlock.tier(3));
    public static final RegistryObject<PartBlock> MOBILE_WING_T4 = part("mobile_wing_t4", () -> com.mrgregles.bsp_mobile.construct.WingBlock.tier(4));
    // the jet engine family (D74 to D81): the Small is one block, the Medium and the Large are multiblocks with fillers
    private static final java.util.Map<JetSize, RegistryObject<Item>> JET_ITEMS = new java.util.EnumMap<>(JetSize.class);
    public static final RegistryObject<JetBlock> MOBILE_JET_ENGINE = registerJet(JetSize.SMALL);
    public static final RegistryObject<JetBlock> MOBILE_JET_ENGINE_MEDIUM = registerJet(JetSize.MEDIUM);
    public static final RegistryObject<JetBlock> MOBILE_JET_ENGINE_LARGE = registerJet(JetSize.LARGE);
    // the Small Jet T4 (MB-30c, D211 to D215): the T3's rules, its own thrust and burn; a stand-in look (D142)
    public static final RegistryObject<JetBlock> MOBILE_SMALL_JET_T4 = BLOCKS.register("mobile_small_jet_t4", () -> new JetBlock(JetSize.SMALL, 4));
    public static final RegistryObject<Item> MOBILE_SMALL_JET_T4_ITEM = smallJetT4Item();
    // the small jet under its old id (MB-20k, see Renames): a stand-in that becomes the mobile_small_jet_t3
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.RenamedJetBlock> RENAMED_SMALL_JET = BLOCKS.register("mobile_jet_engine",
            () -> new com.mrgregles.bsp_mobile.construct.RenamedJetBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.METAL).strength(3.0F).noOcclusion()));
    public static final RegistryObject<JetPartBlock> MOBILE_JET_ENGINE_MEDIUM_PART = BLOCKS.register("mobile_jet_engine_medium_part", JetPartBlock.Medium::new);
    public static final RegistryObject<JetPartBlock> MOBILE_JET_ENGINE_LARGE_PART = BLOCKS.register("mobile_jet_engine_large_part", JetPartBlock.Large::new);
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<JetBlockEntity>> MOBILE_JET_ENTITY = BLOCK_ENTITIES.register("mobile_jet_engine",
            () -> BlockEntityType.Builder.of(JetBlockEntity::new, MOBILE_JET_ENGINE.get(), MOBILE_JET_ENGINE_MEDIUM.get(), MOBILE_JET_ENGINE_LARGE.get(),
                    MOBILE_SMALL_JET_T4.get()).build(null));
    // the Air Propellers (MB-20b, DS28, D110): turned by an engine they touch; stand-in looks until the hand-over (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.AirPropellerBlock> MOBILE_AIR_PROPELLER_LIGHT = BLOCKS.register("mobile_air_propeller_light_t1",
            () -> new com.mrgregles.bsp_mobile.construct.AirPropellerBlock(false));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.AirPropellerBlock> MOBILE_AIR_PROPELLER_HEAVY = BLOCKS.register("mobile_air_propeller_heavy_t1",
            () -> new com.mrgregles.bsp_mobile.construct.AirPropellerBlock(true));
    public static final RegistryObject<Item> MOBILE_AIR_PROPELLER_LIGHT_ITEM = ITEMS.register("mobile_air_propeller_light_t1",
            () -> new PartBlock.PartBlockItem(MOBILE_AIR_PROPELLER_LIGHT.get(), "mobile_air_propeller_light_t1", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_AIR_PROPELLER_HEAVY_ITEM = ITEMS.register("mobile_air_propeller_heavy_t1",
            () -> new PartBlock.PartBlockItem(MOBILE_AIR_PROPELLER_HEAVY.get(), "mobile_air_propeller_heavy_t1", new Item.Properties()));
    // the T2 Air Propellers (MB-30a, D200 to D204): the T1's rules, more thrust and burn; stand-in looks (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.AirPropellerBlock> MOBILE_AIR_PROPELLER_LIGHT_T2 = BLOCKS.register("mobile_air_propeller_light_t2",
            () -> new com.mrgregles.bsp_mobile.construct.AirPropellerBlock(false, 2));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.AirPropellerBlock> MOBILE_AIR_PROPELLER_HEAVY_T2 = BLOCKS.register("mobile_air_propeller_heavy_t2",
            () -> new com.mrgregles.bsp_mobile.construct.AirPropellerBlock(true, 2));
    public static final RegistryObject<Item> MOBILE_AIR_PROPELLER_LIGHT_T2_ITEM = ITEMS.register("mobile_air_propeller_light_t2",
            () -> new PartBlock.PartBlockItem(MOBILE_AIR_PROPELLER_LIGHT_T2.get(), "mobile_air_propeller_light_t2", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_AIR_PROPELLER_HEAVY_T2_ITEM = ITEMS.register("mobile_air_propeller_heavy_t2",
            () -> new PartBlock.PartBlockItem(MOBILE_AIR_PROPELLER_HEAVY_T2.get(), "mobile_air_propeller_heavy_t2", new Item.Properties()));
    // the Contra-rotating Air Propeller T2 (MB-30b, D205 to D210): two discs, a 3-tile engine; a stand-in look (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.ContraPropellerBlock> MOBILE_AIR_PROPELLER_CONTRA_T2 = BLOCKS.register("mobile_air_propeller_contra_t2",
            com.mrgregles.bsp_mobile.construct.ContraPropellerBlock::new);
    public static final RegistryObject<Item> MOBILE_AIR_PROPELLER_CONTRA_T2_ITEM = ITEMS.register("mobile_air_propeller_contra_t2",
            () -> new PartBlock.PartBlockItem(MOBILE_AIR_PROPELLER_CONTRA_T2.get(), "mobile_air_propeller_contra_t2", new Item.Properties()));
    // the Paddlewheels (MB-20c, DS29, D110): grown along the axle; stand-in looks until the hand-over (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.PaddlewheelBlock> MOBILE_PADDLEWHEEL_SMALL = BLOCKS.register("mobile_paddlewheel_small",
            () -> new com.mrgregles.bsp_mobile.construct.PaddlewheelBlock(false));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.PaddlewheelBlock> MOBILE_PADDLEWHEEL_LARGE = BLOCKS.register("mobile_paddlewheel_large",
            () -> new com.mrgregles.bsp_mobile.construct.PaddlewheelBlock(true));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.PartChannelEntity.Paddlewheel>> MOBILE_PADDLEWHEEL_ENTITY = BLOCK_ENTITIES.register("mobile_paddlewheel",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.PartChannelEntity.Paddlewheel::new, MOBILE_PADDLEWHEEL_SMALL.get(), MOBILE_PADDLEWHEEL_LARGE.get()).build(null));
    public static final RegistryObject<Item> MOBILE_PADDLEWHEEL_SMALL_ITEM = ITEMS.register("mobile_paddlewheel_small",
            () -> new PartBlock.PartBlockItem(MOBILE_PADDLEWHEEL_SMALL.get(), "mobile_paddlewheel_small", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_PADDLEWHEEL_LARGE_ITEM = ITEMS.register("mobile_paddlewheel_large",
            () -> new PartBlock.PartBlockItem(MOBILE_PADDLEWHEEL_LARGE.get(), "mobile_paddlewheel_large", new Item.Properties()));
    // the Marine Propellers (MB-20d, DS30, D110): T2, turned by an engine they touch, pushing under water; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.MarinePropellerBlock> MOBILE_MARINE_PROPELLER = BLOCKS.register("mobile_marine_propeller",
            () -> new com.mrgregles.bsp_mobile.construct.MarinePropellerBlock(false));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.MarinePropellerBlock> MOBILE_MARINE_PROPELLER_LARGE = BLOCKS.register("mobile_marine_propeller_large",
            () -> new com.mrgregles.bsp_mobile.construct.MarinePropellerBlock(true));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.MarinePropellerBlock.Entity>> MOBILE_MARINE_PROPELLER_ENTITY = BLOCK_ENTITIES.register("mobile_marine_propeller",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.MarinePropellerBlock.Entity::new, MOBILE_MARINE_PROPELLER.get(), MOBILE_MARINE_PROPELLER_LARGE.get(),
                    ModBlocks.MOBILE_MARINE_PROPELLER_DUCTED.get(), ModBlocks.MOBILE_AZIMUTH_POD.get()).build(null));
    public static final RegistryObject<Item> MOBILE_MARINE_PROPELLER_ITEM = ITEMS.register("mobile_marine_propeller",
            () -> new PartBlock.PartBlockItem(MOBILE_MARINE_PROPELLER.get(), "mobile_marine_propeller", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_MARINE_PROPELLER_LARGE_ITEM = ITEMS.register("mobile_marine_propeller_large",
            () -> new PartBlock.PartBlockItem(MOBILE_MARINE_PROPELLER_LARGE.get(), "mobile_marine_propeller_large", new Item.Properties()));
    // the Ducted Marine Propeller (MB-30h, D238, D239, D400 to D404): T3, a hub in a 3×3 ring of fillers; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.DuctedMarinePropellerBlock> MOBILE_MARINE_PROPELLER_DUCTED = BLOCKS.register("mobile_marine_propeller_ducted",
            com.mrgregles.bsp_mobile.construct.DuctedMarinePropellerBlock::new);
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.DuctedMarinePropellerPartBlock> MOBILE_MARINE_PROPELLER_DUCTED_PART = BLOCKS.register("mobile_marine_propeller_ducted_part",
            com.mrgregles.bsp_mobile.construct.DuctedMarinePropellerPartBlock::new);
    public static final RegistryObject<Item> MOBILE_MARINE_PROPELLER_DUCTED_ITEM = ITEMS.register("mobile_marine_propeller_ducted",
            () -> new PartBlock.PartBlockItem(MOBILE_MARINE_PROPELLER_DUCTED.get(), "mobile_marine_propeller_ducted", new Item.Properties()));
    // the Azimuth Pod (MB-30i, D405 to D412): T4, a pod below its mount, its push swinging with A and D; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.AzimuthPodBlock> MOBILE_AZIMUTH_POD = BLOCKS.register("mobile_azimuth_pod",
            com.mrgregles.bsp_mobile.construct.AzimuthPodBlock::new);
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.AzimuthPodPartBlock> MOBILE_AZIMUTH_POD_PART = BLOCKS.register("mobile_azimuth_pod_part",
            com.mrgregles.bsp_mobile.construct.AzimuthPodPartBlock::new);
    public static final RegistryObject<Item> MOBILE_AZIMUTH_POD_ITEM = ITEMS.register("mobile_azimuth_pod",
            () -> new com.mrgregles.bsp_mobile.construct.AzimuthPodBlock.Item(MOBILE_AZIMUTH_POD.get(), new Item.Properties()));
    // the Lift Rotor (MB-20e, DS33, D110): T3, a 2×2 base of a controller and three fillers; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.LiftRotorBlock> MOBILE_LIFT_ROTOR = BLOCKS.register("mobile_lift_rotor",
            com.mrgregles.bsp_mobile.construct.LiftRotorBlock::new);
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.LiftRotorPartBlock> MOBILE_LIFT_ROTOR_PART = BLOCKS.register("mobile_lift_rotor_part",
            com.mrgregles.bsp_mobile.construct.LiftRotorPartBlock::new);
    public static final RegistryObject<Item> MOBILE_LIFT_ROTOR_ITEM = ITEMS.register("mobile_lift_rotor",
            () -> new PartBlock.PartBlockItem(MOBILE_LIFT_ROTOR.get(), "mobile_lift_rotor", new Item.Properties()));
    // the Coaxial Lift Rotor (MB-30g, D231 to D237): T3, the Lift Rotor's base with two heads; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.CoaxialLiftRotorBlock> MOBILE_LIFT_ROTOR_COAXIAL = BLOCKS.register("mobile_lift_rotor_coaxial",
            com.mrgregles.bsp_mobile.construct.CoaxialLiftRotorBlock::new);
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.CoaxialLiftRotorPartBlock> MOBILE_LIFT_ROTOR_COAXIAL_PART = BLOCKS.register("mobile_lift_rotor_coaxial_part",
            com.mrgregles.bsp_mobile.construct.CoaxialLiftRotorPartBlock::new);
    public static final RegistryObject<Item> MOBILE_LIFT_ROTOR_COAXIAL_ITEM = ITEMS.register("mobile_lift_rotor_coaxial",
            () -> new PartBlock.PartBlockItem(MOBILE_LIFT_ROTOR_COAXIAL.get(), "mobile_lift_rotor_coaxial", new Item.Properties()));
    // the Ducted Fan (MB-30j, D413 to D420): T4, the Lift Rotor's ducted version, a hub in a 5×5 of fillers; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.DuctedFanBlock> MOBILE_DUCTED_FAN = BLOCKS.register("mobile_ducted_fan",
            com.mrgregles.bsp_mobile.construct.DuctedFanBlock::new);
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.DuctedFanPartBlock> MOBILE_DUCTED_FAN_PART = BLOCKS.register("mobile_ducted_fan_part",
            com.mrgregles.bsp_mobile.construct.DuctedFanPartBlock::new);
    public static final RegistryObject<Item> MOBILE_DUCTED_FAN_ITEM = ITEMS.register("mobile_ducted_fan",
            () -> new PartBlock.PartBlockItem(MOBILE_DUCTED_FAN.get(), "mobile_ducted_fan", new Item.Properties()));
    // the gyros (MB-20f, DS37, DR11): steadying beyond the core's own; the bigger ones a cube of fillers; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.GyroBlock> MOBILE_GYRO = BLOCKS.register("mobile_gyro",
            () -> new com.mrgregles.bsp_mobile.construct.GyroBlock(1, 2, com.mrgregles.bsp_mobile.MobileConfig::partsGyro, null));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.GyroBlock> MOBILE_GYRO_MEDIUM = BLOCKS.register("mobile_gyro_medium",
            () -> new com.mrgregles.bsp_mobile.construct.GyroBlock(2, 2, com.mrgregles.bsp_mobile.MobileConfig::partsGyroMedium, ModBlocks.MOBILE_GYRO_MEDIUM_PART));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.GyroBlock> MOBILE_GYRO_LARGE = BLOCKS.register("mobile_gyro_large",
            () -> new com.mrgregles.bsp_mobile.construct.GyroBlock(3, 3, com.mrgregles.bsp_mobile.MobileConfig::partsGyroLarge, ModBlocks.MOBILE_GYRO_LARGE_PART));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.GyroBlock> MOBILE_CONTROL_MOMENT_GYRO = BLOCKS.register("mobile_control_moment_gyro",
            () -> new com.mrgregles.bsp_mobile.construct.GyroBlock(2, 4, com.mrgregles.bsp_mobile.MobileConfig::partsGyroCmg, ModBlocks.MOBILE_CONTROL_MOMENT_GYRO_PART));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.GyroPartBlock.Eight> MOBILE_GYRO_MEDIUM_PART = BLOCKS.register("mobile_gyro_medium_part",
            () -> new com.mrgregles.bsp_mobile.construct.GyroPartBlock.Eight(ModBlocks.MOBILE_GYRO_MEDIUM));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.GyroPartBlock.TwentySeven> MOBILE_GYRO_LARGE_PART = BLOCKS.register("mobile_gyro_large_part",
            () -> new com.mrgregles.bsp_mobile.construct.GyroPartBlock.TwentySeven(ModBlocks.MOBILE_GYRO_LARGE));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.GyroPartBlock.Eight> MOBILE_CONTROL_MOMENT_GYRO_PART = BLOCKS.register("mobile_control_moment_gyro_part",
            () -> new com.mrgregles.bsp_mobile.construct.GyroPartBlock.Eight(ModBlocks.MOBILE_CONTROL_MOMENT_GYRO));
    public static final java.util.List<RegistryObject<Item>> GYRO_ITEMS = java.util.List.of(
            ITEMS.register("mobile_gyro", () -> new PartBlock.PartBlockItem(MOBILE_GYRO.get(), "mobile_gyro", new Item.Properties())),
            ITEMS.register("mobile_gyro_medium", () -> new PartBlock.PartBlockItem(MOBILE_GYRO_MEDIUM.get(), "mobile_gyro_medium", new Item.Properties())),
            ITEMS.register("mobile_gyro_large", () -> new PartBlock.PartBlockItem(MOBILE_GYRO_LARGE.get(), "mobile_gyro_large", new Item.Properties())),
            ITEMS.register("mobile_control_moment_gyro", () -> new PartBlock.PartBlockItem(MOBILE_CONTROL_MOMENT_GYRO.get(), "mobile_control_moment_gyro", new Item.Properties())));
    // the Built Jet (MB-20h, DS23, DR4): T3, grown along, across and up; the Combustion Chamber for a 2-long; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.BuiltJetBlock> MOBILE_BUILT_JET = BLOCKS.register("mobile_jet_t3",
            com.mrgregles.bsp_mobile.construct.BuiltJetBlock::new);
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.PartChannelEntity.BuiltJet>> MOBILE_BUILT_JET_ENTITY = BLOCK_ENTITIES.register("mobile_jet_t3",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.PartChannelEntity.BuiltJet::new, MOBILE_BUILT_JET.get(),
                    ModBlocks.MOBILE_BUILT_JET_T4.get()).build(null)); // the T4 shares it (MB-30d; named in full: it is declared below)
    public static final RegistryObject<Item> MOBILE_BUILT_JET_ITEM = ITEMS.register("mobile_jet_t3",
            () -> new PartBlock.PartBlockItem(MOBILE_BUILT_JET.get(), "mobile_jet_t3", new Item.Properties()));
    // the Built Jet T4 (MB-30d, D216 to D221): its own block, so a T3 tile never joins a T4 tile; a stand-in look (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.BuiltJetBlock> MOBILE_BUILT_JET_T4 = BLOCKS.register("mobile_jet_t4",
            () -> new com.mrgregles.bsp_mobile.construct.BuiltJetBlock(4));
    public static final RegistryObject<Item> MOBILE_BUILT_JET_T4_ITEM = ITEMS.register("mobile_jet_t4",
            () -> new PartBlock.PartBlockItem(MOBILE_BUILT_JET_T4.get(), "mobile_jet_t4", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_COMBUSTION_CHAMBER = ITEMS.register("mobile_combustion_chamber",
            () -> new com.mrgregles.bsp_mobile.construct.CombustionChamberItem(new Item.Properties()));
    // the Vectoring Nozzle (MB-20i, DR4): behind a Built Jet's exhaust, swinging its push with A and D; a stand-in (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.VectoringNozzleBlock> MOBILE_VECTORING_NOZZLE = BLOCKS.register("mobile_vectoring_nozzle_t3",
            com.mrgregles.bsp_mobile.construct.VectoringNozzleBlock::new);
    public static final RegistryObject<Item> MOBILE_VECTORING_NOZZLE_ITEM = ITEMS.register("mobile_vectoring_nozzle_t3",
            () -> new PartBlock.PartBlockItem(MOBILE_VECTORING_NOZZLE.get(), "mobile_vectoring_nozzle_t3", new Item.Properties()));
    // the Vectoring Nozzle T4 (MB-30e, D222 to D226): the T3's rules on a Built Jet T4; a stand-in look (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.VectoringNozzleBlock> MOBILE_VECTORING_NOZZLE_T4 = BLOCKS.register("mobile_vectoring_nozzle_t4",
            () -> new com.mrgregles.bsp_mobile.construct.VectoringNozzleBlock(4));
    public static final RegistryObject<Item> MOBILE_VECTORING_NOZZLE_T4_ITEM = ITEMS.register("mobile_vectoring_nozzle_t4",
            () -> new PartBlock.PartBlockItem(MOBILE_VECTORING_NOZZLE_T4.get(), "mobile_vectoring_nozzle_t4", new Item.Properties()));
    // the Lift Fan (MB-20j, DS24, DS32 C): T3, a grown panel 1 or 2 thick; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.LiftFanBlock> MOBILE_LIFT_FAN = BLOCKS.register("mobile_lift_fan_t3",
            com.mrgregles.bsp_mobile.construct.LiftFanBlock::new);
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.PartChannelEntity.LiftFan>> MOBILE_LIFT_FAN_ENTITY = BLOCK_ENTITIES.register("mobile_lift_fan_t3",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.PartChannelEntity.LiftFan::new, MOBILE_LIFT_FAN.get(),
                    ModBlocks.MOBILE_LIFT_FAN_T4.get()).build(null)); // the T4 shares it (MB-30f; named in full: it is declared below)
    public static final RegistryObject<Item> MOBILE_LIFT_FAN_ITEM = ITEMS.register("mobile_lift_fan_t3",
            () -> new PartBlock.PartBlockItem(MOBILE_LIFT_FAN.get(), "mobile_lift_fan_t3", new Item.Properties()));
    // the Lift Fan T4 (MB-30f, D227 to D230): its own block, so a T3 tile never joins a T4 tile; stand-ins (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.LiftFanBlock> MOBILE_LIFT_FAN_T4 = BLOCKS.register("mobile_lift_fan_t4",
            () -> new com.mrgregles.bsp_mobile.construct.LiftFanBlock(4));
    public static final RegistryObject<Item> MOBILE_LIFT_FAN_T4_ITEM = ITEMS.register("mobile_lift_fan_t4",
            () -> new PartBlock.PartBlockItem(MOBILE_LIFT_FAN_T4.get(), "mobile_lift_fan_t4", new Item.Properties()));
    // the controls (MB-15b, D85, D86): a throttle per channel, a receiver from redstone
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.ThrottleBlock> MOBILE_THROTTLE = BLOCKS.register("mobile_throttle_t1",
            com.mrgregles.bsp_mobile.construct.ThrottleBlock::new);
    /** The throttle under its old id (MB-22h, D165). */
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.Renamed.Throttle> RENAMED_THROTTLE = BLOCKS.register("mobile_throttle",
            () -> new com.mrgregles.bsp_mobile.construct.Renamed.Throttle(MOBILE_THROTTLE));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.ChannelBlock> MOBILE_CHANNEL_RECEIVER = BLOCKS.register("mobile_channel_receiver",
            com.mrgregles.bsp_mobile.construct.ChannelBlock::new);
    public static final RegistryObject<Item> MOBILE_THROTTLE_ITEM = ITEMS.register("mobile_throttle_t1",
            () -> new PartBlock.PartBlockItem(MOBILE_THROTTLE.get(), "mobile_throttle_t1", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_CHANNEL_RECEIVER_ITEM = ITEMS.register("mobile_channel_receiver",
            () -> new PartBlock.PartBlockItem(MOBILE_CHANNEL_RECEIVER.get(), "mobile_channel_receiver", new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.ThrottleBlockEntity>> MOBILE_THROTTLE_ENTITY = BLOCK_ENTITIES.register("mobile_throttle",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.ThrottleBlockEntity::new, MOBILE_THROTTLE.get(), RENAMED_THROTTLE.get(),
                    ModBlocks.MOBILE_THROTTLE_T2.get(), ModBlocks.MOBILE_THROTTLE_T3.get(), ModBlocks.MOBILE_THROTTLE_T4.get()).build(null)); // declared below
    // the T2 to T4 throttles (MB-50c, D289 to D293): the T1's lever, longer banks, tougher blocks; stand-in looks (D142)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.ThrottleBlock> MOBILE_THROTTLE_T2 = BLOCKS.register("mobile_throttle_t2",
            () -> new com.mrgregles.bsp_mobile.construct.ThrottleBlock(2));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.ThrottleBlock> MOBILE_THROTTLE_T3 = BLOCKS.register("mobile_throttle_t3",
            () -> new com.mrgregles.bsp_mobile.construct.ThrottleBlock(3));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.ThrottleBlock> MOBILE_THROTTLE_T4 = BLOCKS.register("mobile_throttle_t4",
            () -> new com.mrgregles.bsp_mobile.construct.ThrottleBlock(4));
    public static final RegistryObject<Item> MOBILE_THROTTLE_T2_ITEM = ITEMS.register("mobile_throttle_t2",
            () -> new PartBlock.PartBlockItem(MOBILE_THROTTLE_T2.get(), "mobile_throttle_t2", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_THROTTLE_T3_ITEM = ITEMS.register("mobile_throttle_t3",
            () -> new PartBlock.PartBlockItem(MOBILE_THROTTLE_T3.get(), "mobile_throttle_t3", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_THROTTLE_T4_ITEM = ITEMS.register("mobile_throttle_t4",
            () -> new PartBlock.PartBlockItem(MOBILE_THROTTLE_T4.get(), "mobile_throttle_t4", new Item.Properties()));
    // the Dual Throttle T1 to T4 (MB-50d, D294 to D299): two levers in one block, their state in the block entity; stand-ins (D142)
    public static final java.util.List<RegistryObject<com.mrgregles.bsp_mobile.construct.DualThrottleBlock>> DUAL_THROTTLES = new java.util.ArrayList<>();
    public static final java.util.List<RegistryObject<Item>> DUAL_THROTTLE_ITEMS = new java.util.ArrayList<>();
    static {
        for (int t = 1; t <= 4; t++) {
            final int tier = t;
            RegistryObject<com.mrgregles.bsp_mobile.construct.DualThrottleBlock> block = BLOCKS.register("mobile_dual_throttle_t" + t,
                    () -> new com.mrgregles.bsp_mobile.construct.DualThrottleBlock(tier));
            DUAL_THROTTLES.add(block);
            DUAL_THROTTLE_ITEMS.add(ITEMS.register("mobile_dual_throttle_t" + t,
                    () -> new PartBlock.PartBlockItem(block.get(), "mobile_dual_throttle_t" + tier, new Item.Properties())));
        }
    }
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.DualThrottleBlockEntity>> MOBILE_DUAL_THROTTLE_ENTITY = BLOCK_ENTITIES.register("mobile_dual_throttle",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.DualThrottleBlockEntity::new,
                    DUAL_THROTTLES.stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));

    // reinforcement (MB-15g, D90): a frame block and plating for any block aboard
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FrameBlock> MOBILE_STRUCTURAL_FRAME = BLOCKS.register("mobile_structural_frame",
            com.mrgregles.bsp_mobile.construct.FrameBlock::new);
    public static final RegistryObject<Item> MOBILE_STRUCTURAL_FRAME_ITEM = ITEMS.register("mobile_structural_frame",
            () -> new PartBlock.PartBlockItem(MOBILE_STRUCTURAL_FRAME.get(), "mobile_structural_frame", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_HULL_PLATING = ITEMS.register("mobile_hull_plating",
            () -> new com.mrgregles.bsp_mobile.construct.PlatingItem(new Item.Properties()));

    // fuel (MB-15h, D92): tanks and the lines joining them to engines and jets; the T1 tank grows to fit (MB-17b), once "mobile_fuel_tank" (see Renames)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FuelTankBlock> MOBILE_FUEL_TANK = BLOCKS.register("mobile_fuel_tank_t1",
            com.mrgregles.bsp_mobile.construct.FuelTankBlock::new);
    /** The tank under its old id: becomes the T1 tank on its first tick (MB-17b). */
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.RenamedTankBlock> RENAMED_FUEL_TANK = BLOCKS.register("mobile_fuel_tank",
            com.mrgregles.bsp_mobile.construct.RenamedTankBlock::new);
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FuelLineBlock> MOBILE_FUEL_LINE = BLOCKS.register("mobile_fuel_line_t1",
            com.mrgregles.bsp_mobile.construct.FuelLineBlock::new);
    /** The fuel line under its old id (MB-22h, D165). */
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.Renamed.FuelLine> RENAMED_FUEL_LINE = BLOCKS.register("mobile_fuel_line",
            () -> new com.mrgregles.bsp_mobile.construct.Renamed.FuelLine(MOBILE_FUEL_LINE));
    public static final RegistryObject<Item> MOBILE_FUEL_TANK_ITEM = ITEMS.register("mobile_fuel_tank_t1",
            () -> new PartBlock.PartBlockItem(MOBILE_FUEL_TANK.get(), "mobile_fuel_tank_t1", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_FUEL_LINE_ITEM = ITEMS.register("mobile_fuel_line_t1",
            () -> new PartBlock.PartBlockItem(MOBILE_FUEL_LINE.get(), "mobile_fuel_line_t1", new Item.Properties()));
    // the Fuel Line T2 to T4 (MB-60h, D357): any flow as the T1, joining every tier; only tougher a tier
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FuelLineBlock> MOBILE_FUEL_LINE_T2 = BLOCKS.register("mobile_fuel_line_t2",
            () -> new com.mrgregles.bsp_mobile.construct.FuelLineBlock(2));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FuelLineBlock> MOBILE_FUEL_LINE_T3 = BLOCKS.register("mobile_fuel_line_t3",
            () -> new com.mrgregles.bsp_mobile.construct.FuelLineBlock(3));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FuelLineBlock> MOBILE_FUEL_LINE_T4 = BLOCKS.register("mobile_fuel_line_t4",
            () -> new com.mrgregles.bsp_mobile.construct.FuelLineBlock(4));
    public static final RegistryObject<Item> MOBILE_FUEL_LINE_T2_ITEM = ITEMS.register("mobile_fuel_line_t2",
            () -> new PartBlock.PartBlockItem(MOBILE_FUEL_LINE_T2.get(), "mobile_fuel_line_t2", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_FUEL_LINE_T3_ITEM = ITEMS.register("mobile_fuel_line_t3",
            () -> new PartBlock.PartBlockItem(MOBILE_FUEL_LINE_T3.get(), "mobile_fuel_line_t3", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_FUEL_LINE_T4_ITEM = ITEMS.register("mobile_fuel_line_t4",
            () -> new PartBlock.PartBlockItem(MOBILE_FUEL_LINE_T4.get(), "mobile_fuel_line_t4", new Item.Properties()));
    // the Pressure Sphere (MB-60i, D358): a fixed 3 x 3 x 3 store of 1,000 buckets, its controller a tank's block entity
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.PressureSphereBlock> MOBILE_PRESSURE_SPHERE = BLOCKS.register("mobile_pressure_sphere",
            com.mrgregles.bsp_mobile.construct.PressureSphereBlock::new);
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.PressureSpherePartBlock> MOBILE_PRESSURE_SPHERE_PART = BLOCKS.register("mobile_pressure_sphere_part",
            com.mrgregles.bsp_mobile.construct.PressureSpherePartBlock::new);
    public static final RegistryObject<Item> MOBILE_PRESSURE_SPHERE_ITEM = ITEMS.register("mobile_pressure_sphere",
            () -> new PartBlock.PartBlockItem(MOBILE_PRESSURE_SPHERE.get(), "mobile_pressure_sphere", new Item.Properties()));
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.PressureSpherePartBlockEntity>> MOBILE_PRESSURE_SPHERE_PART_ENTITY = BLOCK_ENTITIES.register("mobile_pressure_sphere_part",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.PressureSpherePartBlockEntity::new, MOBILE_PRESSURE_SPHERE_PART.get()).build(null));
    // the Fuel Tank T2 to T4 (MB-60g, D356): the T1's drum, more a tile, a side longer and tougher a tier; tiers never join
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FuelTankBlock> MOBILE_FUEL_TANK_T2 = BLOCKS.register("mobile_fuel_tank_t2",
            () -> new com.mrgregles.bsp_mobile.construct.FuelTankBlock(2));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FuelTankBlock> MOBILE_FUEL_TANK_T3 = BLOCKS.register("mobile_fuel_tank_t3",
            () -> new com.mrgregles.bsp_mobile.construct.FuelTankBlock(3));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FuelTankBlock> MOBILE_FUEL_TANK_T4 = BLOCKS.register("mobile_fuel_tank_t4",
            () -> new com.mrgregles.bsp_mobile.construct.FuelTankBlock(4));
    public static final RegistryObject<Item> MOBILE_FUEL_TANK_T2_ITEM = ITEMS.register("mobile_fuel_tank_t2",
            () -> new PartBlock.PartBlockItem(MOBILE_FUEL_TANK_T2.get(), "mobile_fuel_tank_t2", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_FUEL_TANK_T3_ITEM = ITEMS.register("mobile_fuel_tank_t3",
            () -> new PartBlock.PartBlockItem(MOBILE_FUEL_TANK_T3.get(), "mobile_fuel_tank_t3", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_FUEL_TANK_T4_ITEM = ITEMS.register("mobile_fuel_tank_t4",
            () -> new PartBlock.PartBlockItem(MOBILE_FUEL_TANK_T4.get(), "mobile_fuel_tank_t4", new Item.Properties()));
    // the fuel line's fittings (MB-20a, DR15, D118): the valve and the flow gauge
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FuelValveBlock> MOBILE_FUEL_VALVE = BLOCKS.register("mobile_fuel_valve",
            com.mrgregles.bsp_mobile.construct.FuelValveBlock::new);
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FlowGaugeBlock> MOBILE_FLOW_GAUGE = BLOCKS.register("mobile_flow_gauge",
            com.mrgregles.bsp_mobile.construct.FlowGaugeBlock::new);
    public static final RegistryObject<Item> MOBILE_FUEL_VALVE_ITEM = ITEMS.register("mobile_fuel_valve",
            () -> new PartBlock.PartBlockItem(MOBILE_FUEL_VALVE.get(), "mobile_fuel_valve", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_FLOW_GAUGE_ITEM = ITEMS.register("mobile_flow_gauge",
            () -> new PartBlock.PartBlockItem(MOBILE_FLOW_GAUGE.get(), "mobile_flow_gauge", new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity>> MOBILE_FUEL_TANK_ENTITY = BLOCK_ENTITIES.register("mobile_fuel_tank",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity::new, MOBILE_FUEL_TANK.get(), RENAMED_FUEL_TANK.get(),
                    MOBILE_FUEL_TANK_T2.get(), MOBILE_FUEL_TANK_T3.get(), MOBILE_FUEL_TANK_T4.get(), MOBILE_PRESSURE_SPHERE.get()).build(null));

    // the Firebox (MB-60c, D323): furnace fuel into the energy bus; a 2 x 2 x N box is the Boiler Firebox
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.FireboxBlock> MOBILE_FIREBOX = BLOCKS.register("mobile_firebox",
            com.mrgregles.bsp_mobile.construct.FireboxBlock::new);
    public static final RegistryObject<Item> MOBILE_FIREBOX_ITEM = ITEMS.register("mobile_firebox",
            () -> new PartBlock.PartBlockItem(MOBILE_FIREBOX.get(), "mobile_firebox", new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.FireboxBlockEntity>> MOBILE_FIREBOX_ENTITY = BLOCK_ENTITIES.register("mobile_firebox",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.FireboxBlockEntity::new, MOBILE_FIREBOX.get()).build(null));

    // the Combustors (MB-60d, D324): tank fuel into the energy bus; a row of cells is a Combustion Bank
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.CombustorBlock> MOBILE_COMBUSTOR_T2 = BLOCKS.register("mobile_combustor_t2",
            () -> new com.mrgregles.bsp_mobile.construct.CombustorBlock(2));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.CombustorBlock> MOBILE_COMBUSTOR_T3 = BLOCKS.register("mobile_combustor_t3",
            () -> new com.mrgregles.bsp_mobile.construct.CombustorBlock(3));
    public static final RegistryObject<Item> MOBILE_COMBUSTOR_T2_ITEM = ITEMS.register("mobile_combustor_t2",
            () -> new PartBlock.PartBlockItem(MOBILE_COMBUSTOR_T2.get(), "mobile_combustor", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_COMBUSTOR_T3_ITEM = ITEMS.register("mobile_combustor_t3",
            () -> new PartBlock.PartBlockItem(MOBILE_COMBUSTOR_T3.get(), "mobile_combustor", new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.CombustorBlockEntity>> MOBILE_COMBUSTOR_ENTITY = BLOCK_ENTITIES.register("mobile_combustor",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.CombustorBlockEntity::new, MOBILE_COMBUSTOR_T2.get(), MOBILE_COMBUSTOR_T3.get()).build(null));

    // the Power Couplings (MB-60e, D325): FE in from cables, out of the front; the Heavy a fixed 2 x 2 x 1 plate
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.PowerCouplingBlock> MOBILE_POWER_COUPLING = BLOCKS.register("mobile_power_coupling",
            com.mrgregles.bsp_mobile.construct.PowerCouplingBlock::new);
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.HeavyPowerCouplingBlock> MOBILE_HEAVY_POWER_COUPLING = BLOCKS.register("mobile_heavy_power_coupling",
            com.mrgregles.bsp_mobile.construct.HeavyPowerCouplingBlock::new);
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.HeavyPowerCouplingPartBlock> MOBILE_HEAVY_POWER_COUPLING_PART = BLOCKS.register("mobile_heavy_power_coupling_part",
            com.mrgregles.bsp_mobile.construct.HeavyPowerCouplingPartBlock::new);
    public static final RegistryObject<Item> MOBILE_POWER_COUPLING_ITEM = ITEMS.register("mobile_power_coupling",
            () -> new PartBlock.PartBlockItem(MOBILE_POWER_COUPLING.get(), "mobile_power_coupling", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_HEAVY_POWER_COUPLING_ITEM = ITEMS.register("mobile_heavy_power_coupling",
            () -> new PartBlock.PartBlockItem(MOBILE_HEAVY_POWER_COUPLING.get(), "mobile_heavy_power_coupling", new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<com.mrgregles.bsp_mobile.construct.PowerCouplingBlockEntity>> MOBILE_POWER_COUPLING_ENTITY = BLOCK_ENTITIES.register("mobile_power_coupling",
            () -> BlockEntityType.Builder.of(com.mrgregles.bsp_mobile.construct.PowerCouplingBlockEntity::new, MOBILE_POWER_COUPLING.get(),
                    MOBILE_HEAVY_POWER_COUPLING.get(), MOBILE_HEAVY_POWER_COUPLING_PART.get()).build(null));

    // the Drive Couplings (MB-60f, D326, D350): with Create, kinetic blocks from compat/create; without it, blocks that only place
    /** True when Create is loaded: the Drive and Gearbox Couplings are Create's kinetic blocks (D350). */
    public static final boolean CREATE = net.minecraftforge.fml.ModList.get() != null && net.minecraftforge.fml.ModList.get().isLoaded("create");
    public static final RegistryObject<Block> MOBILE_DRIVE_COUPLING = BLOCKS.register("mobile_drive_coupling",
            () -> CREATE ? com.mrgregles.bsp_mobile.compat.create.CreateCouplings.drive() : new com.mrgregles.bsp_mobile.construct.DriveCouplingBlocks.Drive());
    public static final RegistryObject<Block> MOBILE_GEARBOX_COUPLING = BLOCKS.register("mobile_gearbox_coupling",
            () -> CREATE ? com.mrgregles.bsp_mobile.compat.create.CreateCouplings.gearbox() : new com.mrgregles.bsp_mobile.construct.DriveCouplingBlocks.Gearbox());
    public static final RegistryObject<Block> MOBILE_GEARBOX_COUPLING_PART = BLOCKS.register("mobile_gearbox_coupling_part",
            () -> CREATE ? com.mrgregles.bsp_mobile.compat.create.CreateCouplings.gearboxPart() : new com.mrgregles.bsp_mobile.construct.DriveCouplingBlocks.GearboxPart());
    public static final RegistryObject<Item> MOBILE_DRIVE_COUPLING_ITEM = ITEMS.register("mobile_drive_coupling",
            () -> new PartBlock.PartBlockItem(MOBILE_DRIVE_COUPLING.get(), "mobile_drive_coupling", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_GEARBOX_COUPLING_ITEM = ITEMS.register("mobile_gearbox_coupling",
            () -> new PartBlock.PartBlockItem(MOBILE_GEARBOX_COUPLING.get(), "mobile_gearbox_coupling", new Item.Properties()));
    /** Create's block-entity type for the three, registered only with Create (null without it). */
    public static final RegistryObject<BlockEntityType<?>> MOBILE_DRIVE_COUPLING_ENTITY = CREATE
            ? BLOCK_ENTITIES.register("mobile_drive_coupling", () -> com.mrgregles.bsp_mobile.compat.create.CreateCouplings.type()) : null;

    // ground (MB-15j): wheels and tracks
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.WheelBlock> MOBILE_WHEEL = BLOCKS.register("mobile_wheel", () -> new com.mrgregles.bsp_mobile.construct.WheelBlock(false));
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.WheelBlock> MOBILE_TRACK = BLOCKS.register("mobile_track", () -> new com.mrgregles.bsp_mobile.construct.WheelBlock(true));
    public static final RegistryObject<Item> MOBILE_WHEEL_ITEM = ITEMS.register("mobile_wheel", () -> new PartBlock.PartBlockItem(MOBILE_WHEEL.get(), "mobile_wheel", new Item.Properties()));
    public static final RegistryObject<Item> MOBILE_TRACK_ITEM = ITEMS.register("mobile_track", () -> new PartBlock.PartBlockItem(MOBILE_TRACK.get(), "mobile_track", new Item.Properties()));

    // the Damage Control console (MB-15i, D93)
    public static final RegistryObject<com.mrgregles.bsp_mobile.construct.ConsoleBlock> MOBILE_DAMAGE_CONTROL = BLOCKS.register("mobile_damage_control",
            com.mrgregles.bsp_mobile.construct.ConsoleBlock::new);
    public static final RegistryObject<Item> MOBILE_DAMAGE_CONTROL_ITEM = ITEMS.register("mobile_damage_control",
            () -> new PartBlock.PartBlockItem(MOBILE_DAMAGE_CONTROL.get(), "mobile_damage_control", new Item.Properties()));

    // the first repair tool (MB-15f, D91)
    /** The Engineer's Wrench, T1 to T5 (MB-19a, D112). */
    public static final java.util.List<RegistryObject<Item>> ENGINEERS_WRENCHES = java.util.stream.IntStream.rangeClosed(1, 5)
            .mapToObj(t -> ITEMS.<Item>register("mobile_engineers_wrench_t" + t, () -> new com.mrgregles.bsp_mobile.construct.EngineersWrenchItem(t, new Item.Properties())))
            .toList();
    public static final RegistryObject<Item> MOBILE_REPAIR_WRENCH = ITEMS.register("mobile_repair_wrench",
            () -> new com.mrgregles.bsp_mobile.construct.RepairWrenchItem(new Item.Properties()));

    private static RegistryObject<JetBlock> registerJet(JetSize size) {
        RegistryObject<JetBlock> block = BLOCKS.register(size.id, () -> new JetBlock(size));
        RegistryObject<Item> item = ITEMS.register(size.id, () -> new PartBlock.PartBlockItem(block.get(), size.id, new Item.Properties()));
        if (size == JetSize.SMALL) {
            PART_ITEMS.add(item); // the Medium and Large are Built Jets now (MB-20k): their items stay for old stacks, out of the tab
        }
        JET_ITEMS.put(size, item);
        return block;
    }

    /** The Small Jet T4's item, in the creative tab beside the T3's (MB-30c). */
    private static RegistryObject<Item> smallJetT4Item() {
        RegistryObject<Item> item = ITEMS.register("mobile_small_jet_t4", () -> new PartBlock.PartBlockItem(MOBILE_SMALL_JET_T4.get(), "mobile_small_jet_t4", new Item.Properties()));
        PART_ITEMS.add(item);
        return item;
    }

    public static JetBlock jet(JetSize size) {
        return switch (size) {
            case SMALL -> MOBILE_JET_ENGINE.get();
            case MEDIUM -> MOBILE_JET_ENGINE_MEDIUM.get();
            case LARGE -> MOBILE_JET_ENGINE_LARGE.get();
        };
    }

    /** The filler block of a multiblock size, null for the Small. */
    public static JetPartBlock jetPart(JetSize size) {
        return switch (size) {
            case SMALL -> null;
            case MEDIUM -> MOBILE_JET_ENGINE_MEDIUM_PART.get();
            case LARGE -> MOBILE_JET_ENGINE_LARGE_PART.get();
        };
    }

    public static Item jetItem(JetSize size) {
        return JET_ITEMS.get(size).get();
    }

    private static RegistryObject<PartBlock> part(String name, PartBlock.Kind kind) {
        return part(name, () -> new PartBlock(kind));
    }

    /** A control surface of a tier (MB-40j). */
    private static RegistryObject<PartBlock> surface(String name, com.mrgregles.bsp_mobile.construct.SurfaceBlock.Job job, int tier) {
        return part(name, () -> com.mrgregles.bsp_mobile.construct.SurfaceBlock.tier(job, tier));
    }

    private static RegistryObject<PartBlock> part(String name, java.util.function.Supplier<PartBlock> make) {
        RegistryObject<PartBlock> block = BLOCKS.register(name, make);
        PART_ITEMS.add(ITEMS.register(name, () -> new PartBlock.PartBlockItem(block.get(), name, new Item.Properties())));
        return block;
    }

    private ModBlocks() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(ModBlocks::onCreativeTabs);
    }

    private static void onCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(MOBILE_CORE_ITEM);
            event.accept(MOBILE_HELM_ITEM);
            event.accept(MOBILE_HELM_T2_ITEM);
            event.accept(MOBILE_HELM_T3_ITEM);
            event.accept(MOBILE_HELM_T4_ITEM);
            event.accept(MOBILE_BRIDGE_CONSOLE_T3_ITEM);
            event.accept(MOBILE_BRIDGE_CONSOLE_T4_ITEM);
            PART_ITEMS.forEach(event::accept);
            event.accept(MOBILE_THROTTLE_ITEM);
            event.accept(MOBILE_THROTTLE_T2_ITEM);
            event.accept(MOBILE_THROTTLE_T3_ITEM);
            event.accept(MOBILE_THROTTLE_T4_ITEM);
            DUAL_THROTTLE_ITEMS.forEach(event::accept);
            event.accept(MOBILE_CHANNEL_RECEIVER_ITEM);
            event.accept(MOBILE_REPAIR_WRENCH);
            ENGINEERS_WRENCHES.forEach(w -> event.accept(w.get()));
            event.accept(MOBILE_STRUCTURAL_FRAME_ITEM);
            event.accept(MOBILE_HULL_PLATING);
            event.accept(MOBILE_FUEL_TANK_ITEM);
            event.accept(MOBILE_FUEL_TANK_T2_ITEM);
            event.accept(MOBILE_FUEL_TANK_T3_ITEM);
            event.accept(MOBILE_FUEL_TANK_T4_ITEM);
            event.accept(MOBILE_PRESSURE_SPHERE_ITEM);
            event.accept(MOBILE_FUEL_LINE_ITEM);
            event.accept(MOBILE_FUEL_LINE_T2_ITEM);
            event.accept(MOBILE_FUEL_LINE_T3_ITEM);
            event.accept(MOBILE_FUEL_LINE_T4_ITEM);
            event.accept(MOBILE_FUEL_VALVE_ITEM);
            event.accept(MOBILE_FLOW_GAUGE_ITEM);
            event.accept(MOBILE_FIREBOX_ITEM);
            event.accept(MOBILE_COMBUSTOR_T2_ITEM);
            event.accept(MOBILE_COMBUSTOR_T3_ITEM);
            event.accept(MOBILE_POWER_COUPLING_ITEM);
            event.accept(MOBILE_HEAVY_POWER_COUPLING_ITEM);
            event.accept(MOBILE_DRIVE_COUPLING_ITEM);
            event.accept(MOBILE_GEARBOX_COUPLING_ITEM);
            event.accept(MOBILE_AIR_PROPELLER_LIGHT_ITEM);
            event.accept(MOBILE_AIR_PROPELLER_HEAVY_ITEM);
            event.accept(MOBILE_AIR_PROPELLER_LIGHT_T2_ITEM);
            event.accept(MOBILE_AIR_PROPELLER_HEAVY_T2_ITEM);
            event.accept(MOBILE_AIR_PROPELLER_CONTRA_T2_ITEM);
            event.accept(MOBILE_PADDLEWHEEL_SMALL_ITEM);
            event.accept(MOBILE_PADDLEWHEEL_LARGE_ITEM);
            event.accept(MOBILE_MARINE_PROPELLER_ITEM);
            event.accept(MOBILE_MARINE_PROPELLER_LARGE_ITEM);
            event.accept(MOBILE_MARINE_PROPELLER_DUCTED_ITEM);
            event.accept(MOBILE_AZIMUTH_POD_ITEM);
            event.accept(MOBILE_LIFT_ROTOR_ITEM);
            event.accept(MOBILE_LIFT_ROTOR_COAXIAL_ITEM);
            event.accept(MOBILE_DUCTED_FAN_ITEM);
            GYRO_ITEMS.forEach(g -> event.accept(g.get()));
            event.accept(MOBILE_BUILT_JET_ITEM);
            event.accept(MOBILE_BUILT_JET_T4_ITEM);
            event.accept(MOBILE_COMBUSTION_CHAMBER);
            event.accept(MOBILE_VECTORING_NOZZLE_ITEM);
            event.accept(MOBILE_VECTORING_NOZZLE_T4_ITEM);
            event.accept(MOBILE_LIFT_FAN_ITEM);
            event.accept(MOBILE_LIFT_FAN_T4_ITEM);
            event.accept(MOBILE_DAMAGE_CONTROL_ITEM);
            event.accept(MOBILE_WHEEL_ITEM);
            event.accept(MOBILE_TRACK_ITEM);
            event.accept(MOBILE_CORE_PROCESSOR);
            event.accept(MOBILE_CORE_GPS);
            event.accept(MOBILE_CORE_GYROSCOPE);
            event.accept(MOBILE_CORE_LOCK);
        }
    }
}
