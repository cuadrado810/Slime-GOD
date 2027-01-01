package com.slimegod.entity;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import com.slimegod.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cable de telababa. Se anda por el si no esta muy inclinado (si lo esta, se trepa), corta el paso y se hunde
 * al caer encima. Sus extremos pueden estar en un bloque, en otro cable o (el primero) en un mob atado.
 */
public class WebLineEntity extends Entity {
    public static final int LIFETIME_TICKS = 5 * 60 * 20;
    private static final int DISSOLVE_TICKS = 22;
    public static final double RADIUS = 0.12D;
    private static final double STEP = 0.6D;
    /** Hasta esta inclinacion (grados) se puede andar; mas, se trepa. */
    public static final double WALKABLE_DEGREES = 40.0D;
    /** Reloj del cliente (lo avanza client/web/CableClient): asi el cable y el jugador rebotan a la vez. */
    public static long clientTicks;

    private static final EntityDataAccessor<Vector3f> DATA_A = vector();
    private static final EntityDataAccessor<Vector3f> DATA_B = vector();
    private static final EntityDataAccessor<Integer> DATA_COLOR = integer();
    private static final EntityDataAccessor<Integer> DATA_MOB = integer();
    private static final EntityDataAccessor<Integer> DATA_OWNER = integer();
    private static final EntityDataAccessor<Integer> DATA_PARENT_A = integer();
    private static final EntityDataAccessor<Integer> DATA_PARENT_B = integer();
    private static final EntityDataAccessor<Float> DATA_FA = decimal();
    private static final EntityDataAccessor<Float> DATA_FB = decimal();
    private static final EntityDataAccessor<Float> DATA_HIT_AT = decimal();
    private static final EntityDataAccessor<Float> DATA_HIT_DEPTH = decimal();
    private static final EntityDataAccessor<Integer> DATA_HIT_SEQ = integer();
    /** Id del jugador que sujeta el lazo, o -1 si el cable esta fijo. */
    private static final EntityDataAccessor<Integer> DATA_HOLDER = integer();
    private static final EntityDataAccessor<Boolean> DATA_DYING =
            SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.BOOLEAN);

    private static EntityDataAccessor<Vector3f> vector() {
        return SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.VECTOR3);
    }

    private static EntityDataAccessor<Integer> integer() {
        return SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.INT);
    }

    private static EntityDataAccessor<Float> decimal() {
        return SynchedEntityData.defineId(WebLineEntity.class, EntityDataSerializers.FLOAT);
    }

    private UUID owner, mob, parentA, parentB, holder;
    private final LongOpenHashSet cells = new LongOpenHashSet();
    /** Bloques en los que esta pegado cada extremo (null si no es un bloque). */
    private BlockPos blockA, blockB;
    private double tetherLength;
    private float cost;
    private int age, dyingTicks, missingParent;
    /** Rebote en curso. */
    private long hitStart = -1L, predictedAt = -1000L;
    private float hitAt = 0.5F, hitDepth;
    /** Solo cliente: cuando empezo a deshacerse. */
    private long dissolveStart = -1L;

    /** Mob que va andando por el cable. */
    private static final class Rider {
        double f;
        int direction, timer;
    }

    private final Map<Integer, Rider> riders = new HashMap<>();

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
        builder.define(DATA_OWNER, -1);
        builder.define(DATA_PARENT_A, -1);
        builder.define(DATA_PARENT_B, -1);
        builder.define(DATA_FA, 0.0F);
        builder.define(DATA_FB, 0.0F);
        builder.define(DATA_HIT_AT, 0.5F);
        builder.define(DATA_HIT_DEPTH, 0.0F);
        builder.define(DATA_HIT_SEQ, 0);
        builder.define(DATA_DYING, false);
        builder.define(DATA_HOLDER, -1);
    }

    public void setup(Vec3 a, Vec3 b, int color, Player player, float cost, Mob tied,
                      WebLineEntity onA, float fa, WebLineEntity onB, float fb) {
        this.setPos((a.x + b.x) / 2.0D, (a.y + b.y) / 2.0D, (a.z + b.z) / 2.0D);
        this.entityData.set(DATA_A, a.toVector3f());
        this.entityData.set(DATA_B, b.toVector3f());
        this.entityData.set(DATA_COLOR, color);
        this.entityData.set(DATA_OWNER, player.getId());
        this.owner = player.getUUID();
        this.cost = cost;
        if (tied != null) {
            this.mob = tied.getUUID();
            this.entityData.set(DATA_MOB, tied.getId());
            this.tetherLength = Math.max(1.0D, chest(tied).distanceTo(b));
        }
        if (onA != null) {
            this.parentA = onA.getUUID();
            this.entityData.set(DATA_PARENT_A, onA.getId());
            this.entityData.set(DATA_FA, fa);
        }
        this.blockA = tied == null && onA == null ? this.supportAt(a) : null;
        this.blockB = onB == null ? this.supportAt(b) : null;
        if (onB != null) {
            this.parentB = onB.getUUID();
            this.entityData.set(DATA_PARENT_B, onB.getId());
            this.entityData.set(DATA_FB, fb);
        }
    }

    private static boolean solid(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && !(state.getBlock() instanceof LiquidBlock);
    }

    /** El bloque que toca ese punto de la superficie. */
    private BlockPos supportAt(Vec3 p) {
        for (Direction d : Direction.values()) {
            BlockPos pos = BlockPos.containing(p.add(d.getStepX() * 0.05D, d.getStepY() * 0.05D,
                    d.getStepZ() * 0.05D));
            if (solid(this.level(), pos)) {
                return pos;
            }
        }
        return null;
    }

    private boolean lost(BlockPos pos) {
        return pos != null && this.level().isLoaded(pos) && !solid(this.level(), pos);
    }

    // ------------------------------------------------------------------ datos

    public int getColor() {
        return this.entityData.get(DATA_COLOR);
    }

    public int getOwnerEntityId() {
        return this.entityData.get(DATA_OWNER);
    }

    public UUID getOwnerId() {
        return this.owner;
    }

    public float getCost() {
        return this.cost;
    }

    public boolean isDying() {
        return this.entityData.get(DATA_DYING);
    }

    public Entity tied() {
        int id = this.entityData.get(DATA_MOB);
        return id < 0 ? null : this.level().getEntity(id);
    }

    public boolean isTether() {
        return this.entityData.get(DATA_MOB) >= 0 || this.mob != null;
    }

    public static Vec3 chest(Entity entity) {
        return entity.position().add(0.0D, entity.getBbHeight() * 0.6D, 0.0D);
    }

    private Vec3 end(EntityDataAccessor<Vector3f> data, int parent, float f, float partialTicks) {
        if (parent >= 0 && this.level().getEntity(parent) instanceof WebLineEntity support && support != this) {
            return support.point(f, partialTicks);
        }
        return new Vec3(this.entityData.get(data));
    }

    public Vec3 a() {
        return this.a(0.0F);
    }

    public Vec3 b() {
        return this.b(0.0F);
    }

    public Vec3 a(float partialTicks) {
        return this.end(DATA_A, this.entityData.get(DATA_PARENT_A), this.entityData.get(DATA_FA), partialTicks);
    }

    public Vec3 b(float partialTicks) {
        return this.end(DATA_B, this.entityData.get(DATA_PARENT_B), this.entityData.get(DATA_FB), partialTicks);
    }

    /** Inclinacion respecto al suelo, en grados. */
    public double slope() {
        Vec3 d = this.b().subtract(this.a());
        return Math.toDegrees(Math.atan2(Math.abs(d.y), d.horizontalDistance()));
    }

    // ------------------------------------------------------------------ hundimiento y rebote

    private long now() {
        return this.level().isClientSide ? clientTicks : this.level().getGameTime();
    }

    /** Cuanto se hunde segun la velocidad de caida (manda) y la altura. */
    public static float depthFor(double fallSpeed, float fallDistance) {
        if (fallSpeed < 0.45D && fallDistance < 1.5F) {
            return 0.0F;
        }
        return (float) Math.min(30.0D, fallSpeed * fallSpeed * 0.9D + fallSpeed * 0.8D + fallDistance * 0.06D);
    }

    /** Como una cuerda de verdad: cede mucho en el centro y casi nada junto a donde esta sujeta. */
    private float limit(float depth, float f) {
        double length = this.a().distanceTo(this.b());
        double toEnd = Math.min(f, 1.0F - f) * length;
        return (float) Math.min(depth, Math.min(Math.max(1.5D, length * 0.9D), Math.max(0.3D, toEnd * 1.1D)));
    }

    private void startHit(float f, float depth) {
        this.hitAt = Math.max(0.03F, Math.min(0.97F, f));
        this.hitDepth = depth;
        this.hitStart = this.now();
    }

    /** En el cliente del que cae: rebota ya, sin esperar al servidor. */
    public void predictImpact(float f, float depth) {
        this.startHit(f, this.limit(depth, f));
        this.predictedAt = clientTicks;
    }

    /** En el servidor: rebota y avisa a los clientes. */
    public void impact(float f, float depth) {
        this.startHit(f, this.limit(depth, f));
        this.entityData.set(DATA_HIT_AT, this.hitAt);
        this.entityData.set(DATA_HIT_DEPTH, this.hitDepth);
        this.entityData.set(DATA_HIT_SEQ, this.entityData.get(DATA_HIT_SEQ) + 1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!this.level().isClientSide) {
            return;
        }
        if (DATA_HIT_SEQ.equals(key) && this.entityData.get(DATA_HIT_SEQ) > 0 && clientTicks - this.predictedAt > 30L) {
            this.startHit(this.entityData.get(DATA_HIT_AT), this.entityData.get(DATA_HIT_DEPTH));
        }
        if (DATA_DYING.equals(key) && this.isDying()) {
            this.dissolveStart = clientTicks;
        }
    }

    public double offset(double f, float partialTicks) {
        if (this.hitStart < 0L || this.hitDepth <= 0.0F) {
            return 0.0D;
        }
        double t = this.now() - this.hitStart + partialTicks;
        double half = this.bounceHalf();
        if (t <= 0.0D || t > half * 6.0D) {
            return 0.0D;
        }
        double at = this.hitAt;
        double shape = Math.sin((f < at ? f / at : (1.0D - f) / (1.0D - at)) * Math.PI / 2.0D);
        return -this.hitDepth * Math.exp(-t / (half * 2.4D)) * Math.sin(t * Math.PI / half) * shape;
    }

    /** Ticks desde el ultimo golpe, o -1. */
    public double bounceAge() {
        return this.hitStart < 0L ? -1.0D : this.now() - this.hitStart;
    }

    /** Ticks que tarda en hundirse y volver a la altura inicial. */
    public double bounceHalf() {
        return 7.0D + this.hitDepth * 0.55D;
    }

    /** Fuerza del lanzamiento de trampolin, o 0 si la caida no fue grande. */
    public double bounceBoost() {
        return this.hitDepth < 2.0F ? 0.0D : Math.min(3.2D, 0.6D + this.hitDepth * 0.14D);
    }

    public int getHolderEntityId() {
        return this.entityData.get(DATA_HOLDER);
    }

    public UUID getHolderId() {
        return this.holder;
    }

    /** El mob queda sujeto a la mano del jugador. */
    public void hold(Player player) {
        this.holder = player.getUUID();
        this.entityData.set(DATA_HOLDER, player.getId());
    }

    /** Engancha el lazo en un punto fijo. */
    public void fix(Vec3 point, WebLineEntity onB, float fb) {
        this.holder = null;
        this.entityData.set(DATA_HOLDER, -1);
        this.entityData.set(DATA_B, point.toVector3f());
        this.blockB = onB == null ? this.supportAt(point) : null;
        if (onB != null) {
            this.parentB = onB.getUUID();
            this.entityData.set(DATA_PARENT_B, onB.getId());
            this.entityData.set(DATA_FB, fb);
        }
        Entity tied = this.tied();
        if (tied != null) {
            this.tetherLength = Math.max(1.0D, chest(tied).distanceTo(point));
        }
    }

    public UUID getMobId() {
        return this.mob;
    }

    public Vec3 point(double f, float partialTicks) {
        return this.a(partialTicks).lerp(this.b(partialTicks), f).add(0.0D, this.offset(f, partialTicks), 0.0D);
    }

    /** true si al hundirse tanto se llega al suelo: entonces el cable no frena la caida. */
    public boolean reachesGround(float f, float depth) {
        Vec3 from = this.a().lerp(this.b(), f).add(0.0D, -0.2D, 0.0D);
        Vec3 to = from.add(0.0D, -this.limit(depth, f) * 0.7D, 0.0D);
        return this.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() != HitResult.Type.MISS;
    }

    // ------------------------------------------------------------------ choques

    /**
     * Posa la entidad encima del cable o la deja al otro lado. Mira todo el recorrido desde "previous", para
     * que no lo atraviese cayendo muy rapido. Devuelve el punto f de apoyo, o -1.
     */
    public double collide(Entity entity, Vec3 previous, boolean riding, boolean climber) {
        if (this.isDying()) {
            return -1.0D;
        }
        boolean walkable = this.slope() <= WALKABLE_DEGREES;
        if (!walkable && climber) {
            return -1.0D;   // los jugadores lo trepan
        }
        Vec3 a = this.a();
        Vec3 b = this.b();
        double reach = entity.getBbWidth() / 2.0D + RADIUS + 0.05D;
        Vec3 pos = entity.position();
        double mx = pos.x - previous.x;
        double mz = pos.z - previous.z;
        double moved = mx * mx + mz * mz;
        int samples = Math.max(2, (int) Math.ceil(a.distanceTo(b) / 0.2D));
        double standF = -1.0D;
        double standY = -Double.MAX_VALUE;
        Vec3 wall = null;
        double wallDistance = Double.MAX_VALUE;
        for (int i = 0; i <= samples; i++) {
            double f = i / (double) samples;
            Vec3 p = this.point(f, 0.0F);
            // Punto del recorrido de este tick mas cercano a este trozo de cable.
            double s = moved < 1.0E-6D ? 1.0D
                    : Math.max(0.0D, Math.min(1.0D, ((p.x - previous.x) * mx + (p.z - previous.z) * mz) / moved));
            boolean onPath = Math.abs(previous.x + mx * s - p.x) <= reach && Math.abs(previous.z + mz * s - p.z) <= reach;
            boolean here = Math.abs(pos.x - p.x) <= reach && Math.abs(pos.z - p.z) <= reach;
            if (!onPath && !here) {
                continue;
            }
            double top = p.y + RADIUS;
            boolean fromAbove = riding ? here && Math.abs(pos.y - top) < 3.5D
                    : previous.y >= top - 0.4D && pos.y <= top + 0.05D;
            // Un mob no se queda encima de un cable pegado al suelo: lo pasa o lo salta.
            boolean hurdle = entity instanceof Mob && this.nearGround(p);
            if (hurdle && top <= pos.y + STEP) {
                continue;
            }
            if (walkable && !hurdle && fromAbove && entity.getDeltaMovement().y <= (riding ? 0.1D : 0.02D)) {
                if (top > standY) {
                    standY = top;
                    standF = f;
                }
            } else if (here && top > pos.y + STEP && p.y - RADIUS < pos.y + entity.getBbHeight()) {
                if (entity instanceof Mob jumper && top <= pos.y + 1.3D) {   // hasta un bloque: lo salta
                    if (jumper.onGround() && moved > 4.0E-4D) {
                        jumper.getJumpControl().jump();
                        double speed = Math.sqrt(moved);
                        jumper.setDeltaMovement(jumper.getDeltaMovement().add(mx / speed * 0.15D, 0.0D,
                                mz / speed * 0.15D));
                    }
                    continue;
                }
                double distance = (pos.x - p.x) * (pos.x - p.x) + (pos.z - p.z) * (pos.z - p.z);
                if (distance < wallDistance) {
                    wallDistance = distance;
                    wall = p;
                }
            } else if (walkable && here && !riding && entity.onGround() && top > pos.y + 0.01D
                    && top <= pos.y + STEP && top > standY && !this.crowded(entity, top)) {
                standY = top;
                standF = f;
            }
        }
        if (standF >= 0.0D) {
            entity.move(MoverType.SELF, new Vec3(0.0D, standY - entity.getY(), 0.0D));   // respeta los bloques
            Vec3 v = entity.getDeltaMovement();
            entity.setDeltaMovement(v.x, 0.0D, v.z);
            entity.setOnGround(true);
            return standF;
        }
        if (wall != null) {
            // Se empuja perpendicular al cable, hacia el lado del que venia.
            Vec3 line = b.subtract(a).multiply(1.0D, 0.0D, 1.0D);
            line = line.lengthSqr() < 1.0E-4D ? Vec3.ZERO : line.normalize();
            Vec3 side = new Vec3(previous.x - wall.x, 0.0D, previous.z - wall.z);
            side = side.subtract(line.scale(side.dot(line)));
            if (side.lengthSqr() < 1.0E-6D) {
                side = new Vec3(-mx, 0.0D, -mz);
                side = side.subtract(line.scale(side.dot(line)));
            }
            side = side.lengthSqr() < 1.0E-8D ? new Vec3(1.0D, 0.0D, 0.0D) : side.normalize();
            double depth = (pos.x - wall.x) * side.x + (pos.z - wall.z) * side.z;
            double push = reach + 0.02D - depth;
            if (push > 0.0D) {
                entity.setPos(entity.getX() + side.x * push, entity.getY(), entity.getZ() + side.z * push);
                Vec3 v = entity.getDeltaMovement();
                double into = v.x * side.x + v.z * side.z;
                if (into < 0.0D) {
                    entity.setDeltaMovement(v.x - side.x * into, v.y, v.z - side.z * into);
                }
            }
        }
        return -1.0D;
    }

    private boolean nearGround(Vec3 p) {
        return this.level().clip(new ClipContext(p.add(0.0D, -0.15D, 0.0D), p.add(0.0D, -2.5D, 0.0D),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
    }

    /** true si otro cable quedaria atravesando el cuerpo al subirse a esa altura. */
    private boolean crowded(Entity entity, double y) {
        double reach = entity.getBbWidth() / 2.0D + RADIUS + 0.15D;
        for (WebLineEntity other : this.level().getEntitiesOfClass(WebLineEntity.class,
                entity.getBoundingBox().inflate(48.0D), c -> c != this && !c.isDying() && !c.isTether())) {
            int samples = Math.max(2, (int) Math.ceil(other.a().distanceTo(other.b()) / 0.2D));
            for (int i = 0; i <= samples; i++) {
                Vec3 p = other.point(i / (double) samples, 0.0F);
                if (Math.abs(entity.getX() - p.x) <= reach && Math.abs(entity.getZ() - p.z) <= reach
                        && p.y > y + 0.25D && p.y < y + entity.getBbHeight()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Apunta las casillas que los mobs deben rodear (las que no pueden saltar). */
    private void updatePaths() {
        LongOpenHashSet next = new LongOpenHashSet();
        if (!this.isDying() && !this.isTether()) {
            Vec3 a = this.a();
            Vec3 b = this.b();
            int samples = Math.max(2, (int) Math.ceil(a.distanceTo(b) / 0.3D));
            for (int i = 0; i <= samples; i++) {
                Vec3 p = a.lerp(b, i / (double) samples);
                var hit = this.level().clip(new ClipContext(p.add(0.0D, -0.15D, 0.0D), p.add(0.0D, -4.0D, 0.0D),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                if (hit.getType() != HitResult.Type.MISS && p.y - hit.getLocation().y > 1.3D) {
                    next.add(BlockPos.asLong((int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z)));
                }
            }
        }
        if (!next.equals(this.cells)) {
            WebPaths.add(this.level(), this.cells, -1);
            WebPaths.add(this.level(), next, 1);
            this.cells.clear();
            this.cells.addAll(next);
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!this.level().isClientSide && !this.cells.isEmpty()) {
            WebPaths.add(this.level(), this.cells, -1);
            this.cells.clear();
        }
        super.remove(reason);
    }

    // ------------------------------------------------------------------ servidor

    /** Este cable y todos los que cuelgan de el (en cadena). */
    public List<WebLineEntity> chain() {
        List<WebLineEntity> found = new ArrayList<>();
        found.add(this);
        if (this.level() instanceof ServerLevel level) {
            List<? extends WebLineEntity> all = level.getEntities(ModEntities.WEB_LINE.get(), c -> !c.isDying());
            for (int i = 0; i < found.size(); i++) {
                UUID id = found.get(i).getUUID();
                for (WebLineEntity other : all) {
                    if (!found.contains(other) && (id.equals(other.parentA) || id.equals(other.parentB))) {
                        found.add(other);
                    }
                }
            }
        }
        return found;
    }

    /** Empieza a deshacerse (y con el, lo que cuelgue). */
    public void dissolve() {
        for (WebLineEntity cable : this.chain()) {
            cable.entityData.set(DATA_DYING, true);
            cable.updatePaths();
        }
    }

    private boolean followParents() {
        ServerLevel level = (ServerLevel) this.level();
        boolean missing = false;
        if (this.parentA != null) {
            if (level.getEntity(this.parentA) instanceof WebLineEntity support) {
                this.entityData.set(DATA_PARENT_A, support.getId());
                this.entityData.set(DATA_A, support.point(this.entityData.get(DATA_FA), 0.0F).toVector3f());
            } else {
                missing = true;
            }
        }
        if (this.parentB != null) {
            if (level.getEntity(this.parentB) instanceof WebLineEntity support) {
                this.entityData.set(DATA_PARENT_B, support.getId());
                this.entityData.set(DATA_B, support.point(this.entityData.get(DATA_FB), 0.0F).toVector3f());
            } else {
                missing = true;
            }
        }
        this.missingParent = missing ? this.missingParent + 1 : 0;
        return this.missingParent < 40;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (this.isDying()) {
            if (++this.dyingTicks > DISSOLVE_TICKS) {
                this.discard();
            }
            return;
        }
        if (++this.age > LIFETIME_TICKS || !this.followParents()
                || this.age % 5 == 0 && (this.lost(this.blockA) || this.lost(this.blockB))) {
            this.dissolve();
            return;
        }
        if (this.age % 20 == 1) {
            this.updatePaths();
        }
        if (this.mob != null) {
            this.tickTether();
            return;
        }
        AABB area = new AABB(this.a(), this.b()).inflate(2.0D, 12.0D, 2.0D);
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, area)) {
            if (entity instanceof Player) {
                continue;   // los jugadores chocan en su propio cliente
            }
            boolean returning = false;
            if (entity instanceof SlimeGodEntity slime) {
                if (slime.getGlovePhase() == SlimeGodEntity.GLOVE_ON) {
                    continue;
                }
                returning = slime.getGlovePhase() == SlimeGodEntity.GLOVE_RETURNING;   // al quitar el guante
            }
            Rider rider = this.riders.get(entity.getId());
            if (rider != null && entity instanceof Mob walker) {
                if (!this.walk(walker, rider, returning)) {
                    this.riders.remove(entity.getId());
                }
                continue;
            }
            Vec3 previous = new Vec3(entity.xo, entity.yo, entity.zo);
            double speed = previous.y - entity.getY();
            float fall = entity.fallDistance;
            double f = this.collide(entity, previous, returning, false);
            if (f < 0.0D) {
                continue;
            }
            float depth = depthFor(speed, fall);
            if (depth > 0.0F) {
                this.impact((float) f, depth);
                if (this.reachesGround((float) f, depth)) {
                    entity.causeFallDamage(fall, 1.0F, this.damageSources().fall());
                }
            }
            entity.resetFallDistance();
            Rider fresh = new Rider();
            fresh.f = f;
            this.riders.put(entity.getId(), fresh);
        }
    }

    /** Un mob sobre el cable: pasea, persigue a su objetivo o sigue a su dueno. false = ya no esta. */
    private boolean walk(Mob mob, Rider rider, boolean still) {
        Vec3 velocity = mob.getDeltaMovement();
        // Un golpe o un salto lo sacan del cable.
        if (this.slope() > WALKABLE_DEGREES || velocity.y > 0.15D || velocity.horizontalDistance() > 0.3D
                || mob.position().distanceTo(this.point(rider.f, 0.0F)) > 3.0D) {
            return false;
        }
        Vec3 a = this.a();
        Vec3 b = this.b();
        double length = Math.max(0.5D, a.distanceTo(b));
        // Persiguiendo a alguien que no esta sobre el cable: salta hacia el si hay suelo a poca altura.
        LivingEntity prey = mob.getTarget();
        if (prey != null && this.level().clip(new ClipContext(mob.position(), mob.position().add(0.0D, -6.0D, 0.0D),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
            Vec3 along = b.subtract(a);
            double f = Math.max(0.0D, Math.min(1.0D, prey.position().subtract(a).dot(along) / along.lengthSqr()));
            Vec3 side = prey.position().subtract(a.lerp(b, f)).multiply(1.0D, 0.0D, 1.0D);
            if (side.length() > 0.8D) {
                mob.move(MoverType.SELF, side.normalize().scale(0.9D).add(0.0D, 0.35D, 0.0D));
                return false;
            }
        }
        double speed = mob instanceof SlimeGodEntity ? 0.14D : 0.07D;
        Entity goal = mob.getTarget();
        if (goal == null && mob instanceof TamableAnimal pet && pet.getOwner() != null
                && pet.getOwner().distanceTo(mob) > 2.5F) {
            goal = pet.getOwner();
        }
        if (goal == null && mob instanceof Animal animal) {   // le ensenan su comida
            Player tempter = this.level().getNearestPlayer(mob, 12.0D);
            if (tempter != null && (animal.isFood(tempter.getMainHandItem())
                    || animal.isFood(tempter.getOffhandItem()))) {
                goal = tempter;
            }
        }
        if (goal != null) {
            Vec3 along = b.subtract(a);
            double target = Math.max(0.0D, Math.min(1.0D, goal.position().subtract(a).dot(along) / along.lengthSqr()));
            rider.direction = Math.abs(target - rider.f) * length < 0.5D ? 0 : target > rider.f ? 1 : -1;
        } else if (--rider.timer <= 0) {
            rider.timer = 30 + mob.getRandom().nextInt(70);
            rider.direction = mob.getRandom().nextInt(3) - 1;
        }
        if (still || mob.isNoAi()) {
            rider.direction = 0;
        }
        double next = rider.f + rider.direction * speed / length;
        if (next < 0.0D || next > 1.0D) {
            Vec3 end = next < 0.0D ? a : b;
            if (goal != null && this.nearGround(end.add(0.0D, 0.1D, 0.0D))) {   // hay suelo: se baja
                Vec3 out = b.subtract(a).scale(rider.direction).multiply(1.0D, 0.0D, 1.0D).normalize();
                mob.move(MoverType.SELF, out.scale(0.9D).add(0.0D, 0.3D, 0.0D));
                return false;
            }
            rider.direction = -rider.direction;
            next = rider.f;
        }
        rider.f = next;
        Vec3 point = this.point(rider.f, 0.0F);
        Vec3 to = new Vec3(point.x, point.y + RADIUS, point.z).subtract(mob.position());
        mob.move(MoverType.SELF, to);
        mob.setDeltaMovement(0.0D, 0.0D, 0.0D);
        mob.setOnGround(true);
        mob.resetFallDistance();
        mob.getNavigation().stop();
        if (rider.direction != 0) {
            Vec3 heading = b.subtract(a).scale(rider.direction);
            float yaw = (float) Math.toDegrees(Math.atan2(-heading.x, heading.z));
            mob.setYRot(yaw);
            mob.yBodyRot = yaw;
            mob.yHeadRot = yaw;
        }
        return true;
    }

    /** Mob atado: cae y se balancea como un pendulo de verdad, y se va parando. */
    private void tickTether() {
        Entity entity = ((ServerLevel) this.level()).getEntity(this.mob);
        if (!(entity instanceof Mob tied) || !tied.isAlive()) {
            if (this.age > 40) {
                this.dissolve();
            }
            return;
        }
        this.entityData.set(DATA_MOB, tied.getId());
        this.entityData.set(DATA_A, chest(tied).toVector3f());
        Vec3 anchor = this.b();
        if (this.holder != null) {
            Player player = this.level().getPlayerByUUID(this.holder);
            if (player == null || !com.slimegod.manager.CableManager.wearsGlove(player)) {
                if (player != null) {
                    com.slimegod.manager.CableManager.refund(player, this.cost);
                }
                this.dissolve();
                return;
            }
            anchor = player.position().add(0.0D, 1.0D, 0.0D);
            this.entityData.set(DATA_B, anchor.toVector3f());
            this.tetherLength = Math.max(3.0D, this.tetherLength - 0.15D);   // lo vas acercando
        }
        Vec3 out = chest(tied).subtract(anchor);
        double distance = out.length();
        if (distance < this.tetherLength) {
            return;   // cuerda floja: cae como cualquiera
        }
        Vec3 direction = out.scale(1.0D / distance);
        Vec3 velocity = tied.getDeltaMovement();
        if (!tied.onGround()) {
            velocity = new Vec3(velocity.x / 0.91D, velocity.y, velocity.z / 0.91D);
        }
        double outward = velocity.dot(direction);
        if (outward > 0.0D) {
            double before = velocity.length();
            velocity = velocity.subtract(direction.scale(outward));
            double tangent = velocity.length();
            if (tangent > 0.15D) {
                velocity = velocity.scale(Math.min(before, tangent + outward * 0.5D) / tangent);
            }
        }
        velocity = velocity.subtract(direction.scale(Math.min(0.6D, (distance - this.tetherLength) * 0.25D)));
        if (!tied.onGround()) {
            velocity = velocity.scale(velocity.length() > 0.35D ? 0.995D : 0.9D);
            tied.resetFallDistance();
        }
        if (tied.onGround() && distance - this.tetherLength > 0.4D) {   // arrastrado: saltito para salvar escalones
            velocity = new Vec3(velocity.x, Math.max(velocity.y, 0.22D), velocity.z);
            tied.getNavigation().stop();
        }
        tied.setDeltaMovement(velocity);
        tied.hasImpulse = true;
        tied.hurtMarked = true;
    }

    // ------------------------------------------------------------------ dibujo y guardado

    /** Cliente: ticks desde que empezo a deshacerse, o -1. */
    public float dissolveTime(float partialTicks) {
        return this.dissolveStart < 0L ? -1.0F : Math.max(0.0F, clientTicks - this.dissolveStart + partialTicks);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return new AABB(this.a(), this.b()).inflate(16.0D);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 16384.0D;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        Vec3 a = new Vec3(this.entityData.get(DATA_A));
        Vec3 b = new Vec3(this.entityData.get(DATA_B));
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
        tag.putFloat("Fa", this.entityData.get(DATA_FA));
        tag.putFloat("Fb", this.entityData.get(DATA_FB));
        if (this.blockA != null) {
            tag.putLong("BlockA", this.blockA.asLong());
        }
        if (this.blockB != null) {
            tag.putLong("BlockB", this.blockB.asLong());
        }
        if (this.owner != null) {
            tag.putUUID("Owner", this.owner);
        }
        if (this.mob != null) {
            tag.putUUID("Mob", this.mob);
        }
        if (this.parentA != null) {
            tag.putUUID("ParentA", this.parentA);
        }
        if (this.parentB != null) {
            tag.putUUID("ParentB", this.parentB);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_A, new Vec3(tag.getDouble("Ax"), tag.getDouble("Ay"), tag.getDouble("Az"))
                .toVector3f());
        this.entityData.set(DATA_B, new Vec3(tag.getDouble("Bx"), tag.getDouble("By"), tag.getDouble("Bz"))
                .toVector3f());
        this.entityData.set(DATA_COLOR, tag.getInt("Color"));
        this.entityData.set(DATA_FA, tag.getFloat("Fa"));
        this.entityData.set(DATA_FB, tag.getFloat("Fb"));
        this.cost = tag.getFloat("Cost");
        this.blockA = tag.contains("BlockA") ? BlockPos.of(tag.getLong("BlockA")) : null;
        this.blockB = tag.contains("BlockB") ? BlockPos.of(tag.getLong("BlockB")) : null;
        this.age = tag.getInt("Age");
        this.tetherLength = tag.getDouble("Length");
        this.owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        this.mob = tag.hasUUID("Mob") ? tag.getUUID("Mob") : null;
        this.parentA = tag.hasUUID("ParentA") ? tag.getUUID("ParentA") : null;
        this.parentB = tag.hasUUID("ParentB") ? tag.getUUID("ParentB") : null;
    }
}
