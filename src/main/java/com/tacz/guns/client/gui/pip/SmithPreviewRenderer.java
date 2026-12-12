package com.tacz.guns.client.gui.pip;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/** Draws the smith table output (gun / attachment / ammo) as a real rotating 3D model into an off-screen texture. */
@Environment(EnvType.CLIENT)
public class SmithPreviewRenderer extends PictureInPictureRenderer<SmithPreviewRenderState> {
    @Override
    public Class<SmithPreviewRenderState> getRenderStateClass() {
        return SmithPreviewRenderState.class;
    }

    @Override
    protected void renderToTexture(SmithPreviewRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        Minecraft mc = Minecraft.getInstance();
        poseStack.scale(1.0F, -1.0F, -1.0F);
        poseStack.rotate(Axis.XP.rotationDegrees(state.pitch()));
        poseStack.rotate(Axis.YP.rotationDegrees(state.yaw()));
        ItemStackRenderState render = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(render, state.stack(), ItemDisplayContext.FIXED, mc.level, null, 0);
        mc.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
        render.submit(poseStack, collector, 15728880, OverlayTexture.NO_OVERLAY, 0);
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected String getTextureLabel() {
        return "tacz_smith_preview";
    }
}
