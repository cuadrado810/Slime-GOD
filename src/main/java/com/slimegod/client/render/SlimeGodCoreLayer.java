package com.slimegod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slimegod.SlimeGodMod;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/** El nucleo con el color elegido por el jugador. */
public class SlimeGodCoreLayer extends RenderLayer<SlimeGodEntity, SlimeGodModel> {
    private static final ResourceLocation TEXTURE = SlimeGodMod.id("textures/entity/slime_god_core.png");

    public SlimeGodCoreLayer(RenderLayerParent<SlimeGodEntity, SlimeGodModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
                       SlimeGodEntity entity, float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        int color = entity.getCoreColor();
        if (color < 0 || entity.isInvisible()) {
            return;
        }
        this.getParentModel().renderCore(poseStack, bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                packedLight, LivingEntityRenderer.getOverlayCoords(entity, 0.0F), 0xFF000000 | color);
    }
}
