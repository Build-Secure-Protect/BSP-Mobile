package com.mrgregles.bsp_mobile.gametest;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.construct.EngineBlock;
import com.mrgregles.bsp_mobile.construct.JetSize;
import com.mrgregles.bsp_mobile.construct.PartCards;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * MB-19h: the part tooltip cards' figures (C9, DS53, D141). Every part has a card, nothing else does; each figure is
 * the live config's, its bar against the best of its kind (a small jet against the large); the sizes run from one
 * tile to the tier's cap, each with the per-tile figure times its tiles (a tank 1, 8, 27; a flat wing one tile thick;
 * the engine to three cylinders by two banks).
 */
@GameTestHolder(BSPMobile.MODID)
@PrefixGameTestTemplate(false)
public class PartCardGameTests {
    @GameTest(template = SetupGameTests.EMPTY)
    public void every_part_has_a_card_from_the_live_config(GameTestHelper h) {
        List<net.minecraft.world.item.Item> parts = List.of(ModBlocks.MOBILE_ENGINE.get().asItem(), ModBlocks.MOBILE_JET_ENGINE.get().asItem(),
                ModBlocks.MOBILE_JET_ENGINE_MEDIUM.get().asItem(), ModBlocks.MOBILE_JET_ENGINE_LARGE.get().asItem(), ModBlocks.MOBILE_BALLOON.get().asItem(),
                ModBlocks.MOBILE_FLOATER.get().asItem(), ModBlocks.MOBILE_WING.get().asItem(), ModBlocks.MOBILE_FUEL_TANK.get().asItem(),
                ModBlocks.MOBILE_WHEEL_ITEM.get(), ModBlocks.MOBILE_TRACK_ITEM.get());
        for (var item : parts) {
            PartCards.Card c = PartCards.of(item);
            int tier = item instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() instanceof com.mrgregles.bsp_mobile.construct.JetBlock ? 3 : 1; // the jets are T3 (B201, MB-30c)
            if (c == null || c.tier() != tier || c.stats().isEmpty() || c.stats().stream().anyMatch(s -> s.share() < 0 || s.share() > 1 || s.best() < s.value())) {
                h.fail("a card of the part's tier (T1, the jets T3) with figures no better than the best of their kind: " + item + " " + c);
                return;
            }
        }
        if (PartCards.of(Items.OAK_PLANKS) != null || PartCards.of(ModBlocks.MOBILE_CORE.get().asItem()) != null) {
            h.fail("planks and the core have no part card");
            return;
        }
        PartCards.Card small = PartCards.of(ModBlocks.MOBILE_JET_ENGINE.get().asItem());
        double want = JetSize.SMALL.thrust() / JetSize.LARGE.thrust();
        if (Math.abs(small.stats().get(0).share() - want) > 1e-9 || small.stats().get(0).value() != MobileConfig.partsJetThrust() || small.sizes().size() != 3
                || !"card.jet.large".equals(small.sizes().get(2).name())) {
            h.fail("a small jet's thrust from the config, its bar against the large one's; Shift lists the three sizes: " + small);
            return;
        }
        PartCards.Card tank = PartCards.of(ModBlocks.MOBILE_FUEL_TANK.get().asItem());
        int cap = MobileConfig.fuelTankCapacity();
        if (tank.stats().get(0).value() != cap || tank.sizes().size() != 3 || tank.sizes().get(0).tiles() != 1 || tank.sizes().get(1).tiles() != 8
                || tank.sizes().get(2).tiles() != 27 || tank.sizes().get(2).value() != 27.0 * cap) {
            h.fail("a tank holds the config's mB a tile, growing 1, 8, 27 tiles: " + tank);
            return;
        }
        PartCards.Card wing = PartCards.of(ModBlocks.MOBILE_WING.get().asItem());
        PartCards.Size widest = wing.sizes().get(wing.sizes().size() - 1);
        if (widest.y() != 1 || widest.tiles() != 9 || wing.stats().get(0).value() != MobileConfig.partsWingLift()) {
            h.fail("a flat wing grows 3 x 1 x 3 at most with the config's lift: " + wing);
            return;
        }
        PartCards.Card engine = PartCards.of(ModBlocks.MOBILE_ENGINE.get().asItem());
        PartCards.Size biggest = engine.sizes().get(engine.sizes().size() - 1);
        if (biggest.tiles() != EngineBlock.CYLINDERS * EngineBlock.BANKS || biggest.value() != MobileConfig.partsEngineThrust() * biggest.tiles()) {
            h.fail("the engine grows to three cylinders by two banks, its thrust by its tiles: " + engine);
            return;
        }
        h.succeed();
    }
}
