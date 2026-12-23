package com.mrgregles.bsp_mobile.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.Blueprints;
import com.mrgregles.bsp_mobile.construct.ConstructCache;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.construct.Drive;
import com.mrgregles.bsp_mobile.construct.EnergyBus;
import com.mrgregles.bsp_mobile.construct.FireboxBlockEntity;
import com.mrgregles.bsp_mobile.construct.Fuel;
import com.mrgregles.bsp_mobile.construct.FuelTankBlockEntity;
import com.mrgregles.bsp_mobile.construct.Gather;
import com.mrgregles.bsp_mobile.construct.MobileCoreBlockEntity;
import com.mrgregles.bsp_mobile.construct.Parts;
import com.mrgregles.bsp_mobile.construct.Preflight;
import com.mrgregles.bsp_mobile.construct.Tiers;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * MB-25e (D185): every test vehicle of {@code tools/gen_test_vehicles.py} pastes and assembles whole with nothing
 * refused, each block in the state the generator wrote (so the WorldEdit form, which is pasted as written, is right
 * too), every propulsor able to push, and the pre-flight check passed. Whether they fly well only the game can tell.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class VehicleGameTests {
    private static final int TIMEOUT = 600;
    /** What the machines change as they run; everything else must stay as generated. */
    private static final Set<String> RUNNING = Set.of("heat", "burn", "state", "live", "power", "powered", "lit", "enabled", "waterlogged");

    /** Both forms read from the repository: the dev server runs in a folder inside it. */
    private static CompoundTag read(String file) throws IOException {
        return NbtIo.readCompressed(FMLPaths.GAMEDIR.get().toAbsolutePath().normalize().getParent().resolve("docs/vehicles").resolve(file).toFile());
    }

    private static Map<BlockPos, BlockState> states(ServerLevel level, CompoundTag nbt, Map<BlockPos, CompoundTag> data) {
        ListTag palette = nbt.getList("palette", Tag.TAG_COMPOUND), blocks = nbt.getList("blocks", Tag.TAG_COMPOUND);
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag b = blocks.getCompound(i);
            ListTag p = b.getList("pos", Tag.TAG_INT);
            BlockPos at = new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2));
            out.put(at, NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(b.getInt("state"))));
            if (b.contains("nbt")) {
                data.put(at, b.getCompound("nbt"));
            }
        }
        return out;
    }

    /** The WorldEdit form must hold the same blocks and the same block entities; empty when it does. */
    private static String schematic(ServerLevel level, CompoundTag schem, Map<BlockPos, BlockState> states, Map<BlockPos, CompoundTag> data) {
        Map<Integer, BlockState> palette = new HashMap<>();
        CompoundTag names = schem.getCompound("Palette");
        for (String key : names.getAllKeys()) {
            try {
                palette.put(names.getInt(key), BlockStateParser.parseForBlock(level.holderLookup(Registries.BLOCK), key, false).blockState());
            } catch (CommandSyntaxException e) {
                return "the schematic's " + key + " is no block state: " + e.getMessage();
            }
        }
        byte[] bytes = schem.getByteArray("BlockData");
        int w = schem.getShort("Width"), d = schem.getShort("Length"), i = 0, n = 0;
        for (int at = 0; at < bytes.length; n++) {
            int v = 0, shift = 0;
            do {
                v |= (bytes[at] & 0x7F) << shift;
                shift += 7;
            } while ((bytes[at++] & 0x80) != 0);
            BlockPos p = new BlockPos(n % w, n / (w * d), n / w % d);
            BlockState s = palette.get(v);
            if (s.isAir() ? states.containsKey(p) : !s.equals(states.get(p))) {
                return "the schematic has " + s + " at " + p.toShortString() + ", the saved construct " + states.get(p);
            }
            i += s.isAir() ? 0 : 1;
        }
        ListTag entities = schem.getList("BlockEntities", Tag.TAG_COMPOUND);
        for (int k = 0; k < entities.size(); k++) {
            CompoundTag e = entities.getCompound(k).copy();
            int[] p = e.getIntArray("Pos");
            CompoundTag same = data.getOrDefault(new BlockPos(p[0], p[1], p[2]), new CompoundTag()).copy();
            if (!e.getString("Id").equals(same.getString("id")) || !ForgeRegistries.BLOCK_ENTITY_TYPES.containsKey(new net.minecraft.resources.ResourceLocation(e.getString("Id")))) {
                return "the schematic's block entity " + e + " must be the saved construct's " + same;
            }
            e.remove("Pos");
            e.remove("Id");
            same.remove("id");
            if (!e.equals(same)) {
                return "the schematic's block entity holds " + e + ", the saved construct's " + same;
            }
        }
        return i == states.size() && entities.size() == data.size() ? "" : "the schematic holds " + i + " blocks and " + entities.size() + " block entities, not " + states.size() + " and " + data.size();
    }

    private static void vehicle(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        String file = "gametest_" + name;
        BlockPos at = h.absolutePos(new BlockPos(1, 3, 4));
        var admin = MockPlayers.serverPlayer(h, GameType.CREATIVE);
        Waits.afterTicking(h, 1, () -> {
            Map<BlockPos, CompoundTag> data = new HashMap<>();
            Map<BlockPos, BlockState> states;
            Blueprints.Pasted pasted;
            try {
                CompoundTag nbt = read(name + ".nbt");
                states = states(level, nbt, data);
                String wrong = schematic(level, read(name + ".schem"), states, data);
                if (!wrong.isEmpty()) {
                    h.fail(name + ": " + wrong);
                    return;
                }
                Path to = Blueprints.file(file);
                Files.createDirectories(to.getParent());
                NbtIo.writeCompressed(nbt, to.toFile());
                pasted = Blueprints.paste(level, file, at, admin);
            } catch (IOException e) {
                h.fail(name + " could not be read or written: " + e);
                return;
            } finally {
                try {
                    Files.deleteIfExists(Blueprints.file(file)); // no file left behind (MB-22g)
                } catch (IOException ignored) {
                    // the file is gone or never was
                }
            }
            if (!pasted.ok() || pasted.blocks() != states.size()) {
                h.fail(name + " must paste and assemble whole, " + states.size() + " blocks: " + pasted);
                return;
            }
            long id = pasted.shipId();
            Waits.pollThen(h, TIMEOUT, () -> CoreService.coreOf(level, id).map(be -> be.shipId() == id).orElse(false) && ValkyrienSkiesBridge.isLoaded(level.getServer(), id), () -> {
                BlockPos core = CoreService.coreOf(level, id).orElseThrow().getBlockPos();
                BlockPos origin = core.subtract(pasted.corePos().subtract(at));
                String wrong = aboard(level, core, origin, states, data);
                if (!wrong.isEmpty()) {
                    ValkyrienSkiesBridge.remove(level, id, true);
                    h.fail(name + ": " + wrong);
                    return;
                }
                // with nobody near, nothing aboard ticks here: run its machines a second, so the bus has its charge
                run(level, origin, states, 20);
                Waits.pollThen(h, 200, () -> failed(level, id).isEmpty(), () -> {
                    String still = turning(level, id, origin, states);
                    ValkyrienSkiesBridge.remove(level, id, true);
                    if (still.isEmpty()) {
                        h.succeed();
                    } else {
                        h.fail(name + ": " + still);
                    }
                }, () -> {
                    String failed = failed(level, id);
                    ValkyrienSkiesBridge.remove(level, id, true);
                    h.fail(name + ": the pre-flight check must pass: " + failed);
                });
            }, () -> {
                ValkyrienSkiesBridge.remove(level, id, true);
                h.fail(name + " never formed");
            });
        });
    }

    /** With the bus past the couplings' reserve, every Create block aboard must turn; what stands still, or empty. */
    private static String turning(ServerLevel level, long id, BlockPos origin, Map<BlockPos, BlockState> states) {
        if (states.values().stream().noneMatch(VehicleGameTests::creates)) {
            return "";
        }
        EnergyBus.offer(CoreService.coreOf(level, id).orElseThrow(), 100000, false);
        run(level, origin, states, 20);
        for (var e : states.entrySet()) {
            BlockEntity be = creates(e.getValue()) ? level.getBlockEntity(origin.offset(e.getKey())) : null;
            if (creates(e.getValue()) && (be == null || be.saveWithoutMetadata().getFloat("Speed") == 0)) {
                return "not turning: " + e.getValue() + " at " + e.getKey().toShortString();
            }
        }
        return "";
    }

    private static boolean creates(BlockState s) {
        return ForgeRegistries.BLOCKS.getKey(s.getBlock()).getNamespace().equals("create");
    }

    private static void run(ServerLevel level, BlockPos origin, Map<BlockPos, BlockState> states, int ticks) {
        for (int i = 0; i < ticks; i++) {
            for (BlockPos p : states.keySet()) {
                tick(level, level.getBlockEntity(origin.offset(p)));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> void tick(ServerLevel level, T be) {
        if (be != null && be.getBlockState().getBlock() instanceof EntityBlock block) {
            BlockEntityTicker<T> ticker = block.getTicker(level, be.getBlockState(), (BlockEntityType<T>) be.getType());
            if (ticker != null) {
                ticker.tick(level, be.getBlockPos(), be.getBlockState(), be);
            }
        }
    }

    /** What is wrong with the vehicle's blocks aboard, or empty. */
    private static String aboard(ServerLevel level, BlockPos core, BlockPos origin, Map<BlockPos, BlockState> states, Map<BlockPos, CompoundTag> data) {
        Gather.Result g = Gather.gather(level, core, Tiers.allowance(1));
        if (!g.ok() || g.count() != states.size() || !g.refused().isEmpty()) {
            return "a T1 core must take all " + states.size() + " blocks and refuse none: " + g.count() + ", " + g.refused();
        }
        for (var e : states.entrySet()) {
            BlockState is = level.getBlockState(origin.offset(e.getKey())), want = e.getValue();
            if (!is.is(want.getBlock())) {
                return "at " + e.getKey().toShortString() + " stands " + is + ", not " + want;
            }
            for (Property<?> p : want.getProperties()) {
                if (!RUNNING.contains(p.getName()) && !is.getValue(p).equals(want.getValue(p))) {
                    return "at " + e.getKey().toShortString() + " the game makes " + is + " of the generator's " + want;
                }
            }
        }
        for (var e : data.entrySet()) {
            var be = level.getBlockEntity(origin.offset(e.getKey()));
            if (be == null || !e.getValue().getString("id").equals(String.valueOf(ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(be.getType())))) {
                return "at " + e.getKey().toShortString() + " the block entity is " + be + ", not " + e.getValue();
            }
            if (e.getValue().contains("Tank") && (!(be instanceof FuelTankBlockEntity tank) || tank.energy() != e.getValue().getCompound("Tank").getInt("Amount"))) {
                return "the tank at " + e.getKey().toShortString() + " must hold its lava";
            }
            if (e.getValue().contains("Slot") && !(be instanceof FireboxBlockEntity)) {
                return "the Firebox at " + e.getKey().toShortString() + " must hold its coal";
            }
        }
        for (Drive.Part p : CoreService.aboard(level, g).parts().thrusters()) {
            boolean pushes = switch (p.kind()) {
                case JET, PROPELLER, MARINE, PADDLEWHEEL, ROTOR -> true;
                default -> false;
            };
            if (pushes && p.force() <= 0) {
                return "a part that cannot push: " + level.getBlockState(BlockPos.of(p.block())) + " at " + BlockPos.of(p.block()).subtract(origin).toShortString();
            }
        }
        return "";
    }

    /** The pre-flight checks that fail, as the core's screen would list them now, with the figures behind them; empty when all pass. */
    private static String failed(ServerLevel level, long id) {
        MobileCoreBlockEntity be = CoreService.coreOf(level, id).orElse(null);
        var c = ValkyrienSkiesBridge.construct(level.getServer(), id).orElse(null);
        ConstructCache.Entry entry = ConstructCache.forShip(level, id).orElse(null);
        if (be == null || c == null || entry == null) {
            return "not loaded";
        }
        Parts parts = entry.parts();
        ValkyrienSkiesBridge.Air air = ValkyrienSkiesBridge.air(level);
        double lift = parts.lift(Drive.airDensity(c.positionInWorld().y, air.seaLevel(), air.maxY())) / air.gravity() / 1000, mass = c.mass() / 1000;
        Fuel.Networks nets = entry.fuel();
        List<Preflight.Result> bad = Preflight.run(level, parts, nets, lift, mass, EnergyBus.charge(be), EnergyBus.shown(level, entry, be)).stream().filter(r -> !r.ok()).toList();
        if (bad.isEmpty()) {
            BSPMobile.LOGGER.info("BSP-Mobile test vehicle {}: {} blocks, {} t, lift {} t, thrust {} kN, centre of mass {} {}, of lift {}", id, parts.blocks(), Math.round(mass), Math.round(lift),
                    Math.round(parts.thrust(net.minecraft.core.Direction.NORTH) / 1000), c.massCentre() == null ? 0 : c.massCentre().x - be.getBlockPos().getX(),
                    c.massCentre() == null ? 0 : c.massCentre().z - be.getBlockPos().getZ(), java.util.Arrays.toString(relative(parts.liftCentre(1), be.getBlockPos())));
        }
        return bad.isEmpty() ? "" : bad + ", " + Math.round(mass) + " t, lift " + Math.round(lift) + " t, bus " + EnergyBus.charge(be);
    }

    private static double[] relative(double[] at, BlockPos core) {
        return new double[]{at[0] - core.getX(), at[1] - core.getZ()};
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_raft_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_raft");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_airship_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_airship");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_jet_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_jet");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_car_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_car");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_winged_jet_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_winged_jet");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_propellers_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_propellers");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_jet_rig_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_jet_rig");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_lifters_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_lifters");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_boat_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_boat");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_lopsided_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_lopsided");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_fuel_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_fuel");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_firebox_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_firebox");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_boiler_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_boiler");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_combustor_vehicle_assembles_ready_to_go(GameTestHelper h) {
        vehicle(h, "test_combustor");
    }

    @GameTest(template = SetupGameTests.EMPTY, timeoutTicks = 1600)
    public void the_create_vehicle_assembles_ready_to_go(GameTestHelper h) {
        if (!ModBlocks.CREATE) {
            h.succeed(); // Create's blocks are only on the test server with Create (-PwithCreate)
            return;
        }
        vehicle(h, "test_create");
    }
}
