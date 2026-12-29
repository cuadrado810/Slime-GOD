package com.slimegod.client.model;

import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.pet.regeneration.Regeneration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Estado SOLO DE CLIENTE de los cubitos de un slime derrotado (la entidad no lo guarda).
 *
 *  - Suelo: la altura del suelo bajo cada cubito caido, en altura REAL del mundo (asi no depende de si el
 *    slime sigue cayendo), se revisa poco a poco y, si se rompe el bloque de debajo, el cubito cae.
 *  - Reagrupamiento: cada cubito viaja en linea recta desde donde esta hasta el slime; si un bloque
 *    se interpone, se desliza por el en vez de atravesarlo.
 */
final class SwarmSim {
    private static final Map<SlimeGodEntity, SwarmSim> STATES = new WeakHashMap<>();
    /** Medio lado de un cubito de 1 pixel, en bloques. */
    private static final double HALF = 0.03D;
    /** Altura del centro de un cubito apoyado en el suelo, en bloques (0.5 pixeles). */
    private static final double REST_CENTER = 0.5D / 16.0D;

    private final int n;
    private final float[] groundAbs;
    private final float[] restAbs;
    private final float[] fall;
    final float[] outX;
    final float[] outY;
    final float[] outZ;
    private final double[] wx;
    private final double[] wy;
    private final double[] wz;
    private final double[] sx;
    private final double[] sy;
    private final double[] sz;
    private boolean groundReady;
    private boolean planned;
    /** Trozos en que se divide el vuelo para comprobar choques. */
    private static final int STEPS = 32;
    /** Medio lado del casco, en bloques (es mucho mas grande que un cubito). */
    private static final double HELMET_HALF = 0.22D;
    /** Camino de cada cubito (pixeles del modelo) y sitio donde acaba. */
    private final float[][] pathX;
    private final float[][] pathZ;
    final float[] endX;
    final float[] endZ;
    final float[] helmetPathX = new float[STEPS + 1];
    final float[] helmetPathZ = new float[STEPS + 1];
    private float helmetGround;
    /** Multiplica la velocidad hacia arriba: las explosiones lanzan mas alto. */
    float lift = 1.0F;
    private boolean regroupReady;
    private double originX;
    private double originZ;
    private int lastRefreshTick = -1;
    private float lastAge;

    private SwarmSim(int n) {
        this.n = n;
        this.groundAbs = new float[n];
        this.restAbs = new float[n];
        this.fall = new float[n];
        this.outX = new float[n];
        this.outY = new float[n];
        this.outZ = new float[n];
        this.wx = new double[n];
        this.wy = new double[n];
        this.wz = new double[n];
        this.sx = new double[n];
        this.sy = new double[n];
        this.sz = new double[n];
        this.pathX = new float[n][STEPS + 1];
        this.pathZ = new float[n][STEPS + 1];
        this.endX = new float[n];
        this.endZ = new float[n];
    }

    static SwarmSim of(SlimeGodEntity entity, int n) {
        SwarmSim sim = STATES.get(entity);
        if (sim == null || sim.n != n) {
            sim = new SwarmSim(n);
            STATES.put(entity, sim);
        }
        return sim;
    }

    /** Cuando el slime deja de estar derrotado se olvida todo, para la proxima derrota. */
    static void reset(SlimeGodEntity entity) {
        SwarmSim sim = STATES.get(entity);
        if (sim != null) {
            sim.groundReady = false;
            sim.regroupReady = false;
            sim.planned = false;
        }
    }

    /** Desplazamiento (en pixeles del modelo, respecto a los pies del slime) del suelo bajo el cubito i. */
    float restOffsetPx(int i, double entityY) {
        return (float) ((this.restAbs[i] - entityY) * 16.0D);
    }

    // ------------------------------------------------------------------ explosion

