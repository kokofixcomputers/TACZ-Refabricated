package com.tacz.guns.client.renderer.block;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.RecordingBufferSource;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Port shim: 1.21.1 block entity renderers drew immediately into a MultiBufferSource. In 26.x rendering is split
 * into extract (copy state) and submit (record draw commands). This base keeps the original
 * {@code render(blockEntity, partialTick, poseStack, buffer, light, overlay)} bodies working by recording the
 * CPU-transformed vertices and replaying them through {@link SubmitNodeCollector#submitCustomGeometry}.
 */
public abstract class TaczBlockEntityRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, TaczBlockEntityRenderer.State<T>> {
    public static class State<T extends BlockEntity> extends BlockEntityRenderState {
        public T blockEntity;
        public float partialTick;
    }

    private static SubmitNodeCollector CURRENT;

    /** The collector of the block entity currently being submitted (render thread only), or null. */
    public static SubmitNodeCollector currentCollector() {
        return CURRENT;
    }

    @Override
    public State<T> createRenderState() {
        return new State<>();
    }

    @Override
    public void extractRenderState(T blockEntity, State<T> state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.blockEntity = blockEntity;
        state.partialTick = partialTicks;
    }

    @Override
    public void submit(State<T> state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.blockEntity == null) {
            return;
        }
        RecordingBufferSource source = new RecordingBufferSource();
        SubmitNodeCollector previous = CURRENT;
        CURRENT = collector;
        com.tacz.guns.util.RenderHelper.begin(source, collector);
        try {
            render(state.blockEntity, state.partialTick, poseStack, source, state.lightCoords, OverlayTexture.NO_OVERLAY);
        } finally {
            CURRENT = previous;
            com.tacz.guns.util.RenderHelper.end();
        }
        source.flush(collector);
    }

    public abstract void render(T blockEntity, float partialTick, PoseStack poseStack, SbmBufferSource buffer, int light, int overlay);
}
