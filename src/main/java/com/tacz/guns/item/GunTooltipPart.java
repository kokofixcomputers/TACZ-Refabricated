package com.tacz.guns.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public enum GunTooltipPart {
    DESCRIPTION,
    AMMO_INFO,
    BASE_INFO,
    EXTRA_DAMAGE_INFO,
    UPGRADES_TIP,
    PACK_INFO;

    private final int mask = 1 << this.ordinal();

    public int getMask() {
        return this.mask;
    }

    public static int getHideFlags(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.contains("HideFlags")) {
            return tag.getIntOr("HideFlags", 0);
        }
        return /*stack.getItem().getDefaultTooltipHideFlags(stack)*/ 0;
    }

    public static void setHideFlags(ItemStack stack, int mask) {
        boolean hideAll = (mask & 1) == 1;
        java.util.LinkedHashSet<net.minecraft.core.component.DataComponentType<?>> hidden = new java.util.LinkedHashSet<>();
        // "additional tooltip" in 1.21.1 covered the data components' own lines; hide the ones TACZ items carry.
        if ((mask & 2) == 2) {
            hidden.add(DataComponents.ATTRIBUTE_MODIFIERS);
            hidden.add(DataComponents.ENCHANTMENTS);
            hidden.add(DataComponents.UNBREAKABLE);
        }
        if (hideAll || !hidden.isEmpty()) {
            stack.set(DataComponents.TOOLTIP_DISPLAY, new net.minecraft.world.item.component.TooltipDisplay(true, hideAll, hidden));
        }
    }
}
