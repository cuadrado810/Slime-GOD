package com.slimegod.entity;

import com.slimegod.entity.appearance.PetColors;
import com.slimegod.entity.appearance.SlimeExpression;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/**
 * La mascota slime.
 *
 * Esta clase solo contiene lo basico de la entidad. Los sistemas futuros
 * (necesidades, habilidades, regeneracion...) iran en el paquete "pet"
 * para no convertir esta clase en un archivo gigante.
 */
public class SlimeGodEntity extends TamableAnimal {

    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.INT);

    /** true mientras el slime va subido sobre la cabeza de su dueno. */
    private static final EntityDataAccessor<Boolean> DATA_PERCHED =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.BOOLEAN);

    public SlimeGodEntity(EntityType<? extends SlimeGodEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                // Sube escalones de 1 bloque deslizandose, sin saltar.
                .add(Attributes.STEP_HEIGHT, 1.0D);
    }

    // ------------------------------------------------------------------
    // IA basica
    // ------------------------------------------------------------------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // Igual que un lobo: te sigue y, si te alejas mucho (12+ bloques), se teletransporta a ti.
        this.goalSelector.addGoal(1, new FollowOwnerGoal(this, 1.3D, 5.0F, 2.0F));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.6D));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    // ------------------------------------------------------------------
    // Datos sincronizados y guardado
    // ------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COLOR, PetColors.DEFAULT_COLOR);
        builder.define(DATA_PERCHED, false);
    }

    public int getColor() {
        return this.entityData.get(DATA_COLOR);
    }

    /** true si el slime no ha sido teñido (usa su aspecto original en color). */
    public boolean isUndyed() {
        return PetColors.isDefault(this.getColor());
    }

    public void setColor(int rgb) {
        this.entityData.set(DATA_COLOR, rgb & 0xFFFFFF);
    }

    /**
     * Expresion que muestra el slime. De momento siempre neutral;
     * en la Fase 2 dependera de sus necesidades y su estado de animo.
     */
    public SlimeExpression getExpression() {
        return SlimeExpression.NEUTRAL;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("SlimeColor", this.getColor());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SlimeColor")) {
            this.setColor(tag.getInt("SlimeColor"));
        }
    }

    // ------------------------------------------------------------------
    // Interaccion: tintes y cubo de agua
    // ------------------------------------------------------------------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // Shift + clic derecho con la mano vacia: el slime se sube a la cabeza de su dueno.
        if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && player.isShiftKeyDown() && this.isOwnedBy(player)) {
            if (this.isPerched()) {
                return InteractionResult.PASS;
            }
            if (!this.level().isClientSide && player instanceof ServerPlayer serverPlayer) {
                if (this.startPerch(serverPlayer)) {
                    this.playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.8F, 1.2F);
                } else {
                    player.displayClientMessage(Component.translatable("message.slimegod.perch.failed"), true);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // Cubo de agua: lava el tinte y devuelve el slime a su color base.
        if (stack.is(Items.WATER_BUCKET) && this.isOwnedBy(player)) {
            if (this.isUndyed()) {
                return InteractionResult.PASS;
            }
            if (!this.level().isClientSide) {
                this.setColor(PetColors.DEFAULT_COLOR);
                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.SPLASH,
                            this.getX(), this.getY() + 0.3D, this.getZ(), 20, 0.3D, 0.2D, 0.3D, 0.05D);
                }
                this.playSound(SoundEvents.BUCKET_EMPTY, 0.6F, 1.3F);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (stack.getItem() instanceof DyeItem dye && this.isOwnedBy(player)) {
            int newColor = PetColors.rgb(dye.getDyeColor());
            if (newColor == this.getColor()) {
                return InteractionResult.PASS;
            }
            if (!this.level().isClientSide) {
                this.setColor(newColor);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            this.getX(), this.getY() + 0.3D, this.getZ(), 8, 0.25D, 0.2D, 0.25D, 0.02D);
                }
                this.playSound(SoundEvents.SLIME_SQUISH, 0.8F, 1.3F);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    // ------------------------------------------------------------------
    // Proteccion provisional (Fase 1)
    // ------------------------------------------------------------------

    /**
     * PROVISIONAL: hasta la Fase 3 (derrota y regeneracion) el slime es totalmente
     * inmune al dano, para que nunca se pierda la mascota mientras probamos.
     * Solo el comando /kill puede eliminarlo (util para pruebas).
     */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        // Encima de la cabeza del dueno no le afectan los bloques (asfixia) ni el agua (ahogo).
        // Esta regla es DEFINITIVA: se mantiene cuando se quite la inmunidad provisional de abajo.
        if (this.isPerched()
                && (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypes.CRAMMING))) {
            return true;
        }
        if (source.is(DamageTypes.GENERIC_KILL)) {
            return super.isInvulnerableTo(source);
        }
        return true; // PROVISIONAL (Fase 3 la quitara)
    }

    @Override
    public void tick() {
        // Encima de la cabeza se puede construir "a traves" del slime (no bloquea la colocacion de bloques).
        this.blocksBuilding = !this.isPerched();

        super.tick();

        // Mientras va en la cabeza: no se mueve por su cuenta y mira hacia donde mira el cuerpo de su dueno.
        if (this.isPerched()) {
            if (this.getVehicle() instanceof Player vehicle) {
                this.setYRot(vehicle.yBodyRot);
                this.yBodyRot = vehicle.yBodyRot;
                this.setYHeadRot(vehicle.yBodyRot);
                this.getNavigation().stop();
            } else if (!this.level().isClientSide) {
                // Perdio su soporte (el dueno murio, se desconecto, cambio de dimension...): vuelve al suelo.
                this.entityData.set(DATA_PERCHED, false);
            }
        }

        // Si cayera al vacio, vuelve junto a su dueno.
        if (!this.level().isClientSide && this.getY() < this.level().getMinBuildHeight() - 32) {
            LivingEntity owner = this.getOwner();
            if (owner != null) {
                this.moveTo(owner.getX(), owner.getY(), owner.getZ(), this.getYRot(), this.getXRot());
                this.setDeltaMovement(0.0D, 0.0D, 0.0D);
                this.fallDistance = 0.0F;
            }
        }
    }

    // ------------------------------------------------------------------
    // Detalles de comportamiento
    // ------------------------------------------------------------------

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        return null; // No se reproduce.
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false; // La comida se definira en la Fase 2 (necesidades).
    }

    /** Se desliza: sin sonido de pasos. */
    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SLIME_HURT_SMALL;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SLIME_DEATH_SMALL;
    }

    // ------------------------------------------------------------------
    // Encima de la cabeza
    // ------------------------------------------------------------------

    public boolean isPerched() {
        return this.entityData.get(DATA_PERCHED);
    }

    /** Sube el slime a la cabeza de su dueno. Devuelve false si no se ha podido. */
    public boolean startPerch(ServerPlayer player) {
        if (!this.isOwnedBy(player) || this.isPerched()) {
            return false;
        }
        this.getNavigation().stop();
        if (!this.startRiding(player, true)) {
            return false;
        }
        this.entityData.set(DATA_PERCHED, true);
        // El propio jugador tambien debe enterarse de que lleva un pasajero.
        player.connection.send(new ClientboundSetPassengersPacket(player));
        return true;
    }

    /** Baja el slime de la cabeza y lo deja junto a su dueno. */
    public void stopPerch() {
        Entity vehicle = this.getVehicle();
        this.stopRiding();
        this.entityData.set(DATA_PERCHED, false);
        if (vehicle instanceof ServerPlayer player) {
            this.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
            this.setDeltaMovement(0.0D, 0.0D, 0.0D);
            player.connection.send(new ClientboundSetPassengersPacket(player));
        }
    }

    /** El slime de este jugador que va en su cabeza, o null. */
    public static SlimeGodEntity findPerchedSlime(Player player) {
        for (Entity passenger : player.getPassengers()) {
            if (passenger instanceof SlimeGodEntity slime
                    && slime.isPerched()
                    && player.getUUID().equals(slime.getOwnerUUID())) {
                return slime;
            }
        }
        return null;
    }

    // Mientras va en la cabeza no se le puede golpear, tocar, empujar ni chocar con el.
    @Override
    public boolean isPickable() {
        return !this.isPerched() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return !this.isPerched() && super.isPushable();
    }

    @Override
    public boolean canBeCollidedWith() {
        return !this.isPerched() && super.canBeCollidedWith();
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    /** Busca el slime cargado de un jugador en todas las dimensiones. */
    public static SlimeGodEntity findOwnedSlime(MinecraftServer server, UUID ownerId) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof SlimeGodEntity slime
                        && slime.isAlive()
                        && ownerId.equals(slime.getOwnerUUID())) {
                    return slime;
                }
            }
        }
        return null;
    }
}
