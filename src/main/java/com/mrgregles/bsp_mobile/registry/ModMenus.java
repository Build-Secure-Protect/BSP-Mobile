package com.mrgregles.bsp_mobile.registry;

import com.mrgregles.bsp_mobile.BSPMobile;
import com.mrgregles.bsp_mobile.construct.FireboxMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The machines' menus (MB-60c onward): screens with slots, opened from the server. */
public final class ModMenus {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, BSPMobile.MODID);

    public static final RegistryObject<MenuType<FireboxMenu>> FIREBOX = MENUS.register("mobile_firebox", () -> IForgeMenuType.create(FireboxMenu::new));
    public static final RegistryObject<MenuType<com.mrgregles.bsp_mobile.construct.CombustorMenu>> COMBUSTOR = MENUS.register("mobile_combustor",
            () -> IForgeMenuType.create(com.mrgregles.bsp_mobile.construct.CombustorMenu::new));
    public static final RegistryObject<MenuType<com.mrgregles.bsp_mobile.construct.DriveCouplingMenu>> DRIVE_COUPLING = MENUS.register("mobile_drive_coupling",
            () -> IForgeMenuType.create(com.mrgregles.bsp_mobile.construct.DriveCouplingMenu::new));
    public static final RegistryObject<MenuType<com.mrgregles.bsp_mobile.construct.PowerCouplingMenu>> POWER_COUPLING = MENUS.register("mobile_power_coupling",
            () -> IForgeMenuType.create(com.mrgregles.bsp_mobile.construct.PowerCouplingMenu::new));

    private ModMenus() {}

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
    }
}
