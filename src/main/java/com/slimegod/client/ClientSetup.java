package com.slimegod.client;

import com.slimegod.SlimeGodMod;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.client.render.SlimeGodRenderer;
import com.slimegod.client.render.SlimeHatLayer;
import com.slimegod.registry.ModEntities;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Registro de todo lo que solo existe en el cliente (modelos y renderizadores). */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID, value = Dist.CLIENT)
public class ClientSetup {

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SlimeGodModel.LAYER_LOCATION, SlimeGodModel::createBodyLayer);
    }

    /** Anade el slime-gorro a los dos modelos de jugador (brazos anchos y finos). */
    @SubscribeEvent
    public static void addPlayerLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new SlimeHatLayer(renderer,
                        new SlimeGodModel(event.getEntityModels().bakeLayer(SlimeGodModel.LAYER_LOCATION)),
                        event.getEntityModels().bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER_OUTER_ARMOR)));
                renderer.addLayer(new com.slimegod.client.web.SlimeGloveLayer(renderer));
            }
        }
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SLIME_GOD.get(), SlimeGodRenderer::new);
        event.registerEntityRenderer(ModEntities.PLAY_BALL.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.WEB_LINE.get(), com.slimegod.client.web.CableRender::new);
    }
}
