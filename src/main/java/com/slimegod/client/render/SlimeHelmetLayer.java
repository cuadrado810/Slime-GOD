package com.slimegod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimegod.client.model.SlimeGodModel;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.client.ClientHooks;

/** Dibuja el casco asimilado como lo llevaria un jugador, ajustado a la forma del slime. */
public class SlimeHelmetLayer extends RenderLayer<SlimeGodEntity, SlimeGodModel> {
    /** Altura (en pixeles) del "cuello" del casco sobre el suelo, y tamano respecto a la cabeza. */
    private static final float HEIGHT = 1.0F, WIDTH_SCALE = 0.98F, HEIGHT_SCALE = 0.85F;

    private final HumanoidModel<LivingEntity> armor;

    public SlimeHelmetLayer(RenderLayerParent<SlimeGodEntity, SlimeGodModel> parent,
                            EntityRendererProvider.Context context) {
        super(parent);
        this.armor = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        // Por defecto el juego lo trata como de bebe: mas pequeno y un bloque mas abajo.
        this.armor.young = false;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       SlimeGodEntity entity, float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack stack = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (!(stack.getItem() instanceof ArmorItem item) || !entity.isArmorShown()
                || entity.isDefeated() || entity.isInvisible()) {
            return;
        }
        this.armor.setAllVisible(false);
        this.armor.head.visible = true;
        this.armor.hat.visible = true;
        // Los mods con cascos de forma propia devuelven aqui su modelo.
        Model model = ClientHooks.getArmorModel(entity, stack, EquipmentSlot.HEAD, this.armor);

        poseStack.pushPose();
        this.getParentModel().translateToBody(poseStack);
        poseStack.translate(0.0F, -HEIGHT / 16.0F, 0.0F);
        poseStack.scale(WIDTH_SCALE, HEIGHT_SCALE, WIDTH_SCALE);
        ArmorMaterial material = item.getMaterial().value();
        for (ArmorMaterial.Layer layer : material.layers()) {
            int color = layer.dyeable()
                    ? FastColor.ARGB32.opaque(DyedItemColor.getOrDefault(stack, -6265536)) : -1;
            VertexConsumer consumer = buffer.getBuffer(RenderType.armorCutoutNoCull(
                    ClientHooks.getArmorTexture(entity, stack, layer, false, EquipmentSlot.HEAD)));
            model.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY, color);
        }
        ArmorTrim trim = stack.get(DataComponents.TRIM);
        if (trim != null) {   // adornos de la mesa de herreria
            TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager()
                    .getAtlas(Sheets.ARMOR_TRIMS_SHEET).getSprite(trim.outerTexture(item.getMaterial()));
            model.renderToBuffer(poseStack, sprite.wrap(buffer.getBuffer(
                    Sheets.armorTrimsSheet(trim.pattern().value().decal()))), packedLight, OverlayTexture.NO_OVERLAY);
        }
        if (stack.hasFoil()) {   // brillo de encantamiento
            model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.armorEntityGlint()), packedLight,
                    OverlayTexture.NO_OVERLAY);
        }
        poseStack.popPose();
    }
}
