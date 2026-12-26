package com.slimegod.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Boton azul con icono. */
class SlimeButton extends Button {
    /** Numero de icono, o -1 si es un boton de texto. */
    private final int icon;
    /** true = solo el icono, sin fondo (el lapiz). */
    private final boolean bare;

    SlimeButton(int x, int y, int w, int h, Component text, int icon, boolean bare, OnPress onPress) {
        super(x, y, w, h, text, onPress, DEFAULT_NARRATION);
        this.icon = icon;
        this.bare = bare;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean hover = this.isHoveredOrFocused();
        int x = this.getX();
        int y = this.getY();
        if (this.bare) {
            g.pose().pushPose();
            g.pose().translate(x + this.width / 2.0F, y + this.height / 2.0F - (hover ? 1 : 0), 0.0F);
            g.pose().scale(0.6F, 0.6F, 1.0F);   // tamano del lapiz (el raton encima lo sube un poco)
            UiDraw.icon(g, this.icon, -16, -16);
            g.pose().popPose();
            return;
        }
        var font = Minecraft.getInstance().font;
        int textY = y + (this.height - 8) / 2;
        if (this.icon < 0) {
            UiDraw.panel(g, x, y, this.width, this.height,
                    hover ? 0xF02A67C8 : 0xF0143C8C, hover ? 0xFFFFFFFF : UiDraw.BORDER);
            g.drawCenteredString(font, this.getMessage(), x + this.width / 2, textY, UiDraw.TEXT);
        } else {
            UiDraw.image(g, UiDraw.BUTTON, x, y, 0, hover ? 52 : 0, 132, 52, 132, 104);
            UiDraw.icon(g, this.icon, x + 8, y + 10);
            g.drawString(font, this.getMessage(), x + 43, textY, UiDraw.TEXT);
        }
    }
}
