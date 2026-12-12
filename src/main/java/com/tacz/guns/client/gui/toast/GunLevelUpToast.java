package com.tacz.guns.client.gui.toast;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;

@Environment(EnvType.CLIENT)
public class GunLevelUpToast implements Toast {
    private final Component title;
    private final Component subTitle;
    private final ItemStack icon;

    public GunLevelUpToast(ItemStack icon, Component titleComponent, @Nullable Component subtitle) {
        this.icon = icon;
        this.title = titleComponent;
        this.subTitle = subtitle;
    }

    private Visibility wanted = Visibility.SHOW;

    @Override
    public Visibility getWantedVisibility() {
        return wanted;
    }

    @Override
    public void update(net.minecraft.client.gui.components.toasts.ToastManager manager, long fullyVisibleForMs) {
        wanted = fullyVisibleForMs >= 5000L ? Visibility.HIDE : Visibility.SHOW;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, long fullyVisibleForMs) {
        // upstream: unused class, rendering was already commented out.
    }
}
