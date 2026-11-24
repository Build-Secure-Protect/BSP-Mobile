package com.mrgregles.bsp_mobile.registry;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mrgregles.bsp_mobile.BSPMobile;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The mod's particle types (MB-21b, DR6; ids as {@code docs/design/particles-and-sounds.md} section 2 names them,
 * {@code bsp_mobile:<name>}). Three kinds: {@link #TINTED} carry a colour (the smoke's light or dark, the fuel's own, the
 * tier's glow), {@link #BLOCK} carry a block and draw chips of its own texture, {@link #PLAIN} carry nothing. Until the
 * design's sprites arrive, {@code particles/<name>.json} (from {@code tools/gen_particles.py}) points each sprite type at
 * the game's own sprites (D157).
 */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, BSPMobile.MODID);

    /** Types that carry a colour. */
    public static final List<String> TINTED = List.of("exhaust_smoke", "flame_core", "damage_smoke", "fuel_drip", "fuel_spray", "water_splash");
    /** Types that draw chips of a block's own texture (no sprite file of their own). */
    public static final List<String> BLOCK = List.of("debris", "fabric_shred", "downwash_dust", "wheel_dust");
    /** Types with their own sprite and colour. */
    public static final List<String> PLAIN = List.of("heat_shimmer", "steam_puff", "sputter_puff", "rcs_puff", "spark", "fire_flicker", "ember",
            "bubble_trail", "foam_churn", "air_wash");

    private static final Map<String, RegistryObject<? extends ParticleType<?>>> ALL = new LinkedHashMap<>();

    /** A colour for a tinted particle (0xRRGGBB). */
    public record Tint(ParticleType<Tint> type, int rgb) implements ParticleOptions {
        @Override
        public ParticleType<Tint> getType() {
            return type;
        }

        @Override
        public void writeToNetwork(FriendlyByteBuf buf) {
            buf.writeInt(rgb);
        }

        @Override
        public String writeToString() {
            return new ResourceLocation(BSPMobile.MODID, "tint") + String.format(" %06x", rgb & 0xFFFFFF);
        }

        @SuppressWarnings("deprecation")
        static final ParticleOptions.Deserializer<Tint> DESERIALIZER = new ParticleOptions.Deserializer<>() {
            @Override
            public Tint fromCommand(ParticleType<Tint> type, StringReader reader) throws CommandSyntaxException {
                reader.expect(' ');
                return new Tint(type, Integer.parseInt(reader.readUnquotedString(), 16));
            }

            @Override
            public Tint fromNetwork(ParticleType<Tint> type, FriendlyByteBuf buf) {
                return new Tint(type, buf.readInt());
            }
        };
    }

    static {
        for (String id : TINTED) {
            ALL.put(id, TYPES.register(id, () -> new ParticleType<Tint>(false, Tint.DESERIALIZER) {
                @Override
                public Codec<Tint> codec() {
                    ParticleType<Tint> self = this;
                    return Codec.INT.xmap(rgb -> new Tint(self, rgb), Tint::rgb);
                }
            }));
        }
        for (String id : BLOCK) {
            ALL.put(id, TYPES.register(id, () -> new ParticleType<BlockParticleOption>(false, BlockParticleOption.DESERIALIZER) {
                @Override
                public Codec<BlockParticleOption> codec() {
                    return BlockParticleOption.codec(this);
                }
            }));
        }
        for (String id : PLAIN) {
            ALL.put(id, TYPES.register(id, () -> new SimpleParticleType(false)));
        }
    }

    private ModParticles() {}

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    /** The type for an id ({@code exhaust_smoke}), or null. */
    public static ParticleType<?> get(String id) {
        RegistryObject<? extends ParticleType<?>> r = ALL.get(id);
        return r == null || !r.isPresent() ? null : r.get();
    }

    @SuppressWarnings("unchecked")
    public static ParticleType<Tint> tinted(String id) {
        return TINTED.contains(id) ? (ParticleType<Tint>) get(id) : null;
    }

    @SuppressWarnings("unchecked")
    public static ParticleType<BlockParticleOption> block(String id) {
        return BLOCK.contains(id) ? (ParticleType<BlockParticleOption>) get(id) : null;
    }

    public static SimpleParticleType plain(String id) {
        return PLAIN.contains(id) ? (SimpleParticleType) get(id) : null;
    }

    /** Every id, in order. */
    public static List<String> ids() {
        return Collections.unmodifiableList(new ArrayList<>(ALL.keySet()));
    }
}
