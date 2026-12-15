package com.slimegod.entity.appearance;

import net.minecraft.world.item.DyeColor;

/**
 * Sistema de aspecto: colores del slime.
 * El color por defecto es azul celeste; se cambia dandole un tinte (dye).
 */
public final class PetColors {
    /** Azul celeste (RGB). */
    public static final int DEFAULT_COLOR = 0x4FB9F7;

    private PetColors() {}

    /** Color RGB que corresponde a cada tinte de Minecraft. */
    public static int rgb(DyeColor dye) {
        return switch (dye) {
            case WHITE -> 0xF2F2F2;
            case ORANGE -> 0xF9801D;
            case MAGENTA -> 0xC74EBD;
            case LIGHT_BLUE -> 0x3AB3DA;
            case YELLOW -> 0xFED83D;
            case LIME -> 0x80C71F;
            case PINK -> 0xF38BAA;
            case GRAY -> 0x6B7378;
            case LIGHT_GRAY -> 0x9D9D97;
            case CYAN -> 0x169C9C;
            case PURPLE -> 0x8932B8;
            case BLUE -> 0x3C44AA;
            case BROWN -> 0x835432;
            case GREEN -> 0x5E7C16;
            case RED -> 0xB02E26;
            case BLACK -> 0x3A3A40;
        };
    }
}
