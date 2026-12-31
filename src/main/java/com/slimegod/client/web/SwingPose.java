package com.slimegod.client.web;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.WebLineEntity;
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

    /** Postura de cada jugador, suavizada tick a tick (giro del cuerpo y cuanto va "en picado"). */
    private static final class Pose {
        final Quaternionf tilt = new Quaternionf();
        final Quaternionf before = new Quaternionf();
        float dive, diveBefore;
    }

    private static final java.util.Map<java.util.UUID, Pose> POSES = new java.util.HashMap<>();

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

    /** Acerca la postura un paso hacia lo que toca ahora. */
    private static void update(Player player, SlimeGodEntity slime, Pose state) {
        state.before.set(state.tilt);
        state.diveBefore = state.dive;
        boolean attached = slime.isWebAttached();
        boolean diving = !attached && isDiving(player);
        state.dive = Math.max(0.0F, Math.min(1.0F, state.dive + (diving ? 0.12F : -0.18F)));

        if (attached && !player.onGround() && !player.isFallFlying()) {
            // La cabeza apunta siempre al enganche, tambien boca abajo al girar por encima. Se gira desde la
            // postura anterior (sin saltos al pasar por la vertical).
            Vec3 to = slime.getWebAnchor().subtract(player.position().add(0.0D, PIVOT, 0.0D)).normalize();
            Vector3f up = state.tilt.transform(new Vector3f(0.0F, 1.0F, 0.0F));
            Quaternionf step = new Quaternionf().rotationTo(up,
                    new Vector3f((float) to.x, (float) to.y, (float) to.z));
            state.tilt.premul(new Quaternionf().slerp(step, 0.55F)).normalize();
            return;
        }
        Quaternionf target = new Quaternionf();
        if (diving) {   // de cabeza, hacia donde miras
            double yaw = Math.toRadians(player.getYRot());
            // Eje = arriba x adelante: girar sobre el lleva la cabeza hacia delante y abajo.
            target.rotationAxis(diveAngle(player), (float) Math.cos(yaw), 0.0F, (float) Math.sin(yaw));
        } else if (isAirborne(player)) {
            target = tilt(new Vec3(0.0D, 1.0D, 0.0D).add(velocity(player).normalize().scale(1.6D)), 65.0D);
        }
        state.tilt.slerp(target, 0.22F);
    }

    private static float diveAngle(Player player) {
        return (float) Math.toRadians(Math.min(170.0D, 90.0D + player.getXRot()));
    }

    private static Quaternionf bodyTilt(Player player, float partialTicks) {
        Pose state = POSES.get(player.getUUID());
        return state == null ? new Quaternionf() : new Quaternionf(state.before).slerp(state.tilt, partialTicks);
    }

    /** Donde queda en el mundo la mano levantada (tercera persona). */
    static Vec3 raisedHand(Player player, SlimeGodEntity slime, float partialTicks) {
        double side = player.getMainArm() == HumanoidArm.RIGHT ? 1.0D : -1.0D;
        double yaw = Math.toRadians(net.minecraft.util.Mth.rotLerp(partialTicks, player.yBodyRotO, player.yBodyRot));
        Vector3f shoulder = new Vector3f((float) (-Math.cos(yaw) * 0.34D * side), 0.48F,
                (float) (-Math.sin(yaw) * 0.34D * side));
        bodyTilt(player, partialTicks).transform(shoulder);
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
        WebLineEntity rope = player.onGround() ? null : CableClient.steepNear(player);
        if (rope != null) {
            climbPose(model, player, rope);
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
        } else if (isAirborne(player)) {
            main.xRot = 0.5F + wave;               // brazos atras y piernas sueltas
            other.xRot = 0.5F - wave;
            main.zRot = side * 0.45F;
            other.zRot = -side * 0.45F;
            model.rightLeg.xRot = 0.25F + wave;
            model.leftLeg.xRot = -0.35F - wave;
        }
        Pose state = POSES.get(player.getUUID());
        float dive = state == null ? 0.0F : net.minecraft.util.Mth.lerp(
                Math.max(0.0F, Math.min(1.0F, ageInTicks - player.tickCount)), state.diveBefore, state.dive);
        if (dive > 0.0F) {   // brazos pegados, piernas rectas y la mirada hacia donde caes
            main.xRot = net.minecraft.util.Mth.lerp(dive, main.xRot, 0.12F);
            other.xRot = net.minecraft.util.Mth.lerp(dive, other.xRot, 0.12F);
            main.yRot *= 1.0F - dive;
            main.zRot = net.minecraft.util.Mth.lerp(dive, main.zRot, side * 0.14F);
            other.zRot = net.minecraft.util.Mth.lerp(dive, other.zRot, -side * 0.14F);
            model.rightLeg.xRot = net.minecraft.util.Mth.lerp(dive, model.rightLeg.xRot, wave * 0.5F);
            model.leftLeg.xRot = net.minecraft.util.Mth.lerp(dive, model.leftLeg.xRot, -wave * 0.5F);
            // El cuerpo ya gira: la cabeza se compensa para no acabar mirando al cielo.
            float head = (float) Math.toRadians(player.getXRot()) - diveAngle(player);
            model.head.xRot = net.minecraft.util.Mth.lerp(dive, model.head.xRot, head);
            model.hat.copyFrom(model.head);
        } else if (!slime.isWebAttached() && !isAirborne(player)) {
            return;
        }
        model.rightArm.z = 0.0F;
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }

    /** Trepando: manos que se alternan y piernas que abrazan el cable; cambia con la inclinacion. */
    private static void climbPose(PlayerModel<?> model, Player player, WebLineEntity rope) {
        // El ciclo avanza con lo que se ha recorrido: quieto, quieto.
        float phase = (float) (player.getY() * 3.4D);
        float step = net.minecraft.util.Mth.sin(phase);
        boolean upright = rope.slope() > 65.0D;
        float arm = upright ? -2.45F : -1.7F;
        float leg = upright ? -0.85F : -0.4F;
        model.rightArm.xRot = arm + step * 0.55F;
        model.leftArm.xRot = arm - step * 0.55F;
        model.rightArm.yRot = -0.2F;
        model.leftArm.yRot = 0.2F;
        model.rightArm.zRot = -0.08F;
        model.leftArm.zRot = 0.08F;
        model.rightLeg.xRot = leg - step * 0.5F;
        model.leftLeg.xRot = leg + step * 0.5F;
        model.rightLeg.zRot = -0.05F;
        model.leftLeg.zRot = 0.05F;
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
            POSES.clear();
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
            if (slime == null || !slime.isGloveReady()) {
                POSES.remove(player.getUUID());
            } else {
                update(player, slime, POSES.computeIfAbsent(player.getUUID(), id -> new Pose()));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderPlayerEvent.Pre event) {
        pushed = false;
        Player climber = event.getEntity();
        WebLineEntity rope = climber.onGround() || event.isCanceled() ? null : CableClient.steepNear(climber);
        if (rope != null) {   // el cuerpo se inclina como el cable
            Vec3 up = rope.b().subtract(rope.a());
            var stack = event.getPoseStack();
            stack.pushPose();
            stack.translate(0.0D, PIVOT, 0.0D);
            stack.mulPose(tilt(up.y < 0.0D ? up.scale(-1.0D) : up, 50.0D));
            stack.translate(0.0D, -PIVOT, 0.0D);
            pushed = true;
            return;
        }
        SlimeGodEntity slime = GloveRender.gloveOf(event.getEntity(), SlimeGodEntity.GLOVE_ON);
        if (slime == null || !slime.isGloveReady() || event.isCanceled()) {
            return;
        }
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(0.0D, PIVOT, 0.0D);
        pose.mulPose(bodyTilt(event.getEntity(), event.getPartialTick()));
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
