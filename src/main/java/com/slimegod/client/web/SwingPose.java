package com.slimegod.client.web;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Animacion del cuerpo: colgado del cable (se alinea con el) o volando tras el impulso. */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID, value = Dist.CLIENT)
public final class SwingPose {
    /** Altura del centro de giro del cuerpo. */
    private static final double PIVOT = 0.9D;
    private static boolean pushed;
    /** Jugadores en el aire tras usar el cable o cayendo desde alto (caminar y saltar no cuenta). */
    private static final java.util.Set<java.util.UUID> WEBBED = new java.util.HashSet<>();

    private SwingPose() {}

    private static Vec3 velocity(Player player) {
        return new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo);
    }

    /** En el aire con el cable o en una caida de verdad (con los elitros abiertos manda el juego). */
    static boolean isAirborne(Player player) {
        return WEBBED.contains(player.getUUID()) && !player.onGround() && !player.isFallFlying();
    }

    /** Caida en picado: en el aire y mirando hacia abajo. */
    static boolean isDiving(Player player) {
        return isAirborne(player) && player.getXRot() > 45.0F;
    }

    /** Inclinacion del cuerpo, con un tope en grados. */
    private static Quaternionf tilt(Vec3 up, double maxDegrees) {
        Vector3f target = new Vector3f((float) up.x, (float) up.y, (float) up.z).normalize();
        Vector3f vertical = new Vector3f(0.0F, 1.0F, 0.0F);
        float angle = vertical.angle(target);
        float max = (float) Math.toRadians(maxDegrees);
        Quaternionf rotation = new Quaternionf().rotationTo(vertical, target);
        return angle > max ? new Quaternionf().slerp(rotation, max / angle) : rotation;
    }

    private static Quaternionf bodyTilt(Player player, SlimeGodEntity slime) {
        if (player.isFallFlying()) {
            return new Quaternionf();
        }
        if (slime.isWebAttached() && !player.onGround()) {
            return tilt(slime.getWebAnchor().subtract(player.position().add(0.0D, PIVOT, 0.0D)), 70.0D);
        }
        if (isDiving(player)) {   // de cabeza, hacia donde miras
            double yaw = Math.toRadians(player.getYRot());
            float angle = (float) Math.toRadians(Math.min(170.0D, 90.0D + player.getXRot()));
            // Eje = arriba x adelante: girar sobre el lleva la cabeza hacia delante y abajo.
            return new Quaternionf().rotationAxis(angle, (float) Math.cos(yaw), 0.0F, (float) Math.sin(yaw));
        }
        if (isAirborne(player)) {
            return tilt(new Vec3(0.0D, 1.0D, 0.0D).add(velocity(player).normalize().scale(1.6D)), 65.0D);
        }
        return new Quaternionf();
    }

    /** Donde queda en el mundo la mano levantada (tercera persona). */
    static Vec3 raisedHand(Player player, SlimeGodEntity slime, float partialTicks) {
        double side = player.getMainArm() == HumanoidArm.RIGHT ? 1.0D : -1.0D;
        double yaw = Math.toRadians(net.minecraft.util.Mth.rotLerp(partialTicks, player.yBodyRotO, player.yBodyRot));
        Vector3f shoulder = new Vector3f((float) (-Math.cos(yaw) * 0.34D * side), 0.48F,
                (float) (-Math.sin(yaw) * 0.34D * side));
        bodyTilt(player, slime).transform(shoulder);
        Vec3 world = player.getPosition(partialTicks).add(shoulder.x, PIVOT + shoulder.y, shoulder.z);
        // El brazo apunta siempre al enganche, este colgado o de pie.
        Vec3 to = slime.getWebAnchor().subtract(world);
        return world.add(to.normalize().scale(Math.min(0.62D, to.length() * 0.45D)));
    }

    /** Lo llama el mixin despues de la animacion normal. */
    public static void apply(PlayerModel<?> model, Player player, float ageInTicks) {
        if (ageInTicks == 0.0F) {   // es la mano en primera persona: no se toca
            return;
        }
        SlimeGodEntity slime = GloveRender.gloveOf(player, SlimeGodEntity.GLOVE_ON);
        if (slime == null || !slime.isGloveReady() || player.isFallFlying()) {
            return;
        }
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        float side = right ? 1.0F : -1.0F;
        var main = right ? model.rightArm : model.leftArm;
        var other = right ? model.leftArm : model.rightArm;
        float rise = (float) Math.max(-1.0D, Math.min(1.0D, velocity(player).y * 1.5D));
        float wave = (float) Math.sin(player.tickCount * 0.35F) * 0.08F;
        if (slime.isWebAttached() && player.onGround()) {
            // De pie: solo el brazo apunta al enganche; el resto, normal.
            Vec3 to = slime.getWebAnchor().subtract(player.position().add(0.0D, 1.38D, 0.0D));
            float elevation = (float) Math.atan2(to.y, to.horizontalDistance());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            main.xRot = -(float) (Math.PI / 2.0D) - elevation;
            main.yRot = (float) Math.toRadians(net.minecraft.util.Mth.wrapDegrees(yaw - player.yBodyRot));
            main.zRot = 0.0F;
        } else if (slime.isWebAttached()) {
            main.xRot = -(float) Math.PI;          // brazo estirado hacia el cable
            main.yRot = 0.0F;
            main.zRot = 0.0F;
            other.xRot = 0.55F + rise * 0.4F + wave;
            other.zRot = -side * 0.55F;
            model.rightLeg.xRot = 0.45F - rise * 0.6F + wave;
            model.leftLeg.xRot = -0.15F - rise * 0.4F - wave;
        } else if (isDiving(player)) {
            main.xRot = 0.12F;                     // brazos pegados al cuerpo, como una flecha
            other.xRot = 0.12F;
            main.zRot = side * 0.14F;
            other.zRot = -side * 0.14F;
            model.rightLeg.xRot = wave * 0.5F;
            model.leftLeg.xRot = -wave * 0.5F;
        } else if (isAirborne(player)) {
            main.xRot = 0.5F + wave;               // brazos atras y piernas sueltas
            other.xRot = 0.5F - wave;
            main.zRot = side * 0.45F;
            other.zRot = -side * 0.45F;
            model.rightLeg.xRot = 0.25F + wave;
            model.leftLeg.xRot = -0.35F - wave;
        } else {
            return;
        }
        model.rightArm.z = 0.0F;
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }

    @SubscribeEvent
    public static void onTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) {
            WEBBED.clear();
            return;
        }
        for (Player player : level.players()) {
            SlimeGodEntity slime = GloveRender.gloveOf(player, SlimeGodEntity.GLOVE_ON);
            if (slime == null || player.onGround() || player.isInWater() || player.getAbilities().flying) {
                WEBBED.remove(player.getUUID());
            } else if (slime.isWebAttached() || velocity(player).y < -0.5D
                    && level.noCollision(player, player.getBoundingBox().expandTowards(0.0D, -3.0D, 0.0D))) {
                // Colgado, o cayendo deprisa con al menos 3 bloques de aire debajo.
                WEBBED.add(player.getUUID());
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderPlayerEvent.Pre event) {
        pushed = false;
        SlimeGodEntity slime = GloveRender.gloveOf(event.getEntity(), SlimeGodEntity.GLOVE_ON);
        if (slime == null || !slime.isGloveReady() || event.isCanceled()) {
            return;
        }
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(0.0D, PIVOT, 0.0D);
        pose.mulPose(bodyTilt(event.getEntity(), slime));
        pose.translate(0.0D, -PIVOT, 0.0D);
        pushed = true;
    }

    @SubscribeEvent
    public static void after(RenderPlayerEvent.Post event) {
        if (pushed) {
            event.getPoseStack().popPose();
            pushed = false;
        }
    }
}