    /**
     * Calcula una vez por donde volara cada cubito (y el casco): hacia el lado contrario del golpe y
     * chocando con los bloques (resbala por la pared en vez de atravesarla).
     */
    void plan(SlimeGodEntity entity, float[] hx, float[] hy, float[] hz, float[] scx, float[] scz,
              float[] vy, float gravity) {
        if (this.planned) {
            return;
        }
        this.planned = true;
        double yaw = entity.getDefeatYaw() * (Math.PI / 180.0D);
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        float angle = entity.getBlastAngle();
        boolean blast = angle != SlimeGodEntity.NO_BLAST;
        float force = entity.getBlastForce();
        this.lift = force >= 3.0F ? 1.35F : force >= 2.0F ? 1.1F : 1.0F;
        // Direccion del golpe pasada a los ejes del modelo.
        float dirX = blast ? (float) (Math.cos(angle) * c + Math.sin(angle) * s) : 0.0F;
        float dirZ = blast ? (float) (Math.cos(angle) * s - Math.sin(angle) * c) : 0.0F;
        java.util.Random random = new java.util.Random();   // cada derrota se esparce distinto
        float baseAngle = (float) Math.atan2(dirZ, dirX);
        for (int i = 0; i < this.n; i++) {
            float tx = scx[i] * force;
            float tz = scz[i] * force;
            if (blast) {   // como un punado de arena golpeado: hacia delante, pero sin forma fija
                float angle2 = baseAngle + Mth.clamp((float) random.nextGaussian() * 0.55F, -1.7F, 1.7F);
                float distance = 2.0F + Math.abs((float) random.nextGaussian()) * 11.0F + random.nextFloat() * 5.0F;
                if (random.nextFloat() < 0.08F) {   // alguno suelto que sale mucho mas lejos
                    distance += 10.0F + random.nextFloat() * 16.0F;
                }
                distance = Math.min(distance * force, 120.0F);
                tx = Mth.cos(angle2) * distance + (random.nextFloat() - 0.5F) * 4.0F;
                tz = Mth.sin(angle2) * distance + (random.nextFloat() - 0.5F) * 4.0F;
            }
            this.trace(entity, hx[i], hy[i], hz[i], tx, tz, vy[i] * this.lift, gravity, HALF, this.pathX[i], this.pathZ[i]);
            this.endX[i] = this.pathX[i][STEPS];
            this.endZ[i] = this.pathZ[i][STEPS];
        }
        this.trace(entity, 0.0F, 4.0F, 0.0F, blast ? dirX * 14.0F * force + random.nextFloat() * 8.0F - 4.0F : 8.0F,
                blast ? dirZ * 14.0F * force + random.nextFloat() * 8.0F - 4.0F : -6.0F,
                4.5F * this.lift, gravity, HELMET_HALF, this.helmetPathX, this.helmetPathZ);
        this.helmetGround = sampleGround(entity, this.helmetPathX[STEPS], this.helmetPathZ[STEPS]);
    }

    private void trace(SlimeGodEntity entity, float hx, float hy, float hz, float tx, float tz, float vy,
                       float gravity, double half, float[] outPathX, float[] outPathZ) {
        double yaw = entity.getDefeatYaw() * (Math.PI / 180.0D);
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        double ex = entity.getX();
        double ey = entity.getY();
        double ez = entity.getZ();
        Level level = entity.level();
        double minY = ey + half + 0.001D;
        double x = ex + (hx * c + hz * s) / 16.0D;
        double z = ez + (hx * s - hz * c) / 16.0D;
        if (!free(level, x, Math.max(minY, ey + hy / 16.0D), z, half)) {   // pegado a la pared: desde el centro
            x = ex;
            z = ez;
        }
        double stepX = (ex + (tx * c + tz * s) / 16.0D - x) / STEPS;
        double stepZ = (ez + (tx * s - tz * c) / 16.0D - z) / STEPS;
        float flight = (vy + Mth.sqrt(vy * vy + 2.0F * gravity * Math.max(0.0F, hy - 0.5F))) / gravity;
        for (int step = 0; step <= STEPS; step++) {
            if (step > 0) {
                float t = flight * step / STEPS;
                double y = Math.max(minY, ey + (hy + vy * t - 0.5F * gravity * t * t) / 16.0D);
                if (free(level, x + stepX, y, z + stepZ, half)) {
                    x += stepX;
                    z += stepZ;
                } else if (free(level, x + stepX, y, z, half)) {
                    x += stepX;
                } else if (free(level, x, y, z + stepZ, half)) {
                    z += stepZ;
                }
            }
            outPathX[step] = (float) (((x - ex) * c + (z - ez) * s) * 16.0D);
            outPathZ[step] = (float) (((x - ex) * s - (z - ez) * c) * 16.0D);
        }
    }

