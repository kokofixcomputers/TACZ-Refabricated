package com.tacz.guns.client.util;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.commands.arguments.ValidationWrapper;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.flag.FeatureFlags;
import cn.sh1rocu.tacz.TaCZFabric;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;

public final class ClientRegistryAccess {
    private ClientRegistryAccess() {
    }

    public static HolderLookup.Provider registries() {
        var level = Minecraft.getInstance().level;
        return level == null ? TaCZFabric.VANILLA_ACCESS : level.registryAccess();
    }

    /** Parses {@code /particle}-style text; 26.4 made vanilla's {@code readParticle} private. */
    public static ParticleOptions parseParticle(String text) throws CommandSyntaxException {
        return ParticleArgument.INSTANCE.parse(new StringReader(text), new ParseContext.Simple(
                PermissionSet.NO_PERMISSIONS, registries(), FeatureFlags.DEFAULT_FLAGS, ValidationWrapper.Provider.IMMEDIATE));
    }
}
