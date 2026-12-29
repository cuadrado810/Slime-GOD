package com.slimegod.client.render;

import com.slimegod.client.web.GloveRender;
import net.minecraft.client.renderer.culling.Frustum;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.slimegod.SlimeGodMod;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class SlimeGodRenderer extends MobRenderer<SlimeGodEntity, SlimeGodModel> {
    /** Textura en color: el slime sin teñir. */
    private static final ResourceLocation TEXTURE = SlimeGodMod.id("textures/entity/slime_god.png");
    /** Textura gris: se multiplica por el color del tinte. */
    private static final ResourceLocation TEXTURE_DYED = SlimeGodMod.id("textures/entity/slime_god_dyed.png");

    private final ModelPart[] strand = SlimeGodModel.createStrandParts();

    private final float normalShadow;

    public SlimeGodRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeGodModel(context.bakeLayer(SlimeGodModel.LAYER_LOCATION)), 0.4F);
        this.addLayer(new SlimeGodHighlightLayer(this));
        this.addLayer(new SlimeGodCoreLayer(this));
        this.addLayer(new SlimeHelmetLayer(this, context));
        this.normalShadow = this.shadowRadius;
    }

    /** Derrotado no tiene sombra (solo cubitos en el suelo y el nucleo flotando). */
    /** Derrotado usa el giro fijado por el servidor, el mismo con el que se calculan los cubitos. */
    @Override
    protected void setupRotations(SlimeGodEntity entity, PoseStack poseStack, float bob, float yBodyRot,
                                  float partialTicks, float scale) {
        super.setupRotations(entity, poseStack, bob, entity.isDefeated() ? entity.getDefeatYaw() : yBodyRot,
                partialTicks, scale);
    }

    /** Con el guante el slime esta "en" el jugador y el cable puede verse lejos: se dibuja siempre. */
    @Override
    public boolean shouldRender(SlimeGodEntity entity, Frustum frustum, double x, double y, double z) {
        return entity.getGlovePhase() != SlimeGodEntity.GLOVE_NONE || super.shouldRender(entity, frustum, x, y, z);
    }

    /** Modo guante: enjambre yendo o volviendo, y el cable. Devuelve false si el slime esta normal. */
    private boolean renderGloveMode(SlimeGodEntity entity, float partialTicks, PoseStack poseStack,
                                    MultiBufferSource buffer, int light) {
        int phase = entity.getGlovePhase();
        if (phase == SlimeGodEntity.GLOVE_NONE) {
            return false;
        }
        Player owner = entity.getOwnerUUID() == null ? null : entity.level().getPlayerByUUID(entity.getOwnerUUID());
        if (owner == null) {
            return false;
        }
        Vec3 origin = entity.getPosition(partialTicks);
        Vec3 hand = GloveRender.handPosition(owner, partialTicks);
        float elapsed = entity.getGloveElapsed(partialTicks);
        if (phase == SlimeGodEntity.GLOVE_RETURNING) {
            float u = 1.0F - Math.min(1.0F, elapsed / SlimeGodEntity.GLOVE_RETURN_TICKS);
            GloveRender.renderSwarm(poseStack, buffer, entity, origin, hand, origin, u, light);
        } else if (elapsed < SlimeGodEntity.GLOVE_GATHER_TICKS) {
            GloveRender.renderSwarm(poseStack, buffer, entity, origin, hand, origin,
                    elapsed / SlimeGodEntity.GLOVE_GATHER_TICKS, light);
        } else if (entity.isWebAttached()) {
            GloveRender.renderCable(poseStack, buffer, entity, hand, entity.getWebAnchor(), origin,
                    Math.min(1.0F, entity.getWebElapsed(partialTicks) / 4.0F), light);
        }
        return true;
    }

    @Override
    public void render(SlimeGodEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        this.shadowRadius = entity.isDefeated() ? 0.0F : 0.4F;
        if (this.renderGloveMode(entity, partialTicks, poseStack, buffer, packedLight)) {
            this.shadowRadius = 0.0F;
            return;
        }
        this.shadowRadius = this.normalShadow;
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
        if (entity.getAssimPhase() == SlimeGodEntity.ASSIM_PULLING) {
            this.renderPull(entity, partialTicks, poseStack, buffer, packedLight);
        }
    }

    /** El slime se estira hasta su dueno, coge el arma y la arrastra hasta su centro. */
    private void renderPull(SlimeGodEntity entity, float partialTicks, PoseStack poseStack,
                            MultiBufferSource buffer, int light) {
        Player owner = entity.getOwnerUUID() == null ? null : entity.level().getPlayerByUUID(entity.getOwnerUUID());
        if (owner == null) {
            return;
        }
        float t = Math.min(1.0F, entity.getAssimElapsed(partialTicks) / SlimeGodEntity.ASSIM_PULL_TICKS);
        Vec3 center = new Vec3(0.0D, 0.22D, 0.0D);
        Vec3 hand = owner.getPosition(partialTicks).add(0.0D, owner.getBbHeight() * 0.6D, 0.0D)
                .subtract(entity.getPosition(partialTicks));
        boolean reaching = t < 0.45F;
        float u = reaching ? t / 0.45F : 1.0F - (t - 0.45F) / 0.55F;   // cuanto esta estirado
        u = u * u * (3.0F - 2.0F * u);
        Vec3 tip = center.lerp(hand, u);

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(this.getTextureLocation(entity)));
        int color = SlimeGodModel.tintFor(entity.getColor());
        int pieces = 4 + (int) (center.distanceTo(tip) * 12.0D);
        for (int i = 0; i <= pieces; i++) {
            float f = i / (float) pieces;
            Vec3 p = center.lerp(tip, f);
            double wobble = Math.sin(f * 9.0F + entity.tickCount + partialTicks) * 0.03D;
            float size = 3.2F - 1.6F * (float) Math.sin(f * Math.PI);   // mas fino por el medio
            poseStack.pushPose();
            poseStack.translate(p.x + wobble, p.y + Math.sin(f * Math.PI) * 0.15D * u, p.z - wobble);
            poseStack.scale(size, size, size);
            this.strand[i % this.strand.length].render(poseStack, consumer, light, OverlayTexture.NO_OVERLAY, color);
            poseStack.popPose();
        }

        // El arma: espera en tu mano y despues viaja con la punta hasta desaparecer dentro.
        Vec3 item = reaching ? hand : tip;
        float scale = t < 0.8F ? 0.6F : 0.6F * Math.max(0.0F, (1.0F - t) / 0.2F);
        poseStack.pushPose();
        poseStack.translate(item.x, item.y, item.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(reaching ? -owner.getYRot() : t * 540.0F));
        poseStack.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(entity.getAssimItem(), ItemDisplayContext.FIXED,
                light, OverlayTexture.NO_OVERLAY, poseStack, buffer, entity.level(), entity.getId());
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(SlimeGodEntity entity) {
        return entity.isUndyed() ? TEXTURE : TEXTURE_DYED;
    }
}
