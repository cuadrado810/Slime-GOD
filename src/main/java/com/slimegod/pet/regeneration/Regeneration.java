package com.slimegod.pet.regeneration;

import net.minecraft.nbt.CompoundTag;

/**
 * Tiempos de la derrota y regeneracion del slime (en ticks; 20 ticks = 1 segundo).
 *
 * Linea de tiempo desde que lo derrotan (t = 0):
 *   0 .. BURST_TICKS                      el slime "explota desde dentro": los cubitos salen despedidos, caen al suelo
 *                                         y alli se quedan; en el centro queda flotando el NUCLEO (morado).
 *   BURST_TICKS .. COOLDOWN_TICKS         inactivo: cubitos en el suelo, nucleo flotando (recuperacion de 2 minutos).
 *                                         Clic derecho sobre el slime = cuanto falta.
 *   COOLDOWN_TICKS .. TOTAL_TICKS         los cubitos vuelven al nucleo hasta reformar el slime; el nucleo se funde.
 *   TOTAL_TICKS en adelante               el slime vuelve a estar activo.
 *
 * El instante de la derrota se guarda como hora de juego absoluta, asi la cuenta sigue aunque el slime
 * se descargue o se recree junto al jugador.
 */
public final class Regeneration {
    /** Vida: recupera 1 punto (medio corazon) cada 10 segundos. */
    public static final int HEAL_INTERVAL_TICKS = 200;
    /** Al comer cura al instante 1 punto por cada punto de nutricion (pan = 5). */
    public static final float FOOD_HEAL_PER_NUTRITION = 1.0F;

    /** Orden de magnitud de lo que tarda la explosion (cada cubito cae segun su altura; ver SlimeGodModel). */
    public static final int BURST_TICKS = 30;
    /** Tiempo hasta que empieza el reagrupamiento: 2 minutos (decision del usuario). */
    public static final int COOLDOWN_TICKS = 2 * 60 * 20;
    /** Duracion del reagrupamiento (PROVISIONAL). */
    public static final int REGROUP_TICKS = 25;
    public static final int TOTAL_TICKS = COOLDOWN_TICKS + REGROUP_TICKS;

    private Regeneration() {}

    /** Ticks que le quedan de recuperacion segun una copia guardada del slime (0 si no esta derrotado). */
    public static long remainingTicks(CompoundTag snapshot, long gameTime) {
        if (snapshot == null || !snapshot.contains("DefeatStart")) {
            return 0L;
        }
        long start = snapshot.getLong("DefeatStart");
        if (start < 0L) {
            return 0L;
        }
        return Math.max(0L, TOTAL_TICKS - (gameTime - start));
    }
}
