package com.mrgregles.bsp_mobile.registry;

import com.mrgregles.bsp_mobile.BSPMobile;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The mod's sound events (MB-21a, DR7; ids as {@code docs/design/particles-and-sounds.md} section 3 names them,
 * {@code bsp_mobile:<family>.<name>}). Until the design's sound files arrive, {@code sounds.json} (from
 * {@code tools/gen_sounds.py}) points each at one of the game's own sounds.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, BSPMobile.MODID);
    /** The families with a loop and start, stop and sputter one-shots (the id list's one-shot words, and the loops'). */
    public static final List<String> FAMILIES = List.of("engine", "jet", "liftfan", "rotor", "prop", "paddle", "screw", "gyro", "combustor");
    /** Every loop id, the family's own and the extra ones. */
    public static final List<String> LOOPS = List.of("engine.steam_loop", "engine.radial_loop", "jet.loop", "liftfan.loop", "rotor.loop", "prop.loop",
            "paddle.loop", "screw.loop", "burner.loop", "gyro.loop", "combustor.loop", "fire.loop");
    /** The other one-shots of section 3.2. */
    public static final List<String> SHOTS = List.of("damage.rattle", "damage.strain", "damage.break", "balloon.hiss", "balloon.pop", "tank.leak", "tank.burst",
            "hull.creak", "hull.groan", "alarm.part_lost", "alarm.reactor", "control.lever");
    private static final Map<String, RegistryObject<SoundEvent>> ALL = new LinkedHashMap<>();

    static {
        List<String> ids = new ArrayList<>(LOOPS);
        for (String f : FAMILIES) {
            ids.add(f + ".start");
            ids.add(f + ".stop");
            ids.add(f + ".sputter");
        }
        ids.addAll(SHOTS);
        for (String id : ids) {
            ALL.put(id, SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(BSPMobile.MODID, id))));
        }
    }

    private ModSounds() {}

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    /** The event for an id ({@code jet.loop}), or null. */
    public static SoundEvent get(String id) {
        RegistryObject<SoundEvent> r = ALL.get(id);
        return r == null || !r.isPresent() ? null : r.get();
    }

    /** Plays one of the mod's sounds at a block for everyone near (server; nothing when the id is unknown). */
    public static void play(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, String id, float volume, float pitch) {
        SoundEvent ev = get(id);
        if (ev != null && !level.isClientSide) {
            level.playSound(null, pos, ev, net.minecraft.sounds.SoundSource.BLOCKS, volume, pitch);
        }
    }

    /** Every id, in order. */
    public static List<String> ids() {
        return Collections.unmodifiableList(new ArrayList<>(ALL.keySet()));
    }
}
