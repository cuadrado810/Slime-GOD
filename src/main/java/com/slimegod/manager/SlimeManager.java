package com.slimegod.manager;

import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.appearance.PetColors;
import com.slimegod.network.HatSyncPayload;
import com.slimegod.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;
import java.util.UUID;

/**
 * Cerebro del slime de cada jugador. Se encarga de que:
 *  - cada jugador tenga UN solo slime (aunque su chunk este descargado o este en otra dimension);
 *  - el slime aparezca junto al jugador aunque este lejos o en otra dimension ("siempre cargado");
 *  - el slime pueda ir en la cabeza como un gorro (sin ser una entidad: no se desmonta en portales);
 *  - al morir el jugador, el slime vuelva a su orbe.
 *
 * Todo el estado esta en SlimeGodSavedData. El slime "recuerda" su estado en una copia (snapshot)
 * del NBT de la entidad, que se actualiza cada pocos segundos mientras esta en el mundo.
 */
public final class SlimeManager {
    private SlimeManager() {}

    // ------------------------------------------------------------------ busqueda

    /** La entidad con ese UUID si esta cargada, en cualquier dimension. */
    public static SlimeGodEntity findEntity(MinecraftServer server, UUID id) {
        if (id == null) {
            return null;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(id);
            if (entity instanceof SlimeGodEntity slime && slime.isAlive()) {
                return slime;
            }
        }
        return null;
    }

    private static CompoundTag snapshotOf(SlimeGodEntity slime) {
        CompoundTag tag = new CompoundTag();
        return slime.save(tag) ? tag : null;
    }

    // ------------------------------------------------------------------ orbe

    /** Usar el orbe: crea el slime, lo trae a tu lado o lo saca del orbe. */
    public static void summonFromOrb(ServerPlayer player) {
        MinecraftServer server = player.server;
        SlimeGodSavedData data = SlimeGodSavedData.of(server);
        SlimeGodSavedData.Record record = data.get(player.getUUID());

        if (record != null && record.mode == SlimeGodSavedData.Mode.HAT) {
            player.displayClientMessage(Component.translatable("message.slimegod.summon.perched"), true);
            return;
        }

        if (record != null && record.mode == SlimeGodSavedData.Mode.WORLD) {
            SlimeGodEntity existing = findEntity(server, record.activeId);
            if (existing != null && existing.level() == player.level()) {
                existing.getNavigation().stop();
                existing.moveTo(player.getX(), player.getY(), player.getZ(), existing.getYRot(), existing.getXRot());
                existing.setDeltaMovement(0.0D, 0.0D, 0.0D);
                player.displayClientMessage(Component.translatable("message.slimegod.summon.teleported"), true);
                splash(player);
                return;
            }
            // Esta lejos, descargado o en otra dimension: se vuelve a crear a tu lado.
            recall(player, record, existing, data);
            player.displayClientMessage(Component.translatable("message.slimegod.summon.teleported"), true);
            splash(player);
            return;
        }

        // Sin slime todavia, o guardado en el orbe.
        CompoundTag snapshot = record != null ? record.snapshot : null;
        boolean fresh = snapshot == null || snapshot.isEmpty();
        spawnNear(player, snapshot, data);
        player.displayClientMessage(Component.translatable(
                fresh ? "message.slimegod.summon.spawned" : "message.slimegod.summon.teleported"), true);
        splash(player);
    }

    // ------------------------------------------------------------------ gorro

