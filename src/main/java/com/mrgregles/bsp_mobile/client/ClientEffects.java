package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileClientConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.AirPropellerBlock;
import com.mrgregles.bsp_mobile.construct.BalloonBlock;
import com.mrgregles.bsp_mobile.construct.BuiltJetBlock;
import com.mrgregles.bsp_mobile.construct.EffectRules;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.FuelLineBlock;
import com.mrgregles.bsp_mobile.construct.FuelTankBlock;
import com.mrgregles.bsp_mobile.construct.JetBlock;
import com.mrgregles.bsp_mobile.construct.LiftFanBlock;
import com.mrgregles.bsp_mobile.construct.LiftRotorBlock;
import com.mrgregles.bsp_mobile.construct.Losses;
import com.mrgregles.bsp_mobile.construct.MarinePropellerBlock;
import com.mrgregles.bsp_mobile.construct.PaddlewheelBlock;
import com.mrgregles.bsp_mobile.construct.PartStates;
import com.mrgregles.bsp_mobile.construct.SoundRules;
import com.mrgregles.bsp_mobile.construct.WheelBlock;
import com.mrgregles.bsp_mobile.network.HealthPacket;
import com.mrgregles.bsp_mobile.network.LossPacket;
import com.mrgregles.bsp_mobile.network.PartStatePacket;
import com.mrgregles.bsp_mobile.registry.ModParticles;
import com.mrgregles.bsp_mobile.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The client's effects pass (MB-21b, DR6, the design's sections 1, 2 and 4): every tick, the particles of each part by
 * its state and throttle (exhaust, flame, shimmer, steam, sputter, wash, downwash, spray, bubbles, foam, wheel dust,
 * leaks) and of each damaged block by its band (sparks, grey and black smoke, fire, debris, embers), in world space with
 * the construct's own velocity; the player's particle setting, 64 blocks for running effects and 128 for damage, and the
 * budget a construct and in all ({@link EffectRules}), damage spawned first and the nearest first so the far parts' and
 * the exhaust go when it is full. The damage one-shots now and then (rattle, strain), a leaking tank's trickle and a holed
 * balloon's hiss; and the blocks the server says were lost ({@link LossPacket}): debris, a puff of smoke, the balloon's
 * fabric, the break, pop or burst, and the alarm for the crew aboard. Reads {@link ClientParts} and {@link ClientHealth}.
 */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, value = Dist.CLIENT)
public final class ClientEffects {
    private static final EffectRules.Budget BUDGET = new EffectRules.Budget(EffectRules.PER_CONSTRUCT, EffectRules.IN_ALL);
    private static final RandomSource RANDOM = RandomSource.create();
    /** The fuels' tints, by fluid id. */
    private static final Map<String, Integer> FUEL_COLOURS = new HashMap<>();
    private static final int JET_GLOW = 0xFFC060, GREY = 0x7D828A, BLACK = 0x18181A, LIGHT = 0x9A9EA6, DARK = 0x2A2A2E, FUEL = 0xC8A040;
    private static long ticks;
    private static Level seen;
    private static EffectRules.Setting setting = EffectRules.Setting.ALL;
    private static Vec3 eye = Vec3.ZERO;

    private ClientEffects() {}

    /** One part's or damaged block's effects this tick, run in order of need. */
    private record Emitter(long ship, boolean damage, double distance, Runnable run) {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        if (seen != mc.level) {
            BUDGET.clear();
            seen = mc.level;
        }
        ticks++;
        BUDGET.limits(MobileClientConfig.maxPerConstruct(), MobileClientConfig.maxParticles());
        BUDGET.tick(ticks);
        ParticleStatus status = mc.options.particles().get();
        setting = status == ParticleStatus.MINIMAL ? EffectRules.Setting.MINIMAL : status == ParticleStatus.DECREASED ? EffectRules.Setting.DECREASED : EffectRules.Setting.ALL;
        eye = mc.gameRenderer.getMainCamera().getPosition();
        Map<Long, Vec3> velocities = new HashMap<>();
        Map<Long, Map<Long, Integer>> bands = new HashMap<>();
        List<Emitter> emitters = new ArrayList<>();
        for (HealthPacket p : ClientHealth.all()) {
            Map<Long, Integer> mine = bands.computeIfAbsent(p.shipId(), k -> new HashMap<>());
            for (int i = 0; i < Math.min(p.at().length, p.bands().length); i++) {
                mine.put(p.at()[i], (int) p.bands()[i]);
            }
            damage(mc.level, p, velocities, emitters);
        }
        for (Map.Entry<Long, PartStatePacket> e : ClientParts.all().entrySet()) {
            running(mc.level, e.getKey(), e.getValue(), bands.getOrDefault(e.getKey(), Map.of()), velocities, emitters);
        }
        emitters.sort(Comparator.comparing((Emitter x) -> !x.damage()).thenComparingDouble(Emitter::distance));
        for (Emitter x : emitters) {
            x.run().run();
        }
    }

