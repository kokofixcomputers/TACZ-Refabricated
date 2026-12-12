package com.tacz.guns.api.client.other;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/**
 * 用来在收物品时，让其保持一段时间渲染的接口。
 * 26.x: the hand renderer is stateless (state objects are extracted per frame), and the "keep" feature was already
 * disabled upstream, so this is a plain implementation that reports the main-hand item.
 */
public interface KeepingItemRenderer {
    /**
     * 物品保持渲染的时间
     *
     * @param itemStack 保持的物品
     * @param timeMs    时间，单位毫秒
     */
    void keep(ItemStack itemStack, long timeMs);

    /**
     * 获取当前主手正在渲染的物品
     */
    ItemStack getCurrentItem();

    Impl INSTANCE = new Impl();

    static KeepingItemRenderer getRenderer() {
        return INSTANCE;
    }

    final class Impl implements KeepingItemRenderer {
        @Override
        public void keep(ItemStack itemStack, long timeMs) {
            // upstream: no-op in practice (call sites are commented out)
        }

        @Override
        public ItemStack getCurrentItem() {
            var player = Minecraft.getInstance().player;
            return player == null ? ItemStack.EMPTY : player.getMainHandItem();
        }
    }
}
