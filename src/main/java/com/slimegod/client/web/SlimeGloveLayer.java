package com.slimegod.client.web;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;

/** El guante visto en tercera persona (y por los demas jugadores). */
public class SlimeGloveLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public SlimeGloveLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        SlimeGodEntity slime = GloveRender.gloveOf(player, SlimeGodEntity.GLOVE_ON);
        if (slime == null) {
            slime = GloveRender.gloveOf(player, SlimeGodEntity.GLOVE_RETURNING);
        }
        if (slime == null || player.isInvisible()) {
            return;
        }
        HumanoidArm arm = player.getMainArm();
        poseStack.pushPose();
        (arm == HumanoidArm.RIGHT ? this.getParentModel().rightArm : this.getParentModel().leftArm)
                .translateAndRotate(poseStack);
        GloveRender.renderGlove(poseStack, buffer, slime, arm, packedLight, partialTicks);
        // Apunta donde ha quedado la punta del guante, para que el cable salga justo de ahi.
        org.joml.Vector3f tip = poseStack.last().pose().transformPosition(new org.joml.Vector3f(
                (arm == HumanoidArm.RIGHT ? -1.0F : 1.0F) / 16.0F, 9.8F / 16.0F, 0.0F));
        GloveRender.HANDS.put(player.getUUID(), net.minecraft.client.Minecraft.getInstance().gameRenderer
                .getMainCamera().getPosition().add(tip.x, tip.y, tip.z));
        poseStack.popPose();
    }
}
