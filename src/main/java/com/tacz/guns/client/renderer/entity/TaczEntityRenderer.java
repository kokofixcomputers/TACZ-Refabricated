package com.tacz.guns.client.renderer.entity;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.RecordingBufferSource;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;

/**
 * Port shim, see {@link com.tacz.guns.client.renderer.block.TaczBlockEntityRenderer}: keeps the 1.21.1
 * {@code render(entity, yaw, partialTicks, poseStack, buffer, light)} bodies working on top of the 26.x
 * extract/submit split.
 */
public abstract class TaczEntityRenderer<T extends Entity> extends EntityRenderer<T, TaczEntityRenderer.State<T>> {
    public static class State<T extends Entity> extends EntityRenderState {
        public T entity;
        public float partialTicks;
        public float yRot;
    }

    protected TaczEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State<T> createRenderState() {
        return new State<>();
    }

    @Override
    public void extractRenderState(T entity, State<T> state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.entity = entity;
        state.partialTicks = partialTicks;
        state.yRot = entity.getYRot(partialTicks);
    }

    @Override
    public void submit(State<T> state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (state.entity == null) {
            return;
        }
        RecordingBufferSource source = new RecordingBufferSource();
        com.tacz.guns.util.RenderHelper.begin(source, collector);
        try {
            render(state.entity, state.yRot, state.partialTicks, poseStack, source, state.lightCoords);
        } finally {
            com.tacz.guns.util.RenderHelper.end();
        }
        source.flush(collector);
    }

    public abstract void render(T entity, float entityYaw, float partialTicks, PoseStack poseStack, SbmBufferSource buffer, int packedLight);
}
