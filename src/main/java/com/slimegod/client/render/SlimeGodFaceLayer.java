package com.slimegod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.appearance.SlimeExpression;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/**
 * Dibuja encima del cuerpo la cara y los brillos, SIN tinte.
 * Usa la misma geometria que el cuerpo, solo cambia la textura segun la expresion.
 * Tambien se encarga del parpadeo.
 */
public class SlimeGodFaceLayer extends RenderLayer<SlimeGodEntity, SlimeGodModel> {

    public SlimeGodFaceLayer(RenderLayerParent<SlimeGodEntity, SlimeGodModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
                       SlimeGodEntity entity, float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.isInvisible()) {
            return;
        }

        SlimeExpression expression = entity.getExpression();
        // Parpadeo: cada ~5 s cierra los ojos unos 4 ticks (desfasado por entidad para que no sincronicen).
        if (expression == SlimeExpression.NEUTRAL && (entity.tickCount + entity.getId() * 37) % 100 < 4) {
            expression = SlimeExpression.SLEEPING;
        }

        SlimeGodModel model = this.getParentModel();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucentCull(expression.texture()));
        model.setTinted(false);
        model.renderToBuffer(poseStack, consumer, packedLight,
                LivingEntityRenderer.getOverlayCoords(entity, 0.0F), 0xFFFFFFFF);
        model.setTinted(true);
    }
}