    private static float along(float[] path, float u) {
        float f = Mth.clamp(u, 0.0F, 1.0F) * STEPS;
        int a = (int) f;
        return Mth.lerp(f - a, path[a], path[Math.min(a + 1, STEPS)]);
    }

    float flightX(int i, float u) {
        return along(this.pathX[i], u);
    }

    float flightZ(int i, float u) {
        return along(this.pathZ[i], u);
    }

    float helmetX(float u) {
        return along(this.helmetPathX, u);
    }

    float helmetZ(float u) {
        return along(this.helmetPathZ, u);
    }

    /** Suelo bajo el casco caido, en pixeles respecto a los pies del slime. */
    float helmetOffsetPx(double entityY) {
        return (float) ((this.helmetGround - entityY) * 16.0D);
    }

    // ------------------------------------------------------------------ suelo

    void updateGround(SlimeGodEntity entity, float[] scx, float[] scz, float t, float ageInTicks) {
        double dx = entity.getX() - this.originX;
        double dz = entity.getZ() - this.originZ;
        if (!this.groundReady || dx * dx + dz * dz > 2.25D) {
            for (int i = 0; i < this.n; i++) {
                this.groundAbs[i] = sampleGround(entity, scx[i], scz[i]);
                this.restAbs[i] = this.groundAbs[i];
                this.fall[i] = 0.0F;
            }
            this.groundReady = true;
            this.originX = entity.getX();
            this.originZ = entity.getZ();
            this.lastAge = ageInTicks;
        } else if (entity.tickCount != this.lastRefreshTick) {
            if (entity.tickCount % 10 == 0) {
                this.helmetGround = sampleGround(entity, this.helmetPathX[STEPS], this.helmetPathZ[STEPS]);
            }
            // Revision rodante: cada tick se vuelve a mirar 1 de cada 10 cubitos (por si se rompe o se pone un bloque).
            this.lastRefreshTick = entity.tickCount;
            for (int i = entity.tickCount % 10; i < this.n; i += 10) {
                this.groundAbs[i] = sampleGround(entity, scx[i], scz[i]);
            }
        }

        float dt = Mth.clamp(ageInTicks - this.lastAge, 0.0F, 3.0F);
        this.lastAge = ageInTicks;
        boolean landed = t >= Regeneration.BURST_TICKS;
        for (int i = 0; i < this.n; i++) {
            if (this.restAbs[i] > this.groundAbs[i] + 1.0E-4F && landed) {
                // Se quito el suelo de debajo: el cubito cae con gravedad.
                this.fall[i] += 0.04F * dt;
                this.restAbs[i] = Math.max(this.groundAbs[i], this.restAbs[i] - this.fall[i] * dt);
            } else {
                this.restAbs[i] = this.groundAbs[i];
                this.fall[i] = 0.0F;
            }
        }
    }

