package com.tacz.guns.crafting;

import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * 工作台配方序列化器 (RecipeSerializer is a record in 26.x)
 */
public final class GunSmithTableSerializer {
    public static final RecipeSerializer<GunSmithTableRecipe> INSTANCE =
            new RecipeSerializer<>(GunSmithTableRecipe.CODEC, GunSmithTableRecipe.STREAM_CODEC);

    private GunSmithTableSerializer() {
    }
}
