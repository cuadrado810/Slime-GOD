package com.slimegod.entity.appearance;

import com.slimegod.SlimeGodMod;
import net.minecraft.resources.ResourceLocation;

/**
 * Expresiones faciales del slime. Cada una tiene su propia textura de cara.
 * En la Fase 2 las necesidades (hambre, afecto, juego) decidiran cual se muestra.
 */
public enum SlimeExpression {
    NEUTRAL("neutral"),
    HAPPY("happy"),
    LOVE("love"),
    SLEEPING("sleeping"),
    ANGRY("angry");

    private final ResourceLocation texture;

    SlimeExpression(String name) {
        this.texture = SlimeGodMod.id("textures/entity/face_" + name + ".png");
    }

    public ResourceLocation texture() {
        return texture;
    }
}
