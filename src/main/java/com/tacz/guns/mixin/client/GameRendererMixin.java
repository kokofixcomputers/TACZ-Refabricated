package com.tacz.guns.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.client.event.RenderItemInHandBobEvent;
import com.tacz.guns.api.client.event.RenderLevelBobEvent;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.client.renderer.other.GunHurtBobTweak;
import com.tacz.guns.config.client.RenderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.state.level.CameraRenderState;
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** True while the first-person hand is being drawn (renderItemInHand), false while the level projection is built. */
    @Unique
    private boolean tacz$inHandRender;

    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void tacz$beginHand(CallbackInfo ci) {
        this.tacz$inHandRender = true;
    }

    @Inject(method = "renderItemInHand", at = @At("RETURN"))
    private void tacz$endHand(CallbackInfo ci) {
        this.tacz$inHandRender = false;
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void tacz$beginLens(CallbackInfo ci) {
        com.tacz.guns.client.renderer.scope.ScopeLensRenderer.beginFrame();
    }

    /** The hand is drawn and the view rotation is still on the model-view stack. */
    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4fStack;popMatrix()Lorg/joml/Matrix4fStack;"))
    private void tacz$drawLens(CameraRenderState cameraState, net.minecraft.client.renderer.state.level.PlayerRenderState playerState,
                               com.mojang.renderpearl.api.textures.GpuTextureView depthTextureView, CallbackInfo ci) {
        com.tacz.guns.client.renderer.scope.ScopeLensRenderer.render(depthTextureView);
    }

    @Inject(method = "render3dHud", at = @At("HEAD"))
    private void tacz$thermalMask(CallbackInfo ci) {
        com.tacz.guns.client.renderer.scope.ScopeThermalRenderer.renderMask();
    }

    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void onBobHurt(CameraRenderState cameraState, PoseStack pMatrixStack, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        // 取消受伤导致的视角摇晃
        if (mc.getCameraEntity() instanceof LocalPlayer player && !player.isDeadOrDying()) {
            if (GunHurtBobTweak.onHurtBobTweak(player, pMatrixStack, mc.getDeltaTracker().getGameTimeDeltaPartialTick(false))) {
                ci.cancel();
                return;
            }
        }
        // 触发其他事件
        boolean cancel;
        if (this.tacz$inHandRender) {
            var event = new RenderItemInHandBobEvent.BobHurt();
            RenderItemInHandBobEvent.HURT.invoker().post(event);
            cancel = event.isCanceled();
        } else {
            var event = new RenderLevelBobEvent.BobHurt();
            RenderLevelBobEvent.HURT.invoker().post(event);
            cancel = event.isCanceled();
        }
        if (cancel) {
            ci.cancel();
        }
    }

    // 第三个旋转是受伤倾斜；保持死亡旋转及受击方向的前后旋转不变。
    @ModifyArg(method = "bobHurt", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V", ordinal = 2), index = 1)
    private float tacz$scaleHeldGunHurtTilt(float angle) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.getCameraType().isFirstPerson()
                && minecraft.getCameraEntity() instanceof LocalPlayer player
                && !player.isDeadOrDying()
                && player.getMainHandItem().getItem() instanceof AbstractGunItem) {
            // 正面和背面受击以俯仰为主，额外减半；侧面保持配置倍率，斜向平滑过渡。
            float frontBackWeight = Math.abs(Mth.sin(player.getHurtDir() * Mth.DEG_TO_RAD));
            float directionMultiplier = 1.0F - 0.5F * frontBackWeight;
            return angle * RenderConfig.GUN_HURT_BOB_MULTIPLIER.get().floatValue() * directionMultiplier;
        }
        return angle;
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void onBobView(CameraRenderState cameraState, PoseStack pMatrixStack, CallbackInfo ci) {
        boolean cancel;
        if (this.tacz$inHandRender) {
            var event = new RenderItemInHandBobEvent.BobView();
            RenderItemInHandBobEvent.VIEW.invoker().post(event);
            cancel = event.isCanceled();
        } else {
            var event = new RenderLevelBobEvent.BobView();
            RenderLevelBobEvent.VIEW.invoker().post(event);
            cancel = event.isCanceled();
        }
        if (cancel) {
            ci.cancel();
        }
    }
}
