package com.slimegod.manager;

import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.WebLineEntity;
import com.slimegod.registry.ModEntities;
import com.slimegod.skill.SlimeSkill;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/** Poner, recuperar y pisar los cables de telababa (en el servidor). */
public final class CableManager {
    public static final double MAX_LENGTH = 64.0D;

    private CableManager() {}

    private static void say(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.slimegod.cable." + key), true);
    }

    /** Solo pacificos, o neutrales que no esten enfadados contigo. */
    public static boolean canTie(ServerPlayer player, Mob mob) {
        if (mob instanceof SlimeGodEntity || mob.getTarget() == player) {
            return false;
        }
        if (mob instanceof NeutralMob neutral) {
            return !player.getUUID().equals(neutral.getPersistentAngerTarget());
        }
        return !(mob instanceof Enemy);
    }

    public static void place(ServerPlayer player, SlimeGodEntity slime, int mobId, Vec3 a, Vec3 b) {
        if (!slime.isGloveReady() || !slime.hasSkill(SlimeSkill.WEB_CABLE)) {
            return;
        }
        Mob mob = mobId >= 0 && player.level().getEntity(mobId) instanceof Mob found ? found : null;
        if (mobId >= 0 && (mob == null || !canTie(player, mob))) {
            say(player, "hostile");
            return;
        }
        if (mob != null) {
            a = mob.position().add(0.0D, mob.getBbHeight() * 0.6D, 0.0D);
        }
        if (a.distanceTo(b) > MAX_LENGTH || a.distanceTo(b) < 0.5D || player.position().distanceTo(b) > 72.0D
                || player.position().distanceTo(a) > 72.0D) {
            say(player, "too_long");
            return;
        }
        // Cada cable gasta un 10% de la vida maxima; el ultimo deja al slime con 1 punto, nunca lo mata.
        float health = slime.getHealth();
        if (health < 1.99F) {
            say(player, "no_mass");
            return;
        }
        float cost = Math.min(slime.getMaxHealth() * 0.1F, health - 1.0F);
        WebLineEntity cable = ModEntities.WEB_LINE.get().create(player.serverLevel());
        if (cable == null) {
            return;
        }
        cable.setup(a, b, slime.getColor(), player.getUUID(), cost, mob);
        player.serverLevel().addFreshEntity(cable);
        slime.setHealth(health - cost);
        slime.playSound(SoundEvents.SLIME_ATTACK, 0.8F, 1.3F);
        SlimeManager.saveSnapshot(slime);
    }

    /** Clic derecho con el guante sobre un cable propio: vuelve al slime con la vida que costo. */
    public static void remove(ServerPlayer player, WebLineEntity cable) {
        if (!player.getUUID().equals(cable.getOwnerId()) || player.position().distanceTo(cable.position()) > 72.0D) {
            return;
        }
        for (SlimeGodEntity slime : player.serverLevel().getEntitiesOfClass(SlimeGodEntity.class,
                player.getBoundingBox().inflate(96.0D))) {
            if (slime.isOwnedBy(player) && !slime.isDefeated() && slime.getGlovePhase() != SlimeGodEntity.GLOVE_NONE) {
                slime.heal(cable.getCost());
                slime.playSound(SoundEvents.SLIME_SQUISH_SMALL, 1.0F, 1.3F);
                SlimeManager.saveSnapshot(slime);
                cable.discard();
                return;
            }
        }
    }

    /** El jugador esta encima del cable: si venia cayendo, se hunde y absorbe parte del golpe. */
    public static void touch(ServerPlayer player, WebLineEntity cable, float f, float depth) {
        Vec3 point = cable.a().lerp(cable.b(), Math.max(0.0F, Math.min(1.0F, f)));
        if (player.position().distanceTo(point) > 8.0D) {
            return;
        }
        if (depth > 0.0F) {
            cable.impact(f, Math.min(4.0F, depth));
        }
        float fall = player.fallDistance;
        player.resetFallDistance();
        if (fall > WebLineEntity.FALL_ABSORB + 3.0F) {
            player.causeFallDamage(fall - WebLineEntity.FALL_ABSORB, 1.0F, player.damageSources().fall());
        }
    }
}
