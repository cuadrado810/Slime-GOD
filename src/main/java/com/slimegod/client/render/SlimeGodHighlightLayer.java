package com.slimegod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimegod.SlimeGodMod;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Dibuja los brillos blancos por encima del slime teñido, sin tinte,
 * para que el brillo se conserve sea cual sea el color. Usa la misma geometria que el cuerpo.
 * El slime sin teñir ya lleva los brillos en su textura en color.
 */
public class SlimeGodHighlightLayer extends RenderLayer<SlimeGodEntity, SlimeGodModel> {
    private static final ResourceLocation HIGHLIGHT = SlimeGodMod.id("textures/entity/slime_god_highlight.png");

    private static final ResourceLocation FACE = SlimeGodMod.id("textures/entity/slime_god.png");

    public SlimeGodHighlightLayer(RenderLayerParent<SlimeGodEntity, SlimeGodModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
                       SlimeGodEntity entity, float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.isInvisible() || entity.isUndyed()) {
            return;
        }
        SlimeGodModel model = this.getParentModel();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(HIGHLIGHT));
        model.setTintEnabled(false);
        model.renderToBuffer(poseStack, consumer, packedLight,
                LivingEntityRenderer.getOverlayCoords(entity, 0.0F), 0xFFFFFFFF);
        model.setTintEnabled(true);
        // Ojos y sonrojo con sus colores de siempre.
        model.renderFace(poseStack, bufferSource.getBuffer(RenderType.entityCutoutNoCull(FACE)), packedLight,
                LivingEntityRenderer.getOverlayCoords(entity, 0.0F));
    }
}
