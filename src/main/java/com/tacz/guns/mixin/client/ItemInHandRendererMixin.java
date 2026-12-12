package com.tacz.guns.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.client.event.BeforeRenderHandEvent;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.RecordingBufferSource;
import com.tacz.guns.client.event.FirstPersonRenderEvent;
import com.tacz.guns.util.RenderHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** 26.x: fires BeforeRenderHandEvent (camera animation on the hand pose stack) at the start of the hands pass. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class ItemInHandRendererMixin {
    @Inject(method = "submitHandsWithItems", at = @At("HEAD"))
    private void tacz$beforeHandRender(float partialTicks, PoseStack poseStack, SubmitNodeCollector collector,
                                       PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        BeforeRenderHandEvent.CALLBACK.invoker().post(new BeforeRenderHandEvent(poseStack));
    }

    /** Replaces vanilla first-person item rendering for TACZ guns (the old RenderHandEvent hook). */
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void tacz$renderGunInHand(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks,
                                      float xRot, InteractionHand hand, float attack, ItemStack itemStack, float inverseArmHeight,
                                      PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, CallbackInfo ci) {
        if (itemStack.isEmpty() && hand == InteractionHand.MAIN_HAND) {
            return;
        }
        RecordingBufferSource source = new RecordingBufferSource();
        // Reserve submission order: scope lens depth must be replayed before the scope body it masks.
        source.getBuffer(com.tacz.guns.client.renderer.TaczRenderTypes.OCULAR_DEPTH);
        RenderHelper.begin(source, collector);
        boolean cancel;
        try {
            cancel = FirstPersonRenderEvent.renderHand(hand, itemStack, poseStack, source, lightCoords, partialTicks);
        } finally {
            RenderHelper.end();
        }
        if (cancel) {
            source.flush(collector);
            ci.cancel();
        }
    }
}
