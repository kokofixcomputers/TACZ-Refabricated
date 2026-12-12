package com.tacz.guns.client.init;

import com.tacz.guns.GunMod;
import com.tacz.guns.api.client.other.ThirdPersonManager;
import com.tacz.guns.client.gui.overlay.*;
import com.tacz.guns.client.input.GunInputHandler;
import com.tacz.guns.client.resource.ClientAssetsManager;
import com.tacz.guns.client.sound.SoundPlayManager;
import com.tacz.guns.client.tooltip.*;
import com.tacz.guns.compat.ar.ARCompat;
import com.tacz.guns.init.ModBlocks;
import com.tacz.guns.init.ModItems;
import com.tacz.guns.inventory.tooltip.*;
import com.tacz.guns.item.AmmoBoxItem;
import com.tacz.guns.util.RenderHelper;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Environment(EnvType.CLIENT)
public class ClientSetupEvent {
    public static void init() {
        onRegisterShaders();
        registerKeyMappings();
        registerClientTooltips();
        registerGuiOverlays();
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> onClientSetup());
        onClientResourceReload();
    }

    public static void onRegisterShaders() {
        // STAGE2: scope lens render-to-texture setup goes here.
    }

    public static void registerKeyMappings() {
        // 注册键位
        GunInputHandler.registerKeyMappings();
    }

    public static void registerClientTooltips() {
        // Fabric removed TooltipComponentCallback in 26.x; ClientTooltipComponentMixin does the dispatch.
    }

    public static ClientTooltipComponent createTooltip(net.minecraft.world.inventory.tooltip.TooltipComponent tooltip) {
        if (tooltip instanceof GunTooltip gunTooltip) {
            return new ClientGunTooltip(gunTooltip);
        }
        if (tooltip instanceof AmmoBoxTooltip ammoBoxTooltip) {
            return new ClientAmmoBoxTooltip(ammoBoxTooltip);
        }
        if (tooltip instanceof AttachmentItemTooltip attachmentItemTooltip) {
            return new ClientAttachmentItemTooltip(attachmentItemTooltip);
        }
        if (tooltip instanceof AmmoStorageTooltip ammoStorageTooltip) {
            return new ClientAmmoStorageTooltip(ammoStorageTooltip);
        }
        if (tooltip instanceof BlockItemTooltip blockItemTooltip) {
            return new ClientBlockItemTooltip(blockItemTooltip);
        }
        return null;
    }

    public static void registerGuiOverlays() {
        // 注册 HUD
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath("tacz", "gun_hud_overlay"), GunHudOverlay.INSTANCE);
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath("tacz", "heat_bar_overlay"), HeatBarOverlay.INSTANCE);
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath("tacz", "kill_amount_overlay"), KillAmountOverlay.INSTANCE);
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath("tacz", "interact_key_text_overlay"), InteractKeyTextOverlay.INSTANCE);
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath("tacz", "display_case_lock_hint_overlay"), DisplayCaseLockHintOverlay.INSTANCE);
    }

    public static void onClientSetup() {
        RenderHelper.initializeItemEntityStencil();

        // 注册自己的的硬编码第三人称动画
        ThirdPersonManager.registerDefault();

        // STAGE2: ammo box tint (ColorProviderRegistry), ammo_box variant predicate (ItemProperties) and the display
        // case cutout layer (BlockRenderLayerMap) are data-driven in 26.x: items/*.json tints + block model render_type.

        // 初始化自己的枪包下载器
//       ClientGunPackDownloadManager.init();

//        // 与 player animator 的兼容
//       PlayerAnimatorCompat.init();

        // 与 Shoulder Surfing Reloaded 的兼容
        com.tacz.guns.compat.shouldersurfing.ShoulderSurfingCompat.init();

        // 与 Controllable 的兼容
        // STAGE3: ControllableCompat.init();

        // 与 Accelerated Rendering 的兼容
        // STAGE3: ARCompat.init();

        com.tacz.guns.compat.zoomify.ZoomifyCompat.init();
        // STAGE3: ImmediatelyFastCompat.init();
    }

    public static void onClientResourceReload() {
        // STAGE3: PlayerAnimatorCompat.init();

        var clientRegistry = ResourceManagerHelper.get(PackType.CLIENT_RESOURCES);
        clientRegistry.registerReloadListener(new IdentifiableResourceReloadListener() {
            static final Identifier ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "sound_manager");

            @Override
            public Identifier getFabricId() {
                return ID;
            }

            @Override
            public CompletableFuture<Void> reload(net.minecraft.server.packs.resources.PreparableReloadListener.SharedState currentReload, Executor taskExecutor, PreparationBarrier barrier, Executor gameExecutor) {
                return barrier.wait(Void.TYPE).thenRunAsync(SoundPlayManager::clearSoundResourceCache, gameExecutor);
            }
        });
        ClientAssetsManager.INSTANCE.reloadAndRegister(clientRegistry::registerReloadListener);
        // STAGE3: PlayerAnimatorCompat reload listener
    }
}
