package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.PartStates;
import com.mrgregles.bsp_mobile.construct.SoundRules;
import com.mrgregles.bsp_mobile.network.HealthPacket;
import com.mrgregles.bsp_mobile.network.PartStatePacket;
import com.mrgregles.bsp_mobile.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The parts' sounds (MB-21a, DR7, the design's section 3): for each live construct, one loop per family (two jets play
 * as one), at its member nearest the listener, its pitch from the family's highest throttle (0.6 idle to 1.4 full),
 * quieter idling; only the four loudest per construct play, the rest wait silent ({@link SoundRules}). A family's
 * {@code start} as it runs, {@code stop} as it stops, {@code sputter} now and then while it starves. From the state sync
 * ({@link ClientParts}); the game's own sounds stand in until the design's arrive ({@code sounds.json}). MB-21b: a block
 * at band 3 burns ({@code fire.loop}, one of the four, live or not), the screw is heard to 40 blocks by an ear under
 * water, and a family's loop plays slightly louder for more members ({@link SoundRules#together}).
 */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, value = Dist.CLIENT)
public final class PartSounds {
    private static final int EVERY = 4;
    private static final Map<String, Loop> PLAYING = new HashMap<>();
    private static final Map<String, Byte> WAS = new HashMap<>();
    /** Where each family was last heard, so its stop plays where it stood when its construct parks (MB-22e). */
    private static final Map<String, Vec3> LAST_AT = new HashMap<>();
    /** Loops no longer wanted, fading out over a few ticks rather than cut (MB-22e). */
    private static final List<Loop> FADING = new ArrayList<>();
    private static long ticks;

    private PartSounds() {}

    /** One family's state on one construct this pass. */
    private static final class Family {
        final String name;
        Vec3 at;
        double distance = Double.MAX_VALUE, throttle;
        boolean running, starving;
        int members;

