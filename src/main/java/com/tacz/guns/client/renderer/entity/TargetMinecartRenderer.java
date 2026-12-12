package com.tacz.guns.client.renderer.entity;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.RecordingBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.AbstractMinecartRenderer;
import net.minecraft.client.renderer.entity.state.MinecartRenderState;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.resource.InternalAssetLoader;
import com.tacz.guns.entity.TargetMinecart;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MinecartRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

@Environment(EnvType.CLIENT)
public class TargetMinecartRenderer extends AbstractMinecartRenderer<TargetMinecart, TargetMinecartRenderer.State> {
    private static final String HEAD_NAME = "head";
    private static final String HEAD_2_NAME = "head2";

    public static class State extends MinecartRenderState {
        public ResolvableProfile profile;
    }

    private final BlockModelResolver blockResolver;

    public TargetMinecartRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, ModelLayers.TNT_MINECART);
        this.shadowRadius = 0.25F;
        this.blockResolver = ctx.getBlockModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TargetMinecart minecart, State state, float partialTicks) {
        super.extractRenderState(minecart, state, partialTicks);
        state.profile = minecart.getGameProfile();
        // The vanilla pipeline only calls submitMinecartContents for a non-empty display block; use TNT as the
        // marker block, our override draws the target model instead of it.
        this.blockResolver.update(state.displayBlockModel, Blocks.TNT.defaultBlockState(), BLOCK_DISPLAY_CONTEXT);
    }

    public static Optional<BedrockModel> getModel() {
        return InternalAssetLoader.getBedrockModel(InternalAssetLoader.TARGET_MINECART_MODEL_LOCATION);
    }

    @Override
    protected void submitMinecartContents(State state, BlockModelRenderState displayBlock, PoseStack stack, SubmitNodeCollector collector, int pPackedLight) {
        RecordingBufferSource buffer = new RecordingBufferSource();
        renderContents(state, stack, buffer, pPackedLight);
        buffer.flush(collector);
    }

    private void renderContents(State state, PoseStack stack, SbmBufferSource buffer, int pPackedLight) {
        getModel().ifPresent(model -> {
            BedrockPart headModel = model.getNode(HEAD_NAME);
            BedrockPart head2Model = model.getNode(HEAD_2_NAME);
            headModel.visible = false;
            head2Model.visible = false;

            stack.pushPose();
            stack.translate(0.5, 1.875, 0.5);
            stack.scale(1.5f, 1.5f, 1.5f);
            stack.rotate(Axis.ZN.rotationDegrees(180));
            stack.rotate(Axis.YN.rotationDegrees(90));
            RenderType renderType = RenderTypes.entityTranslucent(InternalAssetLoader.TARGET_MINECART_TEXTURE_LOCATION);
            model.render(stack, ItemDisplayContext.NONE, renderType, pPackedLight, OverlayTexture.NO_OVERLAY, buffer);
            if (state.profile != null) {
                stack.translate(0, 1, -4.5 / 16d);
                Minecraft minecraft = Minecraft.getInstance();
                Identifier skin = minecraft.playerSkinRenderCache().getOrDefault(state.profile).playerSkin().body().texturePath();
                headModel.visible = true;
                RenderType skullRenderType = RenderTypes.entityTranslucentCull(skin);
                headModel.render(stack, ItemDisplayContext.NONE, buffer.getBuffer(skullRenderType), pPackedLight, OverlayTexture.NO_OVERLAY);

                head2Model.visible = true;
                stack.translate(0, 0, 0.01);
                head2Model.render(stack, ItemDisplayContext.NONE, buffer.getBuffer(skullRenderType), pPackedLight, OverlayTexture.NO_OVERLAY);
            }
            stack.popPose();
        });
    }
}