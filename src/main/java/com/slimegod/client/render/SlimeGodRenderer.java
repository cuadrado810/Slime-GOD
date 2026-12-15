package com.slimegod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slimegod.SlimeGodMod;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class SlimeGodRenderer extends MobRenderer<SlimeGodEntity, SlimeGodModel> {
    private static final ResourceLocation TEXTURE = SlimeGodMod.id("textures/entity/slime_god.png");

    public SlimeGodRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeGodModel(context.bakeLayer(SlimeGodModel.LAYER_LOCATION)), 0.3F);
        this.addLayer(new SlimeGodFaceLayer(this));
    }

    /** El modelo esta construido al doble de resolucion: se dibuja a la mitad de tamano. */
    @Override
    protected void scale(SlimeGodEntity entity, PoseStack poseStack, float partialTickTime) {
        poseStack.scale(0.5F, 0.5F, 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(SlimeGodEntity entity) {
        return TEXTURE;
    }

    /**
     * El cuerpo es semitransparente, como gelatina.
     * Se usa la version "Cull" (no dibuja las caras traseras) para evitar parpadeos en el interior.
     */
    @Override
    protected RenderType getRenderType(SlimeGodEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        ResourceLocation texture = this.getTextureLocation(entity);
        if (bodyVisible || translucent) {
            return RenderType.entityTranslucentCull(texture);
        }
        return glowing ? RenderType.outline(texture) : null;
    }
}
