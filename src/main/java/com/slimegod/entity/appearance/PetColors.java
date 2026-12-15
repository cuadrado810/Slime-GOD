package com.slimegod.entity.appearance;

import net.minecraft.world.item.DyeColor;

/**
 * Sistema de aspecto: colores del slime.
 *
 * Sin teñir, el slime usa su textura en color (degradado cian -> azul).
 * Teñido, usa la textura gris multiplicada por el color del tinte.
 */
public final class PetColors {
    /** Valor que significa "sin teñir" (azul celeste de origen). */
    public static final int DEFAULT_COLOR = 0x4FB9F7;
    /** Color por defecto de versiones anteriores del mod; se trata igual que "sin teñir". */
    private static final int LEGACY_DEFAULT_COLOR = 0x5BC8F5;

    private PetColors() {}

    public static boolean isDefault(int rgb) {
        return rgb == DEFAULT_COLOR || rgb == LEGACY_DEFAULT_COLOR;
    }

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
