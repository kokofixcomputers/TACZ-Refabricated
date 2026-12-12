package com.tacz.guns.client.renderer.scope;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.RecordingBufferSource;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.tacz.guns.client.resource.pojo.display.attachment.ScopeLensConfig;
import com.tacz.guns.config.client.RenderConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;

/**
 * Local screen-space lens pass, run right after the first-person hand has been drawn.
 * <p>
 * 26.x port: there is no stencil buffer, so the ocular surface is drawn into its own mask target (depth-tested
 * against a copy of the hand depth) and the eye-box circle is tested in the shader. The reticle is held back while
 * the scope is recorded and drawn after the lens so that it is not distorted.
 */
@Environment(EnvType.CLIENT)
public final class ScopeLensRenderer {
    private static final RecordingBufferSource MASK = new RecordingBufferSource();
    private static final RecordingBufferSource RETICLE = new RecordingBufferSource();
    private static final SubmitNodeStorage MASK_NODES = new SubmitNodeStorage();
    private static final SubmitNodeStorage RETICLE_NODES = new SubmitNodeStorage();
    private static TextureTarget snapshot;
    private static TextureTarget mask;
    private static TextureTarget reticleLayer;
    private static Lens lens;

    private ScopeLensRenderer() {
    }

    public static void init() {
        ScopePasses.init();
    }

    /** Drop anything recorded by an interrupted frame. */
    public static void beginFrame() {
        if (lens != null) {
            lens = null;
            MASK.flush(new SubmitNodeStorage());
            RETICLE.flush(new SubmitNodeStorage());
        }
    }

