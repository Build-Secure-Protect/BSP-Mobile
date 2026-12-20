package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.registry.ModBlocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

/** Client-only wiring: the core's ring renderer and the jet engines' fan renderer. */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    /**
     * The channel colours (MB-15b, Look A of tools/preview/controls_concepts.html): a part's band (an engine's, a jet's)
     * or a balloon's fabric takes its channel's colour, its own colour while it answers the helm; a throttle's and a
     * receiver's plate always show theirs, the receiver's dimmed while unpowered.
     */
    @SubscribeEvent
    public static void onBlockColours(net.minecraftforge.client.event.RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> partColour(state, level, pos, 0xFFD23A), ModBlocks.MOBILE_ENGINE.get());
        event.register((state, level, pos, tint) -> partColour(state, level, pos, 0xB58CFF), ModBlocks.MOBILE_BALLOON.get());
        event.register((state, level, pos, tint) -> partColour(state, level, pos, 0xFFFFFF), ModBlocks.MOBILE_FLAP.get(), // the flap's hinge (MB-40d, D270)
                ModBlocks.MOBILE_FLAP_T2.get(), ModBlocks.MOBILE_FLAP_T3.get(), ModBlocks.MOBILE_FLAP_T4.get()); // and the tiers' (MB-40j, D381)
        event.register((state, level, pos, tint) -> partColour(state, level, pos, 0xB58CFF), ModBlocks.MOBILE_BALLOON_T2.get()); // the T2's bands (MB-40f, D361)
        event.register((state, level, pos, tint) -> partColour(state, level, pos, 0xB58CFF), ModBlocks.MOBILE_RIGID_CELL_T2.get(), ModBlocks.MOBILE_RIGID_CELL_T3.get()); // the cell's bands (MB-40g, D367)
        event.register((state, level, pos, tint) -> partColour(state, level, pos, 0x19D3B0), ModBlocks.MOBILE_JET_ENGINE.get(), ModBlocks.MOBILE_JET_ENGINE_MEDIUM.get(),
                ModBlocks.MOBILE_JET_ENGINE_LARGE.get(), ModBlocks.MOBILE_JET_ENGINE_MEDIUM_PART.get(), ModBlocks.MOBILE_JET_ENGINE_LARGE_PART.get(),
                ModBlocks.MOBILE_SMALL_JET_T4.get()); // the Small Jet T4 (MB-30c)
        event.register((state, level, pos, tint) -> com.mrgregles.bsp_mobile.construct.Channels.colour(state.getValue(com.mrgregles.bsp_mobile.construct.Channels.CONTROL_CHANNEL)),
                ModBlocks.MOBILE_THROTTLE.get(), ModBlocks.RENAMED_THROTTLE.get(), ModBlocks.MOBILE_THROTTLE_T2.get(), ModBlocks.MOBILE_THROTTLE_T3.get(),
                ModBlocks.MOBILE_THROTTLE_T4.get());
        // the Dual Throttle's two plates (MB-50d): tint 0 the left lever's channel, tint 2 the right's, from its block entity
        event.register((state, level, pos, tint) -> level != null && pos != null
                        && level.getBlockEntity(pos) instanceof com.mrgregles.bsp_mobile.construct.DualThrottleBlockEntity be
                        ? com.mrgregles.bsp_mobile.construct.Channels.colour(be.channel(tint == 2 ? 1 : 0)) : 0xF9FFFE,
                ModBlocks.DUAL_THROTTLES.stream().map(RegistryObject::get).toArray(net.minecraft.world.level.block.Block[]::new));
        event.register((state, level, pos, tint) -> {
            int c = com.mrgregles.bsp_mobile.construct.Channels.colour(state.getValue(com.mrgregles.bsp_mobile.construct.Channels.CONTROL_CHANNEL));
            return state.getValue(com.mrgregles.bsp_mobile.construct.ChannelBlock.POWER) > 0 ? c : dim(c);
        }, ModBlocks.MOBILE_CHANNEL_RECEIVER.get());
    }

    @SubscribeEvent
    public static void onItemColours(net.minecraftforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> 0xFFD23A, ModBlocks.MOBILE_ENGINE.get());
        event.register((stack, tint) -> 0xB58CFF, ModBlocks.MOBILE_BALLOON.get());
        event.register((stack, tint) -> 0xFFFFFF, ModBlocks.MOBILE_FLAP.get(), ModBlocks.MOBILE_FLAP_T2.get(), ModBlocks.MOBILE_FLAP_T3.get(), ModBlocks.MOBILE_FLAP_T4.get());
        event.register((stack, tint) -> 0xB58CFF, ModBlocks.MOBILE_BALLOON_T2.get());
        event.register((stack, tint) -> 0xB58CFF, ModBlocks.MOBILE_RIGID_CELL_T2.get(), ModBlocks.MOBILE_RIGID_CELL_T3.get());
        event.register((stack, tint) -> 0x19D3B0, ModBlocks.MOBILE_JET_ENGINE.get(), ModBlocks.MOBILE_JET_ENGINE_MEDIUM.get(), ModBlocks.MOBILE_JET_ENGINE_LARGE.get(),
                ModBlocks.MOBILE_SMALL_JET_T4.get()); // the Small Jet T4 (MB-30c)
        event.register((stack, tint) -> 0xF9FFFE, ModBlocks.MOBILE_THROTTLE.get(), ModBlocks.MOBILE_CHANNEL_RECEIVER.get());
        event.register((stack, tint) -> 0xF9FFFE, ModBlocks.MOBILE_THROTTLE_T2.get(), ModBlocks.MOBILE_THROTTLE_T3.get(), ModBlocks.MOBILE_THROTTLE_T4.get()); // MB-50c
        event.register((stack, tint) -> 0xF9FFFE, ModBlocks.DUAL_THROTTLES.stream().map(RegistryObject::get).toArray(net.minecraft.world.level.ItemLike[]::new)); // MB-50d
        // the wrench's first screen pixel (tint 1, from T3) shows the dye of the channel it last set (DS54)
        event.register((stack, tint) -> {
            int ch = com.mrgregles.bsp_mobile.construct.EngineersWrenchItem.lastChannel(stack);
            return tint == 1 && ch >= 0 && ch < 16 ? com.mrgregles.bsp_mobile.construct.Channels.colour(ch) : 0xFFFFFF;
        }, ModBlocks.ENGINEERS_WRENCHES.stream().map(RegistryObject::get).toArray(net.minecraft.world.level.ItemLike[]::new));
    }

    /** A part's channel colour, its own for the helm's; a jet filler asks its controller. */
    private static int partColour(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.BlockAndTintGetter level,
                                  net.minecraft.core.BlockPos pos, int own) {
        net.minecraft.world.level.block.state.BlockState s = state;
        if (state.getBlock() instanceof com.mrgregles.bsp_mobile.construct.JetPartBlock part && level != null && pos != null) {
            s = level.getBlockState(part.controllerPos(pos, state));
        }
        int ch = com.mrgregles.bsp_mobile.construct.Channels.of(level, pos, s); // a grown part's from its block entity (MB-17c)
        return ch < 0 ? own : com.mrgregles.bsp_mobile.construct.Channels.colour(ch);
    }

    private static int dim(int rgb) {
        return ((rgb >> 16 & 0xFF) * 2 / 5) << 16 | ((rgb >> 8 & 0xFF) * 2 / 5) << 8 | (rgb & 0xFF) * 2 / 5;
    }

    /** A resource reload may bring the design's damage overlays: look for them again (MB-18a). */
    /** The Helm HUD (MB-19e, DS46), above the chat line. */
    @SubscribeEvent
    public static void onGuiOverlays(net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) {
        event.registerAbove(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CHAT_PANEL.id(), "helm_hud", HelmHudOverlay::render);
    }

    @SubscribeEvent
    public static void onReloadListeners(net.minecraftforge.client.event.RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
            DamageOverlayRenderer.forget();
            Ui.forget(); // the font may have changed: fitted strings are worked out again
        });
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.MOBILE_CORE_ENTITY.get(), MobileCoreRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.MOBILE_JET_ENTITY.get(), JetRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.MOBILE_DUAL_THROTTLE_ENTITY.get(), DualThrottleRenderer::new); // MB-50d
    }

    /** The throttle's handle and lamp models, for the Dual Throttle's renderer (MB-50d). */
    @SubscribeEvent
    public static void onModels(net.minecraftforge.client.event.ModelEvent.RegisterAdditional event) {
        DualThrottleRenderer.models().forEach(event::register);
    }
}
