package com.slimegod.manager;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.skill.SlimeSkill;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import com.slimegod.entity.appearance.PetColors;
import com.slimegod.network.HatSyncPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Eventos del servidor que conectan el juego con SlimeManager. */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID)
public class SlimeEvents {

    /** Los monstruos hostiles tambien atacan a un slime que sepa pelear, igual que a ti. */
    @SubscribeEvent
    public static void onMonsterJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Monster monster
                && !(monster instanceof NeutralMob) && !(monster instanceof Creeper)) {
            monster.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(monster, SlimeGodEntity.class,
                    10, true, false, target -> ((SlimeGodEntity) target).hasSkill(SlimeSkill.SWORD_ASSIMILATION)));
        }
    }

    /** Cada segundo: el slime siempre debe poder estar junto al jugador. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 10) {
            SlimeManager.maintain(player);
        }
    }

    /** Al morir el jugador, el slime vuelve a su orbe. */
    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SlimeManager.returnToOrb(player);
        }
    }

    /** Tras reaparecer, se le recuerda donde esta su slime. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.isEndConquered()) {
            SlimeGodSavedData.Record record = SlimeGodSavedData.of(player.server).get(player.getUUID());
            if (record != null && record.mode == SlimeGodSavedData.Mode.STORED) {
                player.displayClientMessage(Component.translatable("message.slimegod.returned_to_orb"), false);
            }
        }
    }

    /** Al entrar en el mundo, el cliente se entera de si llevaba el slime como gorro. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SlimeGodSavedData.Record record = SlimeGodSavedData.of(player.server).get(player.getUUID());
            boolean worn = record != null && record.mode == SlimeGodSavedData.Mode.HAT;
            int color = worn ? SlimeManager.hatColor(record) : PetColors.DEFAULT_COLOR;
            PacketDistributor.sendToPlayer(player, new HatSyncPayload(player.getUUID(), worn, color,
                    worn ? SlimeManager.hatFace(record) : -1,
                    worn ? SlimeManager.hatHelmet(record, player.registryAccess())
                            : net.minecraft.world.item.ItemStack.EMPTY));
        }
    }

    /** Cuando un jugador empieza a ver a otro, se le dice si ese otro lleva el slime en la cabeza. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer) {
            SlimeGodSavedData.Record record = SlimeGodSavedData.of(target.server).get(target.getUUID());
            if (record != null && record.mode == SlimeGodSavedData.Mode.HAT) {
                PacketDistributor.sendToPlayer(viewer,
                        new HatSyncPayload(target.getUUID(), true, SlimeManager.hatColor(record),
                                SlimeManager.hatFace(record),
                                SlimeManager.hatHelmet(record, target.registryAccess())));
            }
        }
    }
}