    /**
     * Record the lens for this frame.
     *
     * @param eyeCenter      ocular centre in view space
     * @param eyeRadius      eye-box radius on the z = -90 plane
     * @param ocular         records the ocular geometry
     * @return the buffer the reticle must be drawn into, or null if the normal scope should be used
     */
    public static SbmBufferSource capture(ScopeLensConfig config, Vector3f eyeCenter, float eyeRadius,
                                          Consumer<SbmBufferSource> ocular) {
        if (config == null || eyeRadius <= 0.001f) return null;
        beginFrame();
        ocular.accept(MASK);

        Minecraft mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        int width = mc.gameRenderer.mainRenderTarget().width;
        int height = mc.gameRenderer.mainRenderTarget().height;
        float p11 = (float) (1.0 / Math.tan(Math.toRadians(camera.hudFov) / 2.0));
        float p00 = p11 * height / width;

        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewStack());
        float[] bounds = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        Vector4f point = new Vector4f();
        MASK.forEachPosition((x, y, z) -> {
            modelView.transform(point.set(x, y, z, 1));
            if (point.z >= -0.0001f) return;
            float u = 0.5f + 0.5f * point.x * p00 / -point.z;
            float v = 0.5f + 0.5f * point.y * p11 / -point.z;
            bounds[0] = Math.min(bounds[0], u);
            bounds[1] = Math.min(bounds[1], v);
            bounds[2] = Math.max(bounds[2], u);
            bounds[3] = Math.max(bounds[3], v);
        });
        lens = new Lens(config, bounds,
                (0.5f + 0.5f * eyeCenter.x() * 16 * p00) * width,
                (0.5f + 0.5f * eyeCenter.y() * 16 * p11) * height,
                eyeRadius / 90f * p11 * 0.5f * height);
        if (bounds[2] - bounds[0] <= 0.00001f || bounds[3] - bounds[1] <= 0.00001f) {
            beginFrame();
            return null;
        }
        return RETICLE;
    }

    /** Called after the hand pass, while the view rotation is still on the model-view stack. */
    public static void render(GpuTextureView handDepth) {
        if (lens == null) return;
        Lens current = lens;
        lens = null;
        var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        int width = main.width;
        int height = main.height;
        var depthFormat = handDepth.texture().getFormat();
        if (snapshot == null) {
            snapshot = new TextureTarget("TACZ scope scene", width, height, GpuFormat.RGBA8_UNORM, null);
            mask = new TextureTarget("TACZ scope mask", width, height, GpuFormat.RGBA8_UNORM, depthFormat);
            reticleLayer = new TextureTarget("TACZ scope reticle", width, height, GpuFormat.RGBA8_UNORM, depthFormat);
        } else if (snapshot.width != width || snapshot.height != height) {
            snapshot.resize(width, height);
            mask.resize(width, height);
            reticleLayer.resize(width, height);
        }
        snapshot.copyColorFrom(main);

        // (new Vector4f() would be opaque: w defaults to 1)
        encoder.clearColorTexture(mask.getColorTexture(), new Vector4f(0, 0, 0, 0));
        encoder.copyTextureToTexture(handDepth.texture(), mask.getDepthTexture(), 0, 0, 0, 0, 0, width, height);
        MASK.flush(MASK_NODES);
        drawNodes(MASK_NODES, mask.getColorTextureView(), mask.getDepthTextureView());

        ScopeLensConfig config = current.config;
        float[] bounds = current.bounds;
        boolean opticalLens = RenderConfig.EXPERIMENTAL_SCOPE_LENS.get();
        ScopeLensContour.Lookup contour = opticalLens && config.hasEdgeEffects()
                ? ScopeLensContour.prepare(mask.getColorTextureView(), width, height, bounds[0], bounds[1], bounds[2], bounds[3])
                : null;

        if (opticalLens) {
            ScopeVisionMode mode = config.getVisionMode();
            if (mode.isThermal() && !RenderConfig.SCOPE_THERMAL_ENABLE.get()) mode = ScopeVisionMode.NORMAL;
            GpuTextureView heat = ScopeThermalRenderer.mask(width, height);
            int tint = config.getTint();
            float strength = config.getTintStrength();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                var data = Std140Builder.onStack(stack, 160)
                        .putVec2(width, height)
                        .putVec2((bounds[0] + bounds[2]) * 0.5f, (bounds[1] + bounds[3]) * 0.5f)
                        .putVec2((bounds[2] - bounds[0]) * 0.5f, (bounds[3] - bounds[1]) * 0.5f)
                        .putVec2(contour == null ? 1 : contour.mapWidth(), contour == null ? 1 : contour.mapHeight())
                        .putVec4(contour == null ? 0 : contour.x(), contour == null ? 0 : contour.y(),
                                contour == null ? 1 : contour.width(), contour == null ? 1 : contour.height())
                        .putVec4(1 + (((tint >> 16) & 0xFF) / 255f - 1) * strength,
                                1 + (((tint >> 8) & 0xFF) / 255f - 1) * strength,
                                1 + ((tint & 0xFF) / 255f - 1) * strength, 1)
                        .putVec2(current.eyeX, current.eyeY)
                        .putFloat(current.eyeRadius)
                        .putFloat(config.getDistortion())
                        .putFloat(config.getAberration())
                        .putFloat(config.getEdgeWidth())
                        .putFloat(config.getVignetteStrength())
                        .putFloat(config.getVignetteWidth())
                        .putFloat(config.getVisionGain())
                        .putFloat(config.getVisionNoise())
                        .putFloat((Util.getMillis() % 60000L) / 1000f)
                        .putInt(contour != null ? 1 : 0)
                        .putInt(mode.ordinal())
                        .putInt(heat != null ? 1 : 0);
                ScopePasses.draw(ScopePasses.LENS, main.getColorTextureView(), data.get(),
                        snapshot.getColorTextureView(),
                        heat != null ? heat : snapshot.getColorTextureView(),
                        contour != null ? contour.texture() : mask.getColorTextureView(),
                        mask.getColorTextureView());
            }
        }

        // Reticle and readouts keep their original geometry and colours, on top of the lens.
        encoder.clearColorTexture(reticleLayer.getColorTexture(), new Vector4f(0, 0, 0, 0));
        encoder.copyTextureToTexture(handDepth.texture(), reticleLayer.getDepthTexture(), 0, 0, 0, 0, 0, width, height);
        RETICLE.flush(RETICLE_NODES);
        drawNodes(RETICLE_NODES, reticleLayer.getColorTextureView(), reticleLayer.getDepthTextureView());
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var data = Std140Builder.onStack(stack, 16)
                    .putVec2(current.eyeX, current.eyeY)
                    .putFloat(current.eyeRadius);
            ScopePasses.draw(ScopePasses.RETICLE, main.getColorTextureView(), data.get(),
                    reticleLayer.getColorTextureView(), mask.getColorTextureView());
        }
    }

    static void drawNodes(SubmitNodeStorage nodes, GpuTextureView color, GpuTextureView depth) {
        FeatureRenderDispatcher dispatcher = Minecraft.getInstance().gameRenderer.featureRenderDispatcher();
        try (FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(nodes)) {
            if (!frame.isEmpty()) {
                try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                        .createRenderPass(() -> "TACZ scope geometry", net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH,
                                color, Optional.empty(), depth, OptionalDouble.empty())) {
                    RenderSystem.bindDefaultUniforms(pass);
                    FeatureRenderDispatcher.renderAllFeatures(pass, frame);
                }
            }
        }
    }

    private record Lens(ScopeLensConfig config, float[] bounds, float eyeX, float eyeY, float eyeRadius) {
    }
}
