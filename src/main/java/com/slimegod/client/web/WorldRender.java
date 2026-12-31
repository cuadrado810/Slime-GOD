package com.slimegod.client.web;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Dibuja en el mundo el enjambre y el cable, para que no se muevan con el slime ni con el jugador. */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID, value = Dist.CLIENT)
public final class WorldRender {
    private WorldRender() {}

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            GloveRender.HANDS.clear();   // cada fotograma se vuelven a apuntar al dibujar a los jugadores
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level == null) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffer = mc.renderBuffers().bufferSource();
        boolean drawn = false;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof SlimeGodEntity slime) || slime.getGlovePhase() == SlimeGodEntity.GLOVE_NONE
                    || slime.getOwnerUUID() == null) {
                continue;
            }
            Player owner = mc.level.getPlayerByUUID(slime.getOwnerUUID());
            if (owner == null) {
                continue;
            }
            Vec3 body = slime.getPosition(partial);
            Vec3 hand = GloveRender.handPosition(owner, partial);
            float elapsed = slime.getGloveElapsed(partial);
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(owner.getEyePosition(partial)));   // la mano puede estar dentro de un bloque
            if (slime.getGlovePhase() == SlimeGodEntity.GLOVE_RETURNING) {
                float u = 1.0F - Math.min(1.0F, elapsed / SlimeGodEntity.GLOVE_RETURN_TICKS);
                GloveRender.renderSwarm(pose, buffer, slime, body, hand, camera, u, light);
            } else if (elapsed < SlimeGodEntity.GLOVE_GATHER_TICKS) {
                GloveRender.renderSwarm(pose, buffer, slime, body, hand, camera,
                        elapsed / SlimeGodEntity.GLOVE_GATHER_TICKS, light);
            } else if (slime.isWebAttached()) {
                GloveRender.renderCable(pose, buffer, slime, hand, slime.getWebAnchor(), camera,
                        slime.getWebElapsed(partial), light);
            }
            drawn = true;
        }
        if (mc.player != null && CableClient.renderPending(pose, buffer, camera,
                com.slimegod.entity.appearance.PetColors.DEFAULT_COLOR,
                LevelRenderer.getLightColor(mc.level, BlockPos.containing(mc.player.getEyePosition())), partial)) {
            drawn = true;
        }
        if (drawn) {
            buffer.endBatch();
        }
    }
}
