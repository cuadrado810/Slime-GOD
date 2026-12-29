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
    private static final double RANGE = 32.0D;
    private static Vec3 anchor;
    private static double length;
    private static SlimeGodEntity glove;
    private static boolean wasUse, wasJump;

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
        if (glove == null || mc.screen != null) {
            anchor = null;
            return;
        }
        if (usePressed && glove.isGloveReady() && player.getMainHandItem().isEmpty()) {
            shoot(player);
        }
        if (anchor == null) {
            return;
        }
        if (player.isShiftKeyDown() || player.getAbilities().flying || player.isPassenger()
                || player.position().distanceTo(anchor) > RANGE + 8.0D) {
            release();
            return;
        }
        if (jumpPressed && !player.onGround()) {   // salto: disparado hacia donde miras
            player.setDeltaMovement(player.getViewVector(1.0F).scale(1.6D).add(0.0D, 0.25D, 0.0D));
            release();
            return;
        }
        swing(player);
    }

    private static void shoot(LocalPlayer player) {
        HitResult hit = player.pick(RANGE, 1.0F, false);
        player.swing(InteractionHand.MAIN_HAND);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            anchor = block.getLocation();
            length = Math.max(2.0D, player.getEyePosition().distanceTo(anchor) - 1.0D);
            send(true, anchor);
        } else if (anchor != null) {
            release();
        }
    }

    /** Pendulo: el cable no deja alejarse mas que su longitud. */
    private static void swing(LocalPlayer player) {
        Vec3 velocity = player.getDeltaMovement();
        if (!player.onGround() && !player.isInWater()) {
            // Compensa casi todo el rozamiento del aire para que el balanceo no se apague.
            velocity = new Vec3(velocity.x * 1.07D, velocity.y, velocity.z * 1.07D);
        }
        Vec3 chest = player.position().add(0.0D, player.getBbHeight() * 0.75D, 0.0D);
        Vec3 out = chest.subtract(anchor);
        double distance = out.length();
        if (distance > length) {
            Vec3 direction = out.scale(1.0D / distance);
            double outward = velocity.dot(direction);
            if (outward > 0.0D) {   // quita la parte que tira hacia fuera: queda el giro
                velocity = velocity.subtract(direction.scale(outward));
            }
            velocity = velocity.subtract(direction.scale(Math.min(0.6D, (distance - length) * 0.2D)));
        }
        if (velocity.lengthSqr() > 6.25D) {
            velocity = velocity.normalize().scale(2.5D);
        }
        player.setDeltaMovement(velocity);
        player.resetFallDistance();
    }

    private static void release() {
        if (anchor != null && glove != null) {
            send(false, anchor);
        }
        anchor = null;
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

    /** El guante en primera persona. */
    @SubscribeEvent
    public static void onRenderArm(RenderArmEvent event) {
        if (glove == null || !glove.isGloveReady() || event.getArm() != event.getPlayer().getMainArm()) {
            return;
        }
        var pose = event.getPoseStack();
        float side = event.getArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1.0F : -1.0F;
        pose.pushPose();
        pose.translate(side * -5.0F / 16.0F, 2.0F / 16.0F, 0.0F);
        pose.mulPose(com.mojang.math.Axis.ZP.rotation(side * 0.1F));
        GloveRender.renderGlove(pose, event.getMultiBufferSource(), glove, event.getArm(), event.getPackedLight(),
                Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        pose.popPose();
    }
}
