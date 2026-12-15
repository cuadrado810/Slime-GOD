package com.slimegod.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Modelo del slime: un cuerpo de tres capas apiladas (base, medio y cima) con forma de gota.
 * Al ser capas separadas se pueden mover un poco distinto unas de otras, lo que da
 * sensacion de gelatina. Todo el cuerpo se deforma (estira/aplasta) con la animacion.
 *
 * Disposicion de la textura (64x32), ver slime_god.png:
 *   base: (0,0)  8x4x8     medio: (32,0)  6x2x6     cima: (0,16)  4x1x4
 */
public class SlimeGodModel extends EntityModel<SlimeGodEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(SlimeGodMod.id("slime_god"), "main");

    private final ModelPart body;
    private final ModelPart mid;
    private final ModelPart top;

    /** Color del tinte (ARGB) de la entidad que se esta dibujando. */
    private int tint = 0xFFFFFFFF;

    public SlimeGodModel(ModelPart root) {
        this.body = root.getChild("body");
        this.mid = this.body.getChild("mid");
        this.top = this.body.getChild("top");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // El cuerpo se ancla en el suelo (y = 24) para que al deformarse se aplaste contra el suelo.
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

        body.addOrReplaceChild("base",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 4.0F, 8.0F),
                PartPose.ZERO);
        body.addOrReplaceChild("mid",
                CubeListBuilder.create().texOffs(32, 0).addBox(-3.0F, -2.0F, -3.0F, 6.0F, 2.0F, 6.0F),
                PartPose.offset(0.0F, -4.0F, 0.0F));
        body.addOrReplaceChild("top",
                CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 1.0F, 4.0F),
                PartPose.offset(0.0F, -6.0F, 0.0F));

        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(SlimeGodEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.tint = 0xFF000000 | entity.getColor();

        // move: 0 = quieto, 1 = a toda velocidad.  idle = lo contrario.
        float move = Mth.clamp(limbSwingAmount * 1.6F, 0.0F, 1.0F);
        float idle = 1.0F - move;

        float breathe = Mth.sin(ageInTicks * 0.09F);   // respiracion lenta
        float wave = Mth.sin(limbSwing * 0.7F);        // ondulacion al desplazarse

        // Reposo: respira suavemente (se estira y encoge un poco).
        // Movimiento: se aplasta y se alarga hacia delante, con una ondulacion tipo oruga.
        this.body.yScale = 1.0F + 0.05F * breathe * idle - 0.12F * move + 0.05F * wave * move;
        this.body.zScale = 1.0F - 0.025F * breathe * idle + 0.12F * move - 0.05F * wave * move;
        this.body.xScale = 1.0F - 0.025F * breathe * idle - 0.04F * move;

        // Mira ligeramente hacia donde mira su cabeza (hacia lo que le interesa).
        this.body.yRot = Mth.clamp(netHeadYaw, -40.0F, 40.0F) * Mth.DEG_TO_RAD * 0.4F;

        // Efecto gelatina: las capas altas se balancean y, al avanzar, se inclinan hacia delante (-Z).
        this.mid.x = Mth.sin(ageInTicks * 0.11F) * 0.15F * idle;
        this.mid.z = -0.5F * move;
        this.top.x = Mth.sin(ageInTicks * 0.11F - 0.8F) * 0.3F * idle;
        this.top.z = -1.1F * move;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer,
                               int packedLight, int packedOverlay, int color) {
        this.body.render(poseStack, buffer, packedLight, packedOverlay, multiply(color, this.tint));
    }

    /** Multiplica dos colores ARGB canal por canal. */
    private static int multiply(int a, int b) {
        int alpha = ((a >>> 24) & 0xFF) * ((b >>> 24) & 0xFF) / 255;
        int red = ((a >>> 16) & 0xFF) * ((b >>> 16) & 0xFF) / 255;
        int green = ((a >>> 8) & 0xFF) * ((b >>> 8) & 0xFF) / 255;
        int blue = (a & 0xFF) * (b & 0xFF) / 255;
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }
}
