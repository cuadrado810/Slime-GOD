package com.slimegod.manager;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Datos del mundo (se guardan en data/slimegod_slimes.dat) que recuerdan, para cada jugador,
 * donde esta su slime y una copia de su estado. Funcionan aunque el jugador este desconectado
 * y aunque el slime este en un chunk descargado o en otra dimension.
 *
 * Un jugador tiene como mucho UN registro, asi que tiene como mucho un slime.
 */
public class SlimeGodSavedData extends SavedData {
    private static final String NAME = "slimegod_slimes";

    /** Donde esta el slime. */
    public enum Mode {
        /** Existe como entidad en el mundo (activeId es su UUID). */
        WORLD,
        /** Lo lleva su dueno como un gorro en la cabeza; no es una entidad. */
        HAT,
        /** Esta guardado en su orbe; no es una entidad. */
        STORED
    }

    public static class Record {
        public Mode mode = Mode.STORED;
        /** UUID de la entidad activa (solo en modo WORLD). */
        public UUID activeId;
        /** Copia del estado del slime (NBT de la entidad). Puede estar vacia en un registro nuevo. */
        public CompoundTag snapshot = new CompoundTag();
    }

    private final Map<UUID, Record> records = new HashMap<>();

    public static SlimeGodSavedData of(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(SlimeGodSavedData::new, SlimeGodSavedData::load, null), NAME);
    }

    public Record get(UUID owner) {
        return this.records.get(owner);
    }

    public Record getOrCreate(UUID owner) {
        return this.records.computeIfAbsent(owner, id -> new Record());
    }

    public void setWorld(UUID owner, UUID entityId, CompoundTag snapshot) {
        Record r = this.getOrCreate(owner);
        r.mode = Mode.WORLD;
        r.activeId = entityId;
        if (snapshot != null) {
            r.snapshot = snapshot;
        }
        this.setDirty();
    }

    public void setHat(UUID owner, CompoundTag snapshot) {
        Record r = this.getOrCreate(owner);
        r.mode = Mode.HAT;
        r.activeId = null;
        r.snapshot = snapshot;
        this.setDirty();
    }

    public void setStored(UUID owner, CompoundTag snapshot) {
        Record r = this.getOrCreate(owner);
        r.mode = Mode.STORED;
        r.activeId = null;
        if (snapshot != null) {
            r.snapshot = snapshot;
        }
        this.setDirty();
    }

    public void updateSnapshot(UUID owner, CompoundTag snapshot) {
        Record r = this.records.get(owner);
        if (r != null) {
            r.snapshot = snapshot;
            this.setDirty();
        }
    }

    // ------------------------------------------------------------------ guardado

    public static SlimeGodSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        SlimeGodSavedData data = new SlimeGodSavedData();
        ListTag list = tag.getList("Slimes", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.hasUUID("Owner")) {
                continue;
            }
            Record r = new Record();
            try {
                r.mode = Mode.valueOf(entry.getString("Mode"));
            } catch (IllegalArgumentException e) {
                r.mode = Mode.STORED;
            }
            if (entry.hasUUID("ActiveId")) {
                r.activeId = entry.getUUID("ActiveId");
            }
            r.snapshot = entry.getCompound("Snapshot");
            data.records.put(entry.getUUID("Owner"), r);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Record> e : this.records.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Owner", e.getKey());
            entry.putString("Mode", e.getValue().mode.name());
            if (e.getValue().activeId != null) {
                entry.putUUID("ActiveId", e.getValue().activeId);
            }
            entry.put("Snapshot", e.getValue().snapshot);
            list.add(entry);
        }
        tag.put("Slimes", list);
        return tag;
    }
}
