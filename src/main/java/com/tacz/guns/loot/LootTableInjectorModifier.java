package com.tacz.guns.loot;

import com.tacz.guns.resource.CommonAssetsManager;
import com.tacz.guns.resource.pojo.data.loot.LootTableInjection;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.List;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
public class LootTableInjectorModifier {
    private static final Map<LootTable, Identifier> ID_CACHE = java.util.Collections.synchronizedMap(new WeakHashMap<>());

    /** Appends injected stacks after a table has rolled; 26.x loot tables stream into a Consumer instead of returning a list. */
    public static void doApply(LootContext context, LootTable table, Consumer<ItemStack> output) {
        CommonAssetsManager manager = CommonAssetsManager.getInstance();
        if (manager == null) {
            return;
        }
        Identifier lootTableId = ID_CACHE.get(table);
        if (lootTableId == null) {
            lootTableId = context.getLevel().getServer().reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE)
                    .listElements().filter(h -> h.value() == table).findFirst().map(h -> h.key().identifier()).orElse(null);
            if (lootTableId == null) {
                return;
            }
            ID_CACHE.put(table, lootTableId);
        }
        List<LootTableInjection> injections = manager.getLootTableInjections(lootTableId);
        for (LootTableInjection injection : injections) {
            injection.createStacks(context).forEach(output);
        }
    }
}