    /** Altura REAL (mundo) del suelo en el punto (mx, mz) del modelo, usando la forma VISIBLE del bloque. */
    private static float sampleGround(SlimeGodEntity entity, float mx, float mz) {
        double yaw = entity.getDefeatYaw() * (Math.PI / 180.0D);
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        double wx = entity.getX() + (mx * c + mz * s) / 16.0D;
        double wz = entity.getZ() + (mx * s - mz * c) / 16.0D;
        Level level = entity.level();
        double startY = entity.getY() + 0.3D;
        while (startY < entity.getY() + 2.5D && !free(level, wx, startY, wz)) {
            startY += 0.25D;
        }
        Vec3 from = new Vec3(wx, startY, wz);
        Vec3 to = new Vec3(wx, entity.getY() - 16.0D, wz);
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        if (hit.getType() == HitResult.Type.MISS) {
            return (float) (entity.getY() - 16.0D);
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        VoxelShape collision = state.getCollisionShape(level, pos);
        VoxelShape visible = state.getShape(level, pos);
        // Altura exacta donde el rayo toca el bloque (en una escalera: 0.5 en el escalon bajo, 1 en el alto)...
        double top = hit.getLocation().y;
        if (!collision.isEmpty() && !visible.isEmpty()) {
            // ...pero nunca mas alta que lo que se ve (una valla tiene 1.5 de hitbox y se ve de 1).
            top = Math.min(top, pos.getY() + visible.max(Direction.Axis.Y));
        }
        return (float) top;
    }

    // ------------------------------------------------------------------ reagrupamiento

    /**
     * Mueve cada cubito, en linea recta, desde su sitio en el suelo hasta su sitio en el slime.
     * Resultado en outX/outY/outZ (pixeles del modelo, y hacia arriba desde los pies).
     */
    void stepRegroup(SlimeGodEntity entity, float t, float[] hx, float[] hy, float[] hz, float[] scx, float[] scz) {
        double yaw = entity.getDefeatYaw() * (Math.PI / 180.0D);
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        double ex = entity.getX();
        double ey = entity.getY();
        double ez = entity.getZ();
        Level level = entity.level();
        float u = Mth.clamp((t - Regeneration.COOLDOWN_TICKS) / Regeneration.REGROUP_TICKS, 0.0F, 1.0F);
        double k = u * u * (3.0D - 2.0D * u);

        if (!this.regroupReady) {
            for (int i = 0; i < this.n; i++) {
                this.sx[i] = ex + (scx[i] * c + scz[i] * s) / 16.0D;
                this.sz[i] = ez + (scx[i] * s - scz[i] * c) / 16.0D;
                this.sy[i] = this.restAbs[i] + REST_CENTER;
                this.wx[i] = this.sx[i];
                this.wy[i] = this.sy[i];
                this.wz[i] = this.sz[i];
            }
            this.regroupReady = true;
        }

        for (int i = 0; i < this.n; i++) {
            double homeX = ex + (hx[i] * c + hz[i] * s) / 16.0D;
            double homeZ = ez + (hx[i] * s - hz[i] * c) / 16.0D;
            double homeY = ey + hy[i] / 16.0D;
            if (u >= 1.0F) {
                this.wx[i] = homeX;
                this.wy[i] = homeY;
                this.wz[i] = homeZ;
            } else {
                double dx = this.sx[i] + (homeX - this.sx[i]) * k;
                double dy = this.sy[i] + (homeY - this.sy[i]) * k;
                double dz = this.sz[i] + (homeZ - this.sz[i]) * k;
                double cx = this.wx[i];
                double cy = this.wy[i];
                double cz = this.wz[i];
                if (free(level, dx, dy, dz)) {
                    cx = dx;
                    cy = dy;
                    cz = dz;
                } else {
                    // Choca con un bloque: se desliza por el eje que esta libre, sin atravesarlo.
                    if (free(level, dx, cy, cz)) {
                        cx = dx;
                    }
                    if (free(level, cx, dy, cz)) {
                        cy = dy;
                    }
                    if (free(level, cx, cy, dz)) {
                        cz = dz;
                    }
                }
                this.wx[i] = cx;
                this.wy[i] = cy;
                this.wz[i] = cz;
            }
            double ox = this.wx[i] - ex;
            double oz = this.wz[i] - ez;
            this.outX[i] = (float) ((ox * c + oz * s) * 16.0D);
            this.outZ[i] = (float) ((ox * s - oz * c) * 16.0D);
            this.outY[i] = (float) ((this.wy[i] - ey) * 16.0D);
        }
    }

    private static boolean free(Level level, double x, double y, double z) {
        return free(level, x, y, z, HALF);
    }

    private static boolean free(Level level, double x, double y, double z, double half) {
        return level.noCollision(new AABB(x - half, y - half, z - half, x + half, y + half, z + half));
    }
}
