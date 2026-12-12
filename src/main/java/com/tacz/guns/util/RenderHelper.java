package com.tacz.guns.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.RecordingBufferSource;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * 26.x port. The old helper poked GL directly (blit, stencil, hand buffer source); none of that exists any more.
 * <ul>
 *   <li>Buffer sources: model code asks {@link #getBufferSource} for a {@link SbmBufferSource}. The render entry
 *   point (special-model renderer, first-person hook...) installs a {@link RecordingBufferSource} with
 *   {@link #begin} and flushes it into the {@code SubmitNodeCollector} after drawing.</li>
 *   <li>Stencil: removed. Scope lens rendering is a separate, still-open task (public DepthStencilState has no stencil).</li>
 *   <li>First-person arm rendering and GUI blits are ported with the hand renderer / GUI stages.</li>
 * </ul>
 */
@Environment(EnvType.CLIENT)
public final class RenderHelper {
    private static final ThreadLocal<SbmBufferSource> CURRENT = new ThreadLocal<>();
    private static boolean warned;

    private RenderHelper() {
    }

    private static final ThreadLocal<net.minecraft.client.renderer.SubmitNodeCollector> COLLECTOR = new ThreadLocal<>();

    public static void begin(SbmBufferSource source) {
        CURRENT.set(source);
    }

    /** Also installs the collector used to submit vanilla-model parts (first-person arms) in place. */
    public static void begin(SbmBufferSource source, net.minecraft.client.renderer.SubmitNodeCollector collector) {
        CURRENT.set(source);
        COLLECTOR.set(collector);
    }

    public static void end() {
        CURRENT.remove();
        COLLECTOR.remove();
    }

    /** Prefer passing the caller's buffer. Falls back to a throw-away recorder if nothing is installed. */
    public static SbmBufferSource getBufferSource(ItemDisplayContext context) {
        SbmBufferSource source = CURRENT.get();
        if (source != null) {
            return source;
        }
        if (!warned) {
            warned = true;
            com.tacz.guns.GunMod.LOGGER.warn("TACZ model rendered without an active buffer source; output is discarded (26.x port)");
        }
        return new RecordingBufferSource();
    }

    public static void initializeItemEntityStencil() {
    }

    public static void enableItemEntityStencilTest() {
    }

    public static void disableItemEntityStencilTest() {
    }

    public static void renderFirstPersonArm(LocalPlayer player, HumanoidArm hand, PoseStack matrixStack, int combinedLight) {
        net.minecraft.client.renderer.SubmitNodeCollector collector = COLLECTOR.get();
        if (collector == null || player == null || player.isInvisible()) {
            return;
        }
        var mc = net.minecraft.client.Minecraft.getInstance();
        @SuppressWarnings("unchecked")
        var renderer = (net.minecraft.client.renderer.entity.player.AvatarRenderer<net.minecraft.client.player.AbstractClientPlayer>)
                mc.getEntityRenderDispatcher().getRenderer(player);
        net.minecraft.resources.Identifier skin = player.getSkin().body().texturePath();
        boolean sleeve = player.isModelPartShown(hand == HumanoidArm.RIGHT
                ? net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE : net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE);
        if (hand == HumanoidArm.RIGHT) {
            renderer.submitRightHand(matrixStack, collector, combinedLight, skin, sleeve);
        } else {
            renderer.submitLeftHand(matrixStack, collector, combinedLight, skin, sleeve);
        }
    }

    public static void renderFirstPersonArm(LocalPlayer player, HumanoidArm hand, PoseStack matrixStack, int combinedLight, SbmBufferSource buffer) {
        renderFirstPersonArm(player, hand, matrixStack, combinedLight);
    }

    public static void endBatch(SbmBufferSource buffer, RenderType renderType) {
    }

    public static void endBatch(SbmBufferSource buffer) {
    }
}
