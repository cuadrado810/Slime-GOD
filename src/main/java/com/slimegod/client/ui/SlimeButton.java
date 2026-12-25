package com.slimegod.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Boton azul con icono. */
class SlimeButton extends Button {
    private final String[] icon;
    /** true = solo el icono, sin fondo (el lapiz). */
    private final boolean bare;

    SlimeButton(int x, int y, int w, int h, Component text, String[] icon, boolean bare, OnPress onPress) {
        super(x, y, w, h, text, onPress, DEFAULT_NARRATION);
        this.icon = icon;
        this.bare = bare;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean hover = this.isHoveredOrFocused();
        if (this.bare) {
            if (hover) {
                g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x6063E6FF);
            }
            UiDraw.icon(g, this.icon, this.getX() + 2, this.getY() + 2, 1);
            return;
        }
        UiDraw.panel(g, this.getX(), this.getY(), this.width, this.height,
                hover ? 0xF02A67C8 : 0xF0143C8C, hover ? 0xFFFFFFFF : UiDraw.BORDER);
        var font = Minecraft.getInstance().font;
        int textY = this.getY() + (this.height - 8) / 2;
        if (this.icon == null) {
            g.drawCenteredString(font, this.getMessage(), this.getX() + this.width / 2, textY, UiDraw.TEXT);
        } else {
            UiDraw.icon(g, this.icon, this.getX() + 7, this.getY() + (this.height - this.icon.length * 2) / 2, 2);
            g.drawString(font, this.getMessage(), this.getX() + 30, textY, UiDraw.TEXT);
        }
    }
}
