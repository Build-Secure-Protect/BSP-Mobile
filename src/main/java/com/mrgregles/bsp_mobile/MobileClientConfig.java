package com.mrgregles.bsp_mobile;

import com.mrgregles.bsp_mobile.construct.EffectRules;
import net.minecraftforge.common.ForgeConfigSpec;

/** Each player's own settings (MB-21b): how many of the mod's particles may live at once. */
public final class MobileClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue MAX_PARTICLES, MAX_PER_CONSTRUCT;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("The constructs' smoke, flames, sparks, spray and dust.").push("effects");
        MAX_PARTICLES = b.comment("The most of these particles alive at once, all constructs together. Past it, the farthest parts' effects",
                        "are dropped first, and exhaust before damage smoke.")
                .defineInRange("maxParticles", EffectRules.IN_ALL, 0, 20000);
        MAX_PER_CONSTRUCT = b.comment("The most alive at once for one construct.")
                .defineInRange("maxPerConstruct", EffectRules.PER_CONSTRUCT, 0, 20000);
        b.pop();
        SPEC = b.build();
    }

    private MobileClientConfig() {}

    public static int maxParticles() {
        return read(MAX_PARTICLES, EffectRules.IN_ALL);
    }

    public static int maxPerConstruct() {
        return read(MAX_PER_CONSTRUCT, EffectRules.PER_CONSTRUCT);
    }

    private static int read(ForgeConfigSpec.IntValue v, int dflt) {
        try {
            return SPEC.isLoaded() ? v.get() : dflt;
        } catch (IllegalStateException e) {
            return dflt;
        }
    }
}
