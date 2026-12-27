package com.slimegod.client.render;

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

    public SlimeGodRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeGodModel(context.bakeLayer(SlimeGodModel.LAYER_LOCATION)), 0.4F);
        this.addLayer(new SlimeGodHighlightLayer(this));
        this.addLayer(new SlimeGodCoreLayer(this));
    }

    /** Derrotado no tiene sombra (solo cubitos en el suelo y el nucleo flotando). */
    @Override
    public void render(SlimeGodEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        this.shadowRadius = entity.isDefeated() ? 0.0F : 0.4F;
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SlimeGodEntity entity) {
        return entity.isUndyed() ? TEXTURE : TEXTURE_DYED;
    }
}
