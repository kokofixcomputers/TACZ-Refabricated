package com.tacz.guns.mixin.client;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.animation.third.AnimationRenderContext;
import com.tacz.guns.api.client.other.KeepingItemRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.x: models are driven by render state rather than entities. The first-person hand context is a global
 * flag (AnimationRenderContext), so the state itself is not needed to decide whether to neutralise the arms.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin extends HumanoidModel<AvatarRenderState> {
    @Shadow
    @Final
    public ModelPart leftSleeve;
    @Shadow
    @Final
    public ModelPart rightSleeve;

    public PlayerModelMixin(ModelPart part) {
        super(part);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At(value = "TAIL"))
    private void setRotationAnglesTail(AvatarRenderState state, CallbackInfo ci) {
        if (!AnimationRenderContext.isFirstPersonHandActive()) {
            return;
        }

        // Only neutralize the vanilla arm rotation during an actual hand draw.
        ItemStack currentItem = KeepingItemRenderer.getRenderer().getCurrentItem();
        if (IGun.getIGunOrNull(currentItem) != null) {
            tacz$resetAll(this.rightArm);
            tacz$resetAll(this.leftArm);
            tacz$copy(this.rightArm, this.rightSleeve);
            tacz$copy(this.leftArm, this.leftSleeve);
        }
    }

    @Unique
    private void tacz$copy(ModelPart from, ModelPart to) {
        to.x = from.x;
        to.y = from.y;
        to.z = from.z;
        to.xRot = from.xRot;
        to.yRot = from.yRot;
        to.zRot = from.zRot;
    }

    @Unique
    private void tacz$resetAll(ModelPart part) {
        part.xRot = 0.0F;
        part.yRot = 0.0F;
        part.zRot = 0.0F;
    }
}
