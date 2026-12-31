package com.slimegod.client.web;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.WebLineEntity;
import com.slimegod.network.CablePayload;
import com.slimegod.skill.SlimeSkill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Colocar y quitar cables con el guante, y andar sobre ellos. */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID, value = Dist.CLIENT)
public final class CableClient {
    private static final double RANGE = 64.0D;
    /** Primer punto ya elegido (un bloque o un mob), a la espera del segundo. */
    private static Vec3 first;
    private static Entity firstMob;
    /** Cable sobre el que va el jugador, o -1. */
    private static int riding = -1;
    private static int touchTimer;

    private CableClient() {}

    private static void send(int action, int id, int extra, Vec3 a, Vec3 b) {
        PacketDistributor.sendToServer(new CablePayload(action, id, extra, (float) a.x, (float) a.y, (float) a.z,
                (float) b.x, (float) b.y, (float) b.z));
    }

    private static void say(LocalPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.slimegod.cable." + key), true);
    }

    static void cancel() {
        first = null;
        firstMob = null;
    }

    /** Clic derecho con el guante. Devuelve true si era cosa de los cables (y no hay que lanzar telababa). */
    static boolean use(LocalPlayer player, SlimeGodEntity glove) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        WebLineEntity aimed = aimedCable(player, eye, look);
        if (aimed != null) {
            send(CablePayload.REMOVE, aimed.getId(), -1, Vec3.ZERO, Vec3.ZERO);
            player.swing(InteractionHand.MAIN_HAND);
            return true;
        }
        if (!player.isShiftKeyDown() || !glove.hasSkill(SlimeSkill.WEB_CABLE)) {
            cancel();
            return false;
        }
        player.swing(InteractionHand.MAIN_HAND);
        HitResult block = player.pick(RANGE, 1.0F, false);
        boolean hitBlock = block.getType() == HitResult.Type.BLOCK;
        double limit = hitBlock ? eye.distanceTo(block.getLocation()) : RANGE;
        Vec3 end = eye.add(look.scale(limit));
        EntityHitResult entity = first != null || firstMob != null ? null : ProjectileUtil.getEntityHitResult(player,
                eye, end, new AABB(eye, end).inflate(1.0D),
                e -> e instanceof Mob && !(e instanceof SlimeGodEntity) && e.isAlive(), limit * limit);
        if (entity != null) {
            firstMob = entity.getEntity();
            say(player, "mob_first");
        } else if (!(block instanceof BlockHitResult) || !hitBlock) {
            cancel();
        } else if (first == null && firstMob == null) {
            first = block.getLocation();
            say(player, "first");
        } else {
            Vec3 a = firstMob != null ? firstMob.position() : first;
            send(CablePayload.PLACE, glove.getId(), firstMob != null ? firstMob.getId() : -1, a, block.getLocation());
            cancel();
        }
        return true;
    }

    /** Cable propio o ajeno bajo la mira (hasta 8 bloques). */
    private static WebLineEntity aimedCable(LocalPlayer player, Vec3 eye, Vec3 look) {
        WebLineEntity best = null;
        double bestDistance = 8.0D;
        for (WebLineEntity cable : player.level().getEntitiesOfClass(WebLineEntity.class,
                player.getBoundingBox().inflate(48.0D))) {
            int samples = Math.max(2, (int) Math.ceil(cable.a().distanceTo(cable.b()) / 0.2D));
            for (int i = 0; i <= samples; i++) {
                Vec3 to = cable.point(i / (double) samples, 1.0F).subtract(eye);
                double along = to.dot(look);
                if (along > 0.0D && along < bestDistance && to.subtract(look.scale(along)).length() < 0.3D) {
                    best = cable;
                    bestDistance = along;
                }
            }
        }
        return best;
    }

    /** Antes de que el juego envie la posicion al servidor: apoyarse en los cables o chocar con ellos. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(event.getEntity() instanceof LocalPlayer player) || player != mc.player) {
            return;
        }
        if (player.isSpectator() || player.getAbilities().flying || player.isPassenger()) {
            riding = -1;
            return;
        }
        Vec3 previous = new Vec3(player.xo, player.yo, player.zo);
        double speed = previous.y - player.getY();
        int now = -1;
        for (WebLineEntity cable : player.level().getEntitiesOfClass(WebLineEntity.class,
                player.getBoundingBox().inflate(48.0D))) {
            if (cable.isTether()) {
                continue;
            }
            boolean was = riding == cable.getId();
            double f = cable.collide(player, previous, was);
            if (f >= 0.0D) {
                now = cable.getId();
                float depth = was ? 0.0F : WebLineEntity.depthFor(speed);
                if (depth > 0.0F) {
                    cable.impact((float) f, depth);
                }
                if (!was || ++touchTimer % 5 == 0) {
                    send(CablePayload.TOUCH, cable.getId(), -1, new Vec3(f, depth, 0.0D), Vec3.ZERO);
                }
                break;
            }
        }
        riding = now;
    }

    /** Marca el primer punto elegido mientras falta el segundo. */
    static boolean renderMarker(PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffer,
                                Vec3 camera, int color, int light) {
        Vec3 at = firstMob != null ? firstMob.position().add(0.0D, firstMob.getBbHeight() + 0.3D, 0.0D) : first;
        if (at == null) {
            return false;
        }
        CableRender.blob(pose, buffer, color, at.subtract(camera), 3.0F, light);
        return true;
    }
}
