package com.slimegod.skill;

/**
 * Habilidades del arbol. De momento solo se aprenden y se guardan; su efecto en el juego
 * se programara mas adelante. No cambiar el orden: se guardan por posicion.
 */
public enum SlimeSkill {
    SWORD_ASSIMILATION("sword"),
    ARMOR_ASSIMILATION("helmet");

    private final String key;

    SlimeSkill(String key) {
        this.key = key;
    }

    /** Nombre corto, usado en las traducciones (gui.slimegod.skill.<key>...). */
    public String key() {
        return this.key;
    }
}
