package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.EffectRules;
import com.mrgregles.bsp_mobile.construct.Losses;
import com.mrgregles.bsp_mobile.construct.SoundRules;
import com.mrgregles.bsp_mobile.construct.Stress;
import com.mrgregles.bsp_mobile.construct.ThrottleBlock;
import com.mrgregles.bsp_mobile.network.LossPacket;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import com.mrgregles.bsp_mobile.registry.ModParticles;
import com.mrgregles.bsp_mobile.registry.ModSounds;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * MB-21b: the particles and the remaining sounds (DR6, DR7; D157, D158). Every particle id of the design's section 2 is
 * a registered type, the sprite ones with their description and the block ones without; the player's setting, the
 * reach and the budget; the blocks a construct loses reach its players with what they were (a part, a balloon, a tank,
 * a plain block), the alarm only for a part; the hull creaks then groans; the damage, loss, screw and lever sounds.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class EffectsGameTests {
    private static final List<String> SECTION_2 = List.of("exhaust_smoke", "flame_core", "heat_shimmer", "steam_puff", "sputter_puff", "rcs_puff", "spark",
            "damage_smoke", "fire_flicker", "debris", "ember", "fabric_shred", "fuel_drip", "fuel_spray", "water_splash", "bubble_trail", "foam_churn", "air_wash",
            "downwash_dust", "wheel_dust");

    @GameTest(template = SetupGameTests.EMPTY)
    public void every_particle_is_registered_with_its_sprites(GameTestHelper h) {
        if (!Set.copyOf(ModParticles.ids()).equals(Set.copyOf(SECTION_2)) || ModParticles.ids().size() != SECTION_2.size()) {
            h.fail("the section 2 ids, no more: " + ModParticles.ids());
            return;
        }
        for (String id : SECTION_2) {
            if (!ForgeRegistries.PARTICLE_TYPES.containsKey(new ResourceLocation(BSPMobile.MODID, id))) {
                h.fail("registered: " + id);
                return;
            }
            boolean described = EffectsGameTests.class.getResource("/assets/bsp_mobile/particles/" + id + ".json") != null;
            if (described == ModParticles.BLOCK.contains(id)) {
                h.fail(id + (described ? " draws its block's texture and has no description" : " has its description"));
                return;
            }
        }
        if (ModParticles.tinted("exhaust_smoke") == null || ModParticles.block("debris") == null || ModParticles.plain("spark") == null
                || ModParticles.tinted("spark") != null) {
            h.fail("each id is of its kind: tinted, block or plain");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void effects_follow_the_setting_the_reach_and_the_budget(GameTestHelper h) {
        if (EffectRules.share(EffectRules.Setting.ALL, "heat_shimmer") != 1 || EffectRules.share(EffectRules.Setting.DECREASED, "heat_shimmer") != 0
                || EffectRules.share(EffectRules.Setting.DECREASED, "exhaust_smoke") != 0.5 || EffectRules.share(EffectRules.Setting.MINIMAL, "exhaust_smoke") != 0
                || EffectRules.share(EffectRules.Setting.MINIMAL, "damage_smoke") != 0.25 || EffectRules.share(EffectRules.Setting.MINIMAL, "debris") != 0.25) {
            h.fail("all; decreased half and no shimmer; minimal only damage smoke and debris, a quarter");
            return;
        }
        if (EffectRules.reach("exhaust_smoke") != 64 || EffectRules.reach("damage_smoke") != 128 || EffectRules.reach("fire_flicker") != 128
                || !EffectRules.damage("spark") || EffectRules.damage("flame_core")) {
            h.fail("running effects to 64 blocks, damage to 128");
            return;
        }
        if (EffectRules.byThrottle(4, 14, 0) != 4 || EffectRules.byThrottle(4, 14, 1) != 14 || EffectRules.byThrottle(4, 14, -0.5) != 9
                || EffectRules.count(14, 1, 0.99) != 0 || EffectRules.count(14, 1, 0.5) != 1 || EffectRules.count(40, 1, 0.99) != 2 || EffectRules.count(40, 0, 0) != 0) {
            h.fail("rates by the throttle's size, spawned a tick by chance");
            return;
        }
        EffectRules.Band two = EffectRules.band(2), three = EffectRules.band(3);
        if (two.smoke() != 6 || two.black() || two.fire() != 0 || three.smoke() != 9 || !three.black() || three.fire() != 14 || three.embers() != 3
                || EffectRules.band(1).smoke() != 0 || EffectRules.band(1).sparkBursts() <= 0 || EffectRules.band(0).sparkBursts() != 0) {
            h.fail("band 1 sparks, 2 grey smoke, 3 black smoke with fire, debris and embers");
            return;
        }
        EffectRules.Budget b = new EffectRules.Budget(3, 5);
        b.tick(1000);
        boolean a1 = b.take(1, 10) && b.take(1, 10) && b.take(1, 40), a2 = b.take(1, 10);
        boolean b1 = b.take(2, 10) && b.take(2, 10), b2 = b.take(2, 10);
        if (!a1 || a2 || !b1 || b2 || b.live(1) != 3 || b.total() != 5) {
            h.fail("at most 3 a construct and 5 in all");
            return;
        }
        b.tick(1010);
        if (b.live(1) != 1 || b.live(2) != 0 || b.total() != 1 || !b.take(2, 10)) {
            h.fail("the dead are no longer counted: " + b.live(1) + " " + b.live(2) + " " + b.total());
            return;
        }
        b.tick(5000);
        if (b.total() != 0) {
            h.fail("a jump of the clock forgets everything");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void lost_blocks_reach_the_players_with_what_they_were(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockState balloon = ModBlocks.MOBILE_BALLOON.get().defaultBlockState(), tank = ModBlocks.MOBILE_FUEL_TANK.get().defaultBlockState(),
                engine = ModBlocks.MOBILE_ENGINE.get().defaultBlockState(), planks = Blocks.OAK_PLANKS.defaultBlockState();
        if (Losses.kind(balloon) != Losses.Kind.BALLOON || Losses.kind(tank) != Losses.Kind.TANK || Losses.kind(engine) != Losses.Kind.PART
                || Losses.kind(planks) != Losses.Kind.BLOCK) {
            h.fail("a balloon, a tank, a part, a plain block");
            return;
        }
        long ship = -0x5EED_21BL, plain = -0x5EED_21CL;
        BlockPos at = new BlockPos(1, 2, 3);
        Losses.note(level, ship, at, planks);
        Losses.note(level, ship, at.above(), balloon);
        Losses.note(level, ship, at.east(), Blocks.AIR.defaultBlockState());
        Losses.note(level, plain, at, planks);
        LossPacket p = Losses.take(ship).orElse(null);
        LossPacket q = Losses.take(plain).orElse(null);
        if (p == null || q == null || p.size() != 2 || !p.alarm() || q.alarm() || p.at()[0] != at.asLong()
                || p.kinds()[1] != Losses.Kind.BALLOON.ordinal() || net.minecraft.world.level.block.Block.stateById(p.states()[1]) != balloon) {
            h.fail("each loss with its block and kind, air never; the alarm only when a part was lost");
            return;
        }
        if (Losses.take(ship).isPresent()) {
            h.fail("taken once");
            return;
        }
        for (int i = 0; i < LossPacket.MAX + 10; i++) {
            Losses.note(level, ship, at.above(i), planks);
        }
        LossPacket full = Losses.take(ship).orElseThrow();
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        full.encode(buf);
        LossPacket back = LossPacket.decode(buf);
        if (full.size() != LossPacket.MAX || back.size() != LossPacket.MAX || !Arrays.equals(back.at(), full.at()) || !Arrays.equals(back.states(), full.states())
                || back.alarm() != full.alarm() || back.shipId() != ship) {
            h.fail("at most " + LossPacket.MAX + " a tick, sent whole");
            return;
        }
        h.succeed();
    }

    @GameTest(template = SetupGameTests.EMPTY)
    public void the_hull_damage_losses_and_levers_sound(GameTestHelper h) {
        if (Stress.hullSound(0.5) != null || !"hull.creak".equals(Stress.hullSound(Stress.WARN)) || !"hull.creak".equals(Stress.hullSound(0.9))
                || !"hull.groan".equals(Stress.hullSound(Stress.GROAN)) || !"hull.groan".equals(Stress.hullSound(1.4))) {
            h.fail("quiet below the warning, a creak, a groan near the limit");
            return;
        }
        if (!"damage.rattle".equals(SoundRules.damageShot(1)) || !"damage.strain".equals(SoundRules.damageShot(2)) || SoundRules.damageShot(3) != null
                || SoundRules.damageShot(0) != null || !"fire.loop".equals(SoundRules.loop("fire")) || SoundRules.range("fire") != 32) {
            h.fail("a rattle at band 1, a strain at 2, fire at 3 heard to 32");
            return;
        }
        if (!"damage.break".equals(SoundRules.lossSound(Losses.Kind.PART)) || !"balloon.pop".equals(SoundRules.lossSound(Losses.Kind.BALLOON))
                || !"tank.burst".equals(SoundRules.lossSound(Losses.Kind.TANK)) || SoundRules.lossSound(Losses.Kind.BLOCK) != null) {
            h.fail("a part breaks, a balloon pops, a tank bursts, a plain block makes its own");
            return;
        }
        if (SoundRules.range("screw", true) != 40 || SoundRules.range("screw", false) != 24 || SoundRules.range("jet", true) != 64
                || SoundRules.together(1) != 1f || SoundRules.together(2) <= 1f || SoundRules.together(2) > 1.2f || SoundRules.together(1000) != 1.5f) {
            h.fail("the screw to 40 under water; two loops as one, slightly louder, at most half again");
            return;
        }
        BlockState t = ModBlocks.MOBILE_THROTTLE.get().defaultBlockState();
        if (!ThrottleBlock.moves(t, t.setValue(ThrottleBlock.LEVEL, 3)) || !ThrottleBlock.moves(t, t.setValue(ThrottleBlock.HOLD, !t.getValue(ThrottleBlock.HOLD)))
                || ThrottleBlock.moves(t, t.setValue(com.mrgregles.bsp_mobile.construct.Channels.CONTROL_CHANNEL, 5))) {
            h.fail("the lever clacks when the handle moves, not for a channel");
            return;
        }
        for (String id : List.of("hull.creak", "hull.groan", "damage.rattle", "damage.strain", "damage.break", "balloon.pop", "balloon.hiss", "tank.burst",
                "tank.leak", "alarm.part_lost", "control.lever", "fire.loop")) {
            if (ModSounds.get(id) == null) {
                h.fail("a sound event: " + id);
                return;
            }
        }
        h.succeed();
    }
}
