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
 * Modelo del slime, hecho en Blockbench (ver blockbench/slime.bbmodel).
 * Es una cupula escalonada de 10 x 7 x 6 pixeles con dos ojos planos.
 *
 * Partes:
 *  - bottom: la parte baja y los laterales del cuerpo.
 *  - top:    la punta (dos cubos arriba), que se balancea un poco distinto -> efecto gelatina.
 *  - eye_left / eye_right: ojos, separados para poder parpadear y, mas adelante, cambiar de expresion.
 *
 * Las coordenadas de los cubos son las de Blockbench (y hacia arriba); aqui se invierte la Y
 * porque Minecraft dibuja con la Y hacia abajo y el modelo se ancla al suelo (y = 24).
 * Textura: 64 x 64 (generada con tools/generar_texturas.py).
 */
public class SlimeGodModel extends EntityModel<SlimeGodEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(SlimeGodMod.id("slime_god"), "main");

    private final ModelPart body;
    private final ModelPart top;
    private final ModelPart eyeLeft;
    private final ModelPart eyeRight;

    /** Color del tinte (ARGB). Blanco = sin tinte. */
    private int tint = 0xFFFFFFFF;
    /** Si es false, se dibuja sin tinte (lo usa la capa de brillos). */
    private boolean tintEnabled = true;

    public SlimeGodModel(ModelPart root) {
        this.body = root.getChild("body");
        this.top = this.body.getChild("top");
        this.eyeLeft = this.body.getChild("eye_left");
        this.eyeRight = this.body.getChild("eye_right");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

        // addBox(x, -yAlto, z, ancho, alto, fondo)  con los valores de Blockbench.
        body.addOrReplaceChild("bottom", CubeListBuilder.create()
                        .texOffs(1, 45).addBox(3.0F, -4.0F, -3.0F, 1.0F, 4.0F, 6.0F)
                        .texOffs(23, 18).addBox(-3.0F, -5.0F, -3.0F, 6.0F, 5.0F, 6.0F)
                        .texOffs(15, 45).addBox(-4.0F, -4.0F, -3.0F, 1.0F, 4.0F, 6.0F)
                        .texOffs(47, 23).addBox(4.0F, -2.0F, -2.0F, 1.0F, 2.0F, 4.0F)
                        .texOffs(39, 50).addBox(4.0F, -3.0F, -1.0F, 1.0F, 1.0F, 2.0F)
                        .texOffs(29, 49).addBox(-5.0F, -2.0F, -2.0F, 1.0F, 2.0F, 4.0F)
                        .texOffs(45, 50).addBox(-5.0F, -3.0F, -1.0F, 1.0F, 1.0F, 2.0F)
                        .texOffs(13, 20).addBox(-4.0F, -5.0F, -2.0F, 1.0F, 1.0F, 4.0F)
                        .texOffs(3, 20).addBox(3.0F, -5.0F, -2.0F, 1.0F, 1.0F, 4.0F),
                PartPose.ZERO);

        body.addOrReplaceChild("top", CubeListBuilder.create()
                        .texOffs(29, 10).addBox(-2.0F, -7.0F, -1.0F, 4.0F, 1.0F, 2.0F)
                        .texOffs(25, 13).addBox(-3.0F, -6.0F, -2.0F, 6.0F, 1.0F, 4.0F),
                PartPose.ZERO);

        // Ojos: planos de 1 x 2 pixeles justo delante de la cara (z = -3.1), con el pivote en su centro.
        body.addOrReplaceChild("eye_left",
                CubeListBuilder.create().texOffs(20, 11).addBox(-0.5F, -1.0F, 0.0F, 1.0F, 2.0F, 0.0F),
                PartPose.offset(-1.5F, -3.0F, -3.1F));
        body.addOrReplaceChild("eye_right",
                CubeListBuilder.create().texOffs(20, 13).addBox(-0.5F, -1.0F, 0.0F, 1.0F, 2.0F, 0.0F),
                PartPose.offset(1.5F, -3.0F, -3.1F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(SlimeGodEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        // Sin teñir: textura en color sin tinte. Teñido: textura gris x color del tinte (algo aclarado,
        // para que abajo quede claro y arriba oscuro, con el mismo color).
        this.tint = entity.isUndyed() ? 0xFFFFFFFF : (0xFF000000 | lighten(entity.getColor(), 0.22F));

        // move: 0 = quieto, 1 = a toda velocidad.  idle = lo contrario.
        float move = Mth.clamp(limbSwingAmount * 1.6F, 0.0F, 1.0F);
        float idle = 1.0F - move;

        float breathe = Mth.sin(ageInTicks * 0.09F);   // respiracion lenta
        float wave = Mth.sin(limbSwing * 0.7F);        // ondulacion al desplazarse

        // Reposo: respira suavemente. Movimiento: se aplasta y se alarga hacia delante, con ondulacion tipo oruga.
        this.body.yScale = 1.0F + 0.05F * breathe * idle - 0.14F * move + 0.06F * wave * move;
        this.body.zScale = 1.0F - 0.025F * breathe * idle + 0.14F * move - 0.06F * wave * move;
        this.body.xScale = 1.0F - 0.025F * breathe * idle - 0.04F * move;

        // Gira un poco el cuerpo hacia donde mira.
        this.body.yRot = Mth.clamp(netHeadYaw, -40.0F, 40.0F) * Mth.DEG_TO_RAD * 0.4F;

        // Efecto gelatina: la punta se balancea en reposo y se inclina hacia delante (-Z) al avanzar.
        this.top.x = Mth.sin(ageInTicks * 0.11F - 0.8F) * 0.25F * idle;
        this.top.z = -0.9F * move;

        // Ojos: miran ligeramente hacia donde mira la cabeza (siempre dentro de la cara).
        float lookX = Mth.clamp(netHeadYaw / 40.0F, -1.0F, 1.0F) * 0.45F;
        float lookY = Mth.clamp(headPitch / 40.0F, -1.0F, 1.0F) * 0.3F;
        this.eyeLeft.x = -1.5F + lookX;
        this.eyeRight.x = 1.5F + lookX;
        this.eyeLeft.y = -3.0F + lookY;
        this.eyeRight.y = -3.0F + lookY;

        // Parpadeo: cada ~5 s cierra los ojos unos 4 ticks (desfasado por entidad para que no sincronicen).
        boolean blinking = (entity.tickCount + entity.getId() * 37) % 100 < 4;
        float eyeOpen = blinking ? 0.12F : 1.0F;
        this.eyeLeft.yScale = eyeOpen;
        this.eyeRight.yScale = eyeOpen;
    }

    public void setTintEnabled(boolean enabled) {
        this.tintEnabled = enabled;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer,
                               int packedLight, int packedOverlay, int color) {
        int finalColor = this.tintEnabled ? multiply(color, this.tint) : color;
        this.body.render(poseStack, buffer, packedLight, packedOverlay, finalColor);
    }

    /** Mezcla un color RGB con blanco (amount 0 = igual, 1 = blanco). */
    private static int lighten(int rgb, float amount) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        r += (int) ((255 - r) * amount);
        g += (int) ((255 - g) * amount);
        b += (int) ((255 - b) * amount);
        return (r << 16) | (g << 8) | b;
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
