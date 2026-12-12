package com.tacz.guns.client.model.functional;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tacz.guns.client.model.IFunctionalRenderer;
import com.tacz.guns.client.renderer.TaczRenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.resource.pojo.display.gun.RangefinderManager;
import com.tacz.guns.client.util.FirstPersonRenderMath;
import com.tacz.guns.util.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public class RangefinderImpactPredictionRender implements IFunctionalRenderer {
    private static final float MODEL_TEXT_SCALE = 2.0f / 300.0f;
    private static final float FALLBACK_MODEL_PROJECTION_HALF_HEIGHT = 80.0f;
    private static final float HALF_SIZE = 3.0f;
    private static final float LINE_WIDTH = 1.0f;
    private static final int FULL_BRIGHT = LightCoordsUtil.pack(15, 15);

    private final BedrockModel bedrockModel;

    public RangefinderImpactPredictionRender(BedrockModel bedrockModel) {
        this.bedrockModel = bedrockModel;
    }

    @Override
    public void render(PoseStack poseStack, VertexConsumer vertexBuffer, ItemDisplayContext transformType, int light, int overlay) {
        render(poseStack, vertexBuffer, transformType, light, overlay, RenderHelper.getBufferSource(transformType));
    }

    @Override
    public void render(PoseStack poseStack, VertexConsumer vertexBuffer, ItemDisplayContext transformType, int light, int overlay, SbmBufferSource bufferSource) {
        if (!transformType.firstPerson() || !RangefinderManager.shouldRenderImpactPrediction()) {
            return;
        }

        poseStack.rotate(Axis.ZP.rotationDegrees(180.0f));
        Matrix3f normal = new Matrix3f(poseStack.last().normal());
        Matrix4f pose = new Matrix4f(poseStack.last().pose());

        bedrockModel.delegateRender((poseStack1, vertexBuffer1, transformType1, light1, overlay1) -> {
            PoseStack poseStack2 = new PoseStack();
            poseStack2.last().normal().mul(normal);
            poseStack2.last().pose().mul(pose);
            poseStack2.scale(MODEL_TEXT_SCALE, -MODEL_TEXT_SCALE, -MODEL_TEXT_SCALE);

            RenderType renderType = ImpactPredictionRenderState.getBox();
            VertexConsumer consumer = bufferSource.getBuffer(renderType);
            float yOffset = getCalibratedYOffset(poseStack2.last().pose());
            renderBox(consumer, poseStack2.last().pose(), yOffset, RangefinderManager.getImpactPredictionColor(), RangefinderManager.getImpactPredictionScale());
            RenderHelper.endBatch(bufferSource, renderType);
        });
    }

    private static float getCalibratedYOffset(Matrix4f pose) {
        Minecraft mc = Minecraft.getInstance();
        int height = mc.getWindow().getGuiScaledHeight();
        float targetY = height / 2.0f + RangefinderManager.getImpactProjectionY() * height / 2.0f;
        float originY = projectGuiY(pose, 0.0f);
        float unitY = projectGuiY(pose, 1.0f);
        float pixelsPerLocalY = unitY - originY;
        if (!Float.isFinite(originY) || !Float.isFinite(unitY) || Math.abs(pixelsPerLocalY) < 1.0E-4f) {
            return RangefinderManager.getImpactProjectionY() * FALLBACK_MODEL_PROJECTION_HALF_HEIGHT;
        }
        return Math.clamp((targetY - originY) / pixelsPerLocalY, -1000.0f, 1000.0f);
    }

    // STAGE2: approximates the hand projection with the world FOV (old code read RenderSystem's current matrix).
    private static Matrix4f handProjection() {
        Minecraft mc = Minecraft.getInstance();
        float aspect = (float) mc.getWindow().getWidth() / (float) mc.getWindow().getHeight();
        return new Matrix4f().perspective((float) Math.toRadians(mc.options.fov().get()), aspect, 0.05f, 512f);
    }

    private static float projectGuiY(Matrix4f pose, float localY) {
        int height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        float ndcY = FirstPersonRenderMath.projectNdcY(handProjection(),
                com.mojang.blaze3d.systems.RenderSystem.getModelViewStack(), pose, localY);
        return (1.0f - ndcY) * height / 2.0f;
    }

    private static void renderBox(VertexConsumer consumer, Matrix4f pose, float yOffset, int color, float scale) {
        int a = color >>> 24 & 0xFF;
        int r = color >>> 16 & 0xFF;
        int g = color >>> 8 & 0xFF;
        int b = color & 0xFF;

        float halfSize = HALF_SIZE * scale;
        float left = -halfSize;
        float right = halfSize;
        float top = yOffset - halfSize;
        float bottom = yOffset + halfSize;

        quad(consumer, pose, left, top, right, top + LINE_WIDTH, r, g, b, a);
        quad(consumer, pose, left, bottom - LINE_WIDTH, right, bottom, r, g, b, a);
        quad(consumer, pose, left, top, left + LINE_WIDTH, bottom, r, g, b, a);
        quad(consumer, pose, right - LINE_WIDTH, top, right, bottom, r, g, b, a);
    }

    private static void quad(VertexConsumer consumer, Matrix4f pose, float minX, float minY, float maxX, float maxY,
                             int r, int g, int b, int a) {
        consumer.addVertex(pose, minX, minY, 0.0f).setColor(r, g, b, a).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        consumer.addVertex(pose, minX, maxY, 0.0f).setColor(r, g, b, a).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        consumer.addVertex(pose, maxX, maxY, 0.0f).setColor(r, g, b, a).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        consumer.addVertex(pose, maxX, minY, 0.0f).setColor(r, g, b, a).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static class ImpactPredictionRenderState {
        private static RenderType getBox() {
            return TaczRenderTypes.LASER_BEAM;
        }
    }
}
