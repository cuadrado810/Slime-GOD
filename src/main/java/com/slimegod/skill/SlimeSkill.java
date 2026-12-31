package com.slimegod.skill;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Habilidades del arbol. De momento solo se aprenden y se guardan; su efecto en el juego
 * se programara mas adelante. No cambiar el orden: se guardan por posicion.
 */
public enum SlimeSkill {
    SWORD_ASSIMILATION("sword"),
    ARMOR_ASSIMILATION("helmet"),
    WEB_SHOOTER("web"),
    WEB_CABLE("cable");

    private final String key;

    SlimeSkill(String key) {
        this.key = key;
    }

    /** Objeto que se gasta al aprenderla, o null si no pide nada. */
    public Item requirement() {
        return this == WEB_SHOOTER ? Items.COBWEB : this == WEB_CABLE ? Items.CHAIN : null;
    }

    /** Nombre corto, usado en las traducciones (gui.slimegod.skill.<key>...). */
    public String key() {
        return this.key;
    }
}
