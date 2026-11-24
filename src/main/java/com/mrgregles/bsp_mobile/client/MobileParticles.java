package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * How each of the mod's particles looks and moves (MB-21b, DR6, the design's section 2): its size as it ages, its life,
 * its drift, drag and gravity, its fade, whether it glows (full-bright) and its colour. The sprite types draw the
 * sprites their {@code particles/<name>.json} names (the game's own as stand-ins until the design's arrive, D157); the
 * block types draw chips of the block they carry, as the game's breaking particles do. Velocities arrive in blocks a
 * tick and already carry the construct's own (the effects pass, {@link ClientEffects}).
 */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MobileParticles {
    /**
     * A particle's look: size from and to (blocks across), life in ticks, gravity (the game's 0.04 a tick each), drag a
     * tick, the speed it rises toward (blocks a second), alpha from and to, full-bright, opaque, the sprite by age,
     * bounce (the share of speed kept once), its colour (or the one it is given) and the colour it fades to (-1 none),
     * or how much it lightens as it ages; for chips, their size in texture pixels.
     */
    record Look(float sizeFrom, float sizeTo, int lifeMin, int lifeMax, float gravity, float drag, float rise, float alphaFrom, float alphaTo,
                boolean lit, boolean opaque, boolean animate, float bounce, int colour, int toward, float lighten, int chipW, int chipH, boolean water) {
        static Look of(float sizeFrom, float sizeTo, int lifeMin, int lifeMax, float gravity, float drag, float rise, float alphaFrom, float alphaTo, int colour) {
            return new Look(sizeFrom, sizeTo, lifeMin, lifeMax, gravity, drag, rise, alphaFrom, alphaTo, false, false, true, 0, colour, -1, 0, 4, 4, false);
        }

        Look glowing() {
            return new Look(sizeFrom, sizeTo, lifeMin, lifeMax, gravity, drag, rise, alphaFrom, alphaTo, true, opaque, animate, bounce, colour, toward, lighten, chipW, chipH, water);
        }

        Look still() {
            return new Look(sizeFrom, sizeTo, lifeMin, lifeMax, gravity, drag, rise, alphaFrom, alphaTo, lit, opaque, false, bounce, colour, toward, lighten, chipW, chipH, water);
        }

        Look bounce(float b) {
            return new Look(sizeFrom, sizeTo, lifeMin, lifeMax, gravity, drag, rise, alphaFrom, alphaTo, lit, opaque, animate, b, colour, toward, lighten, chipW, chipH, water);
        }

        Look toward(int rgb) {
            return new Look(sizeFrom, sizeTo, lifeMin, lifeMax, gravity, drag, rise, alphaFrom, alphaTo, lit, opaque, animate, bounce, colour, rgb, lighten, chipW, chipH, water);
        }

        Look lighten(float l) {
            return new Look(sizeFrom, sizeTo, lifeMin, lifeMax, gravity, drag, rise, alphaFrom, alphaTo, lit, opaque, animate, bounce, colour, toward, l, chipW, chipH, water);
        }

        Look chip(int w, int h) {
            return new Look(sizeFrom, sizeTo, lifeMin, lifeMax, gravity, drag, rise, alphaFrom, alphaTo, lit, true, false, bounce, colour, toward, lighten, w, h, water);
        }

        Look inWater() {
            return new Look(sizeFrom, sizeTo, lifeMin, lifeMax, gravity, drag, rise, alphaFrom, alphaTo, lit, opaque, animate, bounce, colour, toward, lighten, chipW, chipH, true);
        }
    }

    /** Section 2's table, as stand-in numbers for the game's sprites. */
    static final Map<String, Look> LOOKS = Map.ofEntries(
            Map.entry("exhaust_smoke", Look.of(0.25f, 0.9f, 30, 50, 0, 0.92f, 0.4f, 0.8f, 0, 0x9A9EA6).lighten(0.35f)),
            Map.entry("flame_core", Look.of(0.4f, 0.15f, 3, 6, 0, 0.8f, 0, 1, 0.6f, 0xFFFFFF).glowing().still()),
            Map.entry("heat_shimmer", Look.of(0.4f, 0.8f, 16, 16, 0, 0.9f, 0.6f, 0.15f, 0, 0xFFFFFF)),
            Map.entry("steam_puff", Look.of(0.2f, 1.0f, 24, 24, 0, 0.88f, 1.2f, 0.8f, 0, 0xF2F4F7)),
            Map.entry("sputter_puff", Look.of(0.3f, 0.6f, 18, 18, 0, 0.85f, 0.3f, 0.95f, 0, 0x141416)),
            Map.entry("rcs_puff", Look.of(0.2f, 0.5f, 5, 5, 0, 0.85f, 0, 0.8f, 0, 0xE8F0F5)),
            Map.entry("spark", Look.of(0.06f, 0.03f, 6, 12, 1, 0.96f, 0, 1, 1, 0xFFF2C0).glowing().bounce(0.5f)),
            Map.entry("damage_smoke", Look.of(0.35f, 1.2f, 50, 70, 0, 0.94f, 0.5f, 0.85f, 0, 0x7D828A).lighten(0.2f)),
            Map.entry("fire_flicker", Look.of(0.3f, 0.15f, 7, 7, 0, 0.9f, 0.9f, 1, 0.7f, 0xFFFFFF).glowing().still()),
            Map.entry("ember", Look.of(0.06f, 0.04f, 20, 40, 0.3f, 0.96f, 0, 1, 1, 0xFFFFFF).glowing().still().toward(0x8A3020)),
            Map.entry("fuel_drip", Look.of(0.08f, 0.08f, 80, 80, 0.6f, 0.98f, 0, 0.9f, 0.9f, 0xC8A040).still()),
            Map.entry("fuel_spray", Look.of(0.07f, 0.04f, 8, 8, 0.3f, 0.9f, 0, 0.9f, 0.5f, 0xC8A040).still()),
            Map.entry("water_splash", Look.of(0.2f, 0.6f, 12, 12, 0.6f, 0.95f, 0, 0.9f, 0.4f, 0xFFFFFF)),
            Map.entry("bubble_trail", Look.of(0.1f, 0.1f, 10, 24, 0, 0.85f, 0.6f, 1, 1, 0xFFFFFF).still().inWater()),
            Map.entry("foam_churn", Look.of(0.5f, 1.4f, 40, 40, 0, 0.9f, 0, 0.6f, 0, 0xFFFFFF)),
            Map.entry("air_wash", Look.of(0.15f, 0.15f, 8, 8, 0, 1, 0, 0.1f, 0, 0xFFFFFF).still()),
            Map.entry("debris", Look.of(0.06f, 0.12f, 24, 36, 1, 0.98f, 0, 1, 1, 0xFFFFFF).bounce(0.3f).chip(4, 4)),
            Map.entry("fabric_shred", Look.of(0.08f, 0.2f, 60, 60, 0.15f, 0.95f, 0, 1, 1, 0xFFFFFF).chip(2, 6)),
            Map.entry("downwash_dust", Look.of(0.2f, 0.7f, 24, 24, 0, 0.9f, 0, 1, 1, 0xFFFFFF).chip(4, 4)),
            Map.entry("wheel_dust", Look.of(0.1f, 0.4f, 16, 16, 0.3f, 0.9f, 0, 1, 1, 0xFFFFFF).chip(4, 4)));

    private MobileParticles() {}

    /** The longest a particle of this id lives, ticks (the budget's count). */
    static int life(String id) {
        Look l = LOOKS.get(id);
        return l == null ? 20 : l.lifeMax();
    }

    @SubscribeEvent
    public static void onProviders(RegisterParticleProvidersEvent event) {
        for (String id : ModParticles.TINTED) {
            sprites(event, ModParticles.tinted(id), LOOKS.get(id), ModParticles.Tint::rgb);
        }
        for (String id : ModParticles.PLAIN) {
            sprites(event, ModParticles.plain(id), LOOKS.get(id), o -> -1);
        }
        for (String id : ModParticles.BLOCK) {
            Look look = LOOKS.get(id);
            event.registerSpecial(ModParticles.block(id), (BlockParticleOption o, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) -> {
                Chip c = new Chip(level, x, y, z, o.getState(), look);
                c.setVelocity(dx, dy, dz);
                return c;
            });
        }
    }

    private static <T extends ParticleOptions> void sprites(RegisterParticleProvidersEvent event, ParticleType<T> type, Look look, ToIntFunction<T> colour) {
        event.registerSpriteSet(type, set -> (ParticleProvider<T>) (o, level, x, y, z, dx, dy, dz) -> {
            Puff p = new Puff(level, x, y, z, set, look, colour.applyAsInt(o));
            p.setVelocity(dx, dy, dz);
            return p;
        });
    }

    /** What every one of the mod's particles shares: size, fade, colour and motion by its look. */
    abstract static class Base extends TextureSheetParticle {
        final Look look;
        final float r0, g0, b0, r1, g1, b1;
        boolean bounced;

        Base(ClientLevel level, double x, double y, double z, Look look, int rgb) {
            super(level, x, y, z);
            this.look = look;
            this.lifetime = look.lifeMin() + (look.lifeMax() > look.lifeMin() ? random.nextInt(look.lifeMax() - look.lifeMin() + 1) : 0);
            this.gravity = look.gravity();
            this.friction = look.drag();
            this.hasPhysics = true;
            int c = rgb < 0 ? look.colour() : rgb;
            r0 = (c >> 16 & 0xFF) / 255f;
            g0 = (c >> 8 & 0xFF) / 255f;
            b0 = (c & 0xFF) / 255f;
            if (look.toward() >= 0) {
                r1 = (look.toward() >> 16 & 0xFF) / 255f;
                g1 = (look.toward() >> 8 & 0xFF) / 255f;
                b1 = (look.toward() & 0xFF) / 255f;
            } else {
                r1 = r0 + (1 - r0) * look.lighten();
                g1 = g0 + (1 - g0) * look.lighten();
                b1 = b0 + (1 - b0) * look.lighten();
            }
            shape(0);
        }

        void setVelocity(double dx, double dy, double dz) {
            this.xd = dx;
            this.yd = dy;
            this.zd = dz;
        }

        void shape(float t) {
            quadSize = (look.sizeFrom() + (look.sizeTo() - look.sizeFrom()) * t) / 2;
            alpha = look.alphaFrom() + (look.alphaTo() - look.alphaFrom()) * t;
            rCol = r0 + (r1 - r0) * t;
            gCol = g0 + (g1 - g0) * t;
            bCol = b0 + (b1 - b0) * t;
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime) {
                remove();
                return;
            }
            if (look.water() && !level.getFluidState(BlockPos.containing(x, y, z)).is(FluidTags.WATER)) {
                remove();
                return;
            }
            // rising toward its own speed under its drag, falling under its gravity
            yd += look.rise() / 20.0 * (1 - friction) - 0.04 * gravity;
            double before = yd;
            move(xd, yd, zd);
            if (onGround && look.bounce() > 0 && !bounced && before < -0.01) {
                yd = -before * look.bounce();
                bounced = true;
            }
            xd *= friction;
            yd *= friction;
            zd *= friction;
            if (onGround) {
                xd *= 0.7;
                zd *= 0.7;
            }
            shape(Math.min(1, age / (float) Math.max(1, lifetime)));
            ageSprite();
        }

        void ageSprite() {}

        @Override
        protected int getLightColor(float partial) {
            return look.lit() ? LightTexture.FULL_BRIGHT : super.getLightColor(partial);
        }
    }

    /** A sprite particle: the sprite by its age when the look animates, else one picked at birth. */
    static final class Puff extends Base {
        private final SpriteSet set;

        Puff(ClientLevel level, double x, double y, double z, SpriteSet set, Look look, int rgb) {
            super(level, x, y, z, look, rgb);
            this.set = set;
            if (look.animate()) {
                setSpriteFromAge(set);
            } else {
                pickSprite(set);
            }
        }

        @Override
        void ageSprite() {
            if (look.animate()) {
                setSpriteFromAge(set);
            }
        }

        @Override
        public ParticleRenderType getRenderType() {
            return look.opaque() ? ParticleRenderType.PARTICLE_SHEET_OPAQUE : ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** A chip of a block's own texture (debris, fabric, dust), tinted as the block is where it was. */
    static final class Chip extends Base {
        private final float uo, vo;

        Chip(ClientLevel level, double x, double y, double z, BlockState state, Look look) {
            super(level, x, y, z, look, tint(level, state, x, y, z));
            setSprite(Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state));
            this.uo = random.nextFloat() * (16 - look.chipW());
            this.vo = random.nextFloat() * (16 - look.chipH());
        }

        private static int tint(ClientLevel level, BlockState state, double x, double y, double z) {
            int c = Minecraft.getInstance().getBlockColors().getColor(state, level, BlockPos.containing(x, y, z), 0);
            return c == -1 ? 0xFFFFFF : c & 0xFFFFFF;
        }

        @Override
        protected float getU0() {
            return sprite.getU(uo);
        }

        @Override
        protected float getU1() {
            return sprite.getU(uo + look.chipW());
        }

        @Override
        protected float getV0() {
            return sprite.getV(vo);
        }

        @Override
        protected float getV1() {
            return sprite.getV(vo + look.chipH());
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.TERRAIN_SHEET;
        }
    }
}
