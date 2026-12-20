package com.mrgregles.bsp_mobile;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** The server config: the tier ladder's allowances and prices, extra blocks a core never takes, when a construct counts as moving, the lock's steal, the totem's caps, driving, damage, where constructs may go, the parts, and the caps. */
public final class MobileConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Integer>> TIER_ALLOWANCE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> TIER_PRICES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> NEVER_MOBILE;
    public static final ForgeConfigSpec.DoubleValue MOVING_SPEED;
    public static final ForgeConfigSpec.IntValue LOCK_STEAL_SECONDS, LOCK_GRACE_SECONDS;
    public static final ForgeConfigSpec.DoubleValue LOCK_STEAL_RADIUS;
    public static final ForgeConfigSpec.DoubleValue TOTEM_MAX_SPEED;
    public static final ForgeConfigSpec.IntValue TOTEM_MAX_HEIGHT;
    public static final ForgeConfigSpec.DoubleValue DRIVE_TURN_RATE, DRIVE_HULL_DRAG, DRIVE_AIR_DRAG, DRIVE_FALL_DRAG, DRIVE_SPEED_CAP, DRIVE_CLIMB_SPEED, DRIVE_CRUISE,
            DRIVE_BUOYANCY, DRIVE_LEVELLING, DRIVE_SPIN_DAMPING, DRIVE_TURBULENCE_START, DRIVE_TURBULENCE_SPAN, DRIVE_TURBULENCE_SPEED, DRIVE_TURBULENCE_TEST;
    public static final ForgeConfigSpec.IntValue DRIVE_PARK_SECONDS;
    public static final ForgeConfigSpec.DoubleValue DAMAGE_IMPACT_SPEED, DAMAGE_BLOCKS_PER_SPEED;
    public static final ForgeConfigSpec.IntValue DAMAGE_MAX_BLOCKS, DAMAGE_COOLDOWN_TICKS, DAMAGE_SETTLE_PER_TICK;
    public static final ForgeConfigSpec.DoubleValue DAMAGE_DROP_CHANCE, DAMAGE_BLAST_PER_RADIUS, DAMAGE_PROJECTILE, DAMAGE_DENT, DAMAGE_ENGINE_WEAR, DAMAGE_REPAIR_PER_USE;
    public static final ForgeConfigSpec.BooleanValue REGIONS_CLOSED, REGIONS_CLOSED_ON_NO_TOTEM_SERVERS, DRIVE_KEY_READOUT;
    public static final ForgeConfigSpec.IntValue LIMIT_PER_SERVER, LIMIT_PER_PLAYER;
    public static final ForgeConfigSpec.BooleanValue FUEL_REQUIRED;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> FUEL_FLUIDS;
    public static final ForgeConfigSpec.IntValue FUEL_TANK_CAPACITY;
    public static final ForgeConfigSpec.DoubleValue FUEL_ENGINE_RATE, FUEL_JET_RATE, FUEL_JET_MEDIUM_RATE, FUEL_JET_LARGE_RATE, FUEL_BUILT_JET_RATE;
    public static final ForgeConfigSpec.DoubleValue PARTS_ENGINE_THRUST, PARTS_JET_THRUST, PARTS_JET_MEDIUM_THRUST, PARTS_JET_LARGE_THRUST,
            PARTS_FLOATER_LIFT, PARTS_BALLOON_LIFT, PARTS_WING_LIFT, PARTS_WING_DRAG, PARTS_WING_CAMBER,
            PARTS_WHEEL_DRIVE, PARTS_TRACK_DRIVE, PARTS_PROPELLER_LIGHT_THRUST, PARTS_PROPELLER_HEAVY_THRUST,
            PARTS_PADDLEWHEEL_SMALL_THRUST, PARTS_PADDLEWHEEL_LARGE_THRUST,
            PARTS_MARINE_THRUST, PARTS_MARINE_LARGE_THRUST, PARTS_LIFT_ROTOR_THRUST,
            PARTS_GYRO, PARTS_GYRO_MEDIUM, PARTS_GYRO_LARGE, PARTS_GYRO_CMG, PARTS_BUILT_JET_THRUST,
            PARTS_LIFT_FAN_THRUST;
    /** The control surfaces (MB-40a, D240 to D246). */
    public static final ForgeConfigSpec.DoubleValue PARTS_RUDDER_FORCE, SURFACE_DEFLECTION, SURFACE_SWING_SECONDS;
    /** The elevator (MB-40b, D254) and the aileron (MB-40c, D261). */
    public static final ForgeConfigSpec.DoubleValue PARTS_ELEVATOR_FORCE, PARTS_AILERON_FORCE, AILERON_BANK;
    /** The flap (MB-40d, D266, D268). */
    public static final ForgeConfigSpec.DoubleValue PARTS_FLAP_LIFT, PARTS_FLAP_DRAG, FLAP_DEFLECTION;
    public static final ForgeConfigSpec.DoubleValue PARTS_RUDDER_T2_FORCE, PARTS_RUDDER_T3_FORCE, PARTS_RUDDER_T4_FORCE, PARTS_ELEVATOR_T2_FORCE,
            PARTS_ELEVATOR_T3_FORCE, PARTS_ELEVATOR_T4_FORCE, PARTS_AILERON_T2_FORCE, PARTS_AILERON_T3_FORCE, PARTS_AILERON_T4_FORCE,
            PARTS_FLAP_T2_LIFT, PARTS_FLAP_T3_LIFT, PARTS_FLAP_T4_LIFT;
    /** The Balloon T2 (MB-40f, D360). */
    public static final ForgeConfigSpec.DoubleValue PARTS_BALLOON_T2_LIFT;
    /** The Rigid Cell T2 and T3 (MB-40g, D365). */
    public static final ForgeConfigSpec.DoubleValue PARTS_RIGID_CELL_T2_LIFT, PARTS_RIGID_CELL_T3_LIFT;
    /** The Pontoon T2 and T3 (MB-40h, D369). */
    public static final ForgeConfigSpec.DoubleValue PARTS_PONTOON_T2_LIFT, PARTS_PONTOON_T3_LIFT;
    /** The Wing T2 to T4 (MB-40i, D373). */
    public static final ForgeConfigSpec.DoubleValue PARTS_WING_T2_LIFT, PARTS_WING_T3_LIFT, PARTS_WING_T4_LIFT, PARTS_WING_T2_DRAG, PARTS_WING_T3_DRAG, PARTS_WING_T4_DRAG;
    /** The Ship's Rudder (MB-40e, D274). */
    public static final ForgeConfigSpec.DoubleValue PARTS_SHIPS_RUDDER_FORCE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("The Mobile Core's tiers: how many blocks a core of each tier may carry (Tier I first).").push("tiers");
        TIER_ALLOWANCE = b.comment("One number per tier, rising. A core's tier never exceeds the number of entries.")
                .defineList("allowance", List.of(200, 500, 1200, 2500, 5000), o -> o instanceof Integer i && i > 0);
        TIER_PRICES = b.comment("What each step up costs, bought at the core by whoever stands there, in BSP-Core's Shatter Coins:",
                        "one entry per step (Tier I to II first) as \"<coin tier>:<count>\", the coin tier being copper, gold, diamond,",
                        "netherite or illyrium. A missing entry makes that step unbuyable.")
                .defineList("prices", List.of("gold:6", "diamond:3", "netherite:2", "illyrium:1"), o -> o instanceof String s && s.matches("[a-z]+:[0-9]+"));
        b.pop();
        b.comment("What a core gathers.").push("gather");
        NEVER_MOBILE = b.comment("Block ids a core never takes, besides bedrock, other cores, the blocks in the tag bsp_mobile:never_mobile",
                        "and the blocks Valkyrien Skies lists as unmovable. Example: \"minecraft:spawner\".")
                .defineList("neverMobile", List.of(), o -> o instanceof String s && s.contains(":"));
        b.pop();
        b.comment("Constructs.").push("constructs");
        MOVING_SPEED = b.comment("A construct faster than this (blocks a second) counts as moving: its core's ring turns and it cannot be released.")
                .defineInRange("movingSpeed", 0.2, 0.0, 100.0);
        b.pop();
        b.comment("The Mobile Core Lock: a locked core admits its owner and their team; anyone else takes it by a timed steal at the core.").push("lock");
        LOCK_STEAL_SECONDS = b.comment("How long a steal takes, in seconds.").defineInRange("stealSeconds", 300, 1, 86400);
        LOCK_STEAL_RADIUS = b.comment("How close to the core (blocks) the thief must stay; the steal pauses while they are farther.")
                .defineInRange("stealRadius", 3.0, 1.0, 64.0);
        LOCK_GRACE_SECONDS = b.comment("How long the thief may stay away before the steal fails, in seconds.").defineInRange("graceSeconds", 30, 0, 3600);
        b.pop();
        b.comment("A construct carrying a placed Shatter Totem (enforced once constructs drive).").push("totem");
        TOTEM_MAX_SPEED = b.comment("Its top speed, blocks a second.").defineInRange("maxSpeed", 5.0, 0.0, 1000.0);
        TOTEM_MAX_HEIGHT = b.comment("How high above the ground beneath it it may go, in blocks.").defineInRange("maxHeight", 64, 0, 4096);
        b.pop();
        b.comment("Driving from a Mobile Helm.").push("drive");
        DRIVE_TURN_RATE = b.comment("Turn rate, degrees a second.").defineInRange("turnRate", 30.0, 0.0, 720.0);
        DRIVE_HULL_DRAG = b.comment("The hull's drag: the fraction of the speed across the ground lost each second, so a coasting construct comes to a halt.")
                .defineInRange("hullDrag", 0.15, 0.0, 10.0);
        DRIVE_AIR_DRAG = b.comment("The air's drag across: newtons per square block of frontal area at one block a second, rising with the square of the speed",
                        "and thinning with height. With the engines' thrust it sets every construct's top speed.").defineInRange("airDrag", 70.0, 0.0, 100000.0);
        DRIVE_FALL_DRAG = b.comment("The air's drag up and down, the same way: it sets the speed a falling construct stops speeding up at.")
                .defineInRange("fallDrag", 12.0, 0.0, 100000.0);
        DRIVE_SPEED_CAP = b.comment("The server's hard cap on any construct's speed, blocks a second.").defineInRange("speedCap", 50.0, 1.0, 1000.0);
        DRIVE_CLIMB_SPEED = b.comment("How fast the helm's lift climbs on space or descends, blocks a second.").defineInRange("climbSpeed", 6.0, 0.0, 100.0);
        DRIVE_TURBULENCE_START = b.comment("Rough air: the server's average tick time, milliseconds, past which the air turns rough for fast constructs.")
                .defineInRange("turbulenceStart", 40.0, 0.0, 1000.0);
        DRIVE_TURBULENCE_SPAN = b.comment("How many milliseconds past the start the air is at its roughest.").defineInRange("turbulenceSpan", 20.0, 0.0, 1000.0);
        DRIVE_TURBULENCE_SPEED = b.comment("Rough air slows and buffets only constructs faster than this, blocks a second.").defineInRange("turbulenceSpeed", 20.0, 0.0, 1000.0);
        DRIVE_TURBULENCE_TEST = b.comment("For trying it out: a fixed roughness from 0 to 1 whatever the tick time; -1 to follow the server.")
                .defineInRange("turbulenceTest", -1.0, -1.0, 1.0);
        DRIVE_CRUISE = b.comment("The engines' throttle on W without sprint (sprint is full throttle).").defineInRange("cruiseThrottle", 0.6, 0.0, 1.0);
        DRIVE_BUOYANCY = b.comment("The engine's own buoyancy factor for a driven construct's hull: 1.0 is Archimedes, so a wooden hull floats",
                        "and a stone one sinks unless Mobile Floaters hold it up.").defineInRange("hullBuoyancy", 1.0, 0.0, 100.0);
        DRIVE_LEVELLING = b.comment("How hard a driven construct rights itself when tilted (the turn toward level, each second squared, times the sine of the tilt); 0 leaves it to tumble.")
                .defineInRange("levelling", 4.0, 0.0, 100.0);
        DRIVE_SPIN_DAMPING = b.comment("How hard a driven construct's pitch and roll are damped (the fraction of the spin lost each second); 0 leaves a spin to go on.")
                .defineInRange("spinDamping", 2.0, 0.0, 100.0);
        DRIVE_KEY_READOUT = b.comment("Diagnostic: show a driver, above the hotbar, the keys the server receives from them (W, S, A, D, space, sprint).")
                .define("keyReadout", false);
        DRIVE_PARK_SECONDS = b.comment("Seconds a construct must stand still with nobody at a helm before it parks itself.")
                .defineInRange("parkSeconds", 3, 0, 3600);
        b.pop();
        b.comment("Damage: an impact knocks blocks off a construct at the point of contact (never the core or a helm).").push("damage");
        DAMAGE_IMPACT_SPEED = b.comment("The relative speed (blocks a second) an impact must reach to knock anything off; 0 disables impact damage when maxBlocksPerImpact is 0.")
                .defineInRange("impactSpeed", 6.0, 0.0, 1000.0);
        DAMAGE_BLOCKS_PER_SPEED = b.comment("One block is knocked off for every this many blocks a second over the threshold.")
                .defineInRange("blocksPerSpeed", 2.0, 0.01, 1000.0);
        DAMAGE_MAX_BLOCKS = b.comment("The most blocks one impact knocks off (0 switches impact damage off).").defineInRange("maxBlocksPerImpact", 8, 0, 4096);
        DAMAGE_DROP_CHANCE = b.comment("The chance a block broken by damage drops as an item (the rest is wreckage).").defineInRange("dropChance", 0.3, 0.0, 1.0);
        DAMAGE_SETTLE_PER_TICK = b.comment("How many blocks a blast's wreckage breaks a tick per blast, under its dust cloud.").defineInRange("settlePerTick", 4, 1, 1000);
        DAMAGE_BLAST_PER_RADIUS = b.comment("A blast's damage at its centre for each block of its radius (a TNT blast of radius 4 deals 48 at its centre).")
                .defineInRange("blastPerRadius", 12.0, 0.0, 10000.0);
        DAMAGE_PROJECTILE = b.comment("The damage an arrow or other projectile deals to the block of a construct it hits.").defineInRange("projectile", 6.0, 0.0, 10000.0);
        DAMAGE_DENT = b.comment("The damage an impact deals, for each block a second over the impact speed, to the blocks around the contact it does not knock off.")
                .defineInRange("dentPerSpeed", 3.0, 0.0, 10000.0);
        DAMAGE_ENGINE_WEAR = b.comment("The health an engine or jet loses each second at full throttle (worn, not broken: it stops at a quarter).")
                .defineInRange("engineWear", 0.02, 0.0, 100.0);
        DAMAGE_REPAIR_PER_USE = b.comment("The health one use of the Mobile Repair Wrench gives back.").defineInRange("repairPerUse", 20.0, 0.0, 10000.0);
        DAMAGE_COOLDOWN_TICKS = b.comment("Ticks after an impact during which the same construct takes no further impact.").defineInRange("cooldownTicks", 20, 0, 12000);
        b.pop();
        b.comment("Where constructs may go. With BSP Region Guard the state flag mobile-constructs decides per region (/rg flag <region> mobile-constructs deny).").push("regions");
        REGIONS_CLOSED = b.comment("true: no construct may be assembled on this server at all.").define("closed", false);
        REGIONS_CLOSED_ON_NO_TOTEM_SERVERS = b.comment("true: a server BSP-Core lists as a no-totem server allows no constructs.").define("closedOnNoTotemServers", true);
        b.pop();
        b.comment("Caps, counted when a construct is assembled.").push("limits");
        LIMIT_PER_SERVER = b.comment("The most constructs this server carries at once (0: no cap).").defineInRange("perServer", 50, 0, 100000);
        LIMIT_PER_PLAYER = b.comment("The most constructs one player owns at once on this server (0: no cap).").defineInRange("perPlayer", 3, 0, 100000);
        b.pop();
        b.comment("Fuel (engines and jets burn it from tanks joined to them by fuel lines).").push("fuel");
        FUEL_REQUIRED = b.comment("true: engines and jets push only while they have fuel; false: they run for nothing.").define("required", true);
        FUEL_FLUIDS = b.comment("The fuels a tank takes, \"modid:fluid=worth\" (the worth of a millibucket); fluids of mods not installed are skipped.")
                .defineList("fluids", List.of("minecraft:lava=1", "createdieselgenerators:diesel=4", "createdieselgenerators:gasoline=4",
                        "immersiveengineering:biodiesel=3", "thermal:refined_fuel=5", "mekanism:ethylene=3"), o -> o instanceof String s && s.contains("="));
        FUEL_TANK_CAPACITY = b.comment("A Mobile Fuel Tank's capacity, millibuckets.").defineInRange("tankCapacity", 8000, 1000, 1000000);
        FUEL_ENGINE_RATE = b.comment("What a Mobile Engine burns a second at full throttle (worth).").defineInRange("engineRate", 10.0, 0.0, 100000.0);
        FUEL_JET_RATE = b.comment("A Mobile Jet Engine's.").defineInRange("jetRate", 20.0, 0.0, 100000.0);
        FUEL_JET_MEDIUM_RATE = b.comment("A Mobile Jet Engine, Medium's.").defineInRange("jetMediumRate", 120.0, 0.0, 100000.0);
        FUEL_JET_LARGE_RATE = b.comment("A Mobile Jet Engine, Large's.").defineInRange("jetLargeRate", 400.0, 0.0, 100000.0);
        FUEL_BUILT_JET_RATE = b.comment("A Built Jet's, for each of its tiles.").defineInRange("builtJetRate", 10.0, 0.0, 100000.0);
        b.pop();
        b.comment("The parts aboard a construct, counted by number anywhere in it.").push("parts");
        PARTS_ENGINE_THRUST = b.comment("One Mobile Engine's full thrust, kilonewtons (a block of oak planks weighs 5).").defineInRange("engineThrust", 40.0, 0.0, 1000000.0);
        PARTS_JET_THRUST = b.comment("One Mobile Jet Engine's full thrust, kilonewtons.").defineInRange("jetThrust", 500.0, 0.0, 1000000.0);
        PARTS_JET_MEDIUM_THRUST = b.comment("One Mobile Jet Engine, Medium (2 x 2 x 3), kilonewtons.").defineInRange("jetMediumThrust", 3000.0, 0.0, 1000000.0);
        PARTS_JET_LARGE_THRUST = b.comment("One Mobile Jet Engine, Large (3 x 3 x 5), kilonewtons.").defineInRange("jetLargeThrust", 10000.0, 0.0, 1000000.0);
        PARTS_PROPELLER_LIGHT_THRUST = b.comment("A Light Air Propeller's full thrust at sea level, kilonewtons, turned by an engine of at least one tile (less in thin air).")
                .defineInRange("propellerLightThrust", 120.0, 0.0, 1000000.0);
        PARTS_PROPELLER_HEAVY_THRUST = b.comment("A Heavy Air Propeller's full thrust at sea level, kilonewtons, turned by an engine of at least two tiles (less in thin air).")
                .defineInRange("propellerHeavyThrust", 400.0, 0.0, 1000000.0);
        PARTS_PADDLEWHEEL_SMALL_THRUST = b.comment("A Small Paddlewheel's full thrust a tile with its paddles under water, kilonewtons, turned by an engine tile a tile.")
                .defineInRange("paddlewheelSmallThrust", 60.0, 0.0, 1000000.0);
        PARTS_PADDLEWHEEL_LARGE_THRUST = b.comment("A Large Paddlewheel's full thrust a tile with its paddles under water, kilonewtons, turned by two engine tiles a tile.")
                .defineInRange("paddlewheelLargeThrust", 150.0, 0.0, 1000000.0);
        PARTS_MARINE_THRUST = b.comment("A Marine Propeller's full thrust with its hub under water, kilonewtons, turned by an engine of at least one tile.")
                .defineInRange("marineThrust", 100.0, 0.0, 1000000.0);
        PARTS_MARINE_LARGE_THRUST = b.comment("A Large Marine Propeller's full thrust with its hub under water, kilonewtons, turned by an engine of at least two tiles.")
                .defineInRange("marineLargeThrust", 350.0, 0.0, 1000000.0);
        PARTS_LIFT_ROTOR_THRUST = b.comment("A Lift Rotor's full thrust at sea level, kilonewtons, turned by an engine of at least four tiles (less in thin air).")
                .defineInRange("liftRotorThrust", 2000.0, 0.0, 1000000.0);
        PARTS_GYRO = b.comment("A Gyro's steadying against pitch and roll, kilonewton-metres a radian of tilt (beyond the core's own gyroscope).")
                .defineInRange("gyro", 500.0, 0.0, 1.0E9);
        PARTS_GYRO_MEDIUM = b.comment("A Gyro 2x2x2's steadying, kilonewton-metres a radian.").defineInRange("gyroMedium", 4000.0, 0.0, 1.0E9);
        PARTS_GYRO_LARGE = b.comment("A Large Gyro's (3x3x3) steadying, kilonewton-metres a radian.").defineInRange("gyroLarge", 15000.0, 0.0, 1.0E9);
        PARTS_GYRO_CMG = b.comment("A Control Moment Gyro's (2x2x2, T4) steadying, kilonewton-metres a radian.").defineInRange("gyroControlMoment", 40000.0, 0.0, 1.0E9);
        PARTS_BUILT_JET_THRUST = b.comment("A Built Jet's thrust for each of its tiles, kilonewtons (a 2x2x3 jet has 12).").defineInRange("builtJetThrust", 250.0, 0.0, 1000000.0);
        PARTS_LIFT_FAN_THRUST = b.comment("A Lift Fan's thrust for each tile inside a fan's circle, kilonewtons (half as much again at 2 thick).").defineInRange("liftFanThrust", 300.0, 0.0, 1000000.0);
        PARTS_FLOATER_LIFT = b.comment("One Mobile Floater's lift when it lies wholly under water, kilonewtons (a stone block weighs 25), less as it rises out.")
                .defineInRange("floaterLift", 60.0, 0.0, 1000000.0);
        PARTS_BALLOON_LIFT = b.comment("One Mobile Balloon's lift at sea level, kilonewtons; it thins with the air higher up.").defineInRange("balloonLift", 200.0, 0.0, 1000000.0);
        PARTS_WING_LIFT = b.comment("A Mobile Wing's lift power (the engine's aerodynamics).").defineInRange("wingLift", 100.0, 0.0, 100000.0);
        PARTS_WING_DRAG = b.comment("A Mobile Wing's drag power.").defineInRange("wingDrag", 20.0, 0.0, 100000.0);
        PARTS_WHEEL_DRIVE = b.comment("A Mobile Wheel's drive at full throttle, kilonewtons (a hub motor: no fuel).").defineInRange("wheelDrive", 20.0, 0.0, 100000.0);
        PARTS_TRACK_DRIVE = b.comment("A Mobile Track's drive at full throttle, kilonewtons.").defineInRange("trackDrive", 30.0, 0.0, 100000.0);
        PARTS_WING_CAMBER = b.comment("A Mobile Wing's camber, degrees: the angle of attack it lifts at when flown level.").defineInRange("wingCamber", 6.0, -45.0, 45.0);
        // the control surfaces (MB-40a, D240 to D246)
        PARTS_RUDDER_FORCE = b.comment("A Rudder T1 tile's side force at full swing, newtons for each (block a second) squared of airspeed at sea level",
                "(40: 16 kN a tile at 20 blocks a second); it thins with the air.").defineInRange("rudderForce", 40.0, 0.0, 1000000.0);
        SURFACE_DEFLECTION = b.comment("How far a control surface swings at full A or D, degrees.").defineInRange("surfaceDeflection", 25.0, 1.0, 60.0);
        PARTS_ELEVATOR_FORCE = b.comment("An Elevator T1 tile's up-and-down force at full swing, newtons for each (block a second) squared of airspeed at",
                "sea level (40: 16 kN a tile at 20 blocks a second); it thins with the air.").defineInRange("elevatorForce", 40.0, 0.0, 1000000.0);
        PARTS_AILERON_FORCE = b.comment("An Aileron T1 tile's up-and-down force at full swing, newtons for each (block a second) squared of airspeed at",
                "sea level (40: 16 kN a tile at 20 blocks a second); it thins with the air.").defineInRange("aileronForce", 40.0, 0.0, 1000000.0);
        AILERON_BANK = b.comment("How far the core's gyroscope lets ailerons bank a construct while A or D is held, degrees; released, it levels it.")
                .defineInRange("aileronBank", 30.0, 0.0, 90.0);
        PARTS_FLAP_LIFT = b.comment("A Flap T1 tile's lift fully lowered, newtons for each (block a second) squared of airspeed at sea level",
                "(40: 16 kN a tile at 20 blocks a second); less as it is raised, and it thins with the air.").defineInRange("flapLift", 40.0, 0.0, 1000000.0);
        PARTS_FLAP_DRAG = b.comment("A Flap T1 tile's drag fully lowered, newtons for each (block a second) squared of airspeed at sea level (20: 8 kN a tile",
                "at 20 blocks a second).").defineInRange("flapDrag", 20.0, 0.0, 1000000.0);
        FLAP_DEFLECTION = b.comment("How far a flap lowers at its channel's full value, degrees (its look).").defineInRange("flapDeflection", 40.0, 1.0, 90.0);
        PARTS_SHIPS_RUDDER_FORCE = b.comment("A Ship's Rudder tile's side force at full swing wholly under water, newtons for each (block a second) squared",
                "of speed through the water (1000: 25 kN a tile at 5 blocks a second); less as it rises out.").defineInRange("shipsRudderForce", 1000.0, 0.0, 1.0E7);
        PARTS_BALLOON_T2_LIFT = b.comment("One Mobile Balloon T2 tile's lift at sea level, kilonewtons; it thins with the air higher up.")
                .defineInRange("balloonT2Lift", 300.0, 0.0, 1000000.0);
        PARTS_RIGID_CELL_T2_LIFT = b.comment("One Mobile Rigid Cell (T2) tile's lift at sea level while whole, kilonewtons; nothing once holed (below half its health).")
                .defineInRange("rigidCellT2Lift", 300.0, 0.0, 1000000.0);
        PARTS_RIGID_CELL_T3_LIFT = b.comment("One Mobile Rigid Cell T3 tile's lift at sea level while whole, kilonewtons; nothing once holed.")
                .defineInRange("rigidCellT3Lift", 450.0, 0.0, 1000000.0);
        PARTS_PONTOON_T2_LIFT = b.comment("One Mobile Pontoon T2 tile's lift when it lies wholly under water, kilonewtons, less as it rises out.")
                .defineInRange("pontoonT2Lift", 90.0, 0.0, 1000000.0);
        PARTS_PONTOON_T3_LIFT = b.comment("One Mobile Pontoon T3 tile's lift when it lies wholly under water, kilonewtons, less as it rises out.")
                .defineInRange("pontoonT3Lift", 120.0, 0.0, 1000000.0);
        PARTS_WING_T2_LIFT = b.comment("A Mobile Wing T2 tile's lift power (the engine's aerodynamics).").defineInRange("wingT2Lift", 150.0, 0.0, 100000.0);
        PARTS_WING_T3_LIFT = b.comment("A Mobile Wing T3 tile's lift power.").defineInRange("wingT3Lift", 200.0, 0.0, 100000.0);
        PARTS_WING_T4_LIFT = b.comment("A Mobile Wing T4 tile's lift power.").defineInRange("wingT4Lift", 250.0, 0.0, 100000.0);
        PARTS_WING_T2_DRAG = b.comment("A Mobile Wing T2 tile's drag power.").defineInRange("wingT2Drag", 30.0, 0.0, 100000.0);
        PARTS_WING_T3_DRAG = b.comment("A Mobile Wing T3 tile's drag power.").defineInRange("wingT3Drag", 40.0, 0.0, 100000.0);
        PARTS_WING_T4_DRAG = b.comment("A Mobile Wing T4 tile's drag power.").defineInRange("wingT4Drag", 50.0, 0.0, 100000.0);
        // the control surfaces T2 to T4 (MB-40j, D379): half the T1's force again a tier
        PARTS_RUDDER_T2_FORCE = b.comment("A Rudder T2 tile's side force at full swing, newtons for each (block a second) squared of airspeed at sea level (60: 24 kN",
                "a tile at 20 blocks a second).").defineInRange("rudderT2Force", 60.0, 0.0, 1000000.0);
        PARTS_RUDDER_T3_FORCE = b.comment("A Rudder T3 tile's side force at full swing (80: 32 kN a tile at 20 blocks a second).").defineInRange("rudderT3Force", 80.0, 0.0, 1000000.0);
        PARTS_RUDDER_T4_FORCE = b.comment("A Rudder T4 tile's side force at full swing (100: 40 kN a tile at 20 blocks a second).").defineInRange("rudderT4Force", 100.0, 0.0, 1000000.0);
        PARTS_ELEVATOR_T2_FORCE = b.comment("An Elevator T2 tile's up-and-down force at full swing, as the T1's (60: 24 kN a tile at 20 blocks a second).")
                .defineInRange("elevatorT2Force", 60.0, 0.0, 1000000.0);
        PARTS_ELEVATOR_T3_FORCE = b.comment("An Elevator T3 tile's up-and-down force at full swing (80).").defineInRange("elevatorT3Force", 80.0, 0.0, 1000000.0);
        PARTS_ELEVATOR_T4_FORCE = b.comment("An Elevator T4 tile's up-and-down force at full swing (100).").defineInRange("elevatorT4Force", 100.0, 0.0, 1000000.0);
        PARTS_AILERON_T2_FORCE = b.comment("An Aileron T2 tile's up-and-down force at full swing, as the T1's (60: 24 kN a tile at 20 blocks a second).")
                .defineInRange("aileronT2Force", 60.0, 0.0, 1000000.0);
        PARTS_AILERON_T3_FORCE = b.comment("An Aileron T3 tile's up-and-down force at full swing (80).").defineInRange("aileronT3Force", 80.0, 0.0, 1000000.0);
        PARTS_AILERON_T4_FORCE = b.comment("An Aileron T4 tile's up-and-down force at full swing (100).").defineInRange("aileronT4Force", 100.0, 0.0, 1000000.0);
        PARTS_FLAP_T2_LIFT = b.comment("A Flap T2 tile's lift fully lowered, as the T1's (60: 24 kN a tile at 20 blocks a second); its drag keeps the T1's share",
                "of its lift (flapDrag over flapLift).").defineInRange("flapT2Lift", 60.0, 0.0, 1000000.0);
        PARTS_FLAP_T3_LIFT = b.comment("A Flap T3 tile's lift fully lowered (80).").defineInRange("flapT3Lift", 80.0, 0.0, 1000000.0);
        PARTS_FLAP_T4_LIFT = b.comment("A Flap T4 tile's lift fully lowered (100).").defineInRange("flapT4Lift", 100.0, 0.0, 1000000.0);
        SURFACE_SWING_SECONDS = b.comment("How long a control surface takes to swing from one side to the other, seconds.").defineInRange("surfaceSwingSeconds", 0.25, 0.0, 10.0);
        b.pop();
        SPEC = b.build();
    }

    private MobileConfig() {}

    /** The moving threshold, or its default before the config is loaded. */
    public static double movingSpeed() {
        return doubleOr(MOVING_SPEED, 0.2);
    }

    public static int lockStealTicks() {
        return intOr(LOCK_STEAL_SECONDS, 300) * 20;
    }

    public static double lockStealRadius() {
        return doubleOr(LOCK_STEAL_RADIUS, 3.0);
    }

    public static int lockGraceTicks() {
        return intOr(LOCK_GRACE_SECONDS, 30) * 20;
    }

    public static double totemMaxSpeed() {
        return doubleOr(TOTEM_MAX_SPEED, 5.0);
    }

    public static int totemMaxHeight() {
        return intOr(TOTEM_MAX_HEIGHT, 64);
    }

    public static double driveTurnRate() {
        return doubleOr(DRIVE_TURN_RATE, 30.0);
    }

    public static double driveLevelling() {
        return doubleOr(DRIVE_LEVELLING, 4.0);
    }

    public static double driveSpinDamping() {
        return doubleOr(DRIVE_SPIN_DAMPING, 2.0);
    }

    public static double driveTurbulenceStart() { return doubleOr(DRIVE_TURBULENCE_START, 40.0); }
    public static double driveTurbulenceSpan() { return doubleOr(DRIVE_TURBULENCE_SPAN, 20.0); }
    public static double driveTurbulenceSpeed() { return doubleOr(DRIVE_TURBULENCE_SPEED, 20.0); }
    public static double driveTurbulenceTest() { return doubleOr(DRIVE_TURBULENCE_TEST, -1.0); }

    /** The drive's figures as the maths takes them. */
    public static com.mrgregles.bsp_mobile.construct.Drive.Tuning driveTuning() {
        return new com.mrgregles.bsp_mobile.construct.Drive.Tuning(driveTurnRate(), doubleOr(DRIVE_HULL_DRAG, 0.15), doubleOr(DRIVE_AIR_DRAG, 70.0),
                doubleOr(DRIVE_FALL_DRAG, 12.0), doubleOr(DRIVE_SPEED_CAP, 50.0), doubleOr(DRIVE_CLIMB_SPEED, 6.0), doubleOr(DRIVE_CRUISE, 0.6),
                driveLevelling(), driveSpinDamping());
    }

    public static double driveBuoyancy() {
        return doubleOr(DRIVE_BUOYANCY, 1.0);
    }

    public static boolean driveKeyReadout() {
        return boolOr(DRIVE_KEY_READOUT, false);
    }

    public static int driveParkTicks() {
        return intOr(DRIVE_PARK_SECONDS, 3) * 20;
    }

    public static double damageImpactSpeed() {
        return doubleOr(DAMAGE_IMPACT_SPEED, 6.0);
    }

    public static double damageBlocksPerSpeed() {
        return doubleOr(DAMAGE_BLOCKS_PER_SPEED, 2.0);
    }

    public static int damageMaxBlocks() {
        return intOr(DAMAGE_MAX_BLOCKS, 8);
    }

    public static double damageDropChance() { return doubleOr(DAMAGE_DROP_CHANCE, 0.3); }
    public static int damageSettlePerTick() { return intOr(DAMAGE_SETTLE_PER_TICK, 4); }
    public static double damageBlastPerRadius() { return doubleOr(DAMAGE_BLAST_PER_RADIUS, 12.0); }
    public static double damageProjectile() { return doubleOr(DAMAGE_PROJECTILE, 6.0); }
    public static double damageDent() { return doubleOr(DAMAGE_DENT, 3.0); }
    public static double damageEngineWear() { return doubleOr(DAMAGE_ENGINE_WEAR, 0.02); }
    public static double damageRepairPerUse() { return doubleOr(DAMAGE_REPAIR_PER_USE, 20.0); }

    public static int damageCooldownTicks() {
        return intOr(DAMAGE_COOLDOWN_TICKS, 20);
    }

    public static boolean regionsClosed() {
        return boolOr(REGIONS_CLOSED, false);
    }

    public static boolean regionsClosedOnNoTotemServers() {
        return boolOr(REGIONS_CLOSED_ON_NO_TOTEM_SERVERS, true);
    }

    public static boolean fuelRequired() { return boolOr(FUEL_REQUIRED, true); }
    public static List<? extends String> fuelFluids() {
        try {
            return SPEC.isLoaded() ? FUEL_FLUIDS.get() : List.of("minecraft:lava=1");
        } catch (IllegalStateException e) {
            return List.of("minecraft:lava=1");
        }
    }
    public static int fuelTankCapacity() { return intOr(FUEL_TANK_CAPACITY, 8000); }
    public static double fuelEngineRate() { return doubleOr(FUEL_ENGINE_RATE, 10.0); }
    public static double fuelJetRate() { return doubleOr(FUEL_JET_RATE, 20.0); }
    public static double fuelJetMediumRate() { return doubleOr(FUEL_JET_MEDIUM_RATE, 120.0); }
    public static double fuelJetLargeRate() { return doubleOr(FUEL_JET_LARGE_RATE, 400.0); }
    public static double fuelBuiltJetRate() { return doubleOr(FUEL_BUILT_JET_RATE, 10.0); }

    public static int limitPerServer() { return intOr(LIMIT_PER_SERVER, 50); }
    public static int limitPerPlayer() { return intOr(LIMIT_PER_PLAYER, 3); }

    public static double partsEngineThrust() { return doubleOr(PARTS_ENGINE_THRUST, 40.0); }
    public static double partsJetThrust() { return doubleOr(PARTS_JET_THRUST, 500.0); }
    public static double partsJetMediumThrust() { return doubleOr(PARTS_JET_MEDIUM_THRUST, 3000.0); }
    public static double partsJetLargeThrust() { return doubleOr(PARTS_JET_LARGE_THRUST, 10000.0); }
    public static double partsPropellerLightThrust() { return doubleOr(PARTS_PROPELLER_LIGHT_THRUST, 120.0); }
    public static double partsPropellerHeavyThrust() { return doubleOr(PARTS_PROPELLER_HEAVY_THRUST, 400.0); }
    public static double partsPaddlewheelSmallThrust() { return doubleOr(PARTS_PADDLEWHEEL_SMALL_THRUST, 60.0); }
    public static double partsPaddlewheelLargeThrust() { return doubleOr(PARTS_PADDLEWHEEL_LARGE_THRUST, 150.0); }
    public static double partsMarineThrust() { return doubleOr(PARTS_MARINE_THRUST, 100.0); }
    public static double partsMarineLargeThrust() { return doubleOr(PARTS_MARINE_LARGE_THRUST, 350.0); }
    public static double partsLiftRotorThrust() { return doubleOr(PARTS_LIFT_ROTOR_THRUST, 2000.0); }
    public static double partsGyro() { return doubleOr(PARTS_GYRO, 500.0); }
    public static double partsGyroMedium() { return doubleOr(PARTS_GYRO_MEDIUM, 4000.0); }
    public static double partsGyroLarge() { return doubleOr(PARTS_GYRO_LARGE, 15000.0); }
    public static double partsGyroCmg() { return doubleOr(PARTS_GYRO_CMG, 40000.0); }
    public static double partsBuiltJetThrust() { return doubleOr(PARTS_BUILT_JET_THRUST, 250.0); }
    public static double partsLiftFanThrust() { return doubleOr(PARTS_LIFT_FAN_THRUST, 300.0); }
    public static double partsFloaterLift() { return doubleOr(PARTS_FLOATER_LIFT, 60.0); }
    public static double partsWingCamber() { return doubleOr(PARTS_WING_CAMBER, 6.0); }
    public static double partsWheelDrive() { return doubleOr(PARTS_WHEEL_DRIVE, 20.0); }
    public static double partsTrackDrive() { return doubleOr(PARTS_TRACK_DRIVE, 30.0); }
    public static double partsBalloonLift() { return doubleOr(PARTS_BALLOON_LIFT, 200.0); }
    public static double partsWingLift() { return doubleOr(PARTS_WING_LIFT, 100.0); }
    public static double partsWingDrag() { return doubleOr(PARTS_WING_DRAG, 20.0); }
    public static double partsRudderForce() { return doubleOr(PARTS_RUDDER_FORCE, 40.0); }
    public static double partsAileronForce() { return doubleOr(PARTS_AILERON_FORCE, 40.0); }
    public static double aileronBank() { return doubleOr(AILERON_BANK, 30.0); }
    public static double partsFlapLift() { return doubleOr(PARTS_FLAP_LIFT, 40.0); }
    public static double partsFlapDrag() { return doubleOr(PARTS_FLAP_DRAG, 20.0); }
    public static double flapDeflection() { return doubleOr(FLAP_DEFLECTION, 40.0); }
    public static double partsShipsRudderForce() { return doubleOr(PARTS_SHIPS_RUDDER_FORCE, 1000.0); }
    public static double partsElevatorForce() { return doubleOr(PARTS_ELEVATOR_FORCE, 40.0); }
    public static double surfaceDeflection() { return doubleOr(SURFACE_DEFLECTION, 25.0); }
    public static double surfaceSwingSeconds() { return doubleOr(SURFACE_SWING_SECONDS, 0.25); }
    public static double partsBalloonT2Lift() { return doubleOr(PARTS_BALLOON_T2_LIFT, 300.0); }
    public static double partsRigidCellT2Lift() { return doubleOr(PARTS_RIGID_CELL_T2_LIFT, 300.0); }
    public static double partsRigidCellT3Lift() { return doubleOr(PARTS_RIGID_CELL_T3_LIFT, 450.0); }
    public static double partsPontoonT2Lift() { return doubleOr(PARTS_PONTOON_T2_LIFT, 90.0); }
    public static double partsPontoonT3Lift() { return doubleOr(PARTS_PONTOON_T3_LIFT, 120.0); }
    public static double partsWingT2Lift() { return doubleOr(PARTS_WING_T2_LIFT, 150.0); }
    public static double partsWingT3Lift() { return doubleOr(PARTS_WING_T3_LIFT, 200.0); }
    public static double partsWingT4Lift() { return doubleOr(PARTS_WING_T4_LIFT, 250.0); }
    public static double partsWingT2Drag() { return doubleOr(PARTS_WING_T2_DRAG, 30.0); }
    public static double partsWingT3Drag() { return doubleOr(PARTS_WING_T3_DRAG, 40.0); }
    public static double partsWingT4Drag() { return doubleOr(PARTS_WING_T4_DRAG, 50.0); }
    public static double partsRudderT2Force() { return doubleOr(PARTS_RUDDER_T2_FORCE, 60.0); }
    public static double partsRudderT3Force() { return doubleOr(PARTS_RUDDER_T3_FORCE, 80.0); }
    public static double partsRudderT4Force() { return doubleOr(PARTS_RUDDER_T4_FORCE, 100.0); }
    public static double partsElevatorT2Force() { return doubleOr(PARTS_ELEVATOR_T2_FORCE, 60.0); }
    public static double partsElevatorT3Force() { return doubleOr(PARTS_ELEVATOR_T3_FORCE, 80.0); }
    public static double partsElevatorT4Force() { return doubleOr(PARTS_ELEVATOR_T4_FORCE, 100.0); }
    public static double partsAileronT2Force() { return doubleOr(PARTS_AILERON_T2_FORCE, 60.0); }
    public static double partsAileronT3Force() { return doubleOr(PARTS_AILERON_T3_FORCE, 80.0); }
    public static double partsAileronT4Force() { return doubleOr(PARTS_AILERON_T4_FORCE, 100.0); }
    public static double partsFlapT2Lift() { return doubleOr(PARTS_FLAP_T2_LIFT, 60.0); }
    public static double partsFlapT3Lift() { return doubleOr(PARTS_FLAP_T3_LIFT, 80.0); }
    public static double partsFlapT4Lift() { return doubleOr(PARTS_FLAP_T4_LIFT, 100.0); }

    private static boolean boolOr(ForgeConfigSpec.BooleanValue v, boolean dflt) {
        try {
            return SPEC.isLoaded() ? v.get() : dflt;
        } catch (IllegalStateException e) {
            return dflt;
        }
    }

    private static double doubleOr(ForgeConfigSpec.DoubleValue v, double dflt) {
        try {
            return SPEC.isLoaded() ? v.get() : dflt;
        } catch (IllegalStateException e) {
            return dflt;
        }
    }

    private static int intOr(ForgeConfigSpec.IntValue v, int dflt) {
        try {
            return SPEC.isLoaded() ? v.get() : dflt;
        } catch (IllegalStateException e) {
            return dflt;
        }
    }
}