    /** Pone el slime en la cabeza de su dueno (se convierte en un dato, ya no es una entidad). */
    public static void putOnHead(ServerPlayer player, SlimeGodEntity slime) {
        if (!slime.isOwnedBy(player)) {
            return;
        }
        CompoundTag snapshot = snapshotOf(slime);
        if (snapshot == null) {
            return;
        }
        SlimeGodSavedData.of(player.server).setHat(player.getUUID(), snapshot);
        player.serverLevel().sendParticles(ParticleTypes.ITEM_SLIME,
                slime.getX(), slime.getY() + 0.2D, slime.getZ(), 10, 0.2D, 0.1D, 0.2D, 0.05D);
        slime.playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.8F, 1.2F);
        slime.discard();
        syncHat(player, true, colorOf(snapshot));
        player.displayClientMessage(Component.translatable("message.slimegod.hat.on"), true);
    }

    /** Baja el slime de la cabeza y lo deja a tu lado (boton del inventario). */
    public static void takeOffHead(ServerPlayer player) {
        SlimeGodSavedData data = SlimeGodSavedData.of(player.server);
        SlimeGodSavedData.Record record = data.get(player.getUUID());
        if (record == null || record.mode != SlimeGodSavedData.Mode.HAT) {
            syncHat(player, false, PetColors.DEFAULT_COLOR);   // por si el cliente estaba desincronizado
            return;
        }
        spawnNear(player, record.snapshot, data);
        syncHat(player, false, PetColors.DEFAULT_COLOR);
        splash(player);
    }

    // ------------------------------------------------------------------ muerte

    /** Al morir el jugador, el slime vuelve a su orbe (este donde este). */
    public static void returnToOrb(ServerPlayer player) {
        SlimeGodSavedData data = SlimeGodSavedData.of(player.server);
        SlimeGodSavedData.Record record = data.get(player.getUUID());
        if (record == null || record.mode == SlimeGodSavedData.Mode.STORED) {
            return;
        }
        boolean wasHat = record.mode == SlimeGodSavedData.Mode.HAT;
        CompoundTag snapshot = record.snapshot;
        if (record.mode == SlimeGodSavedData.Mode.WORLD) {
            SlimeGodEntity entity = findEntity(player.server, record.activeId);
            if (entity != null) {
                CompoundTag fresh = snapshotOf(entity);
                if (fresh != null) {
                    snapshot = fresh;
                }
                ((ServerLevel) entity.level()).sendParticles(ParticleTypes.ITEM_SLIME,
                        entity.getX(), entity.getY() + 0.2D, entity.getZ(), 12, 0.2D, 0.1D, 0.2D, 0.05D);
                entity.discard();
            }
        }
        data.setStored(player.getUUID(), snapshot);
        if (wasHat) {
            syncHat(player, false, PetColors.DEFAULT_COLOR);
        }
    }

    // ------------------------------------------------------------------ mantenimiento

    /**
     * Se llama cada segundo por jugador. Si el slime no esta cargado, o esta en otra dimension,
     * lo vuelve a crear junto al jugador. Asi el slime esta "siempre disponible".
     */
    public static void maintain(ServerPlayer player) {
        if (player.tickCount < 100) {
            return; // al entrar en el mundo se da tiempo a que carguen las entidades cercanas
        }
        SlimeGodSavedData data = SlimeGodSavedData.of(player.server);
        SlimeGodSavedData.Record record = data.get(player.getUUID());
        if (record == null || record.mode != SlimeGodSavedData.Mode.WORLD) {
            return;
        }
        SlimeGodEntity existing = findEntity(player.server, record.activeId);
        if (existing != null && existing.level() == player.level()) {
            return;
        }
        recall(player, record, existing, data);
    }

    /** Recoge el slime (si esta cargado en otro sitio) y lo vuelve a crear junto al jugador. */
    private static void recall(ServerPlayer player, SlimeGodSavedData.Record record,
                               SlimeGodEntity existing, SlimeGodSavedData data) {
        CompoundTag snapshot = record.snapshot;
        if (existing != null) {
            CompoundTag fresh = snapshotOf(existing);
            if (fresh != null) {
                snapshot = fresh;
            }
            existing.discard();
        }
        spawnNear(player, snapshot, data);
    }

    /**
     * Comprobacion que hace cada slime del mundo sobre si mismo. Devuelve sin hacer nada si es el
     * slime activo de su dueno; si no, es un duplicado antiguo y se elimina.
     */
    public static void verify(SlimeGodEntity slime) {
        UUID owner = slime.getOwnerUUID();
        MinecraftServer server = slime.getServer();
        if (owner == null || server == null) {
            return;
        }
        SlimeGodSavedData data = SlimeGodSavedData.of(server);
        SlimeGodSavedData.Record record = data.get(owner);
        if (record == null) {
            // Slime de una version anterior: pasa a ser el slime activo de su dueno.
            data.setWorld(owner, slime.getUUID(), snapshotOf(slime));
            return;
        }
        if (record.mode == SlimeGodSavedData.Mode.WORLD && slime.getUUID().equals(record.activeId)) {
            if (slime.tickCount % 100 == 3) {
                CompoundTag snapshot = snapshotOf(slime);
                if (snapshot != null) {
                    data.updateSnapshot(owner, snapshot);
                }
            }
            return;
        }
        slime.discard(); // duplicado: el slime de este jugador es otro (o esta en la cabeza / en el orbe)
    }

    // ------------------------------------------------------------------ utilidades

    /** Crea el slime junto al jugador (desde una copia guardada o nuevo) y lo marca como el activo. */
    private static void spawnNear(ServerPlayer player, CompoundTag snapshot, SlimeGodSavedData data) {
        ServerLevel level = player.serverLevel();
        SlimeGodEntity slime = null;

        if (snapshot != null && !snapshot.isEmpty()) {
            Optional<Entity> created = EntityType.create(snapshot, level);
            if (created.isPresent() && created.get() instanceof SlimeGodEntity restored) {
                slime = restored;
                slime.setUUID(UUID.randomUUID()); // nueva identidad: el slime antiguo, si sigue en algun chunk, se autodestruira
            }
        }
        if (slime == null) {
            slime = ModEntities.SLIME_GOD.get().create(level);
            if (slime == null) {
                return;
            }
            slime.tame(player);
        }

        slime.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        slime.setDeltaMovement(0.0D, 0.0D, 0.0D);
        slime.fallDistance = 0.0F;
        data.setWorld(player.getUUID(), slime.getUUID(), snapshot);
        level.addFreshEntity(slime);
    }

    private static int colorOf(CompoundTag snapshot) {
        return snapshot != null && snapshot.contains("SlimeColor") ? snapshot.getInt("SlimeColor") : PetColors.DEFAULT_COLOR;
    }

    /** Color con el que se dibuja el gorro de un jugador que lo lleva puesto. */
    public static int hatColor(SlimeGodSavedData.Record record) {
        return colorOf(record.snapshot);
    }

    /** Avisa a los clientes (el propio jugador y los que lo ven) de si lleva el slime en la cabeza. */
    public static void syncHat(ServerPlayer player, boolean worn, int color) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new HatSyncPayload(player.getUUID(), worn, color));
    }

    private static void splash(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.ITEM_SLIME,
                player.getX(), player.getY() + 0.2D, player.getZ(), 15, 0.3D, 0.15D, 0.3D, 0.05D);
        level.playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 1.2F);
    }
}
