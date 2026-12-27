package com.slimegod.entity.appearance;

/**
 * Sistema de aspecto: colores del slime.
 *
 * Con el color predeterminado, el slime usa su textura en color (degradado cian -> azul).
 * Con otro color (elegido en Personalizacion), usa la textura gris multiplicada por ese color.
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
}
