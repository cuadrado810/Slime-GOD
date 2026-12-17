package com.slimegod.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Lo que el cliente sabe sobre que jugadores llevan el slime como gorro y de que color.
 * Solo es un contenedor de datos (sin clases graficas), asi que es seguro en cualquier lado.
 */
public final class ClientHatState {
    private static final Map<UUID, Integer> WEARING = new HashMap<>();

    private ClientHatState() {}

    public static void set(UUID player, boolean worn, int color) {
        if (worn) {
            WEARING.put(player, color);
        } else {
            WEARING.remove(player);
        }
    }

    public static boolean isWearing(UUID player) {
        return WEARING.containsKey(player);
    }

    /** Color del slime que lleva ese jugador, o -1 si no lleva ninguno. */
    public static int colorOf(UUID player) {
        Integer color = WEARING.get(player);
        return color == null ? -1 : color;
    }

    public static void clear() {
        WEARING.clear();
    }
}
