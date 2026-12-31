package com.aamoreadditions.menu;

import com.aamoreadditions.AAMoreAdditions;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, AAMoreAdditions.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<AlloyFurnaceMenu>> ALLOY_FURNACE =
            MENUS.register("alloyfurnace", () -> IMenuTypeExtension.create(AlloyFurnaceMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<CasingCrossMenu>> CASING_CROSS =
            MENUS.register("compact_empowerer", () -> IMenuTypeExtension.create(CasingCrossMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<ItemLaserRelayMenu>> ITEM_LASER_RELAY =
            MENUS.register("item_laser_relay", () -> IMenuTypeExtension.create(ItemLaserRelayMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<AdvancedItemLaserRelayMenu>> ADVANCED_ITEM_LASER_RELAY_P2P =
            MENUS.register("advanced_item_laser_relay_p2p", () -> IMenuTypeExtension.create(AdvancedItemLaserRelayMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<EnergyLaserRelayMenu>> ENERGY_LASER_RELAY =
            MENUS.register("energy_laser_relay", () -> IMenuTypeExtension.create(EnergyLaserRelayMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<FluidLaserRelayMenu>> FLUID_LASER_RELAY =
            MENUS.register("fluid_laser_relay", () -> IMenuTypeExtension.create(FluidLaserRelayMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<UniversalLaserRelayMenu>> UNIVERSAL_LASER_RELAY =
            MENUS.register("universal_laser_relay", () -> IMenuTypeExtension.create(UniversalLaserRelayMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<UniversalPhantomfaceMenu>> UNIVERSAL_PHANTOMFACE =
            MENUS.register("phantomface_universal", () -> IMenuTypeExtension.create(UniversalPhantomfaceMenu::fromNetwork));

    private ModMenus() {}

    public static void register(IEventBus bus) { MENUS.register(bus); }
}
