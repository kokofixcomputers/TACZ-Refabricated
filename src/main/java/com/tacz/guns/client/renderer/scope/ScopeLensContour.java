package com.tacz.guns.client.renderer.scope;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.lwjgl.system.MemoryStack;

/**
 * GPU distance-to-ocular-boundary lookup (jump flood), used for the lens edge distortion and vignette.
 */
@Environment(EnvType.CLIENT)
final class ScopeLensContour {
    private static final int MAX_SIZE = 512;
    private static final TextureTarget[] TARGETS = new TextureTarget[2];

    private ScopeLensContour() {
    }

    static Lookup prepare(GpuTextureView ocularMask, int screenWidth, int screenHeight,
                          float minU, float minV, float maxU, float maxV) {
        // Padding supplies exterior seeds without treating the screen edge as lens geometry.
        int x = (int) Math.max(0, Math.min(screenWidth, Math.floor((double) minU * screenWidth) - 2));
        int y = (int) Math.max(0, Math.min(screenHeight, Math.floor((double) minV * screenHeight) - 2));
        int right = (int) Math.max(0, Math.min(screenWidth, Math.ceil((double) maxU * screenWidth) + 2));
        int top = (int) Math.max(0, Math.min(screenHeight, Math.ceil((double) maxV * screenHeight) + 2));
        int width = right - x;
        int height = top - y;
        if (width <= 0 || height <= 0) return null;
        float scale = Math.min(1f, (float) MAX_SIZE / Math.max(width, height));
        int mapWidth = Math.min(MAX_SIZE, Math.max(1, (int) Math.ceil(width * scale)));
        int mapHeight = Math.min(MAX_SIZE, Math.max(1, (int) Math.ceil(height * scale)));
        for (int i = 0; i < TARGETS.length; i++) {
            if (TARGETS[i] == null) {
                TARGETS[i] = new TextureTarget("TACZ scope contour", MAX_SIZE, MAX_SIZE, GpuFormat.RGBA8_UNORM, null);
            }
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            var data = Std140Builder.onStack(stack, 48)
                    .putVec2(screenWidth, screenHeight)
                    .putVec2(mapWidth, mapHeight)
                    .putVec4(x, y, width, height);
            ScopePasses.draw(ScopePasses.SEED, TARGETS[0].getColorTextureView(), data.get(), ocularMask);
        }
        int source = 0;
        for (int step = Integer.highestOneBit(Math.max(mapWidth, mapHeight) - 1); step > 0; step >>= 1) {
            flood(source, 1 - source, mapWidth, mapHeight, width, height, step);
            source = 1 - source;
        }
        // JFA+1 reduces errors where several edges/corners compete for the nearest seed.
        flood(source, 1 - source, mapWidth, mapHeight, width, height, 1);
        source = 1 - source;
        return new Lookup(TARGETS[source].getColorTextureView(), x, y, width, height, mapWidth, mapHeight);
    }

    private static void flood(int source, int destination, int width, int height,
                              int pixelWidth, int pixelHeight, int step) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var data = Std140Builder.onStack(stack, 32)
                    .putVec2(width, height)
                    .putVec2((float) pixelWidth / width, (float) pixelHeight / height)
                    .putInt(step);
            ScopePasses.draw(ScopePasses.DISTANCE, TARGETS[destination].getColorTextureView(), data.get(),
                    TARGETS[source].getColorTextureView());
        }
    }

    record Lookup(GpuTextureView texture, int x, int y, int width, int height, int mapWidth, int mapHeight) {
    }
}
