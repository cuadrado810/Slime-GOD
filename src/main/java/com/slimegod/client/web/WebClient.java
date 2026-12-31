package com.slimegod.client.web;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.network.WebPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Controles y fisica del lanza telababa (el movimiento del jugador lo manda su propio cliente). */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID, value = Dist.CLIENT)
public final class WebClient {
    private static final double RANGE = 64.0D;
    private static final double TOP_SPEED = 4.0D;
    private static Vec3 anchor;
    private static double length, minLength;
    private static SlimeGodEntity glove;
    private static boolean wasUse, wasJump;
    /** Desde que se usa el cable hasta tocar el suelo se conserva el impulso. */
    private static boolean momentum;
    /** Velocidad con la que se lanzo el cable, hasta que se tensa por primera vez (-1 = ya se tenso). */
    private static double carried = -1.0D;
    /** Si la telababa esta enganchada a un cable: cual, en que punto y lo ultimo avisado al servidor. */
    private static com.slimegod.entity.WebLineEntity anchorCable;
    private static double anchorF;
    private static Vec3 sent = Vec3.ZERO;

    static boolean isAttached() {
        return anchor != null;
    }

    private WebClient() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            anchor = null;
            glove = null;
            return;
        }
        glove = GloveRender.gloveOf(player, SlimeGodEntity.GLOVE_ON);
        boolean use = mc.options.keyUse.isDown();
        boolean jump = mc.options.keyJump.isDown();
        boolean usePressed = use && !wasUse;
        boolean jumpPressed = jump && !wasJump;
        // Si el guante aun se esta formando, el clic que lo activo no cuenta como disparo.
        wasUse = use;
        wasJump = jump;
        if (glove == null) {
            CableClient.cancel();   // sin guante se olvida el primer punto
        }
        if (glove == null || mc.screen != null) {
            release();   // avisa al servidor: si no, seguiria "colgado" y sin dano de caida
            return;
        }
        if (usePressed && glove.isGloveReady() && player.getMainHandItem().isEmpty()) {
            if (!CableClient.use(player, glove)) {
                shoot(player);
            }
        }
        if (anchor == null) {
            keepMomentum(player);
            return;
        }
        if (player.getAbilities().flying || player.isPassenger()
                || player.position().distanceTo(anchor) > RANGE + 8.0D) {
            release();
            return;
        }
        if (jumpPressed) {   // salto: suelta el cable (sin abrir los elitros en esa misma pulsacion)
            player.stopFallFlying();
            release();
            return;
        }
        if (player.isFallFlying()) {   // colgado no se planea
            player.stopFallFlying();
        }
        if (anchorCable != null) {   // enganchado a un cable: el punto se mueve con el
            if (anchorCable.isRemoved() || anchorCable.isDying()) {
                release();
                return;
            }
            anchor = anchorCable.point(anchorF, 0.0F);
            if (anchor.distanceTo(sent) > 0.25D) {
                sent = anchor;
                send(true, anchor);
            }
        }
        swing(player);
    }

    /** En el aire tras usar el cable casi no se frena, para encadenar un balanceo con otro. */
    private static void keepMomentum(LocalPlayer player) {
        if (player.onGround() || player.isInWater() || player.getAbilities().flying || player.isFallFlying()) {
            momentum = false;
            return;
        }
        if (SwingPose.isAirborne(player)) {
            momentum = true;   // una caida desde alto tambien acumula impulso
        }
        if (momentum) {
            Vec3 velocity = player.getDeltaMovement();
            double x = velocity.x * 1.08D;
            double y = velocity.y;
            double z = velocity.z * 1.08D;
            if (SwingPose.isDiving(player)) {   // en picado: mucho mas rapido hacia abajo
                y = Math.max(-3.8D, y / 0.98D - 0.07D);
            }
            player.setDeltaMovement(x, y, z);
        }
    }

    private static void shoot(LocalPlayer player) {
        HitResult hit = player.pick(RANGE, 1.0F, false);
        player.swing(InteractionHand.MAIN_HAND);
        Vec3 eye = player.getEyePosition();
        boolean hitBlock = hit instanceof BlockHitResult && hit.getType() == HitResult.Type.BLOCK;
        CableClient.Aim cable = CableClient.aim(player, eye, player.getViewVector(1.0F),
                hitBlock ? eye.distanceTo(hit.getLocation()) : RANGE);
        if (hitBlock || cable != null) {
            anchorCable = cable == null ? null : cable.cable();
            anchorF = cable == null ? 0.0D : cable.f();
            anchor = cable == null ? hit.getLocation() : cable.point();
            sent = anchor;
            double distance = player.getEyePosition().distanceTo(anchor);
            double speed = player.getDeltaMovement().length();
            boolean fast = speed > 1.0D;   // en picado no se acorta el cable de golpe: se frenaria en seco
            carried = fast ? speed : -1.0D;
            length = Math.max(2.0D, distance * (fast ? 1.0D : 0.9D));
            minLength = Math.max(2.0D, distance * (fast ? 0.75D : 0.65D));
            if (player.onGround()) {   // desde el suelo: saltito para empezar a balancearse
                Vec3 forward = Vec3.directionFromRotation(0.0F, player.getYRot());
                player.setDeltaMovement(player.getDeltaMovement().add(forward.scale(0.5D)).add(0.0D, 0.65D, 0.0D));
            }
            momentum = true;
            send(true, anchor);
        } else if (anchor != null) {
            release();
        }
    }

    /** Pendulo: el cable no deja alejarse mas que su longitud. Con W se gana velocidad; sin tocar nada, se calma. */
    private static void swing(LocalPlayer player) {
        Vec3 velocity = player.getDeltaMovement();
        boolean pushing = player.input.up;
        double speed = velocity.length();
        if (!player.onGround() && !player.isInWater()) {
            // Cuanto se conserva del tick anterior: casi todo si vas rapido o empujas; si no, se va parando.
            double keep = pushing || speed > 1.0D ? 1.0D : speed > 0.45D ? 0.975D : 0.9D;
            velocity = new Vec3(velocity.x / 0.91D * keep, velocity.y / 0.98D * keep - 0.02D,
                    velocity.z / 0.91D * keep);
        }
        if (pushing || speed > 0.8D) {   // recoger el cable acelera; quieto no se recoge
            length = Math.max(minLength, length - 0.12D);
        }
        Vec3 chest = player.position().add(0.0D, player.getBbHeight() * 0.75D, 0.0D);
        Vec3 out = chest.subtract(anchor);
        double distance = out.length();
        Vec3 direction = out.scale(1.0D / Math.max(distance, 1.0E-4D));
        Vec3 look = player.getViewVector(1.0F);
        if (distance > length) {
            double outward = velocity.dot(direction);
            if (outward > 0.0D) {   // quita la parte que tira hacia fuera: queda el giro
                double before = velocity.length();
                velocity = velocity.subtract(direction.scale(outward));
                if (carried > 0.0D) {
                    // Primer tiron tras un picado: TODA la velocidad pasa al balanceo, hacia donde miras.
                    Vec3 forward = new Vec3(look.x, 0.0D, look.z).normalize();
                    Vec3 aim = velocity.add(forward.scale(carried));
                    aim = aim.subtract(direction.scale(aim.dot(direction)));
                    if (aim.lengthSqr() > 1.0E-4D) {
                        velocity = aim.normalize().scale(Math.min(TOP_SPEED, Math.max(carried, before)));
                    }
                    carried = -1.0D;
                } else if (velocity.length() > 0.5D) {
                    double tangent = velocity.length();
                    velocity = velocity.scale(Math.min(before, tangent + outward * 0.7D) / tangent);
                }
            }
            velocity = velocity.subtract(direction.scale(Math.min(0.5D, (distance - length) * 0.2D)));
        }
        if (pushing && !player.onGround()) {
            Vec3 push = look.subtract(direction.scale(look.dot(direction)));
            if (push.lengthSqr() > 1.0E-4D) {
                velocity = velocity.add(push.normalize().scale(0.085D));
            }
        }
        if (velocity.lengthSqr() > TOP_SPEED * TOP_SPEED) {
            velocity = velocity.normalize().scale(TOP_SPEED);
        }
        player.setDeltaMovement(velocity);
    }

    /** Sensacion de velocidad: el campo de vision se abre cuanto mas rapido vas con el guante. */
    @SubscribeEvent
    public static void onFov(net.neoforged.neoforge.client.event.ComputeFovModifierEvent event) {
        if (glove == null || event.getPlayer() != Minecraft.getInstance().player) {
            return;
        }
        double speed = event.getPlayer().getDeltaMovement().length();
        if (speed > 0.8D) {
            event.setNewFovModifier(event.getNewFovModifier() * (float) (1.0D + Math.min(0.3D, (speed - 0.8D) * 0.12D)));
        }
    }

    private static void release() {
        if (anchor != null && glove != null) {
            send(false, anchor);
        }
        anchor = null;
        anchorCable = null;
    }

    private static void send(boolean attached, Vec3 at) {
        PacketDistributor.sendToServer(new WebPayload(glove.getId(), attached,
                (float) at.x, (float) at.y, (float) at.z));
    }

    /** Con el guante, el clic derecho solo lanza el cable (no usa cofres, puertas, escudo...). */
    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.isUseItem() && glove != null && mc.player != null && mc.player.getMainHandItem().isEmpty()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    /** El guante en primera persona (tambien mientras se forma y se deshace). */
    @SubscribeEvent
    public static void onRenderArm(RenderArmEvent event) {
        SlimeGodEntity shown = shownGlove(event.getPlayer());
        if (shown == null || event.getArm() != event.getPlayer().getMainArm()) {
            return;
        }
        var pose = event.getPoseStack();
        float side = event.getArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1.0F : -1.0F;
        pose.pushPose();
        pose.translate(side * -5.0F / 16.0F, 2.0F / 16.0F, 0.0F);
        pose.mulPose(com.mojang.math.Axis.ZP.rotation(side * 0.1F));
        GloveRender.renderGlove(pose, event.getMultiBufferSource(), shown, event.getArm(), event.getPackedLight(),
                Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        pose.popPose();
    }

    private static SlimeGodEntity shownGlove(net.minecraft.world.entity.player.Player player) {
        SlimeGodEntity on = GloveRender.gloveOf(player, SlimeGodEntity.GLOVE_ON);
        return on != null ? on : GloveRender.gloveOf(player, SlimeGodEntity.GLOVE_RETURNING);
    }

    /** Colgado, en primera persona el brazo se estira hacia donde esta enganchado el cable. */
    @SubscribeEvent
    public static void onRenderHand(net.neoforged.neoforge.client.event.RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || anchor == null || event.getHand() != InteractionHand.MAIN_HAND
                || !event.getItemStack().isEmpty() || player.isInvisible()
                || !(mc.getEntityRenderDispatcher().getRenderer(player)
                        instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer)) {
            return;
        }
        event.setCanceled(true);
        boolean right = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        float side = right ? 1.0F : -1.0F;
        var camera = mc.gameRenderer.getMainCamera();
        Vec3 to = anchor.subtract(camera.getPosition());
        org.joml.Vector3f world = new org.joml.Vector3f((float) to.x, (float) to.y, (float) to.z);
        // Del mundo a los ejes de la camara (x derecha, y arriba, -z al frente).
        org.joml.Vector3f direction = new org.joml.Vector3f(-world.dot(camera.getLeftVector()),
                world.dot(camera.getUpVector()), -world.dot(camera.getLookVector()));
        org.joml.Vector3f shoulder = new org.joml.Vector3f(side * 0.42F, -0.55F, -0.45F);
        direction.normalize().mul(1.6F).sub(shoulder).normalize();
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(shoulder.x, shoulder.y, shoulder.z);
        pose.mulPose(new org.joml.Quaternionf().rotationTo(new org.joml.Vector3f(0.0F, 1.0F, 0.0F), direction));
        pose.translate(side * 5.0F / 16.0F, -2.0F / 16.0F, 0.0F);
        // Donde queda la punta del brazo: el brazo cuelga de (-5, 2) y el guante llega 9.8 pixeles mas alla.
        GloveRender.firstPersonTip = pose.last().pose().transformPosition(
                new org.joml.Vector3f(side * -6.97F / 16.0F, 11.65F / 16.0F, 0.0F));   // cuenta el leve giro del brazo
        if (right) {
            renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        } else {
            renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        }
        pose.popPose();
    }
}
