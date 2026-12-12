package com.tacz.guns.client.gui.components.refit;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tacz.guns.client.gui.GunRefitScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import javax.annotation.Nonnull;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public class RefitUnloadButton extends Button implements IComponentTooltip {
    public RefitUnloadButton(int pX, int pY, Button.OnPress pOnPress) {
        super(pX, pY, 8, 8, Component.empty(), pOnPress, DEFAULT_NARRATION);
    }

    @Override
    protected void extractContents(@Nonnull GuiGraphicsExtractor graphics) {

        int x = getX(), y = getY();
        if (isHighlighted()) {
            graphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, GunRefitScreen.UNLOAD_TEXTURE, x, y, (float)0, (float)0, width, height, 80, 80, 160, 80);
        } else {
            graphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, GunRefitScreen.UNLOAD_TEXTURE, x, y, (float)80, (float)0, width, height, 80, 80, 160, 80);
        }

    }

    @Override
    public void renderTooltip(Consumer<List<Component>> consumer) {
        if (this.isHighlighted()) {
            consumer.accept(Collections.singletonList(Component.translatable("tooltip.tacz.refit.unload")));
        }
    }
}
