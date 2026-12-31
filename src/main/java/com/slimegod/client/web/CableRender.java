package com.slimegod.client.web;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimegod.SlimeGodMod;
import com.slimegod.client.model.SlimeGodModel;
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

    private static void strand(PoseStack pose, MultiBufferSource buffer, int color, Vec3 a, Vec3 b, int index,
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
        Vec3 a = tied != null ? tied.getPosition(partialTicks).add(0.0D, tied.getBbHeight() * 0.6D, 0.0D)
                : cable.a();
        Vec3 b = cable.b();
        int color = cable.getColor();
        int light = light(cable, a.lerp(b, 0.5D));
        int segments = Math.max(2, (int) Math.ceil(a.distanceTo(b) / 0.45D));
        Vec3 previous = a.subtract(origin);
        for (int i = 1; i <= segments; i++) {
            double f = i / (double) segments;
            Vec3 p = a.lerp(b, f).add(0.0D, tied == null ? cable.offset(f, partialTicks) : 0.0D, 0.0D)
                    .subtract(origin);
            strand(pose, buffer, color, previous, p, i, 2.4F, light);
            if (i % 3 == 0) {
                blob(pose, buffer, color, p, 3.2F, light);
            }
            previous = p;
        }
        if (tied == null) {
            splat(cable, pose, buffer, a, origin);
        } else {
            blob(pose, buffer, color, a.subtract(origin), 5.0F, light);
        }
        splat(cable, pose, buffer, b, origin);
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
