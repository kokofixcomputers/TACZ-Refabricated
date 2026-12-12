package com.tacz.guns.compat.jrei.common;

import com.tacz.guns.crafting.AmmoStorageUpgradeRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;

public interface JREIConstants {
    int MAX_GUN_SHOW_COUNT = 60;

    /**
     * {@link AmmoStorageUpgradeRecipe} 继承自 {@link net.minecraft.world.item.crafting.CustomRecipe}，
     * 其 isSpecial() 返回 true。JEI 无法处理特殊配方（不会读取其布局与产物，导致无法通过物品检索到配方）。
     * 这里参照原版 JEI 内置插件对特殊配方的处理方式，将其展开为一个等价的、JEI 能够识别的 {@link ShapedRecipe}。
     */
    static RecipeHolder<CraftingRecipe> expandToShapedRecipe(net.minecraft.resources.Identifier id, AmmoStorageUpgradeRecipe recipe) {
        java.util.List<java.util.Optional<net.minecraft.world.item.crafting.Ingredient>> ingredients = new java.util.ArrayList<>();
        for (int slot = 0; slot < 9; slot++) {
            ingredients.add(java.util.Optional.of(net.minecraft.world.item.crafting.Ingredient.of(slot == 4 ? recipe.fromItem() : recipe.materialItem())));
        }
        var pattern = new net.minecraft.world.item.crafting.ShapedRecipePattern(3, 3, ingredients, java.util.Optional.empty());
        return new RecipeHolder<>(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, id),
                new ShapedRecipe(new net.minecraft.world.item.crafting.Recipe.CommonInfo(false),
                        new net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""),
                        pattern, new net.minecraft.world.item.ItemStackTemplate(recipe.toItem())));
    }
}
