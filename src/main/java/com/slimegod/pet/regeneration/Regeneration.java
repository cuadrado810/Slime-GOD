package com.slimegod.pet.regeneration;

import net.minecraft.nbt.CompoundTag;

/**
 * Tiempos de la derrota y regeneracion del slime (en ticks; 20 ticks = 1 segundo).
 *
 * Linea de tiempo desde que lo derrotan (t = 0):
 *   0 .. BURST_TICKS                      los cubitos salen despedidos y se dispersan; el nucleo desaparece.
 *   BURST_TICKS .. COOLDOWN_TICKS         inactivo: los cubitos flotan dispersos (recuperacion de 2 minutos).
 *   COOLDOWN_TICKS .. TOTAL_TICKS         el nucleo reaparece y los cubitos vuelven a el hasta reformar el slime.
 *   TOTAL_TICKS en adelante               el slime vuelve a estar activo.
 *
 * El instante de la derrota se guarda como hora de juego absoluta, asi la cuenta sigue aunque el slime
 * se descargue o se recree junto al jugador.
 */
public final class Regeneration {
    /** Duracion de la dispersion inicial (decision del usuario: recuperacion = 2 minutos en total). */
    public static final int BURST_TICKS = 18;
    /** Tiempo hasta que el nucleo reaparece: 2 minutos (decision del usuario). */
    public static final int COOLDOWN_TICKS = 2 * 60 * 20;
    /** Duracion del reagrupamiento (PROVISIONAL). */
    public static final int REGROUP_TICKS = 40;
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
