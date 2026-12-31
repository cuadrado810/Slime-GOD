package com.slimegod.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Cable de telababa entre dos puntos. Se puede pisar, corta el paso y rebota al caer encima.
 * Con un mob enganchado, el extremo A es el mob y el B el punto de la pared.
 */
public class WebLineEntity extends Entity {
    public static final int LIFETIME_TICKS = 5 * 60 * 20;
    /** Medio grosor del cable a efectos de choque. */
    public static final double RADIUS = 0.12D;
    /** Lo que un mob o jugador puede subir andando. */
    private static final double STEP = 0.6D;
    /** Bloques de caida que absorbe el cable. */
    public static final float FALL_ABSORB = 8.0F;

    private static final EntityDataAccessor<Vector3f> DATA_A =
            SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> DATA_B =
            SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.INT);
    /** Id del mob enganchado, o -1. */
    private static final EntityDataAccessor<Integer> DATA_MOB =
            SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_HIT_AT =
            SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HIT_DEPTH =
            SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> DATA_HIT_TIME =
            SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.LONG);

    private UUID owner;
    private UUID mob;
    private double tetherLength;
    /** Vida que le costo al slime: se devuelve al recuperarlo. */
    private float cost;
    private int age;
    /** Mobs que estan de pie sobre el cable. */
    private final Set<Integer> riders = new HashSet<>();

    public WebLineEntity(EntityType<? extends WebLineEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_A, new Vector3f());
        builder.define(DATA_B, new Vector3f());
        builder.define(DATA_COLOR, 0);
        builder.define(DATA_MOB, -1);
        builder.define(DATA_HIT_AT, 0.5F);
        builder.define(DATA_HIT_DEPTH, 0.0F);
        builder.define(DATA_HIT_TIME, 0L);
    }

    public void setup(Vec3 a, Vec3 b, int color, UUID owner, float cost, Mob tied) {
        this.setPos((a.x + b.x) / 2.0D, (a.y + b.y) / 2.0D, (a.z + b.z) / 2.0D);
        this.entityData.set(DATA_A, a.toVector3f());
        this.entityData.set(DATA_B, b.toVector3f());
        this.entityData.set(DATA_COLOR, color);
        this.owner = owner;
        this.cost = cost;
        if (tied != null) {
            this.mob = tied.getUUID();
            this.entityData.set(DATA_MOB, tied.getId());
            this.tetherLength = Math.max(1.0D, center(tied).distanceTo(b));
        }
    }

    public Vec3 a() {
        return new Vec3(this.entityData.get(DATA_A));
    }

    public Vec3 b() {
        return new Vec3(this.entityData.get(DATA_B));
    }

    public int getColor() {
        return this.entityData.get(DATA_COLOR);
    }

    public UUID getOwnerId() {
        return this.owner;
    }

    public float getCost() {
        return this.cost;
    }

    /** El mob enganchado, o null. */
    public Entity tied() {
        int id = this.entityData.get(DATA_MOB);
        return id < 0 ? null : this.level().getEntity(id);
    }

    public boolean isTether() {
        return this.entityData.get(DATA_MOB) >= 0 || this.mob != null;
    }

    private static Vec3 center(Entity entity) {
        return entity.position().add(0.0D, entity.getBbHeight() * 0.6D, 0.0D);
    }

    // ------------------------------------------------------------------ forma del cable

    /** Alguien cae encima en el punto f (0 a 1): el cable se hunde "depth" bloques y rebota. */
    public void impact(float f, float depth) {
        this.entityData.set(DATA_HIT_AT, Math.max(0.08F, Math.min(0.92F, f)));
        this.entityData.set(DATA_HIT_DEPTH, depth);
        this.entityData.set(DATA_HIT_TIME, this.level().getGameTime());
    }

    /** Cuanto se ha desplazado en vertical el punto f del cable ahora mismo. */
    public double offset(double f, float partialTicks) {
        float depth = this.entityData.get(DATA_HIT_DEPTH);
        double t = this.level().getGameTime() - this.entityData.get(DATA_HIT_TIME) + partialTicks;
        if (depth <= 0.0F || t < 0.0D || t > 60.0D) {
            return 0.0D;
        }
        double at = this.entityData.get(DATA_HIT_AT);
        double shape = Math.sin((f < at ? f / at : (1.0D - f) / (1.0D - at)) * Math.PI / 2.0D);
        return -depth * Math.exp(-t / 14.0D) * Math.sin(t * Math.PI / 10.0D) * shape;
    }

    public Vec3 point(double f, float partialTicks) {
        return this.a().lerp(this.b(), f).add(0.0D, this.offset(f, partialTicks), 0.0D);
    }

    // ------------------------------------------------------------------ choques

    /**
     * Resuelve el choque de una entidad con el cable: se posa encima o se queda al otro lado.
     * "previous" es donde estaba el tick anterior y "riding" si ya iba subida.
     * Devuelve el punto f en el que se apoya, o -1.
     */
    public double collide(Entity entity, Vec3 previous, boolean riding) {
        Vec3 a = this.a();
        Vec3 b = this.b();
        double half = entity.getBbWidth() / 2.0D;
        double reach = half + RADIUS;
        Vec3 pos = entity.position();
        int samples = Math.max(2, (int) Math.ceil(a.distanceTo(b) / 0.2D));
        double standF = -1.0D;
        double standY = -Double.MAX_VALUE;
        Vec3 wall = null;
        double wallDistance = Double.MAX_VALUE;
        for (int i = 0; i <= samples; i++) {
            double f = i / (double) samples;
            Vec3 p = this.point(f, 0.0F);
            double dx = pos.x - p.x;
            double dz = pos.z - p.z;
            if (Math.abs(dx) > reach || Math.abs(dz) > reach) {
                continue;
            }
            double top = p.y + RADIUS;
            // Margen mayor si ya iba encima: el cable baja deprisa al rebotar.
            boolean fromAbove = riding ? pos.y > top - 1.6D && pos.y < top + 1.6D   // al rebotar el cable se mueve hasta ~1.2 bloques por tick
                    : previous.y >= top - 0.35D && pos.y <= top + 0.05D;
            if (fromAbove && entity.getDeltaMovement().y <= (riding ? 0.1D : 0.01D)) {
                if (top > standY) {
                    standY = top;
                    standF = f;
                }
            } else if (top > pos.y + STEP && p.y - RADIUS < pos.y + entity.getBbHeight()) {
                double distance = dx * dx + dz * dz;
                if (distance < wallDistance) {
                    wallDistance = distance;
                    wall = p;
                }
            } else if (!riding && top > pos.y + 0.01D && top <= pos.y + STEP && entity.onGround()
                    && top > standY) {
                standY = top;   // escalon: se sube andando
                standF = f;
            }
        }
        if (standF >= 0.0D) {
            entity.setPos(pos.x, standY, pos.z);
            Vec3 v = entity.getDeltaMovement();
            entity.setDeltaMovement(v.x, 0.0D, v.z);
            entity.setOnGround(true);
            return standF;
        }
        if (wall != null) {   // no se atraviesa: se queda en el lado del que venia
            Vec3 side = new Vec3(previous.x - wall.x, 0.0D, previous.z - wall.z);
            side = side.lengthSqr() < 1.0E-6D ? new Vec3(1.0D, 0.0D, 0.0D) : side.normalize();
            double push = reach + 0.02D;
            entity.setPos(wall.x + side.x * push, pos.y, wall.z + side.z * push);
            Vec3 v = entity.getDeltaMovement();
            double into = v.x * side.x + v.z * side.z;
            if (into < 0.0D) {
                entity.setDeltaMovement(v.x - side.x * into, v.y, v.z - side.z * into);
            }
        }
        return -1.0D;
    }

    /** Fuerza del hundimiento segun la velocidad de caida. */
    public static float depthFor(double fallSpeed) {
        return fallSpeed < 0.6D ? 0.0F : (float) Math.min(4.0D, fallSpeed * 1.8D);
    }

    // ------------------------------------------------------------------ servidor

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (++this.age > LIFETIME_TICKS) {
            this.discard();
            return;
        }
        if (this.mob != null) {
            this.tickTether();
            return;
        }
        AABB area = new AABB(this.a(), this.b()).inflate(2.0D, 6.0D, 2.0D);
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, area)) {
            if (entity instanceof Player || entity instanceof SlimeGodEntity slime && slime.getGlovePhase() != 0) {
                continue;   // los jugadores chocan en su propio cliente
            }
            boolean riding = this.riders.contains(entity.getId());
            Vec3 previous = new Vec3(entity.xo, entity.yo, entity.zo);
            double speed = previous.y - entity.getY();
            double f = this.collide(entity, previous, riding);
            if (f < 0.0D) {
                this.riders.remove(entity.getId());
                continue;
            }
            if (!riding && depthFor(speed) > 0.0F) {
                this.impact((float) f, depthFor(speed));
                if (entity.fallDistance > FALL_ABSORB + 3.0F) {
                    entity.causeFallDamage(entity.fallDistance - FALL_ABSORB, 1.0F, this.damageSources().fall());
                }
            }
            entity.resetFallDistance();
            this.riders.add(entity.getId());
        }
    }

    /** Mob enganchado: no puede alejarse mas que la cuerda; colgando se balancea y se va parando. */
    private void tickTether() {
        Entity entity = ((net.minecraft.server.level.ServerLevel) this.level()).getEntity(this.mob);
        if (!(entity instanceof Mob tied) || !tied.isAlive()) {
            if (this.age > 40) {
                this.discard();
            }
            return;
        }
        this.entityData.set(DATA_MOB, tied.getId());
        Vec3 anchor = this.b();
        Vec3 chest = center(tied);
        this.entityData.set(DATA_A, chest.toVector3f());
        Vec3 out = chest.subtract(anchor);
        double distance = out.length();
        if (distance < this.tetherLength) {
            return;
        }
        Vec3 direction = out.scale(1.0D / distance);
        Vec3 velocity = tied.getDeltaMovement();
        double outward = velocity.dot(direction);
        if (outward > 0.0D) {
            velocity = velocity.subtract(direction.scale(outward));
        }
        velocity = velocity.subtract(direction.scale(Math.min(0.5D, (distance - this.tetherLength) * 0.15D)));
        if (!tied.onGround()) {
            velocity = velocity.scale(0.96D);
            tied.resetFallDistance();
        }
        tied.setDeltaMovement(velocity);
        tied.hasImpulse = true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return new AABB(this.a(), this.b()).inflate(5.0D);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 16384.0D;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        Vec3 a = this.a();
        Vec3 b = this.b();
        tag.putDouble("Ax", a.x);
        tag.putDouble("Ay", a.y);
        tag.putDouble("Az", a.z);
        tag.putDouble("Bx", b.x);
        tag.putDouble("By", b.y);
        tag.putDouble("Bz", b.z);
        tag.putInt("Color", this.getColor());
        tag.putFloat("Cost", this.cost);
        tag.putInt("Age", this.age);
        tag.putDouble("Length", this.tetherLength);
        if (this.owner != null) {
            tag.putUUID("Owner", this.owner);
        }
        if (this.mob != null) {
            tag.putUUID("Mob", this.mob);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_A, new Vec3(tag.getDouble("Ax"), tag.getDouble("Ay"), tag.getDouble("Az"))
                .toVector3f());
        this.entityData.set(DATA_B, new Vec3(tag.getDouble("Bx"), tag.getDouble("By"), tag.getDouble("Bz"))
                .toVector3f());
        this.entityData.set(DATA_COLOR, tag.getInt("Color"));
        this.cost = tag.getFloat("Cost");
        this.age = tag.getInt("Age");
        this.tetherLength = tag.getDouble("Length");
        this.owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        this.mob = tag.hasUUID("Mob") ? tag.getUUID("Mob") : null;
    }
}
