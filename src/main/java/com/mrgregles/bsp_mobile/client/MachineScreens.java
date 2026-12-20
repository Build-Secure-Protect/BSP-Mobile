package com.mrgregles.bsp_mobile.client;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.registry.ModMenus;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Client wiring for the machines' screens (MB-60c onward): each menu type to its screen. */
@Mod.EventBusSubscriber(modid = BSPMobile.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MachineScreens {
    private MachineScreens() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModMenus.FIREBOX.get(), FireboxScreen::new);
            MenuScreens.register(ModMenus.COMBUSTOR.get(), CombustorScreen::new);
            MenuScreens.register(ModMenus.POWER_COUPLING.get(), PowerCouplingScreen::new);
            MenuScreens.register(ModMenus.DRIVE_COUPLING.get(), DriveCouplingScreen::new);
        });
    }
}
