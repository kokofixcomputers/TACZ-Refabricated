package com.tacz.guns.client.renderer.scope;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.util.ClientRegistryAccess;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.util.ThermalImagingHelper;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Heat mask for thermal scopes. 26.x port: the render states of heat sources are collected during extraction and,
 * after the level has been drawn, submitted a second time into a mask target that is depth-tested against a copy of
 * the level depth.
 */
@Environment(EnvType.CLIENT)
public final class ScopeThermalRenderer {
    private static final List<EntityRenderState> HEAT = new ArrayList<>();
    private static final SubmitNodeStorage NODES = new SubmitNodeStorage();
    private static TextureTarget target;
    private static boolean ready;
    private static Boolean thermalScope;

    private ScopeThermalRenderer() {
    }

    public static boolean enabled() {
        Minecraft mc = Minecraft.getInstance();
        if (!RenderConfig.EXPERIMENTAL_SCOPE_LENS.get() || !RenderConfig.SCOPE_THERMAL_ENABLE.get()
                || mc.level == null || mc.player == null || mc.getCameraEntity() != mc.player
                || !mc.options.getCameraType().isFirstPerson()
                || IClientPlayerGunOperator.fromLocalPlayer(mc.player).getClientAimingProgress(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)) <= 0.001f) {
            return false;
        }
        // Resolve attachment data once per frame rather than once per entity.
        if (thermalScope == null) thermalScope = hasThermalScope(mc.player.getMainHandItem());
        return thermalScope;
    }

    private static boolean hasThermalScope(ItemStack gunItem) {
        IGun gun = IGun.getIGunOrNull(gunItem);
        if (gun == null) return false;
        ItemStack scope = gun.getAttachment(ClientRegistryAccess.registries(), gunItem, AttachmentType.SCOPE);
        if (scope.isEmpty()) scope = gun.getBuiltinAttachment(gunItem, AttachmentType.SCOPE);
        IAttachment attachment = IAttachment.getIAttachmentOrNull(scope);
        if (attachment == null) return false;
        var index = TimelessAPI.getClientAttachmentIndex(attachment.getAttachmentId(scope)).orElse(null);
        if (index == null) return false;
        var variant = TimelessAPI.getClientAttachmentVariantIndex(scope).orElse(null);
        // Match AttachmentRender's replacement/overlay selection, including unavailable model fallback.
        if (variant != null && variant.getAttachmentModel() != null && variant.getModelTexture() != null) {
            boolean variantThermal = variant.isScope() && variant.getScopeLens().getVisionMode().isThermal();
            if (variant.isReplaceMode()) return variantThermal;
            if (variantThermal) return true;
        }
        return index.isScope() && index.getScopeLens().getVisionMode().isThermal();
    }

    public static void onExtract(Entity entity, EntityRenderState state) {
        if (!enabled() || !entity.isAlive() || entity.isInvisible() || entity.isSpectator()
                || entity == Minecraft.getInstance().getCameraEntity() || !ThermalImagingHelper.isHeatSource(entity)) {
            return;
        }
        HEAT.add(state);
    }

    /** Called once the level is drawn and before its depth is cleared for the hand. */
    public static void renderMask() {
        ready = false;
        try {
            if (!enabled()) return;
            Minecraft mc = Minecraft.getInstance();
            var main = mc.gameRenderer.mainRenderTarget();
            var depthFormat = main.getDepthTexture().getFormat();
            if (target == null) {
                target = new TextureTarget("TACZ thermal mask", main.width, main.height, GpuFormat.RGBA8_UNORM, depthFormat);
            } else if (target.width != main.width || target.height != main.height) {
                target.resize(main.width, main.height);
            }
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(target.getColorTexture(), new Vector4f(0, 0, 0, 0));
            target.copyDepthFrom(main);

            var camera = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
            var modelView = RenderSystem.getModelViewStack();
            modelView.pushMatrix().mul(camera.viewRotationMatrix);
            try {
                PoseStack poseStack = new PoseStack();
                for (EntityRenderState state : HEAT) {
                    // Only the body counts as heat: no name tag, shadow, fire or glow outline.
                    state.nameTag = null;
                    state.shadowPieces.clear();
                    state.displayFireAnimation = false;
                    state.outlineColor = 0;
                    mc.getEntityRenderDispatcher().submit(state, camera, state.x - camera.pos.x, state.y - camera.pos.y,
                            state.z - camera.pos.z, poseStack, NODES);
                }
                ScopeLensRenderer.drawNodes(NODES, target.getColorTextureView(), target.getDepthTextureView());
                ready = true;
            } finally {
                modelView.popMatrix();
            }
        } finally {
            HEAT.clear();
            thermalScope = null;
        }
    }

    static GpuTextureView mask(int width, int height) {
        return ready && target != null && target.width == width && target.height == height
                ? target.getColorTextureView() : null;
    }
}
