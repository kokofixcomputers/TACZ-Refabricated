package com.tacz.guns.crafting;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 26.x clients no longer receive arbitrary recipes (only recipe-book displays), so the server sends all
 * gun smith table recipes through {@code ServerMessageSyncSmithRecipes}; this is the client-side store.
 */
public final class SmithRecipeCache {
    private static volatile Map<Identifier, GunSmithTableRecipe> recipes = Collections.emptyMap();

    private SmithRecipeCache() {
    }

    public static void set(Map<Identifier, GunSmithTableRecipe> map) {
        recipes = new LinkedHashMap<>(map);
    }

    public static Map<Identifier, GunSmithTableRecipe> all() {
        return recipes;
    }

    @Nullable
    public static GunSmithTableRecipe get(Identifier id) {
        return recipes.get(id);
    }
}
