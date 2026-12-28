package com.slimegod.manager;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.appearance.PetColors;
import com.slimegod.network.HatSyncPayload;
import com.slimegod.pet.regeneration.Regeneration;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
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
 *
 * Todo lo importante deja mensajes en el registro del juego (logs/latest.log) que empiezan por
 * "[SLIME GOD]", para poder ver que ha pasado si algo falla.
 */
public final class SlimeManager {
    /** Si el slime esta a mas de esto del jugador (y no se ha teletransportado solo), se considera atascado. */
    private static final double STUCK_DISTANCE_SQ = 64.0D * 64.0D;
    /** El orbe solo "mueve" al slime si esta cerca; si esta mas lejos se vuelve a crear a tu lado. */
    private static final double NEAR_DISTANCE_SQ = 32.0D * 32.0D;
    /** Tiempo minimo entre dos "re-creaciones" automaticas (ticks), para no crear slimes en bucle. */
    private static final long RECALL_COOLDOWN_TICKS = 100L;

    /** Hora de juego de la ultima vez que se creo el slime de cada jugador (solo memoria). */
    private static final Map<UUID, Long> LAST_SPAWN = new HashMap<>();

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
        ServerLevel level = player.serverLevel();
        SlimeGodSavedData data = SlimeGodSavedData.of(server);
        SlimeGodSavedData.Record record = data.get(player.getUUID());

        if (record != null && record.mode == SlimeGodSavedData.Mode.HAT) {
            player.displayClientMessage(Component.translatable("message.slimegod.summon.perched"), true);
            return;
        }

        if (!level.hasChunkAt(player.blockPosition())) {
            player.displayClientMessage(Component.translatable("message.slimegod.summon.wait"), true);
            return;
        }

        // Si esta derrotado y recuperandose, el orbe no sirve: hay que esperar (decision del usuario).
        if (record != null && record.mode != SlimeGodSavedData.Mode.HAT) {
            SlimeGodEntity loaded = record.mode == SlimeGodSavedData.Mode.WORLD ? findEntity(server, record.activeId) : null;
            CompoundTag state = loaded != null ? snapshotOf(loaded) : record.snapshot;
            long remaining = Regeneration.remainingTicks(state, level.getGameTime());
            if (remaining > 0L) {
                player.displayClientMessage(Component.translatable("message.slimegod.summon.recovering",
                        (remaining + 19L) / 20L), true);
                return;
            }
        }

        if (record != null && record.mode == SlimeGodSavedData.Mode.WORLD) {
            SlimeGodEntity existing = findEntity(server, record.activeId);
            if (existing != null && existing.level() == level && existing.distanceToSqr(player) <= NEAR_DISTANCE_SQ) {
                // Esta cerca y cargado: se mueve a tu lado.
                Vec3 spot = findSpot(player);
                existing.getNavigation().stop();
                existing.moveTo(spot.x, spot.y, spot.z, existing.getYRot(), existing.getXRot());
                existing.setDeltaMovement(0.0D, 0.0D, 0.0D);
                SlimeGodMod.LOGGER.info("[SLIME GOD] Orbe: slime movido junto a {}.", player.getGameProfile().getName());
                player.displayClientMessage(Component.translatable("message.slimegod.summon.teleported"), true);
                splash(player);
                return;
            }
            // Lejos, descargado o en otra dimension: se vuelve a crear a tu lado.
            SlimeGodMod.LOGGER.info("[SLIME GOD] Orbe: slime lejos/descargado/otra dimension (encontrado: {}). Se recrea.",
                    existing != null);
            if (recall(player, record, existing, data)) {
                player.displayClientMessage(Component.translatable("message.slimegod.summon.teleported"), true);
                splash(player);
            } else {
                player.displayClientMessage(Component.translatable("message.slimegod.summon.failed"), true);
            }
            return;
        }

