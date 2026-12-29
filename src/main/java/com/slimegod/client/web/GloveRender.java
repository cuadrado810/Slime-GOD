package com.slimegod.client.web;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimegod.SlimeGodMod;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.appearance.PetColors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Dibujo del lanza telababa: el enjambre que viaja, el guante con ojos y el cable. */
public final class GloveRender {
    private static final ResourceLocation PLAIN = SlimeGodMod.id("textures/entity/slime_god.png");
    private static final ResourceLocation DYED = SlimeGodMod.id("textures/entity/slime_god_dyed.png");
    private static ModelPart[] cubes;
    private static ModelPart eye;

    private GloveRender() {}

    private static void bake() {
        if (cubes == null) {
            cubes = SlimeGodModel.createStrandParts();
            eye = SlimeGodModel.createEyePart();
        }
    }

    /** El slime que esta (o estaba) de guante de este jugador. */
    public static SlimeGodEntity gloveOf(Player player, int phase) {
        if (!(player.level() instanceof net.minecraft.client.multiplayer.ClientLevel level)) {
            return null;
        }
        for (var entity : level.entitiesForRendering()) {
            if (entity instanceof SlimeGodEntity slime && slime.getGlovePhase() == phase
                    && player.getUUID().equals(slime.getOwnerUUID())) {
                return slime;
            }
        }
        return null;
    }

    private static void cube(PoseStack pose, MultiBufferSource buffer, SlimeGodEntity slime, int index,
                             int light, float size) {
        boolean plain = PetColors.isDefault(slime.getColor());
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(plain ? PLAIN : DYED));
        pose.pushPose();
        pose.scale(size, size, size);
        cubes[index % cubes.length].render(pose, consumer, light, OverlayTexture.NO_OVERLAY,
                SlimeGodModel.tintFor(slime.getColor()));
        pose.popPose();
    }

    private static void eyeAt(PoseStack pose, MultiBufferSource buffer, int light) {
        eye.render(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(PLAIN)), light, OverlayTexture.NO_OVERLAY);
    }

    /** Guante sobre el brazo. El pose ya esta en las coordenadas del brazo (pixeles / 16). */
    public static void renderGlove(PoseStack pose, MultiBufferSource buffer, SlimeGodEntity slime, HumanoidArm arm,
                                   int light, float partialTicks) {
        bake();
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float age = slime.tickCount + partialTicks;
        float pop = Math.min(1.0F, (slime.getGloveElapsed(partialTicks) - SlimeGodEntity.GLOVE_GATHER_TICKS) / 6.0F);
        int index = 0;
        // Cubitos sobre la superficie de la caja de la mano (mas alguno suelto hacia la muneca).
        for (int y = 3; y <= 10; y++) {
            for (int x = -3; x <= 1; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean surface = x == -3 || x == 1 || z == -2 || z == 2 || y == 10;
                    if (!surface || y < 6 && (x + z * 3 + y * 7 & 3) != 0) {
                        continue;
                    }
                    float wob = (float) Math.sin(age * 0.25F + index * 1.7F) * 0.08F;
                    float px = x * 1.12F - (x + 1) * 0.05F;
                    float pz = z * 1.12F;
                    pose.pushPose();
                    pose.translate(side * (px + wob) / 16.0F, y / 16.0F, (pz + wob) / 16.0F);
                    cube(pose, buffer, slime, index++, light, pop * (1.0F + (index % 3) * 0.08F));
                    pose.popPose();
                }
            }
        }
        // Los ojitos, en la cara de fuera (la que ves en primera persona).
        for (int z = -1; z <= 1; z += 2) {
            pose.pushPose();
            pose.translate(side * -3.9F / 16.0F, 7.0F / 16.0F, z * 1.1F / 16.0F);
            eyeAt(pose, buffer, light);
            pose.popPose();
        }
    }

    /** Punto del mundo donde esta la mano del jugador (aproximado). */
    public static Vec3 handPosition(Player player, float partialTicks) {
        Minecraft mc = Minecraft.getInstance();
        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        if (player == mc.player && mc.options.getCameraType().isFirstPerson()) {
            Vec3 look = player.getViewVector(partialTicks);
            Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D)).normalize();
            Vec3 up = right.cross(look).normalize();
            return player.getEyePosition(partialTicks).add(look.scale(0.55D)).add(right.scale(0.34D * side))
                    .subtract(up.scale(0.28D));
        }
        double yaw = Math.toRadians(net.minecraft.util.Mth.rotLerp(partialTicks, player.yBodyRotO, player.yBodyRot));
        return player.getPosition(partialTicks).add(-Math.cos(yaw) * 0.36D * side, player.getBbHeight() * 0.42D,
                -Math.sin(yaw) * 0.36D * side);
    }

    /** Enjambre entre el slime y la mano. u va de 0 (cuerpo del slime) a 1 (mano). origin = pose actual. */
    public static void renderSwarm(PoseStack pose, MultiBufferSource buffer, SlimeGodEntity slime, Vec3 body,
                                   Vec3 hand, Vec3 origin, float u, int light) {
        bake();
        for (int i = 0; i < 70; i++) {
            // Cada cubito sale un poco despues que el anterior y describe su propio arco.
            float delay = (i * 37 % 70) / 70.0F * 0.45F;
            float k = Math.max(0.0F, Math.min(1.0F, (u - delay) / 0.55F));
            k = k * k * (3.0F - 2.0F * k);
            double ox = ((i * 13 % 9) - 4) / 16.0D;
            double oy = (i * 7 % 7) / 16.0D;
            double oz = ((i * 11 % 9) - 4) / 16.0D;
            Vec3 from = body.add(ox, oy, oz);
            Vec3 to = hand.add(ox * 0.3D, oy * 0.3D - 0.06D, oz * 0.3D);
            Vec3 p = from.lerp(to, k).add(ox * Math.sin(k * Math.PI), Math.sin(k * Math.PI) * (0.25D + oy),
                    oz * Math.sin(k * Math.PI)).subtract(origin);
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            cube(pose, buffer, slime, i, light, 1.0F - 0.5F * k);
            pose.popPose();
        }
        Vec3 face = body.add(0.0D, 0.2D, 0.0D).lerp(hand, u).subtract(origin);
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            double yaw = Math.toRadians(slime.getYRot());
            pose.translate(face.x + Math.cos(yaw) * side * 0.09D, face.y, face.z + Math.sin(yaw) * side * 0.09D);
            eyeAt(pose, buffer, light);
            pose.popPose();
        }
    }

    /** Cable de cubitos desde la mano hasta el punto de enganche; "extend" (0 a 1) es cuanto ha salido. */
    public static void renderCable(PoseStack pose, MultiBufferSource buffer, SlimeGodEntity slime, Vec3 hand,
                                   Vec3 anchor, Vec3 origin, float extend, int light) {
        bake();
        Vec3 end = hand.lerp(anchor, extend);
        int count = Math.max(2, (int) (hand.distanceTo(end) * 9.0D));
        for (int i = 1; i <= count; i++) {
            float f = i / (float) count;
            // Ondea mientras sale; ya enganchado queda tenso.
            double wave = Math.sin(f * 14.0F) * 0.12D * (1.0F - extend);
            Vec3 p = hand.lerp(end, f).add(wave, wave, 0.0D).subtract(origin);
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            cube(pose, buffer, slime, i, light, i == count ? 2.4F : 0.8F);
            pose.popPose();
        }
    }
}
