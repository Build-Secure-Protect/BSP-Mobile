package com.mrgregles.bsp_mobile.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.SoundRules;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import com.mrgregles.bsp_mobile.registry.ModSounds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * MB-21a: the sounds (DR7, the design's section 3). Every id is a registered sound event and has its entry in
 * sounds.json; each part sounds as its family (a Marine Propeller a screw, not a propeller; planks nothing); a loop's
 * pitch runs from 0.6 idle to 1.4 full; a jet carries 64 blocks and a gyro 12; a construct plays its four loudest loops
 * and none it cannot be heard at.
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class SoundGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void parts_sound_by_their_family_and_the_loudest_four_play(GameTestHelper h) {
        JsonObject json;
        try (var in = SoundGameTests.class.getResourceAsStream("/assets/bsp_mobile/sounds.json")) {
            json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            h.fail("sounds.json reads: " + e);
            return;
        }
        if (ModSounds.ids().size() != json.size()) {
            h.fail("sounds.json has an entry for every id and no more: " + ModSounds.ids().size() + " against " + json.size());
            return;
        }
        for (String id : ModSounds.ids()) {
            if (!ForgeRegistries.SOUND_EVENTS.containsKey(new ResourceLocation(BSPMobile.MODID, id)) || !json.has(id)) {
                h.fail("registered and in sounds.json: " + id);
                return;
            }
        }
        if (!"jet".equals(SoundRules.family(ModBlocks.MOBILE_JET_ENGINE.get().defaultBlockState()))
                || !"jet".equals(SoundRules.family(ModBlocks.MOBILE_BUILT_JET.get().defaultBlockState()))
                || !"screw".equals(SoundRules.family(ModBlocks.MOBILE_MARINE_PROPELLER.get().defaultBlockState()))
                || !"prop".equals(SoundRules.family(ModBlocks.MOBILE_AIR_PROPELLER_LIGHT.get().defaultBlockState()))
                || !"engine.steam_loop".equals(SoundRules.loop(SoundRules.family(ModBlocks.MOBILE_ENGINE.get().defaultBlockState())))
                || SoundRules.family(Blocks.OAK_PLANKS.defaultBlockState()) != null) {
            h.fail("each part sounds as its family; a marine propeller a screw; planks nothing");
            return;
        }
        if (SoundRules.pitch(0) != 0.6f || SoundRules.pitch(1) != 1.4f || Math.abs(SoundRules.pitch(-0.5) - 1.0f) > 1e-6 || SoundRules.range("jet") != 64
                || SoundRules.range("gyro") != 12 || SoundRules.loudness("gyro", 12) != 0) {
            h.fail("pitch 0.6 to 1.4 by the throttle's size; a jet heard to 64, a gyro to 12");
            return;
        }
        List<SoundRules.Want> five = List.of(new SoundRules.Want("jet", 0.9), new SoundRules.Want("prop", 0.2), new SoundRules.Want("engine", 0.5),
                new SoundRules.Want("gyro", 0), new SoundRules.Want("rotor", 0.7), new SoundRules.Want("liftfan", 0.3), new SoundRules.Want("paddle", 0.1));
        List<String> played = SoundRules.loudest(five).stream().map(SoundRules.Want::family).toList();
        if (!played.equals(List.of("jet", "rotor", "engine", "liftfan"))) {
            h.fail("the four loudest play, loudest first, never one out of hearing: " + played);
            return;
        }
        h.succeed();
    }

    /**
     * MB-22e (audit C8): a loop starts as loud as its reach needs (the game fixes the reach then, at the volume times 16
     * blocks, at least 1), and plays within 0 to 1 after: idling quieter than running, more members slightly louder.
     */
    @GameTest(template = SetupGameTests.EMPTY)
    public void loops_start_loud_enough_to_carry_and_play_within_one(GameTestHelper h) {
        for (String fam : new String[]{"engine", "jet", "liftfan", "rotor", "prop", "paddle", "screw", "gyro", "fire"}) {
            float start = SoundRules.startVolume(fam, false);
            if (start * 16 < SoundRules.range(fam) - 1e-3 || start < 1) {
                h.fail(fam + " starts loud enough to carry its " + SoundRules.range(fam) + " blocks: " + start);
                return;
            }
        }
        if (SoundRules.startVolume("screw", true) * 16 < 40 - 1e-3) {
            h.fail("a screw heard under water starts loud enough to carry 40 blocks");
            return;
        }
        float idle = SoundRules.loopVolume(false, 1), run = SoundRules.loopVolume(true, 1), two = SoundRules.loopVolume(true, 2), many = SoundRules.loopVolume(true, 64);
        if (!(idle < run) || !(run < two) || many > 1 || idle <= 0) {
            h.fail("idling quieter than running, two slightly louder than one, never above 1: " + idle + " " + run + " " + two + " " + many);
            return;
        }
        h.succeed();
    }
}
