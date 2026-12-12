package com.tacz.guns.client.input;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** 26.x key mappings take a registered category object instead of a translation-key string. */
@Environment(EnvType.CLIENT)
public final class TaczKeyCategory {
    // Translation key is "key.category.tacz.tacz" (add to lang if the label should change).
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("tacz", "tacz"));

    private TaczKeyCategory() {
    }
}
