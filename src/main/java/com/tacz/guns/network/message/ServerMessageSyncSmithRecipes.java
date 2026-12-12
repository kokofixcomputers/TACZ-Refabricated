package com.tacz.guns.network.message;

import com.tacz.guns.GunMod;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.crafting.SmithRecipeCache;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.Map;

/** Replaces vanilla's pre-26.x "all recipes are synced" behaviour for gun smith table recipes. */
public record ServerMessageSyncSmithRecipes(Map<Identifier, GunSmithTableRecipe> recipes) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ServerMessageSyncSmithRecipes> TYPE = new CustomPacketPayload.Type<>(
            Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "server_sync_smith_recipes"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ServerMessageSyncSmithRecipes> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public @NotNull ServerMessageSyncSmithRecipes decode(RegistryFriendlyByteBuf buf) {
            int size = buf.readVarInt();
            Map<Identifier, GunSmithTableRecipe> map = new LinkedHashMap<>();
            for (int i = 0; i < size; i++) {
                Identifier id = buf.readIdentifier();
                map.put(id, GunSmithTableRecipe.STREAM_CODEC.decode(buf));
            }
            return new ServerMessageSyncSmithRecipes(map);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, ServerMessageSyncSmithRecipes message) {
            buf.writeVarInt(message.recipes.size());
            message.recipes.forEach((id, recipe) -> {
                buf.writeIdentifier(id);
                GunSmithTableRecipe.STREAM_CODEC.encode(buf, recipe);
            });
        }
    };

    @Override
    public @NotNull CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @Environment(EnvType.CLIENT)
    public static void handle(ServerMessageSyncSmithRecipes message, ClientPlayNetworking.Context context) {
        context.client().execute(() -> {
            var level = context.client().level;
            if (level != null) {
                message.recipes.values().forEach(recipe -> recipe.init(level.registryAccess()));
            }
            SmithRecipeCache.set(message.recipes);
        });
    }
}
