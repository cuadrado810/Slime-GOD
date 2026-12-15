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
 * Modelo del slime: una cupula de voxeles hecha de capas apiladas, cada una un poco mas
 * estrecha que la anterior. Las capas se mueven ligeramente distinto (efecto gelatina) y
 * todo el cuerpo se estira/aplasta al moverse.
 *
 * El modelo se dibuja a escala 0.5 (ver SlimeGodRenderer): 16 unidades de modelo = 0.5 bloques.
 * Asi los voxeles son el doble de finos que los de Minecraft.
 *
 * IMPORTANTE: SIZES y HEIGHTS deben coincidir con tools/generar_texturas.py.
 * Textura: 64 x 96. Cada capa usa texOffs(0, v) con v acumulado (size + height).
 */
public class SlimeGodModel extends EntityModel<SlimeGodEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(SlimeGodMod.id("slime_god"), "main");

    /** Ancho (= fondo) de cada capa, de abajo arriba. */
    private static final int[] SIZES = {16, 14, 14, 12, 10, 8};
    /** Alto de cada capa, de abajo arriba. */
    private static final int[] HEIGHTS = {4, 2, 2, 2, 2, 1};

    private final ModelPart body;
    private final ModelPart[] layers = new ModelPart[SIZES.length];

    /** Color del tinte (ARGB) de la entidad que se esta dibujando. */
    private int tint = 0xFFFFFFFF;
    /** Si es false (capa de la cara) no se aplica el tinte. */
    private boolean tinted = true;

    public SlimeGodModel(ModelPart root) {
        this.body = root.getChild("body");
        for (int i = 0; i < this.layers.length; i++) {
            this.layers[i] = this.body.getChild("layer" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // El cuerpo se ancla en el suelo (y = 24) para que al deformarse se aplaste contra el suelo.
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

        int v = 0;          // desplazamiento vertical en la textura
        float height = 0.0F; // altura acumulada
        for (int i = 0; i < SIZES.length; i++) {
            int s = SIZES[i];
            int h = HEIGHTS[i];
            // Las capas se solapan 0.02 para que sus caras no coincidan exactamente (evita parpadeos).
            float poseY = -height + (i > 0 ? 0.02F : 0.0F);
            body.addOrReplaceChild("layer" + i,
                    CubeListBuilder.create().texOffs(0, v)
                            .addBox(-s / 2.0F, -h, -s / 2.0F, s, h, s),
                    PartPose.offset(0.0F, poseY, 0.0F));
            v += s + h;
            height += h;
        }

        return LayerDefinition.create(mesh, 64, 96);
    }

    /** La capa de la cara se dibuja sin tinte (para que el rosa, los brillos, etc. no cambien de color). */
    public void setTinted(boolean tinted) {
        this.tinted = tinted;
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

        // Reposo: respira suavemente. Movimiento: se aplasta y se alarga hacia delante, con ondulacion tipo oruga.
        this.body.yScale = 1.0F + 0.05F * breathe * idle - 0.14F * move + 0.06F * wave * move;
        this.body.zScale = 1.0F - 0.025F * breathe * idle + 0.14F * move - 0.06F * wave * move;
        this.body.xScale = 1.0F - 0.025F * breathe * idle - 0.04F * move;

        // Mira ligeramente hacia donde mira su cabeza.
        this.body.yRot = Mth.clamp(netHeadYaw, -40.0F, 40.0F) * Mth.DEG_TO_RAD * 0.4F;

        // Efecto gelatina: cuanto mas alta la capa, mas se balancea y, al avanzar, mas se inclina hacia delante (-Z).
        for (int i = 1; i < this.layers.length; i++) {
            float t = i / (float) (this.layers.length - 1);
            this.layers[i].x = Mth.sin(ageInTicks * 0.11F - 0.8F * t) * 0.6F * t * idle;
            this.layers[i].z = -2.4F * t * move;
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer,
                               int packedLight, int packedOverlay, int color) {
        int finalColor = this.tinted ? multiply(color, this.tint) : color;
        this.body.render(poseStack, buffer, packedLight, packedOverlay, finalColor);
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
