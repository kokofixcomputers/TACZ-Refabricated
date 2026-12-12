package com.tacz.guns.client.gui.pip;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/** State for the rotating 3D item preview in the gun smith table screen. */
@Environment(EnvType.CLIENT)
public record SmithPreviewRenderState(ItemStack stack, int x0, int y0, int x1, int y1, float scale, float yaw, float pitch,
                                      Matrix3x2f poseMatrix, @Nullable ScreenRectangle scissorArea) implements PictureInPictureRenderState {
    @Override
    public Matrix3x2fc pose() {
        return poseMatrix;
    }

    @Override
    public @Nullable ScreenRectangle bounds() {
        return PictureInPictureRenderState.getBounds(x0, y0, x1, y1, poseMatrix, scissorArea);
    }
}
