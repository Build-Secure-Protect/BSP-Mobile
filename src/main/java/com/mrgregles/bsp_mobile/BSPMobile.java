package com.mrgregles.bsp_mobile;

import com.mojang.logging.LogUtils;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.construct.CoreService;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Entry point for BSP-Mobile: moving bases for the Build Secure Protect network. A Mobile Core turns the blocks around
 * it into a construct that drives, floats or flies, with every machine aboard still working. The moving blocks
 * themselves are Valkyrien Skies ships, reached only through {@link ValkyrienSkiesBridge}; everything else (the core,
 * the allowance, the rules aboard, damage, parts) lives in this mod's own packages and is wired up here.
 */
@Mod(BSPMobile.MODID)
public class BSPMobile {
    /** Mod id. Must match {@code mod_id} in gradle.properties and {@code modId} in mods.toml. */
    public static final String MODID = "bsp_mobile";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BSPMobile(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.SERVER, MobileConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, MobileClientConfig.SPEC);
        ModBlocks.register(context.getModEventBus());
        com.mrgregles.bsp_mobile.registry.ModSounds.register(context.getModEventBus());
        com.mrgregles.bsp_mobile.registry.ModParticles.register(context.getModEventBus());
        com.mrgregles.bsp_mobile.registry.ModMenus.register(context.getModEventBus()); // the machines' menus (MB-60c)
        context.getModEventBus().addListener(com.mrgregles.bsp_mobile.registry.Renames::onRegister);
        MobileNetwork.register();
        context.getModEventBus().addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            ValkyrienSkiesBridge.registerPhysics();
            com.mrgregles.bsp_mobile.compat.RegionGuard.registerFlag();
        }));
        MinecraftForge.EVENT_BUS.addListener(CoreService::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.construct.Turbulence::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.construct.Wreckage::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.construct.Constructs::onServerStopped);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.construct.Constructs::onLoggedOut);
        // first, to see what a blast would break before any protection; it changes nothing (D186)
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.HIGHEST, com.mrgregles.bsp_mobile.construct.DamageEvents::onDetonateFirst);
        // last, after every mod that protects blocks from a blast (BSP-Core's Fortify totems) has taken them out (MB-16b)
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, com.mrgregles.bsp_mobile.construct.DamageEvents::onDetonate);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.construct.DamageEvents::onProjectile);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.construct.HealthSync::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.construct.PartStates::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.construct.Losses::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.construct.BuildOverlay::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.registry.Renames::onChunkLoad);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.registry.Renames::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(ValkyrienSkiesBridge::onAddReloadListeners);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.construct.ConstructCache::onNeighbourNotify);
        MinecraftForge.EVENT_BUS.addListener(com.mrgregles.bsp_mobile.command.MobileCommands::register);
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            if (ValkyrienSkiesBridge.isPresent()) {
                LOGGER.info("BSP-Mobile: constructs run on Valkyrien Skies {}", ValkyrienSkiesBridge.version());
            } else {
                LOGGER.error("BSP-Mobile: Valkyrien Skies is not loaded; no construct can move");
            }
        });
    }
}
