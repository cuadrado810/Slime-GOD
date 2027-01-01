package com.slimegod.entity;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/** Casillas por las que pasa un cable a la altura del cuerpo: los mobs buscan camino rodeandolas. */
public final class WebPaths {
    private static final Map<ResourceKey<Level>, Long2IntOpenHashMap> BLOCKED = new HashMap<>();

    private WebPaths() {}

    static void add(Level level, LongSet cells, int amount) {
        Long2IntOpenHashMap map = BLOCKED.computeIfAbsent(level.dimension(), k -> new Long2IntOpenHashMap());
        for (long cell : cells) {
            if (map.addTo(cell, amount) + amount <= 0) {
                map.remove(cell);
            }
        }
    }

    public static boolean blocked(Level level, int x, int y, int z) {
        Long2IntOpenHashMap map = BLOCKED.get(level.dimension());
        return map != null && !map.isEmpty() && map.containsKey(BlockPos.asLong(x, y, z));
    }
}
