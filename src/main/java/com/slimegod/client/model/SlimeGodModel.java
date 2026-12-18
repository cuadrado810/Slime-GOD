package com.slimegod.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.appearance.PetColors;
import com.slimegod.entity.appearance.SlimeExpression;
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
 * Modelo del slime: un ENJAMBRE de cubitos de 1 pixel que forman el cuerpo de tu modelo de Blockbench
 * (ver blockbench/slime.bbmodel). Cada cubito es una pieza independiente, asi que despues podran
 * dispersarse (derrota) o recolocarse en otra forma (transformaciones).
 *
 * Los datos de los cubitos (posicion, rotacion, fase) estan en SwarmData.java, que genera
 * tools/generar_texturas.py junto con el atlas de colores: el cubito i usa el bloque i + 1 del atlas.
 * El bloque 0 es el color de los ojos.
 *
 * TODOS los cubitos se mueven (tiemblan y giran), tambien los de la cara frontal. Por eso los ojos son
 * dos planos aparte (para parpadear) colocados POR DELANTE del cuerpo, a una distancia suficiente
 * (EYE_Z) para que ningun cubito, por mucho que tiemble o gire, los atraviese.
 * En SwarmData cada cubito lleva una marca "quieto": ahora siempre es 0, pero se conserva por si
 * mas adelante hace falta fijar alguno.
 *
 * Las coordenadas de los datos son las de Blockbench (y hacia arriba); aqui se invierte la Y
 * porque Minecraft dibuja con la Y hacia abajo y el modelo se ancla al suelo (y = 24).
 */