    // ------------------------------------------------------------------ spawning

    private static Vec3 velocity(Level level, long ship, BlockPos pos, Map<Long, Vec3> cache) {
        return cache.computeIfAbsent(ship, k -> ValkyrienSkiesBridge.velocityAt(level, pos).scale(1 / 20.0));
    }

    /** How many of a particle to spawn this tick at a rate a second, at this distance from the camera. */
    private static int count(String id, double perSecond, double distance) {
        if (distance > EffectRules.reach(id)) {
            return 0;
        }
        return EffectRules.count(perSecond, EffectRules.share(setting, id), RANDOM.nextDouble());
    }

    /** Spawns one particle if the construct's budget allows; {@code v} in blocks a tick. */
    private static void spawn(long ship, String id, ParticleOptions o, Vec3 at, Vec3 v) {
        if (o == null || !BUDGET.take(ship, MobileParticles.life(id))) {
            return;
        }
        Minecraft.getInstance().particleEngine.createParticle(o, at.x, at.y, at.z, v.x, v.y, v.z);
    }

    private static ParticleOptions tint(String id, int rgb) {
        var t = ModParticles.tinted(id);
        return t == null ? null : new ModParticles.Tint(t, rgb);
    }

    private static ParticleOptions chips(String id, BlockState state) {
        var t = ModParticles.block(id);
        return t == null || state.isAir() ? null : new BlockParticleOption(t, state);
    }

    private static ParticleOptions plain(String id) {
        SimpleParticleType t = ModParticles.plain(id);
        return t;
    }

    private static Vec3 jitter(double size) {
        return new Vec3((RANDOM.nextDouble() - 0.5) * size, (RANDOM.nextDouble() - 0.5) * size, (RANDOM.nextDouble() - 0.5) * size);
    }

    /** A shipyard direction turned into the world's, at a block. */
    private static Vec3 direction(Level level, BlockPos pos, Vec3 centre, Direction d) {
        Vec3 there = ValkyrienSkiesBridge.toWorld(level, Vec3.atCenterOf(pos).add(d.getStepX(), d.getStepY(), d.getStepZ()));
        Vec3 dir = there.subtract(centre);
        return dir.lengthSqr() < 1e-6 ? new Vec3(d.getStepX(), d.getStepY(), d.getStepZ()) : dir.normalize();
    }

