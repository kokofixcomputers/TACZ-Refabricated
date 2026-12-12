package cn.sh1rocu.tacz.api.extension;


import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public interface IItem {
    default boolean tacz$onEntitySwing(ItemStack stack, LivingEntity entity) {
        return false;
    }

    // STAGE1: getCustomRenderer() removed (BuiltinItemRendererRegistry no longer exists in 26.x)
}