        Family(String name) {
            this.name = name;
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++ticks % EVERY != 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
        boolean underWater = mc.gameRenderer.getMainCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.WATER;
        Set<String> wanted = new HashSet<>();
        Map<Long, PartStatePacket> parts = ClientParts.all();
        Map<Long, HealthPacket> fires = new HashMap<>();
        for (HealthPacket h : ClientHealth.all()) {
            fires.put(h.shipId(), h);
        }
        Set<Long> ships = new HashSet<>(parts.keySet());
        ships.addAll(fires.keySet());
        for (long ship : ships) {
            PartStatePacket p = parts.get(ship);
            Map<String, Family> families = new HashMap<>();
            java.util.function.Function<BlockPos, Vec3> space = null; // one matrix a construct a pass (MB-22e)
            if (p != null) { // a parked construct's parts all read OFF; its machines are heard (MB-60j, D440)
                for (int i = 0; i < p.size(); i++) {
                    byte state = p.data()[i * PartStatePacket.WIDTH];
                    if (state == PartStates.OFF || state == PartStates.LEAKING) {
                        continue;
                    }
                    BlockPos pos = BlockPos.of(p.at()[i]);
                    String fam = SoundRules.family(mc.level.getBlockState(pos));
                    if (fam == null) {
                        continue;
                    }
                    Family f = families.computeIfAbsent(fam, Family::new);
                    if (space == null) {
                        space = ShipSpace.of(mc.level, pos);
                    }
                    Vec3 world = space.apply(pos);
                    double d = world.distanceTo(ear);
                    if (d < f.distance) {
                        f.distance = d;
                        f.at = world;
                    }
                    f.members++;
                    f.throttle = Math.max(f.throttle, Math.abs(p.data()[i * PartStatePacket.WIDTH + 1] / 100.0));
                    f.running |= state == PartStates.RUNNING;
                    f.starving |= state == PartStates.STARVING;
                }
            }
            // a block failing (band 3) burns, whether the construct runs or not (MB-21b)
            HealthPacket h = fires.get(ship);
            if (h != null) {
                for (int i = 0; i < Math.min(h.at().length, h.bands().length); i++) {
                    if (h.bands()[i] < 3) {
                        continue;
                    }
                    Family f = families.computeIfAbsent("fire", Family::new);
                    BlockPos burning = BlockPos.of(h.at()[i]);
                    if (space == null) {
                        space = ShipSpace.of(mc.level, burning);
                    }
                    Vec3 world = space.apply(burning);
                    double d = world.distanceTo(ear);
                    if (d < f.distance) {
                        f.distance = d;
                        f.at = world;
                    }
                    f.members++;
                    f.running = true;
                    f.throttle = 0.5; // the fire's own pitch
                }
            }
            // the one-shots on state changes
            for (String fam : ModSounds.FAMILIES) {
                String key = ship + "/" + fam;
                Family f = families.get(fam);
                byte now = f == null ? PartStates.OFF : f.running ? PartStates.RUNNING : f.starving ? PartStates.STARVING : PartStates.IDLE;
                byte before = WAS.getOrDefault(key, PartStates.OFF);
                if (f != null && now == PartStates.RUNNING && before != PartStates.RUNNING) {
                    shot(fam + ".start", f.at, SoundRules.range(fam));
                } else if (before == PartStates.RUNNING && now != PartStates.RUNNING) {
                    // stopped, or parked (then the family is gone from the pass): where it last stood (MB-22e)
                    shot(fam + ".stop", f != null ? f.at : LAST_AT.get(key), SoundRules.range(fam));
                }
                if (f != null && f.at != null) {
                    LAST_AT.put(key, f.at);
                }
                if (f != null && now == PartStates.STARVING && ticks % 20 < EVERY) {
                    shot(fam + ".sputter", f.at, SoundRules.range(fam));
                }
                if (now == PartStates.OFF) {
                    WAS.remove(key);
                    LAST_AT.remove(key);
                } else {
                    WAS.put(key, now);
                }
            }
            // the four loudest loops play
            List<SoundRules.Want> wants = new ArrayList<>();
            for (Family f : families.values()) {
                wants.add(new SoundRules.Want(f.name, Math.max(0, 1 - f.distance / SoundRules.range(f.name, underWater))));
            }
            for (SoundRules.Want w : SoundRules.loudest(wants)) {
                Family f = families.get(w.family());
                String key = ship + "/" + f.name;
                wanted.add(key);
                Loop loop = PLAYING.get(key);
                float pitch = f.name.equals("fire") ? 1f : f.starving ? SoundRules.IDLE_PITCH : SoundRules.pitch(f.running ? f.throttle : 0);
                if (loop == null || loop.isStopped()) {
                    SoundEvent ev = ModSounds.get(SoundRules.loop(f.name));
                    if (ev == null) {
                        continue;
                    }
                    // placed and as loud as its reach before it plays: the game fixes the reach at the start (MB-22e, audit C8)
                    loop = new Loop(ev, f.at, SoundRules.startVolume(f.name, underWater), pitch);
                    PLAYING.put(key, loop);
                    mc.getSoundManager().play(loop);
                }
                loop.aim(f.at, SoundRules.loopVolume(f.running, f.members), pitch);
            }
        }
        PLAYING.entrySet().removeIf(e -> {
            if (!wanted.contains(e.getKey())) {
                e.getValue().fade(); // eases out over a few ticks, then stops itself
                FADING.add(e.getValue());
                return true;
            }
            return e.getValue().isStopped();
        });
        FADING.removeIf(Loop::isStopped);
        // a construct gone from the client: nothing remembered of it, so it starts afresh if it comes back
        WAS.keySet().removeIf(k -> !ships.contains(shipOf(k)));
        LAST_AT.keySet().removeIf(k -> !ships.contains(shipOf(k)));
    }

    private static long shipOf(String key) {
        int slash = key.indexOf('/');
        try {
            return Long.parseLong(slash < 0 ? key : key.substring(0, slash));
        } catch (NumberFormatException e) {
            return Long.MIN_VALUE;
        }
    }

    private static void shot(String id, Vec3 at, int range) {
        SoundEvent ev = ModSounds.get(id);
        if (ev != null && at != null) {
            Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(ev, SoundSource.BLOCKS, range / 16f, 1f, RandomSource.create(), at.x, at.y, at.z));
        }
    }

    /** A family's loop on a construct: it follows its nearest member and eases toward its volume and pitch. */
    private static final class Loop extends AbstractTickableSoundInstance {
        private float wantVolume, wantPitch;
        private boolean started, fading;

        Loop(SoundEvent event, Vec3 at, float startVolume, float pitch) {
            super(event, SoundSource.BLOCKS, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
            this.volume = startVolume; // read once, when it starts, for how far it carries
            this.pitch = pitch;
            this.wantPitch = pitch;
            if (at != null) {
                this.x = at.x;
                this.y = at.y;
                this.z = at.z;
            }
        }

        void aim(Vec3 at, float volume, float pitch) {
            if (at != null) {
                this.x = at.x;
                this.y = at.y;
                this.z = at.z;
            }
            this.wantVolume = volume;
            this.wantPitch = pitch;
        }

        void fade() {
            fading = true;
            wantVolume = 0;
        }

        @Override
        public void tick() {
            if (!started) {
                started = true;
                volume = wantVolume; // from its starting loudness straight to its playing one
            }
            volume += (wantVolume - volume) * 0.25f;
            pitch += (wantPitch - pitch) * 0.25f;
            if (fading && volume < 0.02f) {
                stop();
            }
        }
    }
}
