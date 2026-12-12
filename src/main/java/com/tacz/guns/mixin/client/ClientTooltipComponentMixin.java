package com.tacz.guns.mixin.client;

import com.tacz.guns.client.init.ClientSetupEvent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replaces Fabric's removed TooltipComponentCallback. */
@Mixin(ClientTooltipComponent.class)
public interface ClientTooltipComponentMixin {
    @Inject(method = "create(Lnet/minecraft/world/inventory/tooltip/TooltipComponent;)Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipComponent;",
            at = @At("HEAD"), cancellable = true)
    private static void tacz$create(TooltipComponent component, CallbackInfoReturnable<ClientTooltipComponent> cir) {
        ClientTooltipComponent result = ClientSetupEvent.createTooltip(component);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
