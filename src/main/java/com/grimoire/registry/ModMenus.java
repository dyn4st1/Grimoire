package com.grimoire.registry;

import com.grimoire.GrimoireMod;
import com.grimoire.equipment.MagicEquipmentMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, GrimoireMod.MOD_ID);

    public static final RegistryObject<MenuType<MagicEquipmentMenu>> MAGIC_EQUIPMENT_MENU =
            MENUS.register("magic_equipment", () -> IForgeMenuType.create(MagicEquipmentMenu::new));

    private ModMenus() {}

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
