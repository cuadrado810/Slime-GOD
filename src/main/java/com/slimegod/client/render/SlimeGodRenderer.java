package com.slimegod.client.render;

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
    }

    @Override
    public ResourceLocation getTextureLocation(SlimeGodEntity entity) {
        return TEXTURE;
    }

    /** El cuerpo es semitransparente, como gelatina. */
    @Override
    protected RenderType getRenderType(SlimeGodEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        ResourceLocation texture = this.getTextureLocation(entity);
        if (bodyVisible || translucent) {
            return RenderType.entityTranslucent(texture);
        }
        return glowing ? RenderType.outline(texture) : null;
    }
}
