package com.slimegod.client.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.slimegod.SlimeGodMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Dibujo de los paneles e iconos de la interfaz (las texturas se generan con tools/gui_art.py). */
final class UiDraw {
    static final int BORDER = 0xFF63E6FF;
    static final int TEXT = 0xFFD8F6FF;

    private UiDraw() {}

    /** Panel con borde celeste y esquinas recortadas, como en el dibujo del usuario. */
    static void panel(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x + 3, y, x + w - 3, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, border);
        g.fill(x, y + 3, x + w, y + h - 3, border);
        g.fill(x + 4, y + 2, x + w - 4, y + h - 2, fill);
        g.fill(x + 2, y + 4, x + w - 2, y + h - 4, fill);
    }

    static final ResourceLocation MENU = SlimeGodMod.id("textures/gui/menu.png");
    static final ResourceLocation BUTTON = SlimeGodMod.id("textures/gui/button.png");
    private static final ResourceLocation ICONS = SlimeGodMod.id("textures/gui/icons.png");

    /** Dibuja un trozo de textura respetando la transparencia. */
    static void image(GuiGraphics g, ResourceLocation texture, int x, int y, int u, int v,
                      int w, int h, int textureW, int textureH) {
        RenderSystem.enableBlend();
        g.blit(texture, x, y, u, v, w, h, textureW, textureH);
        RenderSystem.disableBlend();
    }

    /** Icono numero "index": barras, estrella, paleta, engranaje, lapiz. */
    static void icon(GuiGraphics g, int index, int x, int y) {
        image(g, ICONS, x, y, index * 32, 0, 32, 32, 160, 32);
    }

    /** Dibujito de pixeles: 'w' usa el color principal, 's' el de sombra. */
    static void pixels(GuiGraphics g, String[] rows, int x, int y, int main, int shade) {
        for (int row = 0; row < rows.length; row++) {
            for (int col = 0; col < rows[row].length(); col++) {
                char c = rows[row].charAt(col);
                if (c != '.') {
                    int px = x + col * 3 / 2;
                    int py = y + row * 2;
                    g.fill(px, py, px + 2, py + 2, c == 'w' ? main : shade);
                }
            }
        }
    }
}
