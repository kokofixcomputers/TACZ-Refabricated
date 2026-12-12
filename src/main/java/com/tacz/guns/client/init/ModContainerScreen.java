package com.tacz.guns.client.init;

import com.tacz.guns.client.gui.GunSmithTableScreen;
import com.tacz.guns.client.gui.AmmoStorageScreen;
import com.tacz.guns.init.ModContainer;
import com.tacz.guns.inventory.AmmoStorageMenu;
import com.tacz.guns.inventory.GunSmithTableMenu;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screens.MenuScreens;

@Environment(EnvType.CLIENT)
public class ModContainerScreen {
    public static void registerScreens() {
        MenuScreens.register((net.minecraft.core.WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) net.minecraft.client.core.registries.BuiltInClientRegistries.MENU_SCREEN,
                GunSmithTableMenu.TYPE, GunSmithTableScreen::new);
        MenuScreens.register((net.minecraft.core.WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) net.minecraft.client.core.registries.BuiltInClientRegistries.MENU_SCREEN,
                ModContainer.AMMO_STORAGE_MENU, AmmoStorageScreen::new);
    }
}