    @Nullable
    private static Direction facing(BlockState s) {
        for (var p : s.getProperties()) {
            if (p.getName().equals("facing") && p instanceof DirectionProperty dp) {
                return s.getValue(dp);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ damaged blocks

    private static void damage(Level level, HealthPacket p, Map<Long, Vec3> velocities, List<Emitter> out) {
        long ship = p.shipId();
        java.util.function.Function<BlockPos, Vec3> space = null; // one matrix a construct a tick (MB-22e, audit D2)
        for (int i = 0; i < Math.min(p.at().length, p.bands().length); i++) {
            int band = p.bands()[i];
            if (band <= 0) {
                continue;
            }
            BlockPos pos = BlockPos.of(p.at()[i]);
            if (space == null) {
                space = ShipSpace.of(level, pos);
            }
            Vec3 c = space.apply(pos);
            double d = c.distanceTo(eye);
            if (d > EffectRules.DAMAGE_REACH) {
                continue;
            }
            out.add(new Emitter(ship, true, d, () -> {
                EffectRules.Band b = EffectRules.band(band);
                Vec3 v = velocity(level, ship, pos, velocities);
                if (RANDOM.nextDouble() < b.sparkBursts() / 20.0 && count("spark", 20, d) > 0) {
                    int n = 3 + RANDOM.nextInt(3);
                    for (int k = 0; k < n; k++) {
                        Vec3 out2 = jitter(2).normalize().scale((2 + RANDOM.nextDouble() * 2) / 20.0);
                        spawn(ship, "spark", plain("spark"), c.add(jitter(0.8)), v.add(out2.x, Math.abs(out2.y), out2.z));
                    }
                }
                for (int k = count("damage_smoke", b.smoke(), d); k > 0; k--) {
                    spawn(ship, "damage_smoke", tint("damage_smoke", b.black() ? BLACK : GREY), c.add(jitter(0.8)).add(0, 0.4, 0), v.add(0, 0.5 / 20.0, 0));
                }
                for (int k = count("fire_flicker", b.fire(), d); k > 0; k--) {
                    spawn(ship, "fire_flicker", plain("fire_flicker"), c.add(jitter(0.9)), v);
                }
                BlockState state = level.getBlockState(pos);
                for (int k = count("debris", b.debris(), d); k > 0; k--) {
                    spawn(ship, "debris", chips("debris", state), c.add(jitter(0.9)), v.add(jitter(0.05)));
                }
                if (b.embers() > 0 && fuelled(state)) {
                    for (int k = count("ember", b.embers(), d); k > 0; k--) {
                        spawn(ship, "ember", plain("ember"), c.add(jitter(0.8)), v.add(jitter(0.04)).add(0, 0.06, 0));
                    }
                }
            }));
        }
    }

    private static boolean fuelled(BlockState s) {
        Block b = s.getBlock();
        return b instanceof EngineBlock || b instanceof JetBlock || b instanceof BuiltJetBlock || b instanceof LiftFanBlock || b instanceof FuelTankBlock;
    }

    // ------------------------------------------------------------------ running parts

    private static void running(Level level, long ship, PartStatePacket p, Map<Long, Integer> bands, Map<Long, Vec3> velocities, List<Emitter> out) {
        boolean live = p.live();
        List<Emitter> downwash = new ArrayList<>();
        java.util.function.Function<BlockPos, Vec3> space = null; // one matrix a construct a tick (MB-22e, audit D2)
        for (int i = 0; i < p.size(); i++) {
            int o = i * PartStatePacket.WIDTH;
            byte state = p.data()[o];
            if (state == PartStates.OFF || (!live && state != PartStates.LEAKING)) {
                continue; // parked, only a leaking tank still drips, as it still hisses (MB-22e, audit C14)
            }
            BlockPos pos = BlockPos.of(p.at()[i]);
            if (space == null) {
                space = ShipSpace.of(level, pos);
            }
            Vec3 c = space.apply(pos);
            double d = c.distanceTo(eye);
            if (d > EffectRules.RUNNING_REACH) {
                continue;
            }
            float throttle = Math.abs(p.data()[o + 1] / 100f), spin = p.data()[o + 4] / 100f;
            int fuel = p.data()[o + 2];
            String fluid = fuel >= 0 && fuel < p.fluids().length ? p.fluids()[fuel] : null;
            BlockState s = level.getBlockState(pos);
            Block b = s.getBlock();
            boolean run = state == PartStates.RUNNING, starving = state == PartStates.STARVING;
            if (b instanceof FuelTankBlock) {
                if (state == PartStates.LEAKING) {
                    out.add(new Emitter(ship, false, d, () -> {
                        Vec3 v = velocity(level, ship, pos, velocities);
                        for (int k = count("fuel_drip", 3, d); k > 0; k--) {
                            spawn(ship, "fuel_drip", tint("fuel_drip", fuelColour(fluid)), c.add(jitter(0.8)).add(0, -0.55, 0), v);
                        }
                    }));
                }
                continue;
            }
            if (b instanceof FuelLineBlock) {
                if (run && bands.getOrDefault(p.at()[i], 0) >= 3) {
                    out.add(new Emitter(ship, false, d, () -> {
                        Vec3 v = velocity(level, ship, pos, velocities);
                        for (int k = count("fuel_spray", 25, d); k > 0; k--) {
                            spawn(ship, "fuel_spray", tint("fuel_spray", fuelColour(fluid)), c.add(jitter(0.3)), v.add(jitter(0.3).normalize().scale(3 / 20.0)));
                        }
                    }));
                }
                continue;
            }
            Direction f = facing(s);
            String family = SoundRules.family(s);
            if (b instanceof WheelBlock) {
                out.add(new Emitter(ship, false, d, () -> wheel(level, ship, pos, c, d, spin, velocities)));
                continue;
            }
            if (family == null || f == null) {
                continue;
            }
            switch (family) {
                case "engine", "jet" -> {
                    if (level.getBlockState(pos.relative(f)).getBlock() == b) {
                        continue; // only the tile at the exhaust face smokes
                    }
                    boolean jet = family.equals("jet");
                    out.add(new Emitter(ship, false, d, () -> {
                        Vec3 v = velocity(level, ship, pos, velocities), dir = direction(level, pos, c, f), mouth = c.add(dir.scale(0.6));
                        double smoke = EffectRules.byThrottle(4, 14, run ? throttle : 0) * (starving ? 0.3 : 1);
                        for (int k = count("exhaust_smoke", smoke, d); k > 0; k--) {
                            spawn(ship, "exhaust_smoke", tint("exhaust_smoke", !jet && throttle > 0.8 ? DARK : LIGHT), mouth.add(jitter(0.3)), v.add(dir.scale(0.05)));
                        }
                        if (jet && run) {
                            for (int k = count("flame_core", 30 * throttle, d); k > 0; k--) {
                                spawn(ship, "flame_core", tint("flame_core", JET_GLOW), mouth.add(jitter(0.2)), v.add(dir.scale((3 + RANDOM.nextDouble() * 3) / 20.0)));
                            }
                            if (throttle >= 0.9) {
                                for (int k = count("heat_shimmer", 6, d); k > 0; k--) {
                                    spawn(ship, "heat_shimmer", plain("heat_shimmer"), mouth.add(dir.scale(0.6)).add(jitter(0.4)), v);
                                }
                            }
                        }
                        if (!jet && run) {
                            // the steam engine chuffs twice a turn
                            for (int k = count("steam_puff", 2 * (1 + 4 * spin), d); k > 0; k--) {
                                spawn(ship, "steam_puff", plain("steam_puff"), c.add(0, 0.6, 0).add(jitter(0.3)), v.add(jitter(0.03)));
                            }
                        }
                        sputter(ship, starving, mouth, dir, v, d);
                    }));
                    if (family.equals("jet") && run && f == Direction.DOWN) {
                        downwash.add(new Emitter(ship, false, d, () -> downwash(level, ship, pos, c, throttle, velocities)));
                    }
                }
                case "liftfan" -> {
                    out.add(new Emitter(ship, false, d, () -> {
                        Vec3 v = velocity(level, ship, pos, velocities), dir = direction(level, pos, c, f);
                        if (run && throttle >= 0.9) {
                            for (int k = count("air_wash", 6, d); k > 0; k--) {
                                spawn(ship, "air_wash", plain("air_wash"), c.add(dir.scale(0.6)).add(jitter(0.6)), v.add(dir.scale(6 / 20.0)));
                            }
                        }
                        sputter(ship, starving, c.add(dir.scale(0.6)), dir, v, d);
                    }));
                    if (run) {
                        downwash.add(new Emitter(ship, false, d, () -> downwash(level, ship, pos, c, throttle, velocities)));
                    }
                }
                case "rotor" -> {
                    if (run) {
                        downwash.add(new Emitter(ship, false, d, () -> downwash(level, ship, pos, c, throttle, velocities)));
                    }
                }
                case "prop" -> {
                    if (run && throttle >= 0.9 && b instanceof AirPropellerBlock && !(b instanceof MarinePropellerBlock)) {
                        out.add(new Emitter(ship, false, d, () -> {
                            Vec3 v = velocity(level, ship, pos, velocities), back = direction(level, pos, c, f).scale(-1);
                            for (int k = count("air_wash", 6, d); k > 0; k--) {
                                spawn(ship, "air_wash", plain("air_wash"), c.add(back.scale(0.6)).add(jitter(1.2)), v.add(back.scale(6 / 20.0)));
                            }
                        }));
                    }
                }
                case "screw" -> {
                    if (run) {
                        out.add(new Emitter(ship, false, d, () -> screw(level, ship, pos, c, f, throttle, d, velocities)));
                    }
                }
                case "paddle" -> {
                    if (run) {
                        out.add(new Emitter(ship, false, d, () -> paddle(level, ship, pos, c, spin, throttle, d, velocities)));
                    }
                }
                default -> {
                }
            }
        }
        if (!downwash.isEmpty()) {
            // the ring of dust is shared by the construct's lifting parts, not multiplied by them
            int n = downwash.size();
            for (Emitter x : downwash) {
                if (RANDOM.nextInt(n) == 0) {
                    out.add(x);
                }
            }
        }
    }

    private static void sputter(long ship, boolean starving, Vec3 at, Vec3 dir, Vec3 v, double d) {
        // irregular: a puff or two after gaps of 0.1 to 0.6 seconds
        if (starving && RANDOM.nextInt(7) == 0 && count("sputter_puff", 20, d) > 0) {
            for (int k = 1 + RANDOM.nextInt(2); k > 0; k--) {
                spawn(ship, "sputter_puff", plain("sputter_puff"), at.add(jitter(0.3)), v.add(dir.scale(1.5 / 20.0)));
            }
        }
    }

    /** Dust blown out along the ground under a lifting part, up to 40 a second within 12 blocks, less with height. */
    private static void downwash(Level level, long ship, BlockPos pos, Vec3 c, float throttle, Map<Long, Vec3> velocities) {
        BlockPos.MutableBlockPos at = BlockPos.containing(c).mutable();
        for (int h = 1; h <= 12; h++) {
            at.move(Direction.DOWN);
            BlockState ground = level.getBlockState(at);
            boolean water = level.getFluidState(at).is(FluidTags.WATER);
            if (ground.isAir() && !water) {
                continue;
            }
            double d = Vec3.atCenterOf(at).distanceTo(eye);
            int n = count("downwash_dust", 40 * Math.max(0.2, throttle) * (1 - (h - 1) / 12.0), d);
            Vec3 top = new Vec3(c.x, at.getY() + 1.05, c.z);
            for (int k = 0; k < n; k++) {
                double a = RANDOM.nextDouble() * Math.PI * 2;
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                Vec3 from = top.add(out.scale(0.5 + RANDOM.nextDouble()));
                if (water) {
                    spawn(ship, "water_splash", tint("water_splash", BiomeColors.getAverageWaterColor(level, at)), from, out.scale(0.15).add(0, 0.05, 0));
                } else {
                    spawn(ship, "downwash_dust", chips("downwash_dust", ground), from, out.scale(0.25)); // leaves give leaf chips, sand pale
                }
            }
            return;
        }
    }

    private static void screw(Level level, long ship, BlockPos pos, Vec3 c, Direction f, float throttle, double d, Map<Long, Vec3> velocities) {
        if (!level.getFluidState(BlockPos.containing(c)).is(FluidTags.WATER)) {
            return;
        }
        Vec3 v = velocity(level, ship, pos, velocities), back = direction(level, pos, c, f).scale(-1);
        for (int k = count("bubble_trail", 12 * throttle, d); k > 0; k--) {
            spawn(ship, "bubble_trail", plain("bubble_trail"), c.add(back.scale(0.6)).add(jitter(0.4)), v.add(back.scale(0.15)));
        }
        BlockPos.MutableBlockPos up = BlockPos.containing(c).mutable();
        for (int h = 0; h < 4; h++) {
            up.move(Direction.UP);
            if (!level.getFluidState(up).is(FluidTags.WATER)) {
                for (int k = count("foam_churn", 3 * throttle, d); k > 0; k--) {
                    spawn(ship, "foam_churn", plain("foam_churn"), new Vec3(c.x, up.getY() + 0.05, c.z).add(back.scale(1.0)).add(jitter(0.8).multiply(1, 0, 1)), v.scale(0.5));
                }
                return;
            }
        }
    }

    private static void paddle(Level level, long ship, BlockPos pos, Vec3 c, float spin, float throttle, double d, Map<Long, Vec3> velocities) {
        BlockPos below = BlockPos.containing(c.add(0, -1, 0));
        if (!level.getFluidState(below).is(FluidTags.WATER) && !level.getFluidState(BlockPos.containing(c)).is(FluidTags.WATER)) {
            return;
        }
        Vec3 v = velocity(level, ship, pos, velocities);
        int water = BiomeColors.getAverageWaterColor(level, below);
        // a strike for each paddle that meets the surface
        for (int k = count("water_splash", 1 + 6 * Math.max(spin, throttle), d); k > 0; k--) {
            spawn(ship, "water_splash", tint("water_splash", water), c.add(0, -0.6, 0).add(jitter(1.0)), v.add(jitter(0.05)).add(0, 0.08, 0));
        }
        for (int k = count("foam_churn", 3 * throttle, d); k > 0; k--) {
            spawn(ship, "foam_churn", plain("foam_churn"), c.add(0, -0.8, 0).add(jitter(1.2).multiply(1, 0, 1)), v.scale(0.5));
        }
    }

    private static void wheel(Level level, long ship, BlockPos pos, Vec3 c, double d, float spin, Map<Long, Vec3> velocities) {
        if (spin <= 0.02) {
            return;
        }
        BlockPos under = BlockPos.containing(c.add(0, -1, 0));
        BlockState ground = level.getBlockState(under);
        if (ground.isAir() || !ground.isSolidRender(level, under)) {
            return;
        }
        Vec3 v = velocity(level, ship, pos, velocities);
        for (int k = count("wheel_dust", 12 * spin, d); k > 0; k--) {
            spawn(ship, "wheel_dust", chips("wheel_dust", ground), c.add(0, -0.45, 0).add(jitter(0.6)), v.scale(-0.3).add(0, 0.06, 0));
        }
    }

    private static int fuelColour(@Nullable String fluid) {
        if (fluid == null) {
            return FUEL;
        }
        return FUEL_COLOURS.computeIfAbsent(fluid, id -> {
            ResourceLocation key = ResourceLocation.tryParse(id);
            Fluid f = key == null ? null : BuiltInRegistries.FLUID.get(key);
            if (f == null) {
                return FUEL;
            }
            int tint = IClientFluidTypeExtensions.of(f).getTintColor() & 0xFFFFFF;
            return tint == 0xFFFFFF ? FUEL : tint;
        });
    }

    // ------------------------------------------------------------------ sounds now and then

    @SubscribeEvent
    public static void onSoundTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        for (HealthPacket p : ClientHealth.all()) {
            if ((ticks + p.shipId()) % 10 != 0) {
                continue; // the scan every 10 ticks, the chance ten times as high: the same rate, a tenth the work (MB-22e, audit D2)
            }
            java.util.function.Function<BlockPos, Vec3> space = null;
            Vec3[] nearest = new Vec3[3];
            double[] best = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
            Vec3 balloon = null;
            double balloonBest = 16;
            for (int i = 0; i < Math.min(p.at().length, p.bands().length); i++) {
                int band = p.bands()[i];
                if (band < 1 || band > 3) {
                    continue;
                }
                BlockPos pos = BlockPos.of(p.at()[i]);
                if (space == null) {
                    space = ShipSpace.of(mc.level, pos);
                }
                Vec3 c = space.apply(pos);
                double d = c.distanceTo(eye);
                if (d < best[band - 1]) {
                    best[band - 1] = d;
                    nearest[band - 1] = c;
                }
                if (d < balloonBest && mc.level.getBlockState(pos).getBlock() instanceof BalloonBlock) {
                    balloonBest = d;
                    balloon = c;
                }
            }
            for (int band = 1; band <= 2; band++) {
                String id = SoundRules.damageShot(band);
                if (id != null && nearest[band - 1] != null && best[band - 1] < 24 && RANDOM.nextInt(16) == 0) {
                    play(id, nearest[band - 1], 1f, 0.9f + RANDOM.nextFloat() * 0.2f);
                }
            }
            if (balloon != null && (ticks + p.shipId()) % 30 == 0) {
                play("balloon.hiss", balloon, 0.5f, 1.2f);
            }
        }
        for (Map.Entry<Long, PartStatePacket> e : ClientParts.all().entrySet()) {
            PartStatePacket p = e.getValue();
            if ((ticks + e.getKey()) % 40 != 0) {
                continue;
            }
            Vec3 leak = null;
            double best = 16;
            for (int i = 0; i < p.size(); i++) {
                if (p.data()[i * PartStatePacket.WIDTH] != PartStates.LEAKING) {
                    continue;
                }
                Vec3 c = ValkyrienSkiesBridge.toWorld(mc.level, Vec3.atCenterOf(BlockPos.of(p.at()[i])));
                if (c.distanceTo(eye) < best && mc.level.getBlockState(BlockPos.of(p.at()[i])).getBlock() instanceof FuelTankBlock) {
                    best = c.distanceTo(eye);
                    leak = c;
                }
            }
            if (leak != null) {
                play("tank.leak", leak, 0.6f, 1f);
            }
        }
    }

    private static void play(String id, Vec3 at, float volume, float pitch) {
        SoundEvent ev = ModSounds.get(id);
        if (ev != null) {
            Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(ev, SoundSource.BLOCKS, volume, pitch, RandomSource.create(), at.x, at.y, at.z));
        }
    }

    // ------------------------------------------------------------------ blocks lost

    /** The server says these blocks were lost to damage: debris, smoke, fabric, the sounds, and the alarm aboard. */
    public static void lost(LossPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        Set<String> played = new HashSet<>();
        Losses.Kind[] kinds = Losses.Kind.values();
        Vec3 v = Vec3.ZERO;
        for (int i = 0; i < p.size(); i++) {
            BlockPos pos = BlockPos.of(p.at()[i]);
            if (i == 0) {
                v = ValkyrienSkiesBridge.velocityAt(mc.level, pos).scale(1 / 20.0);
            }
            BlockState state = Block.stateById(p.states()[i]);
            Losses.Kind kind = p.kinds()[i] >= 0 && p.kinds()[i] < kinds.length ? kinds[p.kinds()[i]] : Losses.Kind.BLOCK;
            Vec3 c = ValkyrienSkiesBridge.toWorld(mc.level, Vec3.atCenterOf(pos));
            double d = c.distanceTo(mc.gameRenderer.getMainCamera().getPosition());
            if (d <= EffectRules.DAMAGE_REACH) {
                int burst = (int) Math.round((24 + RANDOM.nextInt(9)) * EffectRules.share(setting, "debris"));
                for (int k = 0; k < burst; k++) {
                    Vec3 fling = jitter(2).normalize().scale((1 + RANDOM.nextDouble() * 2) / 20.0);
                    spawn(p.shipId(), "debris", chips("debris", state), c.add(jitter(0.8)), v.add(fling.x, Math.abs(fling.y), fling.z));
                }
                int puffs = (int) Math.ceil(3 * EffectRules.share(setting, "damage_smoke"));
                for (int k = 0; k < puffs; k++) {
                    spawn(p.shipId(), "damage_smoke", tint("damage_smoke", GREY), c.add(jitter(0.6)), v.add(0, 0.03, 0));
                }
                if (kind == Losses.Kind.BALLOON) {
                    for (int k = (int) Math.round(20 * Math.max(EffectRules.share(setting, "fabric_shred"), 0.25)); k > 0; k--) {
                        spawn(p.shipId(), "fabric_shred", chips("fabric_shred", state), c.add(jitter(0.9)), v.add(jitter(0.12)));
                    }
                }
            }
            String sound = SoundRules.lossSound(kind);
            if (sound != null && played.add(sound)) {
                play(sound, c, 2f, 0.9f + RANDOM.nextFloat() * 0.2f);
            }
        }
        if (p.alarm() && ValkyrienSkiesBridge.constructsNear(mc.level, mc.player.position(), 1).contains(p.shipId())) {
            play("alarm.part_lost", mc.player.position(), 0.8f, 1f);
        }
    }

    /** The live particles counted for a construct (the tests' and the debug's view). */
    static int live(long ship) {
        return BUDGET.live(ship);
    }
}