public class SlimeGodModel extends EntityModel<SlimeGodEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(SlimeGodMod.id("slime_god"), "main");

    // ---- Ajustes del enjambre (se pueden tocar sin miedo) ----
    /** Cuanto tiembla cada cubito (en pixeles). 0 = nada. */
    private static final float JITTER = 0.07F;
    /** Cuanto gira cada cubito alrededor de su rotacion base (radianes). */
    private static final float SHIMMER = 0.10F;
    /** Posicion Z de los ojos: la cara del cuerpo esta en -3.0; los ojos van delante para no ser atravesados. */
    private static final float EYE_Z = -3.55F;

    // ---- Atlas de color: bloques de 8 x 4 pixeles, 16 por fila (igual que tools/generar_texturas.py) ----
    private static final int ATLAS_COLS = 16;
    private static final int BLOCK_W = 8;
    private static final int BLOCK_H = 4;
    /** Bloques 0 (ojos) y 1 (mejillas rosas) son fijos; los cubitos empiezan en el 2. */
    private static final int FIRST_VOXEL_BLOCK = 2;

    // ---- Caras. Posiciones (x, y) del CENTRO de cada pixel, en pixeles; y hacia arriba desde el suelo ----
    private static final int DARK_PIXELS = 6;
    private static final int PINK_PIXELS = 4;
    private static final float[][] NO_PIXELS = {};
    /** Contento: "^ ^". */
    private static final float[][] HAPPY_PIXELS = {
            {-2.5F, 3.5F}, {-3.5F, 2.5F}, {-1.5F, 2.5F}, {2.5F, 3.5F}, {1.5F, 2.5F}, {3.5F, 2.5F}};
    /** Enfadado: "> <". */
    private static final float[][] ANGRY_PIXELS = {
            {-3.5F, 3.5F}, {-2.5F, 2.5F}, {-3.5F, 1.5F}, {3.5F, 3.5F}, {2.5F, 2.5F}, {3.5F, 1.5F}};
    /** Dormido / sin energia: "- -". */
    private static final float[][] SLEEPING_PIXELS = {
            {-2.5F, 2.5F}, {-1.5F, 2.5F}, {1.5F, 2.5F}, {2.5F, 2.5F}};
    /** Cariño: mejillas rosas debajo y fuera de los ojos (los ojos normales siguen puestos). */
    private static final float[][] BLUSH_PIXELS = {
            {-3.5F, 1.5F}, {-2.5F, 1.5F}, {2.5F, 1.5F}, {3.5F, 1.5F}};

    // ---- Datos de los cubitos, leidos de SwarmData ----
    private static final int COUNT = SwarmData.VOXELS.length;
    private static final int TEX_W = ATLAS_COLS * BLOCK_W;
    private static final int TEX_H = ((COUNT + FIRST_VOXEL_BLOCK + ATLAS_COLS - 1) / ATLAS_COLS) * BLOCK_H;
    private static final float[] X = new float[COUNT];
    private static final float[] Y = new float[COUNT];
    private static final float[] Z = new float[COUNT];
    private static final boolean[] CALM = new boolean[COUNT];
    private static final float[] PHASE = new float[COUNT];
    private static final float[] RX = new float[COUNT];
    private static final float[] RY = new float[COUNT];
    private static final float[] RZ = new float[COUNT];

    static {
        for (int i = 0; i < COUNT; i++) {
            String[] t = SwarmData.VOXELS[i].split(" ");
            X[i] = Float.parseFloat(t[0]);
            Y[i] = Float.parseFloat(t[1]);
            Z[i] = Float.parseFloat(t[2]);
            CALM[i] = t[3].equals("1");
            PHASE[i] = Float.parseFloat(t[4]);
            RX[i] = Float.parseFloat(t[5]);
            RY[i] = Float.parseFloat(t[6]);
            RZ[i] = Float.parseFloat(t[7]);
        }
    }

    private final ModelPart body;
    private final ModelPart[] voxels = new ModelPart[COUNT];
    private final ModelPart eyeLeft;
    private final ModelPart eyeRight;
    /** Pixeles de 1 x 1 para dibujar las caras: oscuros (ojos/cejas) y rosas (mejillas). */
    private final ModelPart[] darkPixels = new ModelPart[DARK_PIXELS];
    private final ModelPart[] pinkPixels = new ModelPart[PINK_PIXELS];

    /** Color del tinte (ARGB). Blanco = sin tinte. */
    private int tint = 0xFFFFFFFF;
    /** Si es false, se dibuja sin tinte (lo usa la capa de brillos). */
    private boolean tintEnabled = true;

    public SlimeGodModel(ModelPart root) {
        this.body = root.getChild("body");
        ModelPart swarm = this.body.getChild("swarm");
        for (int i = 0; i < COUNT; i++) {
            this.voxels[i] = swarm.getChild("v" + i);
        }
        this.eyeLeft = this.body.getChild("eye_left");
        this.eyeRight = this.body.getChild("eye_right");
        for (int i = 0; i < DARK_PIXELS; i++) {
            this.darkPixels[i] = this.body.getChild("px_d" + i);
        }
        for (int i = 0; i < PINK_PIXELS; i++) {
            this.pinkPixels[i] = this.body.getChild("px_p" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition swarm = body.addOrReplaceChild("swarm", CubeListBuilder.create(), PartPose.ZERO);

        for (int i = 0; i < COUNT; i++) {
            int block = i + FIRST_VOXEL_BLOCK;   // los bloques 0 y 1 son de los ojos y las mejillas
            int u = (block % ATLAS_COLS) * BLOCK_W;
            int v = (block / ATLAS_COLS) * BLOCK_H;
            swarm.addOrReplaceChild("v" + i,
                    CubeListBuilder.create().texOffs(u, v).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F),
                    PartPose.offsetAndRotation(X[i], -Y[i], Z[i], RX[i], RY[i], RZ[i]));
        }

        // Ojos: planos de 1 x 2 pixeles delante de la cara (z = EYE_Z), con el pivote en su centro.
        // Usan el bloque 0 del atlas (oscuro).
        body.addOrReplaceChild("eye_left",
                CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -1.0F, 0.0F, 1.0F, 2.0F, 0.0F),
                PartPose.offset(-1.5F, -3.0F, EYE_Z));
        body.addOrReplaceChild("eye_right",
                CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -1.0F, 0.0F, 1.0F, 2.0F, 0.0F),
                PartPose.offset(1.5F, -3.0F, EYE_Z));

        // Pixeles sueltos para las otras expresiones (planos de 1 x 1): oscuros = bloque 0, rosas = bloque 1.
        for (int i = 0; i < DARK_PIXELS; i++) {
            body.addOrReplaceChild("px_d" + i,
                    CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 0.0F),
                    PartPose.offset(0.0F, -3.0F, EYE_Z));
        }
        for (int i = 0; i < PINK_PIXELS; i++) {
            body.addOrReplaceChild("px_p" + i,
                    CubeListBuilder.create().texOffs(BLOCK_W, 0).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 0.0F),
                    PartPose.offset(0.0F, -3.0F, EYE_Z));
        }

        return LayerDefinition.create(mesh, TEX_W, TEX_H);
    }

    @Override
    public void setupAnim(SlimeGodEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.animate(entity.getColor(), false, entity.tickCount, entity.getId(), entity.getExpression(),
                limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
    }

    /**
     * Coloca todas las piezas. No necesita una entidad, asi que tambien lo usa el slime-gorro.
     *
     * @param still  true si va en la cabeza de un jugador: no se desliza aunque el jugador se mueva
     * @param blinkSeed numero que desfasa el parpadeo para que no todos parpadeen a la vez
     */
    public void animate(int color, boolean still, int tickCount, int blinkSeed, SlimeExpression expression,
                        float limbSwing, float limbSwingAmount, float ageInTicks,
                        float netHeadYaw, float headPitch) {
        // Sin teñir: atlas en color sin tinte. Teñido: atlas gris x color del tinte (algo aclarado,
        // para que abajo quede claro y arriba oscuro, con el mismo color).
        this.tint = PetColors.isDefault(color) ? 0xFFFFFFFF : (0xFF000000 | lighten(color, 0.22F));

        // move: 0 = quieto, 1 = a toda velocidad.  idle = lo contrario.
        // move: 0 = quieto, 1 = a toda velocidad.  (Como gorro siempre 0: solo respira y tiembla.)
        float move = still ? 0.0F : Mth.clamp(limbSwingAmount * 1.6F, 0.0F, 1.0F);
        float idle = 1.0F - move;

        float breathe = Mth.sin(ageInTicks * 0.09F);   // respiracion lenta
        float wave = Mth.sin(limbSwing * 0.7F);        // ondulacion al desplazarse

        // Reposo: respira suavemente. Movimiento: se aplasta y se alarga hacia delante, con ondulacion tipo oruga.
        this.body.yScale = 1.0F + 0.05F * breathe * idle - 0.14F * move + 0.06F * wave * move;
        this.body.zScale = 1.0F - 0.025F * breathe * idle + 0.14F * move - 0.06F * wave * move;
        this.body.xScale = 1.0F - 0.025F * breathe * idle - 0.04F * move;

        // Gira un poco el cuerpo hacia donde mira.
        this.body.yRot = Mth.clamp(netHeadYaw, -40.0F, 40.0F) * Mth.DEG_TO_RAD * 0.4F;

        // Efecto gelatina: la parte alta se balancea en reposo y se inclina hacia delante (-Z) al avanzar.
        float sway = Mth.sin(ageInTicks * 0.11F - 0.8F) * 0.25F * idle;
        float lean = 0.9F * move;

        for (int i = 0; i < COUNT; i++) {
            ModelPart part = this.voxels[i];
            float up = Mth.clamp((Y[i] - 4.0F) / 2.5F, 0.0F, 1.0F);   // 0 en la parte baja (y en los ojos), 1 arriba del todo
            float x = X[i] + sway * up;
            float y = Y[i];
            float z = Z[i] - lean * up;

            if (!CALM[i]) {
                // Cada cubito tiembla y gira un poco por su cuenta: aspecto de enjambre vivo.
                float w = ageInTicks * 0.12F + PHASE[i];
                x += Mth.sin(w) * JITTER;
                float bob = Mth.sin(w * 1.3F + 1.7F) * JITTER * 0.8F;
                y += Y[i] < 1.0F ? Math.abs(bob) : bob;   // la base solo sube, para no hundirse en el suelo
                z += Mth.cos(w * 0.9F) * JITTER;
                part.xRot = RX[i] + Mth.sin(w * 0.7F) * SHIMMER;
                part.yRot = RY[i] + Mth.sin(w * 1.1F + 1.0F) * SHIMMER;
                part.zRot = RZ[i] + Mth.cos(w * 0.8F) * SHIMMER;
                // Al avanzar, una ondulacion recorre el cuerpo de atras hacia delante.
                y += Mth.sin(limbSwing * 0.7F - Z[i] * 0.9F) * 0.10F * move;
            }

            part.x = x;
            part.y = -y;
            part.z = z;
        }

        // Cara. Los ojos miran ligeramente hacia donde mira la cabeza (siempre dentro de la cara).
        float lookX = Mth.clamp(netHeadYaw / 40.0F, -1.0F, 1.0F) * 0.45F;
        float lookY = Mth.clamp(headPitch / 40.0F, -1.0F, 1.0F) * 0.3F;

        // Normal y cariño: los dos ojos altos de 1 x 2 (con parpadeo). Las demas expresiones usan pixeles sueltos.
        boolean tallEyes = expression == SlimeExpression.NEUTRAL || expression == SlimeExpression.LOVE;
        this.eyeLeft.visible = tallEyes;
        this.eyeRight.visible = tallEyes;
        if (tallEyes) {
            this.eyeLeft.x = -1.5F + lookX;
            this.eyeRight.x = 1.5F + lookX;
            this.eyeLeft.y = -3.0F + lookY;
            this.eyeRight.y = -3.0F + lookY;
            // Parpadeo: cada ~5 s cierra los ojos unos 4 ticks (desfasado para que no sincronicen).
            boolean blinking = (tickCount + blinkSeed * 37) % 100 < 4;
            float eyeOpen = blinking ? 0.12F : 1.0F;
            this.eyeLeft.yScale = eyeOpen;
            this.eyeRight.yScale = eyeOpen;
        }

        float[][] dark = switch (expression) {
            case HAPPY -> HAPPY_PIXELS;
            case ANGRY -> ANGRY_PIXELS;
            case SLEEPING -> SLEEPING_PIXELS;
            default -> NO_PIXELS;
        };
        float[][] pink = expression == SlimeExpression.LOVE ? BLUSH_PIXELS : NO_PIXELS;
        placePixels(this.darkPixels, dark, lookX, lookY);
        placePixels(this.pinkPixels, pink, lookX, lookY);
    }

    private static void placePixels(ModelPart[] parts, float[][] pattern, float lookX, float lookY) {
        for (int i = 0; i < parts.length; i++) {
            if (i < pattern.length) {
                parts[i].visible = true;
                parts[i].x = pattern[i][0] + lookX;
                parts[i].y = -pattern[i][1] + lookY;
            } else {
                parts[i].visible = false;
            }
        }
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
