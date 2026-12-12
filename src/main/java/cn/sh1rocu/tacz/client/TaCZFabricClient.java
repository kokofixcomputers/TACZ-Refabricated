package cn.sh1rocu.tacz.client;

import cn.sh1rocu.simplebedrockmodel.api.event.RenderFrameEvent;
import cn.sh1rocu.simplebedrockmodel.api.event.ViewportEvent;
import cn.sh1rocu.tacz.api.event.*;
import cn.sh1rocu.tacz.api.extension.IItem;
import com.tacz.guns.api.client.event.BeforeRenderHandEvent;
import com.tacz.guns.api.client.event.RenderItemInHandBobEvent;
import com.tacz.guns.api.client.event.SwapItemWithOffHand;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.client.animation.screen.RefitTransform;
import com.tacz.guns.client.event.*;
import com.tacz.guns.client.gui.overlay.DisplayCaseLockHintOverlay;
import com.tacz.guns.client.init.*;
import com.tacz.guns.client.input.AimKey;
import com.tacz.guns.client.input.GunInputHandler;
import com.tacz.guns.client.input.ReloadKey;
import com.tacz.guns.client.input.ShootKey;
import com.tacz.guns.client.renderer.TaczRenderTypes;
import com.tacz.guns.client.renderer.item.GeoItemModel;
import com.tacz.guns.client.renderer.item.TaczItemRenderers;
import com.tacz.guns.client.sound.SoundPlayManager;
import com.tacz.guns.init.CommonRegistry;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.network.message.handshake.SyncedEntityDataMappingS2CPacket;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;

import static cn.sh1rocu.tacz.TaCZFabric.*;

