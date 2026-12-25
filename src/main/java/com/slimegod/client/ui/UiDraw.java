package com.slimegod.client.ui;

import net.minecraft.client.gui.GuiGraphics;

/** Dibujo de los paneles e iconos de la interfaz (todo por codigo, sin texturas). */
final class UiDraw {
    static final int BORDER = 0xFF63E6FF;
    static final int TEXT = 0xFFD8F6FF;

    static final String[] BARS = {
            "........ww", "........ww", "....ww..ww", "....ww..ww", "ww..ww..ww",
            "ww..ww..ww", "ww..ww..ww", "ww..ww..ww"};
    static final String[] STAR = {
            "....ww....", "....ww....", "...wwww...", "wwwwwwwwww", ".wwwwwwww.",
            "..wwwwww..", "..wwwwww..", ".www..www.", ".ww....ww."};
    static final String[] PALETTE = {
            "...yyyy...", ".yybbyyyy.", ".yybbyrry.", "yyyyyyrryy", "ybbyyyyyyy",
            "ybbyyyy...", ".yyggyyy..", "..yggyyy..", "...yyyy..."};
    static final String[] GEAR = {
            "....ss....", ".ss.ss.ss.", ".ssssssss.", "..ss..ss..", "sss....sss",
            "sss....sss", "..ss..ss..", ".ssssssss.", ".ss.ss.ss.", "....ss...."};
    static final String[] PENCIL = {
            ".......rr.", "......yrrr", ".....yyyr.", "....yyy...", "...yyy....",
            "..yyy.....", ".wyy......", ".ww.......", "k........."};

    private UiDraw() {}

    /** Panel con borde celeste y esquinas recortadas, como en el dibujo del usuario. */
    static void panel(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x + 3, y, x + w - 3, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, border);
        g.fill(x, y + 3, x + w, y + h - 3, border);
        g.fill(x + 4, y + 2, x + w - 4, y + h - 2, fill);
        g.fill(x + 2, y + 4, x + w - 2, y + h - 4, fill);
    }

    /** Icono pixel art: cada letra es un color. */
    static void icon(GuiGraphics g, String[] rows, int x, int y, int pixel) {
        for (int row = 0; row < rows.length; row++) {
            for (int col = 0; col < rows[row].length(); col++) {
                int color = switch (rows[row].charAt(col)) {
                    case 'w' -> 0xFF6FE0FF;
                    case 'y' -> 0xFFF2C94C;
                    case 'r' -> 0xFFC0506A;
                    case 'g' -> 0xFF2FA88F;
                    case 'b' -> 0xFF2F80ED;
                    case 's' -> 0xFFD5E4FF;
                    case 'k' -> 0xFF202030;
                    default -> 0;
                };
                if (color != 0) {
                    g.fill(x + col * pixel, y + row * pixel, x + (col + 1) * pixel, y + (row + 1) * pixel, color);
                }
            }
        }
    }
}
