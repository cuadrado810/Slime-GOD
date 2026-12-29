package com.slimegod.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.entity.appearance.PetColors;
import com.slimegod.entity.appearance.SlimeExpression;
import com.slimegod.pet.regeneration.Regeneration;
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
    /** Bloques fijos: 0 = ojos, 1 = mejillas rosas, 2 = nucleo; los cubitos empiezan en el 3. */
    private static final int FIRST_VOXEL_BLOCK = 3;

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

    /** Datos de la explosion de cada cubito: donde cae, velocidad inicial hacia arriba y como gira. */
    private static final float[] SCX = new float[COUNT];
    private static final float[] SCZ = new float[COUNT];
    private static final float[] VY0 = new float[COUNT];
    private static final float[] TUMX = new float[COUNT];
    private static final float[] TUMZ = new float[COUNT];
    private static final float[] SPIN = new float[COUNT];
    /** Altura del centro de un cubito apoyado en el suelo (pixeles). */
    private static final float REST_Y = 0.5F;
    /** Gravedad de los cubitos (pixeles por tick al cuadrado). */
    private static final float GRAVITY = 0.7F;

    static {
        java.util.Random scatter = new java.util.Random(77L);
        for (int i = 0; i < COUNT; i++) {
            float angle = scatter.nextFloat() * (float) (Math.PI * 2.0D);
            float radius = 6.0F + scatter.nextFloat() * 16.0F;
            SCX[i] = Mth.cos(angle) * radius;
            SCZ[i] = Mth.sin(angle) * radius;
            VY0[i] = 3.0F + scatter.nextFloat() * 3.5F;
            TUMX[i] = (scatter.nextFloat() - 0.5F) * 12.0F;
            TUMZ[i] = (scatter.nextFloat() - 0.5F) * 12.0F;
            SPIN[i] = (scatter.nextFloat() - 0.5F) * 0.3F;
        }
    }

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
    /** El nucleo del slime: desaparece al ser derrotado y reaparece al terminar la recuperacion. */
    private final ModelPart core;
    private final ModelPart eyeRight;
    /** Pixeles de 1 x 1 para dibujar las caras: oscuros (ojos/cejas) y rosas (mejillas). */
    private final ModelPart[] darkPixels = new ModelPart[DARK_PIXELS];
    private final ModelPart[] pinkPixels = new ModelPart[PINK_PIXELS];

    /** Estado del slime derrotado que se esta dibujando (solo durante setupAnim/animate); null si no esta derrotado. */
    private SwarmSim sim;
    private double simEntityY;

    /** Temblor fuerte de la asimilacion (0 a 1). */
    private float shake;

    /** Altura del casco puesto, en pixeles sobre el suelo. */
    private static final float HELMET_HEIGHT = 1.0F;
    /** Donde va el casco en este fotograma (pixeles, y hacia arriba) y cuanto esta girado. */
    public float helmetX, helmetY = HELMET_HEIGHT, helmetZ, helmetPitch, helmetRoll;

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
        this.core = this.body.getChild("core");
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

        // Nucleo: cubo de 2 x 2 x 2 en el centro del cuerpo (bloque 2 del atlas).
        body.addOrReplaceChild("core",
                CubeListBuilder.create().texOffs(2 * BLOCK_W, 0).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F),
                PartPose.offset(0.0F, -3.5F, 0.0F));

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
        float defeat = entity.getDefeatElapsed(ageInTicks);
        this.sim = null;
        if (defeat >= 0.0F) {
            SwarmSim state = SwarmSim.of(entity, COUNT);
            this.simEntityY = Mth.lerp(ageInTicks - entity.tickCount, entity.yo, entity.getY());
            state.plan(entity, X, Y, Z, SCX, SCZ, VY0, GRAVITY);
            state.updateGround(entity, state.endX, state.endZ, defeat, ageInTicks);
            if (defeat >= Regeneration.COOLDOWN_TICKS) {
                state.stepRegroup(entity, defeat, X, Y, Z, state.endX, state.endZ);
            }
            this.sim = state;
        } else {
            SwarmSim.reset(entity);
        }
        this.shake = entity.getVibration(ageInTicks - entity.tickCount);
        this.core.skipDraw = entity.getCoreColor() >= 0;   // con color propio lo dibuja SlimeGodCoreLayer
        this.animate(entity.getColor(), false, entity.tickCount, entity.getId(), entity.getExpression(),
                defeat, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
    }

    /**
     * Coloca todas las piezas. No necesita una entidad, asi que tambien lo usa el slime-gorro.
     *
     * @param still  true si va en la cabeza de un jugador: no se desliza aunque el jugador se mueva
     * @param blinkSeed numero que desfasa el parpadeo para que no todos parpadeen a la vez
     */
    public void animate(int color, boolean still, int tickCount, int blinkSeed, SlimeExpression expression,
                        float defeatElapsed, float limbSwing, float limbSwingAmount, float ageInTicks,
                        float netHeadYaw, float headPitch) {
        // Sin teñir: atlas en color sin tinte. Teñido: atlas gris x color del tinte (algo aclarado,
        // para que abajo quede claro y arriba oscuro, con el mismo color).
        this.tint = PetColors.isDefault(color) ? 0xFFFFFFFF : (0xFF000000 | lighten(color, 0.22F));

        // move: 0 = quieto, 1 = a toda velocidad.  idle = lo contrario.
        // move: 0 = quieto, 1 = a toda velocidad.  (Como gorro siempre 0: solo respira y tiembla.)
        // Con color propio, ojos y mejillas no se tinen: se dibujan aparte (renderFace).
        this.setFaceSkipped(!PetColors.isDefault(color));

        float move = still ? 0.0F : Mth.clamp(limbSwingAmount * 1.6F, 0.0F, 1.0F);
        float idle = 1.0F - move;

        float breathe = Mth.sin(ageInTicks * 0.09F);   // respiracion lenta
        float wave = Mth.sin(limbSwing * 0.7F);        // ondulacion al desplazarse

        // Reposo: respira suavemente. Movimiento: se aplasta y se alarga hacia delante, con ondulacion tipo oruga.
        if (defeatElapsed >= 0.0F) {
            // Derrotado: los cubitos del suelo no respiran ni se deforman.
            this.body.xScale = 1.0F;
            this.body.yScale = 1.0F;
            this.body.zScale = 1.0F;
        } else {
            this.body.yScale = 1.0F + 0.05F * breathe * idle - 0.14F * move + 0.06F * wave * move;
            this.body.zScale = 1.0F - 0.025F * breathe * idle + 0.14F * move - 0.06F * wave * move;
            this.body.xScale = 1.0F - 0.025F * breathe * idle - 0.04F * move;
        }

        // Gira un poco el cuerpo hacia donde mira.
        this.body.yRot = defeatElapsed >= 0.0F ? 0.0F : Mth.clamp(netHeadYaw, -40.0F, 40.0F) * Mth.DEG_TO_RAD * 0.4F;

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

            // Derrota: el slime explota desde dentro. Cada cubito sale despedido, cae con gravedad hasta el suelo
            // que tiene debajo y se queda alli; al terminar la recuperacion vuelve en linea recta al slime.
            if (defeatElapsed >= 0.0F && this.sim != null) {
                float t = defeatElapsed;
                float hx = x;
                float hy = y;
                float hz = z;
                if (t < Regeneration.COOLDOWN_TICKS) {
                    float restY = REST_Y + this.sim.restOffsetPx(i, this.simEntityY);
                    float vy = VY0[i] * this.sim.lift;
                    float disc = Math.max(0.0F, vy * vy + 2.0F * GRAVITY * (hy - restY));
                    float flight = (vy + Mth.sqrt(disc)) / GRAVITY;          // lo que tarda en llegar al suelo
                    float u = Math.min(1.0F, t / flight);
                    x = this.sim.flightX(i, u);
                    z = this.sim.flightZ(i, u);
                    y = Math.max(restY, hy + vy * t - 0.5F * GRAVITY * t * t);
                    float tumble = 1.0F - u;
                    part.xRot = TUMX[i] * tumble;
                    part.zRot = TUMZ[i] * tumble;
                    part.yRot = RY[i] + SPIN[i] * t * tumble;
                } else {
                    // Reagrupamiento: recto desde donde esta hasta el slime (sin girar, sin arcos, sin atravesar bloques).
                    float u = Math.min(1.0F, (t - Regeneration.COOLDOWN_TICKS) / Regeneration.REGROUP_TICKS);
                    float smooth = u * u * (3.0F - 2.0F * u);
                    x = this.sim.outX[i];
                    y = this.sim.outY[i];
                    z = this.sim.outZ[i];
                    part.xRot = RX[i] * smooth;
                    part.zRot = RZ[i] * smooth;
                    part.yRot = RY[i];
                }
            }

            if (this.shake > 0.0F) {
                // Cada cubito vibra fuerte y a su ritmo.
                x += Mth.sin(ageInTicks * 2.9F + PHASE[i] * 7.0F) * 0.5F * this.shake;
                float jump = Mth.sin(ageInTicks * 3.7F + PHASE[i] * 13.0F) * 0.45F * this.shake;
                y += Y[i] < 1.0F ? Math.abs(jump) : jump;
                z += Mth.cos(ageInTicks * 3.3F + PHASE[i] * 5.0F) * 0.5F * this.shake;
            }

            part.x = x;
            part.y = -y;
            // Derrotado, cada cubito es un pelin distinto en tamano y altura: asi no parpadean al solaparse.
            float uneven = defeatElapsed < 0.0F ? 0.0F : 1.0F - Mth.clamp(
                    (defeatElapsed - Regeneration.COOLDOWN_TICKS) / Regeneration.REGROUP_TICKS, 0.0F, 1.0F);
            part.y -= (i % 41) * 0.006F * uneven;
            part.xScale = part.yScale = part.zScale = 1.0F - (i % 7) * 0.014F * uneven;
            part.z = z;
        }

        // Cara. Los ojos miran ligeramente hacia donde mira la cabeza (siempre dentro de la cara).
        this.placeHelmet(defeatElapsed);

        float lookX = Mth.clamp(netHeadYaw / 40.0F, -1.0F, 1.0F) * 0.45F;
        float lookY = Mth.clamp(headPitch / 40.0F, -1.0F, 1.0F) * 0.3F;

        // Normal y cariño: los dos ojos altos de 1 x 2 (con parpadeo). Las demas expresiones usan pixeles sueltos.
        boolean faceHidden = defeatElapsed >= 0.0F
                && defeatElapsed < Regeneration.COOLDOWN_TICKS + Regeneration.REGROUP_TICKS * 0.8F;
        boolean tallEyes = !faceHidden && (expression == SlimeExpression.NEUTRAL || expression == SlimeExpression.LOVE);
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
        if (faceHidden) {
            dark = NO_PIXELS;
            pink = NO_PIXELS;
        }
        this.updateCore(defeatElapsed, ageInTicks);
        placePixels(this.darkPixels, dark, lookX, lookY);
        placePixels(this.pinkPixels, pink, lookX, lookY);
    }

    /**
     * El nucleo (morado, 2 x 2 x 2) aparece en el centro al explotar el slime, se queda flotando y
     * moviendose un poco en su sitio durante toda la recuperacion, y se funde al terminar de reagruparse.
     */
    /** Al ser derrotado el casco sale despedido, cae al suelo y al revivir vuelve como un cubito mas. */
    private void placeHelmet(float t) {
        this.helmetX = 0.0F;
        this.helmetY = HELMET_HEIGHT;
        this.helmetZ = 0.0F;
        this.helmetPitch = 0.0F;
        this.helmetRoll = 0.0F;
        if (t < 0.0F || this.sim == null) {
            return;
        }
        float vy = 4.5F * this.sim.lift;
        float restY = HELMET_HEIGHT + this.sim.helmetOffsetPx(this.simEntityY);
        if (t < Regeneration.COOLDOWN_TICKS) {
            float disc = Math.max(0.0F, vy * vy + 2.0F * GRAVITY * (HELMET_HEIGHT - restY));
            float u = Math.min(1.0F, t / ((vy + Mth.sqrt(disc)) / GRAVITY));
            this.helmetX = this.sim.helmetX(u);
            this.helmetZ = this.sim.helmetZ(u);
            this.helmetY = Math.max(restY, HELMET_HEIGHT + vy * t - 0.5F * GRAVITY * t * t);
            this.helmetPitch = 7.0F * (1.0F - u);
            this.helmetRoll = -5.0F * (1.0F - u) + 0.25F * u;   // queda algo ladeado
        } else {
            float u = Math.min(1.0F, (t - Regeneration.COOLDOWN_TICKS) / Regeneration.REGROUP_TICKS);
            float smooth = u * u * (3.0F - 2.0F * u);
            this.helmetX = this.sim.helmetX(1.0F) * (1.0F - smooth);
            this.helmetZ = this.sim.helmetZ(1.0F) * (1.0F - smooth);
            this.helmetY = Mth.lerp(smooth, restY, HELMET_HEIGHT) + 3.0F * Mth.sin(smooth * Mth.PI);
            this.helmetRoll = 0.25F * (1.0F - smooth);
        }
    }

    private void updateCore(float t, float ageInTicks) {
        if (t < 0.0F) {
            this.core.visible = false;
            return;
        }
        float rise = Mth.clamp(t / 30.0F, 0.0F, 1.0F);
        rise = rise * rise * (3.0F - 2.0F * rise);
        float y = 3.5F + rise + Mth.sin(ageInTicks * 0.1F) * 0.5F * rise;
        float scale = 1.0F;
        if (t >= Regeneration.COOLDOWN_TICKS) {
            float u = Math.min(1.0F, (t - Regeneration.COOLDOWN_TICKS) / Regeneration.REGROUP_TICKS);
            float smooth = u * u * (3.0F - 2.0F * u);
            y = y + (3.5F - y) * smooth;
            if (t > Regeneration.TOTAL_TICKS - 8.0F) {
                scale = Math.max(0.0F, (Regeneration.TOTAL_TICKS - t) / 8.0F);
            }
        }
        this.core.visible = scale > 0.02F;
        this.core.x = Mth.sin(ageInTicks * 0.07F) * 0.4F * rise;
        this.core.y = -y;
        this.core.z = Mth.cos(ageInTicks * 0.06F) * 0.4F * rise;
        this.core.xScale = scale;
        this.core.yScale = scale;
        this.core.zScale = scale;
        this.core.yRot = ageInTicks * 0.05F + 0.8F;
        this.core.xRot = 0.6F + Mth.sin(ageInTicks * 0.08F) * 0.2F;
        this.core.zRot = 0.4F;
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

    /** Dibuja solo el nucleo, tenido (textura gris). */
    public void renderCore(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        boolean skip = this.core.skipDraw;
        this.core.skipDraw = false;
        poseStack.pushPose();
        this.body.translateAndRotate(poseStack);
        this.core.render(poseStack, buffer, packedLight, packedOverlay, color);
        poseStack.popPose();
        this.core.skipDraw = skip;
    }

    private void setFaceSkipped(boolean skipped) {
        this.eyeLeft.skipDraw = skipped;
        this.eyeRight.skipDraw = skipped;
        for (ModelPart part : this.darkPixels) {
            part.skipDraw = skipped;
        }
        for (ModelPart part : this.pinkPixels) {
            part.skipDraw = skipped;
        }
    }

    /** Dibuja solo la cara (ojos y mejillas) con sus colores originales. */
    public void renderFace(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay) {
        this.setFaceSkipped(false);
        poseStack.pushPose();
        this.body.translateAndRotate(poseStack);
        this.eyeLeft.render(poseStack, buffer, packedLight, packedOverlay);
        this.eyeRight.render(poseStack, buffer, packedLight, packedOverlay);
        for (ModelPart part : this.darkPixels) {
            part.render(poseStack, buffer, packedLight, packedOverlay);
        }
        for (ModelPart part : this.pinkPixels) {
            part.render(poseStack, buffer, packedLight, packedOverlay);
        }
        poseStack.popPose();
        this.setFaceSkipped(true);
    }

    /** Color con el que se tinen las piezas (blanco si usa el color original). */
    /** Coloca el dibujo donde esta el cuerpo, con su misma deformacion. */
    public void translateToBody(PoseStack poseStack) {
        this.body.translateAndRotate(poseStack);
    }

    public static int tintFor(int color) {
        return PetColors.isDefault(color) ? 0xFFFFFFFF : (0xFF000000 | lighten(color, 0.22F));
    }

    /** Cubitos sueltos, con los colores del cuerpo, para el "brazo" que coge el arma. */
    public static ModelPart[] createStrandParts() {
        ModelPart[] parts = new ModelPart[8];
        for (int i = 0; i < parts.length; i++) {
            int block = FIRST_VOXEL_BLOCK + i * COUNT / parts.length;
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("c", CubeListBuilder.create()
                    .texOffs((block % ATLAS_COLS) * BLOCK_W, (block / ATLAS_COLS) * BLOCK_H)
                    .addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F), PartPose.ZERO);
            parts[i] = LayerDefinition.create(mesh, TEX_W, TEX_H).bakeRoot();
        }
        return parts;
    }

    /** Un ojito suelto (negro), para el guante y el enjambre. */
    public static ModelPart createEyePart() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("e", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-0.5F, -1.0F, -0.5F, 1.0F, 2.0F, 1.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, TEX_W, TEX_H).bakeRoot();
    }

    /** Posicion de reposo del cubito i (pixeles del modelo, y hacia arriba). */
    public static float[] voxelHome(int i) {
        return new float[]{X[i], Y[i], Z[i]};
    }

    /** Todos los cubitos del cuerpo sueltos, cada uno con su color. */
    public static ModelPart[] createVoxelParts() {
        ModelPart[] parts = new ModelPart[COUNT];
        for (int i = 0; i < COUNT; i++) {
            int block = FIRST_VOXEL_BLOCK + i;
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("v", CubeListBuilder.create()
                    .texOffs((block % ATLAS_COLS) * BLOCK_W, (block / ATLAS_COLS) * BLOCK_H)
                    .addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F), PartPose.ZERO);
            parts[i] = LayerDefinition.create(mesh, TEX_W, TEX_H).bakeRoot();
        }
        return parts;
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
