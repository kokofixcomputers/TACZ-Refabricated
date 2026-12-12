package com.tacz.guns.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Replacements for removed AbstractWidget/GuiGraphics helpers. */
public final class GuiHelper {
    private GuiHelper() {
    }

    /** Old AbstractWidget#renderScrollingString: clipped single-line text, centred vertically in the box. Does not marquee. */
    public static void scrollingString(GuiGraphicsExtractor g, Font font, Component text, int minX, int minY, int maxX, int maxY, int color) {
        int y = (minY + maxY - font.lineHeight) / 2 + 1;
        g.enableScissor(minX, minY, maxX, maxY);
        g.text(font, text, minX, y, color | 0xFF000000);
        g.disableScissor();
    }

    /** Variant for centred buttons (old 4-arg renderScrollingString(g, font, margin, color) on the widget message). */
    public static void centeredClipped(GuiGraphicsExtractor g, Font font, Component text, int minX, int minY, int maxX, int maxY, int color) {
        int width = font.width(text);
        int x = Math.max(minX, (minX + maxX - width) / 2);
        int y = (minY + maxY - font.lineHeight) / 2 + 1;
        g.enableScissor(minX, minY, maxX, maxY);
        g.text(font, text, x, y, color | 0xFF000000);
        g.disableScissor();
    }
}
