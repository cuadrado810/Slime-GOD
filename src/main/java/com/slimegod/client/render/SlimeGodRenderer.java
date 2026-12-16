package com.slimegod.client.render;

import com.slimegod.SlimeGodMod;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.entity.SlimeGodEntity;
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
    }

    @Override
    public ResourceLocation getTextureLocation(SlimeGodEntity entity) {
        return entity.isUndyed() ? TEXTURE : TEXTURE_DYED;
    }
}
