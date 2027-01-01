package com.slimegod.manager;

import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.WebLineEntity;
import com.slimegod.network.CablePayload;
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

    private static WebLineEntity support(ServerPlayer player, int id) {
        return id >= 0 && player.level().getEntity(id) instanceof WebLineEntity cable && !cable.isDying()
                && !cable.isTether() ? cable : null;
    }

    public static void place(ServerPlayer player, SlimeGodEntity slime, CablePayload p) {
        if (!slime.isGloveReady() || !slime.hasSkill(SlimeSkill.WEB_CABLE)) {
            return;
        }
        Mob mob = p.extra() >= 0 && player.level().getEntity(p.extra()) instanceof Mob found ? found : null;
        if (p.extra() >= 0 && (mob == null || !canTie(player, mob))) {
            say(player, "hostile");
            return;
        }
        WebLineEntity onA = mob == null ? support(player, p.parentA()) : null;
        WebLineEntity onB = support(player, p.parentB());
        float fa = Math.max(0.0F, Math.min(1.0F, p.fa()));
        float fb = Math.max(0.0F, Math.min(1.0F, p.fb()));
        Vec3 a = mob != null ? WebLineEntity.chest(mob) : onA != null ? onA.point(fa, 0.0F)
                : new Vec3(p.ax(), p.ay(), p.az());
        Vec3 b = onB != null ? onB.point(fb, 0.0F) : new Vec3(p.bx(), p.by(), p.bz());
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
        cable.setup(a, b, slime.getColor(), player, cost, mob, onA, fa, onB, fb);
        player.serverLevel().addFreshEntity(cable);
        slime.setHealth(health - cost);
        slime.playSound(SoundEvents.SLIME_ATTACK, 0.8F, 1.3F);
        SlimeManager.saveSnapshot(slime);
    }

    public static boolean wearsGlove(net.minecraft.world.entity.player.Player player) {
        return !gloveSlimes(player).isEmpty();
    }

    private static java.util.List<SlimeGodEntity> gloveSlimes(net.minecraft.world.entity.player.Player player) {
        return player.level().getEntitiesOfClass(SlimeGodEntity.class, player.getBoundingBox().inflate(96.0D),
                s -> s.isOwnedBy(player) && !s.isDefeated() && s.getGlovePhase() == SlimeGodEntity.GLOVE_ON);
    }

    /** Devuelve vida al slime cuando el lazo se suelta solo. */
    public static void refund(net.minecraft.world.entity.player.Player player, float amount) {
        for (SlimeGodEntity slime : player.level().getEntitiesOfClass(SlimeGodEntity.class,
                player.getBoundingBox().inflate(96.0D), s -> s.isOwnedBy(player) && !s.isDefeated())) {
            slime.heal(amount);
            return;
        }
    }

    /** Primer Shift + clic sobre un mob: queda atado a tu mano. */
    public static void lasso(ServerPlayer player, SlimeGodEntity slime, int mobId) {
        if (!slime.isGloveReady() || !slime.hasSkill(SlimeSkill.WEB_CABLE)
                || !(player.level().getEntity(mobId) instanceof Mob mob) || player.distanceTo(mob) > MAX_LENGTH) {
            return;
        }
        if (!canTie(player, mob)) {
            say(player, "hostile");
            return;
        }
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
        cable.setup(WebLineEntity.chest(mob), player.position().add(0.0D, 1.0D, 0.0D), slime.getColor(), player,
                cost, mob, null, 0.0F, null, 0.0F);
        cable.hold(player);
        player.serverLevel().addFreshEntity(cable);
        slime.setHealth(health - cost);
        slime.playSound(SoundEvents.SLIME_ATTACK, 0.8F, 1.3F);
        SlimeManager.saveSnapshot(slime);
    }

    /** Segundo Shift + clic: el lazo que llevas se engancha ahi. */
    public static void fix(ServerPlayer player, CablePayload p) {
        WebLineEntity onB = support(player, p.parentB());
        float fb = Math.max(0.0F, Math.min(1.0F, p.fb()));
        Vec3 b = onB != null ? onB.point(fb, 0.0F) : new Vec3(p.bx(), p.by(), p.bz());
        if (player.position().distanceTo(b) > 72.0D) {
            say(player, "too_long");
            return;
        }
        for (WebLineEntity cable : player.serverLevel().getEntities(ModEntities.WEB_LINE.get(),
                c -> !c.isDying() && player.getUUID().equals(c.getHolderId()))) {
            cable.fix(b, onB, fb);
        }
    }

    /** Recuperar un cable propio: vuelve al slime la vida de ese y de todos los que colgaban de el. */
    public static void remove(ServerPlayer player, WebLineEntity cable) {
        if (cable.isDying() || !player.getUUID().equals(cable.getOwnerId())) {
            return;
        }
        for (SlimeGodEntity slime : player.serverLevel().getEntitiesOfClass(SlimeGodEntity.class,
                player.getBoundingBox().inflate(96.0D))) {
            if (slime.isOwnedBy(player) && !slime.isDefeated() && slime.getGlovePhase() != SlimeGodEntity.GLOVE_NONE) {
                float back = 0.0F;
                for (WebLineEntity part : cable.chain()) {
                    if (player.getUUID().equals(part.getOwnerId())) {
                        back += part.getCost();
                    }
                }
                slime.heal(back);
                slime.playSound(SoundEvents.SLIME_SQUISH_SMALL, 1.0F, 1.3F);
                SlimeManager.saveSnapshot(slime);
                cable.dissolve();
                return;
            }
        }
    }

    /** Clic derecho con el guante en un mob atado: recupera todos sus cables. */
    public static void untie(ServerPlayer player, Mob mob) {
        for (WebLineEntity cable : player.serverLevel().getEntities(ModEntities.WEB_LINE.get(),
                c -> !c.isDying() && mob.getUUID().equals(c.getMobId()))) {
            remove(player, cable);
        }
    }

    /** El jugador esta en el cable. Si venia cayendo se hunde; solo hay dano si llega a tocar el suelo. */
    public static void touch(ServerPlayer player, WebLineEntity cable, float f, float depth) {
        f = Math.max(0.0F, Math.min(1.0F, f));
        Vec3 point = cable.a().lerp(cable.b(), f);
        if (cable.isDying() || player.position().distanceTo(point) > 40.0D) {
            return;
        }
        float fall = player.fallDistance;
        player.resetFallDistance();
        if (depth > 0.0F) {
            depth = Math.min(30.0F, depth);
            cable.impact(f, depth);
            if (cable.reachesGround(f, depth)) {
                player.causeFallDamage(fall, 1.0F, player.damageSources().fall());
            }
        }
    }
}
