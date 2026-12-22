package com.slimegod.pet.needs;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/**
 * Necesidades del slime: HAMBRE y AFECTO (0 a 100 cada una).
 *
 * Decisiones del usuario:
 *  - Come cualquier comida de Minecraft.
 *  - No hay caricias. El afecto sube JUGANDO con el (pelota) y, mucho menos, dandole de comer.
 *  - El hambre tarda unos 60 minutos de juego en vaciarse.
 *
 * Los valores marcados PROVISIONAL no los ha decidido el usuario: se pueden ajustar aqui.
 * El tiempo solo pasa mientras el slime esta en el mundo (no en la cabeza ni en el orbe).
 */
public class PetNeeds {
    public static final float MAX = 100.0F;

    /** Hambre: baja de 100 a 0 en 60 minutos (decision del usuario). */
    public static final float HUNGER_PER_TICK = MAX / (60.0F * 60.0F * 20.0F);

    // ---- PROVISIONAL ----
    /** Afecto: baja de 100 a 0 en 90 minutos. */
    public static final float AFFECTION_PER_TICK = MAX / (90.0F * 60.0F * 20.0F);
    /** Puntos de hambre que da cada punto de nutricion de la comida (pan = 5 -> 25 puntos). */
    public static final float FOOD_POINTS_PER_NUTRITION = 5.0F;
    /** Afecto que se gana comiendo (poco)... */
    public static final float AFFECTION_FROM_FOOD = 5.0F;
    /** ...y jugando (mucho mas, como pidio el usuario). */
    public static final float AFFECTION_FROM_PLAY = 25.0F;
    /** Con tanta hambre o menos se considera "con hambre". */
    public static final float HUNGRY_BELOW = 20.0F;
    /** Con tanta hambre o mas no quiere comer mas. */
    public static final float FULL_ABOVE = 95.0F;
    /** Valores iniciales de un slime nuevo. */
    public static final float START_HUNGER = MAX;
    public static final float START_AFFECTION = 50.0F;

    private float hunger = START_HUNGER;
    private float affection = START_AFFECTION;

    /** Se llama una vez por tick mientras el slime esta en el mundo. */
    public void tick() {
        this.hunger = Math.max(0.0F, this.hunger - HUNGER_PER_TICK);
        this.affection = Math.max(0.0F, this.affection - AFFECTION_PER_TICK);
    }

    public float getHunger() {
        return this.hunger;
    }

    public float getAffection() {
        return this.affection;
    }

    public void setHunger(float value) {
        this.hunger = Mth.clamp(value, 0.0F, MAX);
    }

    public void setAffection(float value) {
        this.affection = Mth.clamp(value, 0.0F, MAX);
    }

    public boolean isHungry() {
        return this.hunger <= HUNGRY_BELOW;
    }

    public boolean isFull() {
        return this.hunger >= FULL_ABOVE;
    }

    /** Come algo con esa nutricion. */
    public void feed(int nutrition) {
        this.hunger = Math.min(MAX, this.hunger + Math.max(1, nutrition) * FOOD_POINTS_PER_NUTRITION);
        this.affection = Math.min(MAX, this.affection + AFFECTION_FROM_FOOD);
    }

    /** Ha jugado (ha traido la pelota). */
    public void play() {
        this.affection = Math.min(MAX, this.affection + AFFECTION_FROM_PLAY);
    }

    public void save(CompoundTag tag) {
        tag.putFloat("Hunger", this.hunger);
        tag.putFloat("Affection", this.affection);
    }

    public void load(CompoundTag tag) {
        if (tag.contains("Hunger")) {
            this.hunger = Mth.clamp(tag.getFloat("Hunger"), 0.0F, MAX);
        }
        if (tag.contains("Affection")) {
            this.affection = Mth.clamp(tag.getFloat("Affection"), 0.0F, MAX);
        }
    }
}