        // Sin slime todavia, o guardado en el orbe.
        CompoundTag snapshot = record != null ? record.snapshot : null;
        boolean fresh = snapshot == null || snapshot.isEmpty();
        if (spawnNear(player, snapshot, data)) {
            player.displayClientMessage(Component.translatable(
                    fresh ? "message.slimegod.summon.spawned" : "message.slimegod.summon.teleported"), true);
            splash(player);
        } else {
            player.displayClientMessage(Component.translatable("message.slimegod.summon.failed"), true);
        }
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
        slime.dropCarriedBall();
        slime.discard();
        syncHat(player, true, colorOf(snapshot), faceOf(snapshot), helmetOf(snapshot, player.registryAccess()));
        player.displayClientMessage(Component.translatable("message.slimegod.hat.on"), true);
    }

    /** Baja el slime de la cabeza y lo deja a tu lado (boton del inventario). */
    public static void takeOffHead(ServerPlayer player) {
        SlimeGodSavedData data = SlimeGodSavedData.of(player.server);
        SlimeGodSavedData.Record record = data.get(player.getUUID());
        if (record == null || record.mode != SlimeGodSavedData.Mode.HAT) {
            syncHat(player, false, PetColors.DEFAULT_COLOR, -1, ItemStack.EMPTY);   // por si el cliente estaba desincronizado
            return;
        }
        if (!spawnNear(player, record.snapshot, data)) {
            player.displayClientMessage(Component.translatable("message.slimegod.summon.failed"), true);
            return; // se queda en la cabeza
        }
        syncHat(player, false, PetColors.DEFAULT_COLOR, -1, ItemStack.EMPTY);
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
                entity.dropCarriedBall();
                entity.discard();
            }
        }
        data.setStored(player.getUUID(), snapshot);
        SlimeGodMod.LOGGER.info("[SLIME GOD] {} murio: su slime vuelve al orbe.", player.getGameProfile().getName());
        if (wasHat) {
            syncHat(player, false, PetColors.DEFAULT_COLOR, -1, ItemStack.EMPTY);
        }
    }

    // ------------------------------------------------------------------ mantenimiento

    /**
     * Se llama cada segundo por jugador. Si el slime no esta cargado, esta en otra dimension o se ha
     * quedado atascado lejos (por ejemplo en un chunk que ya no se actualiza), lo vuelve a crear
     * junto al jugador. Asi el slime esta "siempre disponible".
     */
    public static void maintain(ServerPlayer player) {
        if (player.tickCount < 100) {
            return; // al entrar en el mundo se da tiempo a que carguen las entidades cercanas
        }
        ServerLevel level = player.serverLevel();
        if (!level.hasChunkAt(player.blockPosition())) {
            return; // el terreno donde esta el jugador aun no ha cargado (por ejemplo, justo tras un /tp)
        }
        SlimeGodSavedData data = SlimeGodSavedData.of(player.server);
        SlimeGodSavedData.Record record = data.get(player.getUUID());
        if (record == null || record.mode != SlimeGodSavedData.Mode.WORLD) {
            return;
        }
        Long last = LAST_SPAWN.get(player.getUUID());
        long now = level.getGameTime();
        if (last != null && now >= last && now - last < RECALL_COOLDOWN_TICKS) {
            return; // se acaba de crear: se le da tiempo a aparecer antes de comprobarlo
        }
        SlimeGodEntity existing = findEntity(player.server, record.activeId);
        // Derrotado: se queda donde cayo hasta recuperarse (decision del usuario); no se trae ni se recrea.
        if (existing != null ? existing.isDefeated()
                : Regeneration.remainingTicks(record.snapshot, level.getGameTime()) > 0L) {
            return;
        }
        if (existing != null && existing.level() == level && existing.distanceToSqr(player) <= STUCK_DISTANCE_SQ) {
            return; // esta cargado y cerca: su propia IA lo teletransporta a ti si hace falta
        }
        SlimeGodMod.LOGGER.info("[SLIME GOD] Mantenimiento: slime de {} no disponible (encontrado: {}). Se recrea.",
                player.getGameProfile().getName(), existing != null);
        recall(player, record, existing, data);
    }

    /** Recoge el slime (si esta cargado en otro sitio) y lo vuelve a crear junto al jugador. */
    private static boolean recall(ServerPlayer player, SlimeGodSavedData.Record record,
                                  SlimeGodEntity existing, SlimeGodSavedData data) {
        CompoundTag snapshot = record.snapshot;
        if (existing != null) {
            CompoundTag fresh = snapshotOf(existing);
            if (fresh != null) {
                snapshot = fresh;
            }
        }
        // Primero se crea el nuevo; el antiguo solo se elimina si el nuevo ha aparecido.
        boolean ok = spawnNear(player, snapshot, data);
        if (ok && existing != null) {
            existing.dropCarriedBall();
            existing.discard();
        }
        return ok;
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
        SlimeGodMod.LOGGER.info("[SLIME GOD] Slime duplicado/antiguo de {} eliminado (modo {}).", owner, record.mode);
        slime.discard(); // duplicado: el slime de este jugador es otro (o esta en la cabeza / en el orbe)
    }

    // ------------------------------------------------------------------ utilidades

    // ------------------------------------------------------------------ comandos (solo operadores)

    /** Resultado de un comando: si ha ido bien y el mensaje para quien lo ejecuta. */
    public record Result(boolean ok, String message) {}

    /** /slimegod revivir: salta la espera del slime derrotado y empieza ya el reagrupamiento. */
    public static Result revive(ServerPlayer target) {
        MinecraftServer server = target.server;
        SlimeGodSavedData data = SlimeGodSavedData.of(server);
        SlimeGodSavedData.Record record = data.get(target.getUUID());
        String name = target.getGameProfile().getName();
        if (record == null) {
            return new Result(false, name + " no tiene slime.");
        }
        if (record.mode == SlimeGodSavedData.Mode.HAT) {
            return new Result(false, "El slime de " + name + " lo lleva en la cabeza: no esta derrotado.");
        }
        long now = target.serverLevel().getGameTime();
        SlimeGodEntity loaded = record.mode == SlimeGodSavedData.Mode.WORLD ? findEntity(server, record.activeId) : null;
        if (record.mode == SlimeGodSavedData.Mode.WORLD) {
            if (loaded != null) {
                if (!loaded.isDefeated()) {
                    return new Result(false, "El slime de " + name + " no esta derrotado.");
                }
                if (loaded.level() == target.level()) {
                    loaded.reviveNow();
                    return new Result(true, "Reviviendo el slime de " + name + ".");
                }
            } else if (Regeneration.remainingTicks(record.snapshot, now) <= 0L) {
                return new Result(false, "El slime de " + name + " no esta derrotado.");
            }
        }
        // Esta guardado en el orbe, en otra dimension o descargado: se recrea junto al jugador ya reagrupandose.
        CompoundTag snapshot = record.snapshot;
        if (loaded != null) {
            CompoundTag fresh = snapshotOf(loaded);
            if (fresh != null) {
                snapshot = fresh;
            }
        }
        if (snapshot == null || !snapshot.contains("id")) {
            snapshot = null;   // sin copia: se crea uno nuevo
        } else {
            snapshot = snapshot.copy();
            snapshot.putLong("DefeatStart", now - Regeneration.COOLDOWN_TICKS);
        }
        if (!spawnNear(target, snapshot, data)) {
            return new Result(false, "No se pudo crear el slime de " + name + ".");
        }
        if (loaded != null) {
            loaded.dropCarriedBall();
            loaded.discard();
        }
        return new Result(true, "Slime de " + name + " revivido junto a el.");
    }

    /** /slimegod hambre|afecto: pone esa necesidad al porcentaje indicado (0 a 100). */
    public static Result setNeed(ServerPlayer target, boolean hunger, float value) {
        SlimeGodSavedData data = SlimeGodSavedData.of(target.server);
        SlimeGodSavedData.Record record = data.get(target.getUUID());
        String name = target.getGameProfile().getName();
        String label = hunger ? "hambre" : "afecto";
        if (record == null) {
            return new Result(false, name + " no tiene slime.");
        }
        SlimeGodEntity loaded = record.mode == SlimeGodSavedData.Mode.WORLD ? findEntity(target.server, record.activeId) : null;
        if (loaded != null) {
            if (hunger) {
                loaded.getNeeds().setHunger(value);
            } else {
                loaded.getNeeds().setAffection(value);
            }
            CompoundTag snapshot = snapshotOf(loaded);
            if (snapshot != null) {
                data.updateSnapshot(target.getUUID(), snapshot);
            }
        } else if (record.snapshot != null && record.snapshot.contains("id")) {
            CompoundTag snapshot = record.snapshot.copy();
            snapshot.putFloat(hunger ? "Hunger" : "Affection", value);
            data.updateSnapshot(target.getUUID(), snapshot);
        } else {
            return new Result(false, "El slime de " + name + " aun no tiene datos guardados; prueba en unos segundos.");
        }
        return new Result(true, "El " + label + " del slime de " + name + " ahora es " + Math.round(value) + "%.");
    }

    /** /slimegod vida: pone la vida al porcentaje indicado. Con 0 el slime es derrotado. */
    public static Result setHealth(ServerPlayer target, int percent) {
        SlimeGodSavedData data = SlimeGodSavedData.of(target.server);
        SlimeGodSavedData.Record record = data.get(target.getUUID());
        String name = target.getGameProfile().getName();
        if (record == null) {
            return new Result(false, name + " no tiene slime.");
        }
        SlimeGodEntity loaded = record.mode == SlimeGodSavedData.Mode.WORLD ? findEntity(target.server, record.activeId) : null;
        if (loaded != null) {
            if (loaded.isDefeated()) {
                return new Result(false, "El slime de " + name + " esta derrotado: usa /slimegod revivir.");
            }
            loaded.setHealth(loaded.getMaxHealth() * percent / 100.0F);
            if (percent == 0) {
                loaded.die(loaded.damageSources().generic());
            }
            saveSnapshot(loaded);
        } else if (percent == 0) {
            return new Result(false, "Para derrotarlo, el slime de " + name + " debe estar en el mundo.");
        } else if (record.snapshot != null && record.snapshot.contains("id")) {
            CompoundTag snapshot = record.snapshot.copy();
            snapshot.putFloat("Health", 20.0F * percent / 100.0F);   // 20 = vida maxima
            data.updateSnapshot(target.getUUID(), snapshot);
        } else {
            return new Result(false, "El slime de " + name + " aun no tiene datos guardados; prueba en unos segundos.");
        }
        return new Result(true, "La vida del slime de " + name + " ahora es " + percent + "%.");
    }

    /** /slimegod reiniciar_habilidades: olvida las habilidades (las memorias se conservan). */
    public static Result resetSkills(ServerPlayer target) {
        SlimeGodSavedData.Record record = SlimeGodSavedData.of(target.server).get(target.getUUID());
        String name = target.getGameProfile().getName();
        SlimeGodEntity loaded = record != null && record.mode == SlimeGodSavedData.Mode.WORLD
                ? findEntity(target.server, record.activeId) : null;
        if (loaded == null) {
            return new Result(false, "El slime de " + name + " tiene que estar en el mundo (no en la cabeza).");
        }
        loaded.resetSkills();
        saveSnapshot(loaded);
        return new Result(true, "Habilidades del slime de " + name + " reiniciadas.");
    }

    /** Guarda ya una copia del estado del slime (por ejemplo, justo al ser derrotado). */
    public static void saveSnapshot(SlimeGodEntity slime) {
        UUID owner = slime.getOwnerUUID();
        MinecraftServer server = slime.getServer();
        CompoundTag snapshot = snapshotOf(slime);
        if (owner != null && server != null && snapshot != null) {
            SlimeGodSavedData.of(server).updateSnapshot(owner, snapshot);
        }
    }

    /**
     * Crea el slime junto al jugador (desde una copia guardada o nuevo) y lo marca como el activo.
     * Solo se considera hecho si el juego ha aceptado de verdad la nueva entidad.
     */
    private static boolean spawnNear(ServerPlayer player, CompoundTag snapshot, SlimeGodSavedData data) {
        ServerLevel level = player.serverLevel();
        Vec3 spot = findSpot(player);

        // 1) Desde la copia guardada (conserva color y, mas adelante, necesidades).
        if (snapshot != null && !snapshot.isEmpty()) {
            Optional<Entity> created = EntityType.create(snapshot, level);
            if (created.isPresent() && created.get() instanceof SlimeGodEntity restored) {
                restored.setUUID(UUID.randomUUID()); // nueva identidad: el antiguo, si sigue en algun chunk, se autodestruira
                if (place(player, level, restored, spot, data, snapshot)) {
                    return true;
                }
                SlimeGodMod.LOGGER.warn("[SLIME GOD] No se pudo anadir el slime restaurado; se prueba con uno nuevo.");
            } else {
                SlimeGodMod.LOGGER.warn("[SLIME GOD] No se pudo restaurar el slime desde su copia; se prueba con uno nuevo.");
            }
        }

        // 2) Uno nuevo (si lo anterior fallo, conserva el color de la copia si lo tenia).
        SlimeGodEntity fresh = ModEntities.SLIME_GOD.get().create(level);
        if (fresh == null) {
            SlimeGodMod.LOGGER.error("[SLIME GOD] No se pudo crear la entidad del slime.");
            return false;
        }
        fresh.tame(player);
        if (snapshot != null && snapshot.contains("SlimeColor")) {
            fresh.setColor(snapshot.getInt("SlimeColor"));
        }
        if (snapshot != null && snapshot.contains("SlimeCore")) {
            fresh.setCoreColor(snapshot.getInt("SlimeCore"));
            fresh.setFace(snapshot.getInt("SlimeFace"));
            fresh.setSkills(snapshot.getInt("SlimeSkills"));
        }
        if (snapshot != null && snapshot.contains("HandItems")) {
            fresh.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack
                    .parseOptional(fresh.registryAccess(), snapshot.getList("HandItems", 10).getCompound(0)));
        }
        if (snapshot != null && snapshot.contains("SlimeMemories")) {
            fresh.loadMemories(SlimeGodEntity.KIND_WEAPON, snapshot.getCompound("SlimeMemories"));
        }
        if (snapshot != null && snapshot.contains("SlimeHelmets")) {
            fresh.loadMemories(SlimeGodEntity.KIND_HELMET, snapshot.getCompound("SlimeHelmets"));
            int helmet = fresh.getActiveMemory(SlimeGodEntity.KIND_HELMET);
            if (helmet >= 0 && helmet < fresh.getMemories(SlimeGodEntity.KIND_HELMET).size()) {
                fresh.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
                        fresh.getMemories(SlimeGodEntity.KIND_HELMET).get(helmet));
            }
        }
        if (place(player, level, fresh, spot, data, snapshot)) {
            return true;
        }
        SlimeGodMod.LOGGER.error("[SLIME GOD] El juego rechazo al slime nuevo en {}.", spot);
        return false;
    }

    private static boolean place(ServerPlayer player, ServerLevel level, SlimeGodEntity slime, Vec3 spot,
                                 SlimeGodSavedData data, CompoundTag snapshot) {
        slime.moveTo(spot.x, spot.y, spot.z, player.getYRot(), 0.0F);
        slime.setDeltaMovement(0.0D, 0.0D, 0.0D);
        slime.fallDistance = 0.0F;
        if (!level.addFreshEntity(slime)) {
            return false;
        }
        data.setWorld(player.getUUID(), slime.getUUID(), snapshot);
        LAST_SPAWN.put(player.getUUID(), level.getGameTime());
        SlimeGodMod.LOGGER.info("[SLIME GOD] Slime de {} creado en {} ({}).",
                player.getGameProfile().getName(), spot, level.dimension().location());
        return true;
    }

    /** Un sitio libre delante del jugador (para que se vea y no aparezca dentro de el). */
    private static Vec3 findSpot(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        double dx = look.x;
        double dz = look.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-3D) {
            dx = 0.0D;
            dz = 1.0D;
            len = 1.0D;
        }
        dx /= len;
        dz /= len;
        for (double distance : new double[]{1.5D, 1.0D, 2.0D, 0.5D}) {
            double x = player.getX() + dx * distance;
            double z = player.getZ() + dz * distance;
            double y = player.getY();
            AABB box = new AABB(x - 0.31D, y, z - 0.31D, x + 0.31D, y + 0.44D, z + 0.31D);
            if (level.noCollision(box)) {
                return new Vec3(x, y, z);
            }
        }
        return player.position();
    }

    private static int colorOf(CompoundTag snapshot) {
        return snapshot != null && snapshot.contains("SlimeColor") ? snapshot.getInt("SlimeColor") : PetColors.DEFAULT_COLOR;
    }

    /** Casco que se dibuja en el gorro: la cabeza es la cuarta pieza de "ArmorItems". */
    private static ItemStack helmetOf(CompoundTag snapshot, HolderLookup.Provider registries) {
        if (snapshot == null || snapshot.contains("SlimeShowArmor") && !snapshot.getBoolean("SlimeShowArmor")) {
            return ItemStack.EMPTY;
        }
        return ItemStack.parseOptional(registries, snapshot.getList("ArmorItems", 10).getCompound(3));
    }

    public static ItemStack hatHelmet(SlimeGodSavedData.Record record, HolderLookup.Provider registries) {
        return helmetOf(record.snapshot, registries);
    }

    private static int faceOf(CompoundTag snapshot) {
        return snapshot != null && snapshot.contains("SlimeFace") ? snapshot.getInt("SlimeFace") : -1;
    }

    public static int hatFace(SlimeGodSavedData.Record record) {
        return faceOf(record.snapshot);
    }

    /** Color con el que se dibuja el gorro de un jugador que lo lleva puesto. */
    public static int hatColor(SlimeGodSavedData.Record record) {
        return colorOf(record.snapshot);
    }

    /** Avisa a los clientes (el propio jugador y los que lo ven) de si lleva el slime en la cabeza. */
    public static void syncHat(ServerPlayer player, boolean worn, int color, int face, ItemStack helmet) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new HatSyncPayload(player.getUUID(), worn, color, face, helmet));
    }

    private static void splash(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.ITEM_SLIME,
                player.getX(), player.getY() + 0.2D, player.getZ(), 15, 0.3D, 0.15D, 0.3D, 0.05D);
        level.playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 1.2F);
    }
}
