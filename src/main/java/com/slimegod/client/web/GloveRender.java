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
    private static ModelPart[] voxels;
    private static ModelPart eye;
    /** Punta del guante tal y como se acaba de dibujar (posicion en el mundo), por jugador. */
    static final java.util.Map<java.util.UUID, Vec3> HANDS = new java.util.HashMap<>();
    /** Lo mismo en primera persona, en coordenadas de la camara (x derecha, y arriba, -z al frente). */
    static org.joml.Vector3f firstPersonTip;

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

    /** Guante sobre el brazo, hecho de cubitos pequenos. El pose ya esta en coordenadas del brazo. */
    public static void renderGlove(PoseStack pose, MultiBufferSource buffer, SlimeGodEntity slime, HumanoidArm arm,
                                   int light, float partialTicks) {
        bake();
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float age = slime.tickCount + partialTicks;
        // 0 = sin formar, 1 = guante completo. Al volver al slime se deshace igual que se formo.
        boolean returning = slime.getGlovePhase() == SlimeGodEntity.GLOVE_RETURNING;
        float u = returning
                ? 1.0F - slime.getGloveElapsed(partialTicks) / SlimeGodEntity.GLOVE_RETURN_TICKS
                : slime.getGloveElapsed(partialTicks) / SlimeGodEntity.GLOVE_GATHER_TICKS;
        u = Math.max(0.0F, Math.min(1.35F, u));
        float[] ys = {5.9F, 6.65F, 7.4F, 8.15F, 8.9F, 9.65F, 10.25F};
        float[] xs = {-3.25F, -2.5F, -1.75F, -1.0F, -0.25F, 0.5F, 1.25F};
        float[] zs = {-2.25F, -1.5F, -0.75F, 0.0F, 0.75F, 1.5F, 2.25F};
        int index = 0;
        for (int iy = 0; iy < ys.length; iy++) {
            for (int ix = 0; ix < xs.length; ix++) {
                for (int iz = 0; iz < zs.length; iz++) {
                    boolean surface = ix == 0 || ix == xs.length - 1 || iz == 0 || iz == zs.length - 1
                            || iy == ys.length - 1;
                    // Borde irregular en la muneca.
                    if (!surface || iy == 0 && (ix * 5 + iz * 3) % 3 != 0) {
                        continue;
                    }
                    index++;
                    // Cada cubito llega en su momento, subiendo en espiral desde la muneca hasta los dedos.
                    float start = 0.35F + 0.55F * (iy + (index % 5) * 0.2F) / ys.length;
                    float k = Math.min(1.0F, (u - start) / 0.25F);
                    if (k <= 0.0F) {
                        continue;
                    }
                    float away = (1.0F - k) * (1.0F - k);
                    float x = xs[ix];
                    float z = zs[iz];
                    float angle = (float) Math.atan2(z, x + 1.0F) + away * 4.0F;
                    float radius = (float) Math.hypot(x + 1.0F, z) + away * 5.0F;
                    float wob = (float) Math.sin(age * 0.22F + index * 1.7F) * 0.05F;
                    float px = -1.0F + (float) Math.cos(angle) * radius + wob;
                    float pz = (float) Math.sin(angle) * radius + wob;
                    pose.pushPose();
                    pose.translate(side * px / 16.0F, (ys[iy] - away * 4.0F) / 16.0F, pz / 16.0F);
                    cube(pose, buffer, slime, index, light, 0.78F + (index % 4) * 0.04F);
                    pose.popPose();
                }
            }
        }
        if (u < 0.85F) {
            return;
        }
        // Los ojitos, en la cara de fuera (la que ves en primera persona).
        for (int z = -1; z <= 1; z += 2) {
            pose.pushPose();
            pose.translate(side * -3.75F / 16.0F, 8.0F / 16.0F, z * 0.85F / 16.0F);
            pose.scale(0.7F, 0.75F, 0.7F);
            eyeAt(pose, buffer, light);
            pose.popPose();
        }
    }

    /** Punto del mundo donde esta la mano del jugador (aproximado). */
    public static Vec3 handPosition(Player player, float partialTicks) {
        Minecraft mc = Minecraft.getInstance();
        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        SlimeGodEntity slime = gloveOf(player, SlimeGodEntity.GLOVE_ON);
        boolean swinging = slime != null && slime.isWebAttached();
        if (player == mc.player && mc.options.getCameraType().isFirstPerson()) {
            Vec3 look = player.getViewVector(partialTicks);
            Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D)).normalize();
            Vec3 up = right.cross(look).normalize();
            Vec3 eye = player.getEyePosition(partialTicks);
            if (swinging && firstPersonTip != null) {
                // La mano se dibuja con un campo de vision fijo de 70: se corrige para que coincida en pantalla.
                double fov = mc.options.fov().get() * mc.player.getFieldOfViewModifier();
                double k = Math.tan(Math.toRadians(fov) / 2.0D) / Math.tan(Math.toRadians(35.0D));
                return eye.add(right.scale(firstPersonTip.x * k)).add(up.scale(firstPersonTip.y * k))
                        .add(look.scale(-firstPersonTip.z));
            }
            if (swinging) {   // brazo estirado hacia el enganche
                Vec3 shoulder = eye.add(look.scale(0.35D)).add(right.scale(0.38D * side)).subtract(up.scale(0.5D));
                Vec3 to = slime.getWebAnchor().subtract(shoulder);
                return shoulder.add(to.normalize().scale(Math.min(0.55D, to.length() * 0.45D)));
            }
            return eye.add(look.scale(0.55D)).add(right.scale(0.34D * side)).subtract(up.scale(0.28D));
        }
        Vec3 drawn = HANDS.get(player.getUUID());
        if (drawn != null) {
            return drawn;
        }
        if (swinging) {
            return SwingPose.raisedHand(player, slime, partialTicks);
        }
        double yaw = Math.toRadians(net.minecraft.util.Mth.rotLerp(partialTicks, player.yBodyRotO, player.yBodyRot));
        return player.getPosition(partialTicks).add(-Math.cos(yaw) * 0.36D * side, player.getBbHeight() * 0.42D,
                -Math.sin(yaw) * 0.36D * side);
    }

    /**
     * El slime se va deshojando: al principio tiene su forma exacta y los cubitos salen poco a poco (primero
     * los mas cercanos a la mano) hasta formar el guante. u va de 0 (slime entero) a 1 (todo en la mano).
     */
    public static void renderSwarm(PoseStack pose, MultiBufferSource buffer, SlimeGodEntity slime, Vec3 body,
                                   Vec3 hand, Vec3 origin, float u, int light) {
        bake();
        if (voxels == null) {
            voxels = SlimeGodModel.createVoxelParts();
        }
        double yaw = Math.toRadians(slime.yBodyRot);
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        Vec3 along = hand.subtract(body).normalize();
        Vec3 sideAxis = along.cross(new Vec3(0.0D, 1.0D, 0.0D)).normalize();
        Vec3 upAxis = sideAxis.cross(along).normalize();
        boolean plain = PetColors.isDefault(slime.getColor());
        ResourceLocation texture = plain ? PLAIN : DYED;
        int color = SlimeGodModel.tintFor(slime.getColor());
        for (int i = 0; i < voxels.length; i++) {
            float[] home = SlimeGodModel.voxelHome(i);
            Vec3 from = body.add((home[0] * cos + home[2] * sin) / 16.0D, home[1] / 16.0D,
                    (home[0] * sin - home[2] * cos) / 16.0D);
            // Cuanto mas lejos de la mano, mas tarde sale.
            double front = from.subtract(body).dot(along);
            float delay = (float) Math.max(0.0D, Math.min(0.5D, 0.25D - front * 0.8D)) + (i * 37 % 11) * 0.008F;
            float k = (u - delay) / 0.42F;
            if (k >= 1.0F) {
                continue;   // ya llego a la mano
            }
            k = Math.max(0.0F, k);
            float eased = k * k * (3.0F - 2.0F * k);
            double swirl = i * 2.4D + eased * 8.0D;
            double width = Math.sin(eased * Math.PI) * (0.08D + (i % 5) * 0.03D);
            Vec3 p = from.lerp(hand, eased)
                    .add(sideAxis.scale(Math.cos(swirl) * width))
                    .add(upAxis.scale(Math.sin(swirl) * width + Math.sin(eased * Math.PI) * 0.22D))
                    .subtract(origin);
            float size = 1.0F - 0.35F * eased;
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            pose.scale(size, size, size);
            voxels[i].render(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(texture)), light,
                    OverlayTexture.NO_OVERLAY, color);
            pose.popPose();
        }
        // Los ojos empiezan en su sitio de la cara y viajan los ultimos.
        float eyes = Math.max(0.0F, Math.min(1.0F, (u - 0.45F) / 0.4F));
        if (eyes >= 1.0F) {
            return;   // ya estan en el guante
        }
        float eased = eyes * eyes * (3.0F - 2.0F * eyes);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 from = body.add((side * 1.5D * cos - 3.6D * sin) / 16.0D, 3.0D / 16.0D,
                    (side * 1.5D * sin + 3.6D * cos) / 16.0D);
            Vec3 p = from.lerp(hand, eased).add(0.0D, Math.sin(eased * Math.PI) * 0.3D, 0.0D).subtract(origin);
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            eyeAt(pose, buffer, light);
            pose.popPose();
        }
    }

    /** Barra de baba de a a b (grosor en pixeles). */
    private static void strand(PoseStack pose, MultiBufferSource buffer, SlimeGodEntity slime, Vec3 a, Vec3 b,
                               Vec3 origin, int index, float thickness, int light) {
        Vec3 d = b.subtract(a);
        float len = (float) d.length();
        if (len < 1.0E-3F) {
            return;
        }
        Vec3 middle = a.add(b).scale(0.5D).subtract(origin);
        boolean plain = PetColors.isDefault(slime.getColor());
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(plain ? PLAIN : DYED));
        pose.pushPose();
        pose.translate(middle.x, middle.y, middle.z);
        pose.mulPose(new org.joml.Quaternionf().rotationTo(0.0F, 0.0F, 1.0F,
                (float) d.x / len, (float) d.y / len, (float) d.z / len));
        pose.scale(thickness, thickness, len * 16.0F);   // el cubito mide 1 pixel: se estira
        cubes[index % cubes.length].render(pose, consumer, light, OverlayTexture.NO_OVERLAY,
                SlimeGodModel.tintFor(slime.getColor()));
        pose.popPose();
    }

    /** Cable continuo desde la mano; al llegar a la pared se esparce y se queda pegado. */
    public static void renderCable(PoseStack pose, MultiBufferSource buffer, SlimeGodEntity slime, Vec3 hand,
                                   Vec3 anchor, Vec3 origin, float elapsed, int light) {
        bake();
        float extend = Math.min(1.0F, elapsed / 4.0F);
        Vec3 end = hand.lerp(anchor, extend);
        int segments = Math.max(2, (int) Math.ceil(hand.distanceTo(end) / 0.45D));
        Vec3 previous = hand;
        for (int i = 1; i <= segments; i++) {
            float f = i / (float) segments;
            double wave = Math.sin(f * 18.0F - elapsed * 2.0F) * Math.sin(f * Math.PI) * 0.35D
                    * Math.max(0.0F, 1.0F - elapsed / 7.0F);
            Vec3 p = hand.lerp(end, f).add(0.0D, wave, 0.0D);
            strand(pose, buffer, slime, previous, p, origin, i, 0.9F, light);
            if (i % 3 == 0) {   // grumitos de baba a lo largo
                Vec3 q = p.subtract(origin);
                pose.pushPose();
                pose.translate(q.x, q.y, q.z);
                cube(pose, buffer, slime, i + 3, light, 1.4F);
                pose.popPose();
            }
            previous = p;
        }
        if (extend >= 1.0F) {
            splat(pose, buffer, slime, anchor, origin, Math.min(1.0F, (elapsed - 4.0F) / 4.0F), light);
        }
    }

    /** Cara del bloque en la que esta el punto: fuera hay aire y dentro bloque. */
    private static net.minecraft.core.Direction faceAt(net.minecraft.world.level.Level level, Vec3 point) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            Vec3 step = new Vec3(d.getStepX(), d.getStepY(), d.getStepZ()).scale(0.03D);
            if (free(level, point.add(step)) && !free(level, point.subtract(step))) {
                return d;
            }
        }
        return net.minecraft.core.Direction.UP;
    }

    private static boolean free(net.minecraft.world.level.Level level, Vec3 p) {
        return level.noCollision(new net.minecraft.world.phys.AABB(p, p).inflate(0.01D));
    }

    /** La mancha que queda en el bloque: chorretones que se abren sobre la cara golpeada. */
    private static void splat(PoseStack pose, MultiBufferSource buffer, SlimeGodEntity slime,
                              Vec3 anchor, Vec3 origin, float spread, int light) {
        net.minecraft.core.Direction face = faceAt(slime.level(), anchor);
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        Vec3 a = face.getAxis() == net.minecraft.core.Direction.Axis.Y ? new Vec3(1.0D, 0.0D, 0.0D)
                : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 b = normal.cross(a).normalize();
        Vec3 center = anchor.add(normal.scale(0.02D));
        light = net.minecraft.client.renderer.LevelRenderer.getLightColor(slime.level(),
                net.minecraft.core.BlockPos.containing(anchor.add(normal.scale(0.4D))));
        float grow = 1.0F - (1.0F - spread) * (1.0F - spread);
        for (int arm = 0; arm < 8; arm++) {
            double angle = arm * Math.PI / 4.0D + (arm % 3) * 0.25D;
            double reach = (0.22D + (arm * 5 % 7) * 0.04D) * grow;
            Vec3 direction = a.scale(Math.cos(angle)).add(b.scale(Math.sin(angle)));
            Vec3 tip = center.add(direction.scale(reach));
            strand(pose, buffer, slime, center, tip, origin, arm, 1.1F, light);
            Vec3 q = tip.subtract(origin);
            pose.pushPose();
            pose.translate(q.x, q.y, q.z);
            cube(pose, buffer, slime, arm, light, 1.6F);
            pose.popPose();
        }
        Vec3 q = center.subtract(origin);
        pose.pushPose();
        pose.translate(q.x, q.y, q.z);
        cube(pose, buffer, slime, 1, light, 2.0F + 2.5F * grow);
        pose.popPose();
    }
}