public class TaCZFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientConfigurationNetworking.registerGlobalReceiver(SyncedEntityDataMappingS2CPacket.TYPE, SyncedEntityDataMappingS2CPacket::handle);
        NetworkHandler.registerClientReceivers();

        net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry.register(ctx -> new com.tacz.guns.client.gui.pip.SmithPreviewRenderer());
        if (System.getenv("TACZ_MIXIN_AUDIT") != null) {
            // dev aid: force-apply every mixin now so APPLY errors show up in the log instead of mid-game
            try {
                org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
            } catch (Throwable t) {
                com.tacz.guns.GunMod.LOGGER.error("[audit] mixin audit failed", t);
            }
        }
        ClientSetupEvent.init();
        ModContainerScreen.registerScreens();
        ModEntitiesRender.registerEntityRenderers();
        ParticleFactories.registerParticles();
        // 26.x: no BuiltinItemRendererRegistry; items are drawn by the tacz:geo item model (see GeoItemModel).
        TaczRenderTypes.init();
        com.tacz.guns.client.renderer.scope.ScopeLensRenderer.init();
        GeoItemModel.register();
        TaczItemRenderers.register();
        GunPegboardColors.setup();
        GunPegboardColors.itemColors();
        GunPegboardColors.blockColors();

        subscribeEvents();
    }

    private void subscribeEvents() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> CommonRegistry.onLoadComplete());

        RenderFrameEvent.EVENT.register(RefitTransform::tickInterpolation);

        ViewportEvent.CAMERA.register(CameraSetupEvent::applyLevelCameraAnimation);
        BeforeRenderHandEvent.CALLBACK.register(CameraSetupEvent::applyItemInHandCameraAnimation);
        ViewportEvent.FOV.register(CameraSetupEvent::applyScopeMagnification);
        ViewportEvent.FOV.register(CameraSetupEvent::applyGunModelFovModifying);
        GunFireEvent.CALLBACK.register(CameraSetupEvent::initialCameraRecoil);
        ViewportEvent.CAMERA.register(CameraSetupEvent::applyCameraRecoil);
        ComputeFovModifierEvent.CALLBACK.register(CameraSetupEvent::onComputeMovementFov);

        EntityHurtByGunEvent.POST.register(ClientHitMark::onEntityHurt);
        EntityKillByGunEvent.CALLBACK.register(ClientHitMark::onEntityKill);

        InputEvent.InteractionKeyMappingTriggered.EVENT.register(ClientPreventGunClick::onClickInput);

        ClientPlayConnectionEvents.JOIN.register(CommonNetworkCacheEvent::onClientPlayerLoggingIn);
        ClientPlayConnectionEvents.DISCONNECT.register(CommonNetworkCacheEvent::onClientPlayerLoggingOut);

        // RenderHandEvent.EVENT.register(FirstPersonRenderEvent::onRenderHand);

        RenderItemInHandBobEvent.VIEW.register(FirstPersonRenderGunEvent::cancelItemInHandViewBobbing);
        GunFireEvent.CALLBACK.register(FirstPersonRenderGunEvent::onGunFire);

        ClientTickEvents.START_CLIENT_TICK.register(client -> InventoryEvent.onPlayerChangeSelect(client, false));
        ClientTickEvents.END_CLIENT_TICK.register(client -> InventoryEvent.onPlayerChangeSelect(client, true));
        SwapItemWithOffHand.CALLBACK.register(InventoryEvent::onPlayerSwapMainHand);
        ClientPlayConnectionEvents.DISCONNECT.register(InventoryEvent::onPlayerLoggedOut);

        CommandRegistrationCallback.EVENT.register(PlayerEnterWorld::registerClientCommands);
        ClientReceiveMessageEvents.ALLOW_GAME.register(PlayerEnterWorld::onSystemChatReceived);
        ClientPlayConnectionEvents.JOIN.register(PlayerEnterWorld::onClientPlayerEnterWorld);
        PlayerEvent.LOGGED_IN.register(PlayerEnterWorld::onPlayerEnterWorld);

        EntityHurtByGunEvent.POST.register(PlayerHurtByGunEvent::onPlayerHurtByGun);

        ClientPlayerNetworkEvent.CLONE.register(RefreshClonePlayerDataEvent::onClientPlayerClone);
        ClientTickEvents.START_CLIENT_TICK.register(RefreshClonePlayerDataEvent::onClientTick);

        TextureStitchEvent.POST.register(ReloadResourceEvent::onTextureStitchEventPost);

        RenderFrameEvent.EVENT.register(RenderCrosshairEvent::onRenderTick);

        LevelRenderEvents.AFTER_TRANSLUCENT_FEATURES.register(RenderHeadShotAABB::onRenderLevel);
        LevelRenderEvents.COLLECT_SUBMITS.register(com.github.mcmodderanchor.simplebedrockmodel.v1.particle.world.WorldEmitterManager::onCollectSubmits);
        ClientTickEvents.START_CLIENT_TICK.register(com.github.mcmodderanchor.simplebedrockmodel.v1.particle.world.WorldEmitterManager::onClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register(com.github.mcmodderanchor.simplebedrockmodel.v1.particle.world.WorldEmitterManager::onLoggingOut);

        // SBM's own client initializer is excluded from the port; register the parts TACZ relies on for
        // first-person bedrock particles (muzzle effects): their clock, their ticker and the camera values.
        cn.sh1rocu.simplebedrockmodel.api.event.RenderFrameEvent.EVENT.register(com.github.mcmodderanchor.simplebedrockmodel.v1.client.event.ClientAnimationClockTicker::onRenderTick);
        ClientPlayConnectionEvents.DISCONNECT.register(com.github.mcmodderanchor.simplebedrockmodel.v1.client.event.ClientAnimationClockTicker::onLoggingOut);
        cn.sh1rocu.simplebedrockmodel.api.event.RenderFrameEvent.EVENT.register(com.github.mcmodderanchor.simplebedrockmodel.v1.client.handler.FirstPersonRenderHandler::tickAnimation);
        ClientPlayConnectionEvents.DISCONNECT.register(com.github.mcmodderanchor.simplebedrockmodel.v1.client.handler.FirstPersonRenderHandler::onPlayerLoggedOut);
        cn.sh1rocu.simplebedrockmodel.api.event.ViewportEvent.CAMERA.register(cn.sh1rocu.simplebedrockmodel.api.event.BaseEvent.LOWEST, com.github.mcmodderanchor.simplebedrockmodel.v1.particle.render.CameraStateCache::onComputeCameraAngles);
        cn.sh1rocu.simplebedrockmodel.api.event.ViewportEvent.FOV.register(cn.sh1rocu.simplebedrockmodel.api.event.BaseEvent.LOWEST, com.github.mcmodderanchor.simplebedrockmodel.v1.particle.render.CameraStateCache::onComputeFov);
        ClientTickEvents.START_CLIENT_TICK.register(TickAnimationEvent::tickAnimation);
        ClientTickEvents.END_CLIENT_TICK.register(TickAnimationEvent::tickAnimation);
        RenderFrameEvent.EVENT.register(TickAnimationEvent::tickAnimation);

        ItemTooltipCallback.EVENT.register(TooltipEvent::onTooltip);

        ClientTickEvents.END_CLIENT_TICK.register(AimKey::cancelAim);
        ClientTickEvents.START_CLIENT_TICK.register(AimKey::onAimHoldingPreInput);
        ClientTickEvents.END_CLIENT_TICK.register(AimKey::onAimHoldingPreInput);

        PlayerTickEvent.START.register(ReloadKey::autoReload);

        ClientTickEvents.START_CLIENT_TICK.register(mc -> ShootKey.autoShoot(mc, false));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> ShootKey.autoShoot(mc, true));

        InputEvent.Key.EVENT.register(GunInputHandler::onKeyPress);
        InputEvent.MouseButton.Post.EVENT.register(GunInputHandler::onMousePress);
        InputEvent.MouseButton.Pre.EVENT.register(GunInputHandler::onMousePressPre);

        ClientTickEvents.END_CLIENT_TICK.register(SoundPlayManager::onClientTick);

        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((ctx, outline) -> {
            if (Minecraft.getInstance().hitResult instanceof BlockHitResult blockHitResult) {
                return GunPegboardHighlightEvent.onRenderBlockHighlight(ctx, blockHitResult);
            }
            return true;
        });

        ClientTickEvents.END_CLIENT_TICK.register(DisplayCaseLockHintOverlay::onClientTick);


        ClientPlayConnectionEvents.DISCONNECT.addPhaseOrdering(HIGHEST, HIGH);
        ClientPlayConnectionEvents.DISCONNECT.addPhaseOrdering(HIGH, Event.DEFAULT_PHASE);
        ClientPlayConnectionEvents.DISCONNECT.addPhaseOrdering(Event.DEFAULT_PHASE, LOW);
        ClientPlayConnectionEvents.DISCONNECT.addPhaseOrdering(LOW, LOWEST);
        ClientPlayConnectionEvents.DISCONNECT.register(LOWEST, ClientGunTimeResetEvent::onLoggingOut);

        InputEvent.Key.EVENT.register(GunDisplayCaseClientInteractionEvent::onUseKey);
        InputEvent.MouseButton.Post.EVENT.register(GunDisplayCaseClientInteractionEvent::onUseMouse);

        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((ctx, outline) -> {
            if (Minecraft.getInstance().hitResult instanceof BlockHitResult blockHitResult) {
                return GunDisplayCaseHighlightEvent.onRenderBlockHighlight(ctx, blockHitResult);
            }
            return true;
        });
    }
}
