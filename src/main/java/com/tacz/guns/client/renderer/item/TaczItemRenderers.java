package com.tacz.guns.client.renderer.item;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.renderer.GeoItemRenderers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.init.ModItems;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Replaces the old per-item {@code getCustomRenderer()} BEWLR: maps each TACZ item to the object that draws it, for
 * both the held (first-person) path via {@link GeoItemRenderers} and the generic item path via {@link GeoItemModel}.
 */
@Environment(EnvType.CLIENT)
public final class TaczItemRenderers {
    @FunctionalInterface
    public interface ItemDraw {
        void draw(ItemStack stack, ItemDisplayContext ctx, PoseStack poseStack, SbmBufferSource buffer, int light, int overlay);
    }

    private static final Map<Item, ItemDraw> DRAWS = new HashMap<>();

    private TaczItemRenderers() {
    }

    public static ItemDraw get(Item item) {
        return DRAWS.get(item);
    }

    public static void register() {
        // Guns: one renderer instance per item (each owns its animation state machine, like the old getCustomRenderer()).
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof AbstractGunItem) {
                GunItemRendererWrapper renderer = new GunItemRendererWrapper();
                GeoItemRenderers.register(item, renderer);
                DRAWS.put(item, renderer::renderByItem);
            }
        }
        AmmoItemRenderer ammo = new AmmoItemRenderer();
        DRAWS.put(ModItems.AMMO, ammo::renderByItem);
        AttachmentItemRenderer attachment = new AttachmentItemRenderer();
        DRAWS.put(ModItems.ATTACHMENT, attachment::renderByItem);
        GunSmithTableItemRenderer table = new GunSmithTableItemRenderer();
        for (Item item : new Item[]{ModItems.GUN_SMITH_TABLE, ModItems.WORKBENCH_111, ModItems.WORKBENCH_211, ModItems.WORKBENCH_121}) {
            DRAWS.put(item, table::renderByItem);
        }
    }

    /**
     * Replacement for the removed {@code ItemRenderer.renderStatic}: TACZ items go through their geo renderer into
     * {@code buffer}; everything else is resolved through the vanilla item model pipeline and submitted to the
     * collector of the block entity being rendered.
     */
    public static void renderStatic(ItemStack stack, ItemDisplayContext ctx, int light, int overlay, PoseStack poseStack,
                                    SbmBufferSource buffer, net.minecraft.world.level.Level level, int seed) {
        ItemDraw draw = get(stack.getItem());
        if (draw != null) {
            // The old ItemRenderer applied the item model's display transform and translate(-0.5) before the custom
            // renderer; do the same here (only the attachment model has a "fixed" transform).
            poseStack.pushPose();
            if (ctx == ItemDisplayContext.FIXED && stack.getItem() == ModItems.ATTACHMENT) {
                poseStack.rotate(com.mojang.math.Axis.YP.rotationDegrees(180));
            }
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            draw.draw(stack, ctx, poseStack, buffer, light, overlay);
            poseStack.popPose();
            return;
        }
        var collector = com.tacz.guns.client.renderer.block.TaczBlockEntityRenderer.currentCollector();
        if (collector == null) {
            return;
        }
        var state = new net.minecraft.client.renderer.item.ItemStackRenderState();
        net.minecraft.client.Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, stack, ctx, level, null, seed);
        state.submit(poseStack, collector, light, overlay, 0);
    }
}
