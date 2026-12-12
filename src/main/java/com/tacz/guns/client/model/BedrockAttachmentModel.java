package com.tacz.guns.client.model;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.client.model.bedrock.BedrockCube;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.model.bedrock.ModelRendererWrapper;
import com.tacz.guns.client.model.functional.BeamRenderer;
import com.tacz.guns.client.model.functional.RangefinderImpactPredictionRender;
import com.tacz.guns.client.model.functional.TextShowRender;
import com.tacz.guns.client.resource.pojo.display.attachment.ScopeLensConfig;
import com.tacz.guns.client.resource.pojo.display.gun.TextShow;
import com.tacz.guns.client.resource.pojo.model.BedrockModelPOJO;
import com.tacz.guns.client.resource.pojo.model.BedrockVersion;
import com.tacz.guns.client.resource.pojo.model.BonesItem;
import com.tacz.guns.client.util.FirstPersonRenderMath;
import com.tacz.guns.compat.ar.ARCompat;
import com.tacz.guns.compat.iris.IrisCompat;
import com.tacz.guns.config.ClientConfig;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.util.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BedrockAttachmentModel extends BedrockAnimatedModel {
    private static final String SCOPE_VIEW_NODE = "scope_view";
    private static final String SCOPE_BODY_NODE = "scope_body";
    private static final String OCULAR_RING_NODE = "ocular_ring";
    private static final String DIVISION_NODE = "division";
    private static final String OCULAR_NODE = "ocular";
    private static final String OCULAR_SIGHT_NODE = "ocular_sight";
    private static final String OCULAR_SCOPE_NODE = "ocular_scope";
    private static final Pattern OCULAR_PATTERN = Pattern.compile("^(" + OCULAR_NODE + "|" + OCULAR_SIGHT_NODE + "|" + OCULAR_SCOPE_NODE + ")(_(\\d+))?$");
    private static final String RANGEFINDER_IMPACT_PREDICTION_NODE = "rangefinder_impact_prediction_pos";
    private static final Pattern LASER_BEAM_PATTERN = Pattern.compile("^laser_beam(_(\\d+))?$");

    protected List<List<BedrockPart>> scopeViewPaths;
    protected @Nullable List<BedrockPart> scopeBodyPath;
    protected @Nullable List<BedrockPart> ocularRingPath;
    protected List<List<BedrockPart>> ocularNodePaths;
    protected List<Boolean> isScopeOcular;
    protected List<List<BedrockPart>> divisionNodePaths;
    protected @Nullable List<List<BedrockPart>> laserBeamPaths;

    private @Nullable ItemStack currentGunItem;
    private @Nullable ItemStack attachmentItem;

    private boolean isScope = false;
    private boolean isSight = false;
    private ScopeLensConfig scopeLens = new ScopeLensConfig();
    private float scopeViewRadiusModifier = 1;

    public BedrockAttachmentModel(BedrockModelPOJO pojo, BedrockVersion version) {
        super(pojo, version);
        scopeViewPaths = new ArrayList<>();
        ocularNodePaths = new ArrayList<>();
        isScopeOcular = new ArrayList<>();
        divisionNodePaths = new ArrayList<>();
        laserBeamPaths = new ArrayList<>();
        // 初始化 view 的 node path
        List<BedrockPart> path = getPath(modelMap.get(SCOPE_VIEW_NODE));
        int i = 2;
        while (path != null) {
            scopeViewPaths.add(path);
            path = getPath(modelMap.get(SCOPE_VIEW_NODE + '_' + i++));
        }
        // 初始化 ocular 的 node path
        TreeMap<Integer, OcularWrapper> map = new TreeMap<>();
        for (Map.Entry<String, ModelRendererWrapper> entry : modelMap.entrySet()) {
            Matcher matcher = OCULAR_PATTERN.matcher(entry.getKey());
            if (matcher.matches()) {
                int num = 1;
                String numStr = matcher.group(3);
                if (numStr != null) {
                    num = Integer.parseInt(numStr);
                }
                String type = matcher.group(1);
                boolean isScope = OCULAR_SCOPE_NODE.equals(type);
                map.put(num, new OcularWrapper(entry.getValue(), isScope));
            }
            if (LASER_BEAM_PATTERN.matcher(entry.getKey()).find()) {
                laserBeamPaths.add(getPath(entry.getValue()));
            }
        }
        for (OcularWrapper wrapper : map.values()) {
            ocularNodePaths.add(getPath(wrapper.renderer));
            isScopeOcular.add(wrapper.isScope);
        }
        // 初始化 division 的 node path
        ModelRendererWrapper divisionModel = modelMap.get(DIVISION_NODE);
        path = getPath(modelMap.get(DIVISION_NODE));
        i = 2;
        while (path != null) {
            divisionNodePaths.add(path);
            divisionModel.setHidden(true);
            divisionModel = modelMap.get(DIVISION_NODE + '_' + i++);
            path = getPath(divisionModel);
        }

        scopeBodyPath = getPath(modelMap.get(SCOPE_BODY_NODE));
        ocularRingPath = getPath(modelMap.get(OCULAR_RING_NODE));
    }

    @Override
    protected float getExtraCubeInflate(BonesItem bone) {
        if (ClientConfig.CLIENT_CONFIG_SPEC == null || !ClientConfig.CLIENT_CONFIG_SPEC.isLoaded()
                || !RenderConfig.ENABLE_OCULAR_INFLATE.get()) {
            return 0;
        }
        // The stencil draw includes child parts. The bone index is complete before cubes are baked.
        for (int i = 0; bone != null && i < indexBones.size(); i++) {
            if (OCULAR_PATTERN.matcher(bone.getName()).matches()) {
                return RenderConfig.OCULAR_INFLATE.get().floatValue();
            }
            bone = indexBones.get(bone.getParent());
        }
        return 0;
    }

    @Nullable
    public List<BedrockPart> getScopeViewPath(int viewSwitchCount) {
        if (scopeViewPaths.isEmpty()) {
            return null;
        }
        if (viewSwitchCount >= scopeViewPaths.size()) {
            return scopeViewPaths.get(0);
        }
        return scopeViewPaths.get(viewSwitchCount);
    }

    public void setIsScope(boolean isScope) {
        this.isScope = isScope;
    }

    public void setIsSight(boolean isSight) {
        this.isSight = isSight;
    }

    public boolean isScope() {
        return isScope;
    }

    public boolean isSight() {
        return isSight;
    }

    public void setScopeLens(ScopeLensConfig scopeLens) {
        this.scopeLens = scopeLens;
    }

    public void setScopeViewRadiusModifier(float scopeViewRadiusModifier) {
        this.scopeViewRadiusModifier = scopeViewRadiusModifier;
    }

    /**
     * 添加枪械自定义的文本显示
     */
    public void setTextShowList(Map<String, TextShow> textShowList) {
        textShowList.forEach((name, textShow) -> this.setFunctionalRenderer(name,
                bedrockPart -> new TextShowRender(this, textShow, currentGunItem)));
        boolean hasRangefinder = textShowList.values().stream().anyMatch(textShow -> textShow.getRangefinder() != null);
        if (hasRangefinder && modelMap.containsKey(RANGEFINDER_IMPACT_PREDICTION_NODE)) {
            this.setFunctionalRenderer(RANGEFINDER_IMPACT_PREDICTION_NODE,
                    bedrockPart -> new RangefinderImpactPredictionRender(this));
        }
    }

    public void render(@Nullable ItemStack attachmentItem, ItemStack currentGunItem, PoseStack matrixStack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay) {
        render(attachmentItem, currentGunItem, matrixStack, transformType, renderType, light, overlay, 1.0F);
    }

    public void render(@Nullable ItemStack attachmentItem, ItemStack currentGunItem, PoseStack matrixStack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, float alpha) {
        render(attachmentItem, currentGunItem, matrixStack, transformType, renderType, light, overlay, alpha, RenderHelper.getBufferSource(transformType));
    }

    public void render(@Nullable ItemStack attachmentItem, ItemStack currentGunItem, PoseStack matrixStack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, float alpha, SbmBufferSource bufferSource) {
        this.currentGunItem = currentGunItem;
        this.attachmentItem = attachmentItem;
        if (transformType.firstPerson()) {
            if (isScope && isSight) {
                renderBoth(matrixStack, transformType, renderType, light, overlay, bufferSource);
            } else if (isScope) {
                renderScope(matrixStack, transformType, renderType, light, overlay, bufferSource);
            } else if (isSight) {
                renderSight(matrixStack, transformType, renderType, light, overlay, bufferSource);
            }
        } else {
            if (scopeBodyPath != null) {
                renderTempPart(matrixStack, transformType, renderType, light, overlay, scopeBodyPath, alpha, bufferSource);
            }
            if (ocularRingPath != null) {
                renderTempPart(matrixStack, transformType, renderType, light, overlay, ocularRingPath, alpha, bufferSource);
            }
        }
        if (!isScope && !isSight && laserBeamPaths != null) {
            for (var entry : laserBeamPaths) {
                BeamRenderer.renderLaserBeam(attachmentItem, matrixStack, transformType, entry, bufferSource);
            }
        }
        super.render(matrixStack, transformType, renderType, light, overlay, 1.0F, 1.0F, 1.0F, alpha, bufferSource);
        if ((isScope || isSight) && laserBeamPaths != null) {
            for (var entry : laserBeamPaths) {
                BeamRenderer.renderLaserBeam(attachmentItem, matrixStack, transformType, entry, bufferSource);
            }
        }
    }

    private Vector3f getBedrockPartCenter(PoseStack poseStack, @Nonnull List<BedrockPart> path) {
        poseStack.pushPose();
        for (BedrockPart part : path) {
            part.translateAndRotateAndScale(poseStack);
        }
        Vector3f result = FirstPersonRenderMath.viewPosition(com.mojang.blaze3d.systems.RenderSystem.getModelViewStack(), poseStack.last().pose());
        poseStack.popPose();
        return result;
    }

    private void renderTempPart(PoseStack poseStack, ItemDisplayContext transformType, RenderType renderType,
                                int light, int overlay, @Nonnull List<BedrockPart> path, SbmBufferSource bufferSource) {
        renderTempPart(poseStack, transformType, renderType, light, overlay, path, 1.0F, bufferSource);
    }

    private void renderTempPart(PoseStack poseStack, ItemDisplayContext transformType, RenderType renderType,
                                int light, int overlay, @Nonnull List<BedrockPart> path, float alpha, SbmBufferSource bufferSource) {
        poseStack.pushPose();
        for (int i = 0; i < path.size() - 1; ++i) {
            path.get(i).translateAndRotateAndScale(poseStack);
        }
        BedrockPart part = path.get(path.size() - 1);
        part.visible = true;
        VertexConsumer vertexConsumer = bufferSource.getBuffer(renderType);
        part.render(poseStack, transformType, vertexConsumer, light, overlay, 1.0F, 1.0F, 1.0F, alpha, bufferSource);
        if (!IrisCompat.endBatch(bufferSource)) {
            RenderHelper.endBatch(bufferSource, renderType);
        }
        part.visible = false;
        poseStack.popPose();
    }

    /*
     * 26.x port note: the old code wrote the ocular lens into the stencil buffer, drew the scope body around it,
     * then drew the division (reticle) clipped to that stencil. TACZ's scopes zoom by changing the world FOV
     * (CameraSetupEvent), so nothing has to be rendered *inside* the lens: leaving the ocular surface undrawn lets the
     * zoomed world show through the hole. The stencil step is therefore a no-op, and the reticle is drawn directly.
     * The experimental render-to-texture lens is {@link com.tacz.guns.client.renderer.scope.ScopeLensRenderer}.
     */
    private void renderOcularStencil(PoseStack matrixStack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, boolean isScope, SbmBufferSource bufferSource) {
        // No stencil buffer in 26.x: write the ocular (lens) surface into the depth buffer only, so the scope body
        // behind it fails the depth test and the zoomed world shows through the lens.
        for (int i = 0; i < ocularNodePaths.size(); i++) {
            if (isScope && !isScopeOcular.get(i)) {
                continue;
            }
            renderTempPart(matrixStack, transformType, com.tacz.guns.client.renderer.TaczRenderTypes.OCULAR_DEPTH, light, overlay, ocularNodePaths.get(i), bufferSource);
        }
    }

    private void renderDivisionOnly(PoseStack matrixStack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, SbmBufferSource bufferSource) {
        SbmBufferSource reticle = captureLens(matrixStack, transformType, renderType, light, overlay);
        for (List<BedrockPart> path : divisionNodePaths) {
            renderTempPart(matrixStack, transformType, renderType, light, overlay, path, reticle != null ? reticle : bufferSource);
        }
    }

    /** Records the screen-space lens; returns where the reticle then has to go, or null for the normal scope. */
    @Nullable
    private SbmBufferSource captureLens(PoseStack matrixStack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null || scopeLens == null || ocularNodePaths.isEmpty()) {
            return null;
        }
        float aiming = com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(player)
                .getClientAimingProgress(net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        // A scope's reticle is only visible through its eye box, which opens while aiming; a plain sight's is
        // limited by the lens surface alone.
        if (isScope && aiming <= 0.001f) {
            return new com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.RecordingBufferSource();
        }
        if (!isScope && aiming <= 0.001f) {
            return null;
        }
        float eyeRadius = isScope ? 80 * scopeViewRadiusModifier * aiming : 1.0e4f;
        Vector3f center = getBedrockPartCenter(matrixStack, ocularNodePaths.get(0));
        return com.tacz.guns.client.renderer.scope.ScopeLensRenderer.capture(scopeLens, center, eyeRadius, mask -> {
                    for (List<BedrockPart> path : ocularNodePaths) {
                        renderTempPart(matrixStack, transformType, renderType, light, overlay, path, mask);
                    }
                });
    }

    private void renderOcularAndDivision(PoseStack matrixStack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, boolean selective, SbmBufferSource bufferSource) {
        renderDivisionOnly(matrixStack, transformType, renderType, light, overlay, bufferSource);
    }

    /** Inspect geometry only; functional renderers must not run a second time for the bounds probe. */

    /** Resolve functional readouts now, before the shared model is animated/reset for another draw. */

    private void renderBoth(PoseStack matrixStack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, SbmBufferSource bufferSource) {
		// 当加速渲染加载则使用加速渲染提供的方法进行加速

        // 清空模板缓冲区、准备绘制模板缓冲
        if (ocularRingPath != null) {
            // 渲染目镜外环
            renderTempPart(matrixStack, transformType, renderType, light, overlay, ocularRingPath, bufferSource);
        }
        // 渲染目镜以写入模板桓冲值 (暂时只渲染 ocular_scope)
        renderOcularStencil(matrixStack, transformType, renderType, light, overlay, true, bufferSource);
        // 渲染镜身
        if (scopeBodyPath != null) {
            renderTempPart(matrixStack, transformType, renderType, light, overlay, scopeBodyPath, bufferSource);
        }
        // 渲染目镜以写入模板桓冲值 (渲染其他的目镜)
        renderOcularStencil(matrixStack, transformType, renderType, light, overlay, false, bufferSource);
        // 渲染目镜遮罩和划分
        renderOcularAndDivision(matrixStack, transformType, renderType, light, overlay, true, bufferSource);
        // 关闭模板缓冲
        // 渲染其他部分
        super.render(matrixStack, transformType, renderType, light, overlay, bufferSource);
    }

    private void renderSight(PoseStack matrixStack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, SbmBufferSource bufferSource) {

        // 清空模板缓冲区、准备绘制模板缓冲
        // 渲染目镜以写入模板桓冲值
        renderOcularStencil(matrixStack, transformType, renderType, light, overlay, false, bufferSource);
        // 渲染划分
        renderDivisionOnly(matrixStack, transformType, renderType, light, overlay, bufferSource);
        // 关闭模板缓冲
        // 渲染其他部分
        if (scopeBodyPath != null) {
            renderTempPart(matrixStack, transformType, renderType, light, overlay, scopeBodyPath, bufferSource);
        }
        super.render(matrixStack, transformType, renderType, light, overlay, bufferSource);
    }

    private void renderScope(PoseStack matrixStack, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, SbmBufferSource bufferSource) {

        // 清空模板缓冲区、准备绘制模板缓冲
        // 渲染目镜外环
        if (ocularRingPath != null) {
            renderTempPart(matrixStack, transformType, renderType, light, overlay, ocularRingPath, bufferSource);
        }
        // 渲染目镜以写入模板桓冲值
        renderOcularStencil(matrixStack, transformType, renderType, light, overlay, false, bufferSource);
        // 渲染镜身
        if (scopeBodyPath != null) {
            renderTempPart(matrixStack, transformType, renderType, light, overlay, scopeBodyPath, bufferSource);
        }
        // 渲染目镜遮罩和划分
        renderOcularAndDivision(matrixStack, transformType, renderType, light, overlay, false, bufferSource);
        // 关闭模板缓冲
        // 渲染其他部分
        super.render(matrixStack, transformType, renderType, light, overlay, bufferSource);
    }





    private static class OcularWrapper{
        public ModelRendererWrapper renderer;
        public boolean isScope;

        public OcularWrapper (ModelRendererWrapper renderer, boolean isScope){
            this.renderer = renderer;
            this.isScope = isScope;
        }
    }
}
