package com.slimegod.client.web;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimegod.SlimeGodMod;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.WebLineEntity;
import com.slimegod.entity.appearance.PetColors;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Dibuja los cables colocados, con sus manchas en los extremos. */
public class CableRender extends EntityRenderer<WebLineEntity> {
    private static final ResourceLocation PLAIN = SlimeGodMod.id("textures/entity/slime_god.png");
    private static final ResourceLocation DYED = SlimeGodMod.id("textures/entity/slime_god_dyed.png");
    private static ModelPart[] cubes;

    public CableRender(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(WebLineEntity entity) {
        return PLAIN;
    }

    private static void draw(PoseStack pose, MultiBufferSource buffer, int color, int index, int light) {
        if (cubes == null) {
            cubes = SlimeGodModel.createStrandParts();
        }
        VertexConsumer consumer = buffer.getBuffer(
                RenderType.entityCutoutNoCull(PetColors.isDefault(color) ? PLAIN : DYED));
        cubes[index % cubes.length].render(pose, consumer, light, OverlayTexture.NO_OVERLAY,
                SlimeGodModel.tintFor(color));
    }

    static void blob(PoseStack pose, MultiBufferSource buffer, int color, Vec3 at, float size, int light) {
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.scale(size, size, size);
        draw(pose, buffer, color, 1, light);
        pose.popPose();
    }

    static void strand(PoseStack pose, MultiBufferSource buffer, int color, Vec3 a, Vec3 b, int index,
                               float thickness, int light) {
        Vec3 d = b.subtract(a);
        float len = (float) d.length();
        if (len < 1.0E-3F) {
            return;
        }
        Vec3 middle = a.add(b).scale(0.5D);
        pose.pushPose();
        pose.translate(middle.x, middle.y, middle.z);
        pose.mulPose(new Quaternionf().rotationTo(0.0F, 0.0F, 1.0F,
                (float) d.x / len, (float) d.y / len, (float) d.z / len));
        pose.scale(thickness, thickness, len * 16.0F);
        draw(pose, buffer, color, index, light);
        pose.popPose();
    }

    @Override
    public void render(WebLineEntity cable, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffer,
                       int packedLight) {
        Vec3 origin = cable.getPosition(partialTicks);
        var tied = cable.tied();
        // El jugador se dibuja entre su posicion anterior y la actual: el cable, igual de "atrasado".
        float time = partialTicks - 1.0F;
        Vec3 a = tied != null ? tied.getPosition(partialTicks).add(0.0D, tied.getBbHeight() * 0.6D, 0.0D)
                : cable.a(time);
        Vec3 b = cable.b(time);
        boolean held = cable.getHolderEntityId() >= 0;
        if (held && cable.level().getEntity(cable.getHolderEntityId()) instanceof Player holding) {
            b = GloveRender.handPosition(holding, partialTicks);   // el lazo llega hasta tu mano
        }
        int color = cable.getColor();
        int light = light(cable, a);
        float dissolve = cable.dissolveTime(partialTicks);

        // Recien puesto: sale disparado desde la mano hasta el segundo punto.
        float shot = (cable.tickCount + partialTicks) / 5.0F;
        Vec3 flying = null;
        if (!held && shot < 1.0F && cable.level().getEntity(cable.getOwnerEntityId()) instanceof Player owner
                && GloveRender.gloveOf(owner, SlimeGodEntity.GLOVE_ON) != null) {
            flying = GloveRender.handPosition(owner, partialTicks).lerp(b, shot);
        }

        int segments = Math.max(2, (int) Math.ceil(a.distanceTo(b) / 0.45D));
        Vec3 previous = a.subtract(origin);
        for (int i = 1; i <= segments; i++) {
            double f = i / (double) segments;
            Vec3 p = a.lerp(flying != null ? flying : b, f)
                    .add(0.0D, tied == null ? cable.offset(f, time) : 0.0D, 0.0D).subtract(origin);
            light = lightUnlessBuried(cable, p.add(origin), light);
            float k = dissolve < 0.0F ? 0.0F : dissolve - (i * 37 % 11) * 0.5F;
            if (k <= 0.0F) {
                strand(pose, buffer, color, previous, p, i, 2.4F, light);
                if (i % 3 == 0) {
                    blob(pose, buffer, color, p, 3.2F, light);
                }
            } else if (k < 14.0F) {   // se deshace: gotas que caen y encogen
                double jitter = ((i * 13 % 7) - 3) * 0.015D * k;
                blob(pose, buffer, color, previous.lerp(p, 0.5D).add(jitter, -0.012D * k * k, -jitter),
                        3.6F * (1.0F - k / 14.0F), light);
            }
            previous = p;
        }
        if (dissolve < 6.0F) {
            if (tied == null) {
                splat(cable, pose, buffer, a, origin);
            } else {
                blob(pose, buffer, color, a.subtract(origin), 5.0F, light);
            }
            if (flying == null && !held) {
                splat(cable, pose, buffer, b, origin);
            }
        }
        if (flying != null) {
            blob(pose, buffer, color, flying.subtract(origin), 4.0F, light);
        }
    }

    /** Dentro de un bloque no hay luz (se veria negro): se queda con la del trozo anterior. */
    private static int lightUnlessBuried(WebLineEntity cable, Vec3 at, int previous) {
        var pos = net.minecraft.core.BlockPos.containing(at);
        return cable.level().getBlockState(pos).isSolidRender(cable.level(), pos) ? previous : light(cable, at);
    }

    private static int light(WebLineEntity cable, Vec3 at) {
        return net.minecraft.client.renderer.LevelRenderer.getLightColor(cable.level(),
                net.minecraft.core.BlockPos.containing(at));
    }

    private static boolean free(WebLineEntity cable, Vec3 p) {
        return cable.level().noCollision(new AABB(p, p).inflate(0.01D));
    }

    /** Mancha pegada en la cara del bloque. */
    private static void splat(WebLineEntity cable, PoseStack pose, MultiBufferSource buffer, Vec3 anchor,
                              Vec3 origin) {
        Direction face = Direction.UP;
        for (Direction d : Direction.values()) {
            Vec3 step = new Vec3(d.getStepX(), d.getStepY(), d.getStepZ()).scale(0.03D);
            if (free(cable, anchor.add(step)) && !free(cable, anchor.subtract(step))) {
                face = d;
                break;
            }
        }
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        Vec3 u = face.getAxis() == Direction.Axis.Y ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 v = normal.cross(u).normalize();
        Vec3 center = anchor.add(normal.scale(0.02D));
        int light = light(cable, anchor.add(normal.scale(0.4D)));
        Vec3 local = center.subtract(origin);
        for (int arm = 0; arm < 8; arm++) {
            double angle = arm * Math.PI / 4.0D + (arm % 3) * 0.25D;
            Vec3 tip = local.add(u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)))
                    .scale(0.22D + (arm * 5 % 7) * 0.04D));
            strand(pose, buffer, cable.getColor(), local, tip, arm, 1.6F, light);
            blob(pose, buffer, cable.getColor(), tip, 2.0F, light);
        }
        blob(pose, buffer, cable.getColor(), local, 5.0F, light);
    }
}
