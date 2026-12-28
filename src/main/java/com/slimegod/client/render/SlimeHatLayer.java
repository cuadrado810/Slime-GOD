package com.slimegod.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimegod.SlimeGodMod;
import com.slimegod.client.ClientHatState;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.entity.appearance.PetColors;
import com.slimegod.entity.appearance.SlimeExpression;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Dibuja el slime como un gorro pegado a la cabeza del jugador.
 * Va anclado al hueso de la cabeza del modelo del jugador, asi que acompana a la cabeza al nadar,
 * volar con elytros, agacharse, etc. (igual que un casco). Como no es una entidad, tampoco le
 * afectan los portales ni los bloques.
 */
public class SlimeHatLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEXTURE = SlimeGodMod.id("textures/entity/slime_god.png");
    private static final ResourceLocation TEXTURE_DYED = SlimeGodMod.id("textures/entity/slime_god_dyed.png");
    private static final ResourceLocation HIGHLIGHT = SlimeGodMod.id("textures/entity/slime_god_highlight.png");

    /** Tamano del slime-gorro respecto al slime normal (0.8 = justo el ancho de la cabeza). */
    private static final float HAT_SCALE = 0.8F;
    /** Separacion en bloques sobre la cabeza, para que no se mezcle con un casco puesto. */
    private static final float HAT_LIFT = 0.03F;

    private final SlimeGodModel model;
    private final HumanoidModel<LivingEntity> armor;

    public SlimeHatLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                         SlimeGodModel model, ModelPart armorRoot) {
        super(parent);
        this.model = model;
        this.armor = SlimeHelmetLayer.createArmor(armorRoot);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        int color = ClientHatState.colorOf(player.getUUID());
        if (color < 0 || player.isInvisible()) {
            return;
        }

        poseStack.pushPose();
        // Origen en la cabeza del jugador (con su giro y su posicion, incluidos nadar, elytros, agachado...).
        this.getParentModel().head.translateAndRotate(poseStack);
        // El suelo del slime (y = 1.5 bloques en el espacio del modelo) se coloca sobre la coronilla (y = -0.5).
        poseStack.translate(0.0F, -0.5F - HAT_LIFT, 0.0F);
        poseStack.scale(HAT_SCALE, HAT_SCALE, HAT_SCALE);
        poseStack.translate(0.0F, -1.5F, 0.0F);

        boolean undyed = PetColors.isDefault(color);
        this.model.animate(color, true, player.tickCount, player.getId(),
                ClientHatState.faceOf(player.getUUID()) >= 0
                        ? SlimeExpression.values()[ClientHatState.faceOf(player.getUUID())] : SlimeExpression.NEUTRAL, -1.0F,
                0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);

        VertexConsumer body = bufferSource.getBuffer(RenderType.entityCutoutNoCull(undyed ? TEXTURE : TEXTURE_DYED));
        this.model.setTintEnabled(true);
        this.model.renderToBuffer(poseStack, body, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);

        if (!undyed) {
            VertexConsumer glow = bufferSource.getBuffer(RenderType.entityTranslucent(HIGHLIGHT));
            this.model.setTintEnabled(false);
            this.model.renderToBuffer(poseStack, glow, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            this.model.setTintEnabled(true);
            this.model.renderFace(poseStack, bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY);
        }
        SlimeHelmetLayer.draw(this.armor, this.model, player, ClientHatState.helmetOf(player.getUUID()),
                poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }
}
