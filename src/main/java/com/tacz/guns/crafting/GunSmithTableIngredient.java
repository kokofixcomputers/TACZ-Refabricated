package com.tacz.guns.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.Ingredient;

public class GunSmithTableIngredient {
    /**
     * Gun packs write custom ingredients as {@code {"type": "tacz:nbt", ...}}; Fabric only looks at
     * {@code "fabric:type"}, so copy the key over before decoding (the old RecipeManager mixin did this).
     */
    public static final Codec<Ingredient> INGREDIENT_CODEC = Codec.of(Ingredient.CODEC, new com.mojang.serialization.Decoder<>() {
        @Override
        public <T> com.mojang.serialization.DataResult<com.mojang.datafixers.util.Pair<Ingredient, T>> decode(com.mojang.serialization.DynamicOps<T> ops, T input) {
            T value = input;
            var map = ops.getMap(input).result().orElse(null);
            if (map != null && map.get("type") != null && map.get("fabric:type") == null) {
                value = ops.mergeToMap(input, ops.createString("fabric:type"), map.get("type")).result().orElse(input);
            }
            return Ingredient.CODEC.decode(ops, value);
        }
    });

    public static final Codec<GunSmithTableIngredient> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            INGREDIENT_CODEC.fieldOf("item").forGetter(GunSmithTableIngredient::getIngredient),
            Codec.INT.optionalFieldOf("count", 1).forGetter(GunSmithTableIngredient::getCount)
    ).apply(instance, GunSmithTableIngredient::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, GunSmithTableIngredient> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, GunSmithTableIngredient::getIngredient,
            ByteBufCodecs.INT, GunSmithTableIngredient::getCount,
            GunSmithTableIngredient::new
    );

    private final Ingredient ingredient;
    private final int count;

    public GunSmithTableIngredient(Ingredient ingredient, int count) {
        this.ingredient = ingredient;
        this.count = count;
    }

    public Ingredient getIngredient() {
        return ingredient;
    }

    public int getCount() {
        return count;
    }
}