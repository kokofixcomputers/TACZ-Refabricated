package com.tacz.guns.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.Supplier;

/**
 * 26.x requires every Block/Item to carry its registry key in its Properties before construction.
 * Registration helpers set the pending id; constructors obtain pre-keyed Properties from here.
 */
public final class ModProps {
    private static final ThreadLocal<Identifier> PENDING = new ThreadLocal<>();

    private ModProps() {
    }

    public static <T> T withId(Identifier id, Supplier<T> factory) {
        Identifier old = PENDING.get();
        PENDING.set(id);
        try {
            return factory.get();
        } finally {
            if (old == null) PENDING.remove();
            else PENDING.set(old);
        }
    }

    public static BlockBehaviour.Properties block() {
        BlockBehaviour.Properties p = BlockBehaviour.Properties.of();
        Identifier id = PENDING.get();
        return id == null ? p : p.setId(ResourceKey.create(Registries.BLOCK, id));
    }

    public static Item.Properties item() {
        Item.Properties p = new Item.Properties();
        Identifier id = PENDING.get();
        return id == null ? p : p.setId(ResourceKey.create(Registries.ITEM, id));
    }

    public static Item.Properties blockItem() {
        Item.Properties p = item();
        return p.useBlockDescriptionPrefix();
    }
}
