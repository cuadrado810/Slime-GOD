package com.slimegod.entity;

import org.joml.Vector3f;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import com.slimegod.entity.appearance.PetColors;
import com.slimegod.entity.appearance.SlimeExpression;
import com.slimegod.manager.SlimeManager;
import com.slimegod.skill.SlimeSkill;
import com.slimegod.network.OpenSlimeScreenPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import com.slimegod.pet.needs.PetNeeds;
import com.slimegod.pet.play.FetchBallGoal;
import com.slimegod.pet.regeneration.Regeneration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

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

    /** Expresion que muestra el slime (ordinal de SlimeExpression); la decide el servidor. */
    private static final EntityDataAccessor<Integer> DATA_EXPRESSION =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.INT);

    /** Hora de juego en que lo derrotaron (-1 = no esta derrotado). Lo usa tambien el cliente para animar. */
    private static final EntityDataAccessor<Long> DATA_DEFEAT_START =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.LONG);

    /** Hambre y afecto (0-100), copiados al cliente para la interfaz. */
    private static final EntityDataAccessor<Float> DATA_HUNGER =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AFFECTION =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.FLOAT);

    /** Color del nucleo (-1 = morado original) y cara fija (-1 = automatica). */
    private static final EntityDataAccessor<Integer> DATA_CORE =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FACE =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.INT);
    /** Habilidades aprendidas: un bit por cada SlimeSkill. */
    private static final EntityDataAccessor<Integer> DATA_SKILLS =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.INT);
    // ---- Asimilacion: fase, momento en que empezo la fase y arma que se esta tragando (para animar) ----
    public static final int ASSIM_NONE = 0, ASSIM_WAITING = 1, ASSIM_PULLING = 2, ASSIM_CALMING = 3;
    public static final int ASSIM_WAIT_TICKS = 200, ASSIM_PULL_TICKS = 24, ASSIM_CALM_TICKS = 20;
    private static final EntityDataAccessor<Integer> DATA_ASSIM =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_ASSIM_START =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<ItemStack> DATA_ASSIM_ITEM =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.ITEM_STACK);
    /** Armas asimiladas: {items:[...], active:n}. La activa es la que el slime tiene en la mano. */
    private static final EntityDataAccessor<CompoundTag> DATA_MEMORIES =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Cascos asimilados, con el mismo formato que las armas. El activo es el que lleva puesto. */
    private static final EntityDataAccessor<CompoundTag> DATA_HELMETS =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Que se esta asimilando (y que tipo de memorias). */
    public static final int KIND_WEAPON = 0, KIND_HELMET = 1;
    private static final EntityDataAccessor<Integer> DATA_ASSIM_KIND =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.INT);
    /** Ajuste: si se dibuja la armadura que lleva. */
    private static final EntityDataAccessor<Boolean> DATA_SHOW_ARMOR =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.BOOLEAN);
    /** El casco cubre todo el slime: su armadura y dureza se multiplican por 4. */
    private static final ResourceLocation COVERAGE = ResourceLocation.fromNamespaceAndPath("slimegod", "helmet_coverage");
    /** Hacia donde sale despedido al ser derrotado (angulo en el mundo), o NO_BLAST si no hubo golpe. */
    private static final EntityDataAccessor<Float> DATA_BLAST =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.FLOAT);
    public static final float NO_BLAST = 1000.0F;
    /** Fuerza con la que salen los cubitos, y giro fijo del cuerpo mientras esta derrotado. */
    private static final EntityDataAccessor<Float> DATA_FORCE =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DEFEAT_YAW =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.FLOAT);
    private static final float FORCE_SOFT = 1.0F, FORCE_HIT = 2.0F, FORCE_EXPLOSION = 3.5F;
    // ---- Modo guante (lanza telababa). No se guarda: al volver a entrar el slime esta normal. ----
    public static final int GLOVE_NONE = 0, GLOVE_ON = 1, GLOVE_RETURNING = 2;
    public static final int GLOVE_GATHER_TICKS = 24, GLOVE_RETURN_TICKS = 18, GLOVE_HOLD_TICKS = 20;
    private static final EntityDataAccessor<Integer> DATA_GLOVE =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_GLOVE_START =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.LONG);
    /** Punto donde esta enganchado el cable (si DATA_WEB es true) y momento en que se lanzo. */
    private static final EntityDataAccessor<Boolean> DATA_WEB =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3f> DATA_WEB_POS =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Long> DATA_WEB_START =
            SynchedEntityData.defineId(SlimeGodEntity.class, EntityDataSerializers.LONG);
    private long holdStart, lastHold;
    /** Casilla de la barra con la que se activo el guante. */
    private int gloveSlot;
    private double lastOwnerY;
    /** Requisito ya cobrado cuya animacion falta por mostrar (al cerrar la interfaz). */
    private ItemStack pendingAbsorb = ItemStack.EMPTY;
    /** Con estos usos o menos, un arma es demasiado fragil para asimilarla. */
    private static final int FRAGILE_USES = 5;
    private static final TagKey<Item> MELEE_WEAPONS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "tools/melee_weapon"));
    /** Momento del juego a partir del cual puede volver a golpear. */
    private long nextAttackTime;
    /** Hasta este momento del juego se queda quieto porque su dueno esta mirando la interfaz. */
    private long stillUntil;

    /** Solo cliente: {color, nucleo, cara} que se estan probando en la pantalla de personalizacion. */
    private int[] preview;

    /** Velocidades segun el hambre (PROVISIONAL: "con hambre es menos activo"). */
    private static final double SPEED_NORMAL = 0.30D;
    private static final double SPEED_HUNGRY = 0.21D;
    private static final double SPEED_STARVING = 0.15D;

    private final PetNeeds needs = new PetNeeds();
    /** Orientacion fija mientras esta derrotado (para que no gire y los cubitos caigan donde se calculo). */
    private float frozenYaw;
    private boolean yawFrozen;
    /** La pelota que lleva en este momento, si esta jugando. */
    private ItemStack carriedBall = ItemStack.EMPTY;
    /** La ultima pelota que dejo el: la ignora hasta que se recoja, para no repetir el juego sin parar. */
    private UUID ignoredBall;
    /** Reaccion temporal (por ejemplo contento tras comer). */
    private int reactionTicks;
    private SlimeExpression reaction = SlimeExpression.NEUTRAL;

    public SlimeGodEntity(EntityType<? extends SlimeGodEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);   // lo asimilado nunca se cae solo
        this.setDropChance(EquipmentSlot.HEAD, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                // Sube escalones de 1 bloque deslizandose, sin saltar.
                .add(Attributes.STEP_HEIGHT, 1.0D)
                // Sin arma pega flojo; con arma asimilada se suman el dano y la velocidad del arma.
                .add(Attributes.ATTACK_DAMAGE, 1.0D)
                .add(Attributes.ATTACK_SPEED, 4.0D);
    }

    // ------------------------------------------------------------------
    // IA basica
    // ------------------------------------------------------------------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // Igual que un lobo: te sigue y, si te alejas mucho (12+ bloques), se teletransporta a ti.
        this.goalSelector.addGoal(1, new FightGoal());
        this.goalSelector.addGoal(1, new FetchBallGoal(this));
        // Pelea como un perro: ataca lo que ataca su dueno, lo que ataca a su dueno y lo que le pega a el.
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return SlimeGodEntity.this.canFight() && super.canUse();
            }
        });
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this) {
            @Override
            public boolean canUse() {
                return SlimeGodEntity.this.canFight() && super.canUse();
            }
        });
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return SlimeGodEntity.this.canFight() && super.canUse();
            }
        });
        this.goalSelector.addGoal(2, new FollowOwnerGoal(this, 1.3D, 5.0F, 2.0F));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.6D));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    // ------------------------------------------------------------------
    // Datos sincronizados y guardado
    // ------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COLOR, PetColors.DEFAULT_COLOR);
        builder.define(DATA_EXPRESSION, 0);
        builder.define(DATA_CORE, -1);
        builder.define(DATA_FACE, -1);
        builder.define(DATA_SKILLS, 0);
        builder.define(DATA_ASSIM, ASSIM_NONE);
        builder.define(DATA_ASSIM_START, 0L);
        builder.define(DATA_ASSIM_ITEM, ItemStack.EMPTY);
        builder.define(DATA_MEMORIES, new CompoundTag());
        builder.define(DATA_HELMETS, new CompoundTag());
        builder.define(DATA_ASSIM_KIND, KIND_WEAPON);
        builder.define(DATA_SHOW_ARMOR, true);
        builder.define(DATA_BLAST, NO_BLAST);
        builder.define(DATA_GLOVE, GLOVE_NONE);
        builder.define(DATA_GLOVE_START, 0L);
        builder.define(DATA_WEB, false);
        builder.define(DATA_WEB_POS, new Vector3f());
        builder.define(DATA_WEB_START, 0L);
        builder.define(DATA_FORCE, FORCE_SOFT);
        builder.define(DATA_DEFEAT_YAW, 0.0F);
        builder.define(DATA_DEFEAT_START, -1L);
        builder.define(DATA_HUNGER, PetNeeds.START_HUNGER);
        builder.define(DATA_AFFECTION, PetNeeds.START_AFFECTION);
    }

    public int getColor() {
        return this.preview != null ? this.preview[0] : this.entityData.get(DATA_COLOR);
    }

    public int getCoreColor() {
        return this.preview != null ? this.preview[1] : this.entityData.get(DATA_CORE);
    }

    public int getFace() {
        return this.preview != null ? this.preview[2] : this.entityData.get(DATA_FACE);
    }

    public void setCoreColor(int rgb) {
        this.entityData.set(DATA_CORE, rgb < 0 ? -1 : rgb & 0xFFFFFF);
    }

    public void setFace(int face) {
        this.entityData.set(DATA_FACE, face >= 0 && face < SlimeExpression.values().length ? face : -1);
    }

    public boolean hasSkill(SlimeSkill skill) {
        return (this.entityData.get(DATA_SKILLS) & (1 << skill.ordinal())) != 0;
    }

    public void learnSkill(SlimeSkill skill) {
        this.entityData.set(DATA_SKILLS, this.entityData.get(DATA_SKILLS) | (1 << skill.ordinal()));
    }

    public void setSkills(int bits) {
        this.entityData.set(DATA_SKILLS, bits);
    }

    public void setPreview(int[] values) {
        this.preview = values;
    }

    /** true si el slime no ha sido teñido (usa su aspecto original en color). */
    public boolean isUndyed() {
        return PetColors.isDefault(this.getColor());
    }

    public void setColor(int rgb) {
        this.entityData.set(DATA_COLOR, rgb & 0xFFFFFF);
    }

    /** Expresion que muestra el slime (la decide el servidor segun sus necesidades y reacciones). */
    public SlimeExpression getExpression() {
        SlimeExpression[] all = SlimeExpression.values();
        int face = this.getFace();
        int index = face >= 0 ? face : this.entityData.get(DATA_EXPRESSION);
        return index >= 0 && index < all.length ? all[index] : SlimeExpression.NEUTRAL;
    }

    public PetNeeds getNeeds() {
        return this.needs;
    }

    /** Hambre que ve el cliente (se actualiza cada medio segundo). */
    public float getSyncedHunger() {
        return this.entityData.get(DATA_HUNGER);
    }

    public float getSyncedAffection() {
        return this.entityData.get(DATA_AFFECTION);
    }

    /** Reaccion temporal: muestra esa expresion durante unos ticks. */
    public void react(SlimeExpression expression, int ticks) {
        this.reaction = expression;
        this.reactionTicks = ticks;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("SlimeColor", this.getColor());
        tag.putInt("SlimeCore", this.entityData.get(DATA_CORE));
        tag.putInt("SlimeFace", this.entityData.get(DATA_FACE));
        tag.putInt("SlimeSkills", this.entityData.get(DATA_SKILLS));
        tag.put("SlimeMemories", this.entityData.get(DATA_MEMORIES).copy());
        tag.put("SlimeHelmets", this.entityData.get(DATA_HELMETS).copy());
        tag.putBoolean("SlimeShowArmor", this.isArmorShown());
        this.needs.save(tag);
        tag.putLong("DefeatStart", this.entityData.get(DATA_DEFEAT_START));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SlimeColor")) {
            this.setColor(tag.getInt("SlimeColor"));
        }
        if (tag.contains("SlimeCore")) {
            this.setCoreColor(tag.getInt("SlimeCore"));
        }
        if (tag.contains("SlimeFace")) {
            this.setFace(tag.getInt("SlimeFace"));
        }
        this.setSkills(tag.getInt("SlimeSkills"));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        this.setDropChance(EquipmentSlot.HEAD, 0.0F);
        if (tag.contains("SlimeShowArmor")) {
            this.setArmorShown(tag.getBoolean("SlimeShowArmor"));
        }
        if (tag.contains("SlimeHelmets")) {
            this.loadMemories(KIND_HELMET, tag.getCompound("SlimeHelmets"));
        }
        if (tag.contains("SlimeMemories")) {
            this.loadMemories(KIND_WEAPON, tag.getCompound("SlimeMemories"));
        }
        // Slimes de la version anterior: el arma que ya tenian pasa a ser su primera memoria.
        if (this.getMemories(KIND_WEAPON).isEmpty() && !this.getMainHandItem().isEmpty()) {
            this.addMemory(KIND_WEAPON, this.getMainHandItem().copy());
        }
        this.needs.load(tag);
        if (tag.contains("DefeatStart")) {
            this.entityData.set(DATA_DEFEAT_START, tag.getLong("DefeatStart"));
        }
    }

    // ------------------------------------------------------------------
    // Interaccion: gorro, interfaz y comida
    // ------------------------------------------------------------------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // Mientras se recupera: clic derecho sobre el nucleo = cuanto falta para que reaparezca.
        if (this.isDefeated()) {
            if (!this.level().isClientSide) {
                long remaining = Regeneration.TOTAL_TICKS
                        - (this.level().getGameTime() - this.entityData.get(DATA_DEFEAT_START));
                player.displayClientMessage(Component.translatable("message.slimegod.core.remaining",
                        Math.max(1L, (remaining + 19L) / 20L)), true);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // Lanza telababa: dejar pulsado el clic derecho (mano vacia, sin agacharse) 2 segundos.
        if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && !player.isShiftKeyDown()
                && this.isOwnedBy(player) && this.hasSkill(SlimeSkill.WEB_SHOOTER)
                && this.getAssimPhase() == ASSIM_NONE && this.getGlovePhase() == GLOVE_NONE) {
            if (player instanceof ServerPlayer serverPlayer) {
                this.holdForGlove(serverPlayer);
            }
            return InteractionResult.CONSUME;
        }

        // Modo asimilacion: clic derecho del dueno con un arma cuerpo a cuerpo.
        if (this.getAssimPhase() == ASSIM_WAITING && this.isOwnedBy(player) && this.acceptsForAssim(stack)) {
            if (!this.level().isClientSide) {
                if (isTooFragile(stack)) {
                    player.displayClientMessage(Component.translatable(isHelmet(stack)
                            ? "message.slimegod.assim.fragile_helmet" : "message.slimegod.assim.fragile"), true);
                } else {
                    this.assimilate(player, stack);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // Shift + clic derecho con la mano vacia: el slime se pone como un gorro en la cabeza de su dueno.
        if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && player.isShiftKeyDown() && this.isOwnedBy(player)) {
            if (!this.level().isClientSide && player instanceof ServerPlayer serverPlayer) {
                SlimeManager.putOnHead(serverPlayer, this);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // Shift + clic derecho con un palo: abre la interfaz del slime.
        if (stack.is(Items.STICK) && player.isShiftKeyDown() && this.isOwnedBy(player)) {
            if (player instanceof ServerPlayer serverPlayer) {
                this.holdStill();
                PacketDistributor.sendToPlayer(serverPlayer, new OpenSlimeScreenPayload(this.getId()));
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // Comida: cualquier comida de Minecraft. El slime se la come y se le quita el hambre.
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null && this.isOwnedBy(player)) {
            if (this.needs.isFull() && this.getHealth() >= this.getMaxHealth()) {
                if (!this.level().isClientSide) {
                    player.displayClientMessage(Component.translatable("message.slimegod.feed.full"), true);
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
            if (!this.level().isClientSide) {
                ItemStack remainder = stack.getCraftingRemainingItem();
                this.needs.feed(food.nutrition());
                this.heal(food.nutrition() * Regeneration.FOOD_HEAL_PER_NUTRITION);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                    if (!remainder.isEmpty() && !player.addItem(remainder)) {
                        player.drop(remainder, false);
                    }
                }
                this.react(SlimeExpression.HAPPY, 60);
                this.refreshExpression();
                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            this.getX(), this.getY() + 0.3D, this.getZ(), 6, 0.25D, 0.2D, 0.25D, 0.02D);
                }
                this.playSound(SoundEvents.GENERIC_EAT, 0.8F, 1.2F);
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
        if (source.is(DamageTypes.GENERIC_KILL)) {
            return super.isInvulnerableTo(source);   // /kill lo elimina de verdad (util para pruebas)
        }
        // Es inmune al ahogamiento (decision del usuario) y, mientras se recupera, a todo.
        if (source.is(DamageTypes.DROWN) || this.isDefeated() || this.getGlovePhase() != GLOVE_NONE) {
            return true;
        }
        return super.isInvulnerableTo(source);
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide) {
            if (!this.isTame() && this.getOwnerUUID() != null) {
                this.setTame(true, false);   // los objetivos "de lobo" exigen que este domesticado
            }
            this.tickAssimilation();
            this.tickGlove();
            if (!this.pendingAbsorb.isEmpty() && this.getAssimPhase() == ASSIM_NONE
                    && this.getGlovePhase() == GLOVE_NONE && this.level().getGameTime() >= this.stillUntil) {
                this.entityData.set(DATA_ASSIM_ITEM, this.pendingAbsorb);
                this.pendingAbsorb = ItemStack.EMPTY;
                this.setAssimPhase(ASSIM_PULLING);
                this.playSound(SoundEvents.SLIME_SQUISH, 1.0F, 0.7F);
            }
            this.updateCoverage(Attributes.ARMOR);
            this.updateCoverage(Attributes.ARMOR_TOUGHNESS);
        }

        // Servidor: cada segundo comprueba que sea EL slime activo de su dueno (si no, es un duplicado
        // antiguo que se autodestruye) y cada 5 s guarda una copia de su estado.
        if (!this.level().isClientSide && this.tickCount % 20 == 3) {
            SlimeManager.verify(this);
        }

        // Derrotado: no gira ni se desliza (si no, los cubitos caerian en sitios distintos de los calculados).
        if (this.isDefeated()) {
            if (!this.yawFrozen) {
                this.frozenYaw = this.yBodyRot;
                this.yawFrozen = true;
            }
            if (this.level().isClientSide) {
                this.frozenYaw = this.getDefeatYaw();   // el mismo giro que usa el servidor
            } else {
                this.entityData.set(DATA_DEFEAT_YAW, this.frozenYaw);
            }
            this.yBodyRot = this.frozenYaw;
            this.yBodyRotO = this.frozenYaw;
            this.setYRot(this.frozenYaw);
            this.yRotO = this.frozenYaw;
            this.yHeadRot = this.frozenYaw;
            this.yHeadRotO = this.frozenYaw;
            if (!this.level().isClientSide) {
                this.setDeltaMovement(0.0D, Math.min(0.0D, this.getDeltaMovement().y), 0.0D);   // sin saltos por la explosion
            }
        } else {
            this.yawFrozen = false;
        }

        // Servidor: las necesidades pasan con el tiempo y deciden la expresion y la energia.
        if (!this.level().isClientSide) {
            this.updateDefeatState();
            if (!this.isDefeated()) {
                this.needs.tick();
                if (this.tickCount % Regeneration.HEAL_INTERVAL_TICKS == 0) {
                    this.heal(1.0F);
                }
            }
            if (this.tickCount % 10 == 0) {
                this.entityData.set(DATA_HUNGER, this.needs.getHunger());
                this.entityData.set(DATA_AFFECTION, this.needs.getAffection());
            }
            if (this.reactionTicks > 0) {
                this.reactionTicks--;
            }
            if (this.tickCount % 10 == 0) {
                this.refreshExpression();
            }
            if (this.tickCount % 40 == 0) {
                this.applyHungerEffects();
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
    // Necesidades: expresion y efectos (valores PROVISIONALES, ajustables)
    // ------------------------------------------------------------------

    /** Decide la cara: reaccion reciente > con hambre (sin energia) > mucho afecto > normal. */
    private void refreshExpression() {
        SlimeExpression expression;
        if (this.reactionTicks > 0) {
            expression = this.reaction;
        } else if (this.needs.isHungry()) {
            expression = SlimeExpression.SLEEPING;
        } else if (this.needs.getAffection() >= 90.0F) {
            expression = SlimeExpression.LOVE;
        } else if (this.needs.getAffection() >= 60.0F) {
            expression = SlimeExpression.HAPPY;
        } else {
            expression = SlimeExpression.NEUTRAL;
        }
        if (this.entityData.get(DATA_EXPRESSION) != expression.ordinal()) {
            this.entityData.set(DATA_EXPRESSION, expression.ordinal());
        }
    }

    /** Con hambre se mueve mas despacio ("menos activo"); sin comida nunca se va ni se muere. */
    private void applyHungerEffects() {
        net.minecraft.world.entity.ai.attributes.AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            double target = this.needs.getHunger() <= 0.0F ? SPEED_STARVING
                    : this.needs.isHungry() ? SPEED_HUNGRY : SPEED_NORMAL;
            if (speed.getBaseValue() != target) {
                speed.setBaseValue(target);
            }
        }
    }

    // ------------------------------------------------------------------
    // Derrota y regeneracion (Fase 3)
    // ------------------------------------------------------------------

    /** true desde que lo derrotan hasta que termina de reagruparse. */
    public boolean isDefeated() {
        long start = this.entityData.get(DATA_DEFEAT_START);
        return start >= 0L && this.level().getGameTime() - start < Regeneration.TOTAL_TICKS;
    }

    /** Ticks transcurridos desde la derrota (con decimales para animar suave), o -1 si no esta derrotado. */
    public float getDefeatElapsed(float ageInTicks) {
        long start = this.entityData.get(DATA_DEFEAT_START);
        if (start < 0L) {
            return -1.0F;
        }
        float elapsed = (this.level().getGameTime() - start) + (ageInTicks - this.tickCount);
        return elapsed >= Regeneration.TOTAL_TICKS ? -1.0F : Math.max(0.0F, elapsed);
    }

    /** Salta la espera: empieza ya el reagrupamiento (lo usa el comando /slimegod revivir). */
    public void reviveNow() {
        this.entityData.set(DATA_DEFEAT_START, this.level().getGameTime() - Regeneration.COOLDOWN_TICKS);
    }

    /** Al llegar a 0 de vida no muere: se dispersa y se recupera. Solo /kill lo mata de verdad. */
    @Override
    public void die(DamageSource source) {
        if (this.level().isClientSide || source.is(DamageTypes.GENERIC_KILL)) {
            super.die(source);
            return;
        }
        this.entityData.set(DATA_BLAST, this.blastAngle(source));
        boolean explosion = source.is(DamageTypeTags.IS_EXPLOSION);
        this.entityData.set(DATA_FORCE, explosion ? FORCE_EXPLOSION
                : source.getEntity() != null ? FORCE_HIT : FORCE_SOFT);
        this.startDefeat();
    }

    public float getBlastAngle() {
        return this.entityData.get(DATA_BLAST);
    }

    public float getBlastForce() {
        return this.entityData.get(DATA_FORCE);
    }

    public float getDefeatYaw() {
        return this.entityData.get(DATA_DEFEAT_YAW);
    }

    /** Direccion contraria al golpe. En una explosion cuenta donde exploto, no quien la encendio. */
    private float blastAngle(DamageSource source) {
        Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        Vec3 from = !source.is(DamageTypeTags.IS_EXPLOSION) && attacker != null && attacker != this
                ? attacker.position() : source.getSourcePosition();
        if (from == null) {
            return NO_BLAST;
        }
        double dx = this.getX() - from.x;
        double dz = this.getZ() - from.z;
        return dx * dx + dz * dz < 1.0E-4D ? NO_BLAST : (float) Math.atan2(dz, dx);
    }

    private void startDefeat() {
        this.dropCarriedBall();
        this.setAssimPhase(ASSIM_NONE);
        this.setTarget(null);
        this.frozenYaw = this.yBodyRot;
        this.yawFrozen = true;
        this.entityData.set(DATA_DEFEAT_YAW, this.frozenYaw);
        this.setHealth(this.getMaxHealth());
        this.getNavigation().stop();
        this.entityData.set(DATA_DEFEAT_START, this.level().getGameTime());
        this.setNoAi(true);
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.ITEM_SLIME,
                    this.getX(), this.getY() + 0.3D, this.getZ(), 30, 0.3D, 0.2D, 0.3D, 0.1D);
        }
        if (this.getOwner() instanceof Player owner) {
            owner.displayClientMessage(Component.translatable("message.slimegod.defeated"), true);
        }
        SlimeManager.saveSnapshot(this);
    }

    /** Mantiene coherente el estado: sin IA mientras se recupera y al terminar vuelve a ser normal. */
    private void updateDefeatState() {
        long start = this.entityData.get(DATA_DEFEAT_START);
        boolean defeated = this.isDefeated();
        if (start >= 0L && !defeated) {
            this.entityData.set(DATA_DEFEAT_START, -1L);   // recuperado
            this.playSound(SoundEvents.SLIME_SQUISH, 0.8F, 1.3F);
        }
        if (defeated != this.isNoAi()) {
            this.setNoAi(defeated);
        }
    }

    // Mientras se recupera no se le puede empujar (el nucleo si se puede clicar), y la nube de cubitos
    // necesita mas margen de dibujo.
    @Override
    public boolean isPushable() {
        return !this.isDefeated() && this.getGlovePhase() == GLOVE_NONE && super.isPushable();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling();
        if (this.getAssimPhase() == ASSIM_PULLING || this.getGlovePhase() != GLOVE_NONE) {
            return box.inflate(72.0D);
        }
        return this.entityData.get(DATA_DEFEAT_START) >= 0L ? box.inflate(8.0D) : box;
    }

    // ------------------------------------------------------------------
    // Combate
    // ------------------------------------------------------------------

    /** Sabe pelear (tiene la habilidad) y esta en condiciones de hacerlo. */
    public boolean canFight() {
        return this.hasSkill(SlimeSkill.SWORD_ASSIMILATION) && !this.isDefeated()
                && this.getAssimPhase() == ASSIM_NONE && this.getGlovePhase() == GLOVE_NONE;
    }

    /** Como el lobo: no ataca creepers ni ghasts, ni a las mascotas de su dueno. */
    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof Creeper || target instanceof Ghast || target instanceof ArmorStand) {
            return false;
        }
        if (target instanceof TamableAnimal pet && pet.getOwner() == owner) {
            return false;
        }
        return !(target instanceof Player other && owner instanceof Player self && !self.canHarmPlayer(other));
    }

    /** Derrotado, los monstruos dejan de verlo como objetivo. */
    @Override
    public boolean canBeSeenAsEnemy() {
        return !this.isDefeated() && this.getGlovePhase() == GLOVE_NONE && super.canBeSeenAsEnemy();
    }

    /**
     * Golpea con el arma asimilada: el juego ya aplica su dano y encantamientos (esta en su mano).
     * Se avisa al arma del golpe (efectos de armas de otros mods) sin gastarle durabilidad.
     */
    @Override
    public boolean doHurtTarget(Entity target) {
        ItemStack weapon = this.getMainHandItem();
        if (target instanceof LivingEntity living && this.getOwner() instanceof Player owner) {
            living.setLastHurtByPlayer(owner);   // botin y experiencia como si lo golpearas tu
        }
        boolean hit = super.doHurtTarget(target);
        if (hit && !weapon.isEmpty() && target instanceof LivingEntity living) {
            weapon.getItem().hurtEnemy(weapon, living, this);
        }
        return hit;
    }

    /** Persigue y golpea, con la cadencia que marca el arma. */
    private class FightGoal extends MeleeAttackGoal {
        FightGoal() {
            super(SlimeGodEntity.this, 1.3D, true);
        }

        @Override
        public boolean canUse() {
            return SlimeGodEntity.this.canFight() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return SlimeGodEntity.this.canFight() && super.canContinueToUse();
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            SlimeGodEntity slime = SlimeGodEntity.this;
            long now = slime.level().getGameTime();
            if (now >= slime.nextAttackTime && slime.isWithinMeleeAttackRange(target)
                    && slime.getSensing().hasLineOfSight(target)) {
                int cooldown = slime.getMainHandItem().isEmpty() ? 20
                        : (int) Math.ceil(20.0D / Math.max(0.1D, slime.getAttributeValue(Attributes.ATTACK_SPEED)));
                slime.nextAttackTime = now + cooldown;
                slime.swing(InteractionHand.MAIN_HAND);
                slime.doHurtTarget(target);
            }
        }
    }

    // ------------------------------------------------------------------
    // Asimilacion
    // ------------------------------------------------------------------

    public static boolean isMeleeWeapon(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof MaceItem || stack.getItem() instanceof TridentItem
                || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(MELEE_WEAPONS));
    }

    public int getAssimPhase() {
        return this.entityData.get(DATA_ASSIM);
    }

    public ItemStack getAssimItem() {
        return this.entityData.get(DATA_ASSIM_ITEM);
    }

    /** Ticks (con decimales) desde que empezo la fase actual. */
    public float getAssimElapsed(float partialTicks) {
        return Math.max(0.0F, this.level().getGameTime() - this.entityData.get(DATA_ASSIM_START) + partialTicks);
    }

    /** Fuerza del temblor de los cubitos: 0 = nada, 1 = a tope. */
    public float getVibration(float partialTicks) {
        float elapsed = this.getAssimElapsed(partialTicks);
        return switch (this.getAssimPhase()) {
            case ASSIM_WAITING -> Math.min(1.0F, elapsed / 8.0F);
            case ASSIM_PULLING -> 1.0F;
            case ASSIM_CALMING -> Math.max(0.0F, 1.0F - elapsed / ASSIM_CALM_TICKS);
            default -> 0.0F;
        };
    }

    private void setAssimPhase(int phase) {
        this.entityData.set(DATA_ASSIM_START, this.level().getGameTime());
        this.entityData.set(DATA_ASSIM, phase);
    }

    /** Solo cascos (de cualquier mod) como armadura. */
    public static boolean isHelmet(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(ItemTags.HEAD_ARMOR)
                || (stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == EquipmentSlot.HEAD));
    }

    private boolean acceptsForAssim(ItemStack stack) {
        return this.entityData.get(DATA_ASSIM_KIND) == KIND_HELMET ? isHelmet(stack) : isMeleeWeapon(stack);
    }

    public static SlimeSkill skillFor(int kind) {
        return kind == KIND_HELMET ? SlimeSkill.ARMOR_ASSIMILATION : SlimeSkill.SWORD_ASSIMILATION;
    }

    private static EquipmentSlot slotFor(int kind) {
        return kind == KIND_HELMET ? EquipmentSlot.HEAD : EquipmentSlot.MAINHAND;
    }

    private static EntityDataAccessor<CompoundTag> dataFor(int kind) {
        return kind == KIND_HELMET ? DATA_HELMETS : DATA_MEMORIES;
    }

    public boolean isArmorShown() {
        return this.entityData.get(DATA_SHOW_ARMOR);
    }

    public void setArmorShown(boolean shown) {
        this.entityData.set(DATA_SHOW_ARMOR, shown);
    }

    /** Con casco puesto multiplica por 4 (suma un +300%) la defensa; sin casco, lo quita. */
    private void updateCoverage(Holder<Attribute> attribute) {
        AttributeInstance instance = this.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        boolean wearing = !this.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        if (wearing && !instance.hasModifier(COVERAGE)) {
            instance.addTransientModifier(new AttributeModifier(COVERAGE, 3.0D,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else if (!wearing && instance.hasModifier(COVERAGE)) {
            instance.removeModifier(COVERAGE);
        }
    }

    /** Efectos como Espinas gastan la armadura: lo asimilado no se desgasta. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        ItemStack before = this.getItemBySlot(EquipmentSlot.HEAD).copy();
        boolean hurt = super.hurt(source, amount);
        if (!this.level().isClientSide && !before.isEmpty()) {
            ItemStack after = this.getItemBySlot(EquipmentSlot.HEAD);
            if (after.isEmpty()) {
                this.setItemSlot(EquipmentSlot.HEAD, before);
            } else if (after.getDamageValue() != before.getDamageValue()) {
                after.setDamageValue(before.getDamageValue());
            }
        }
        return hurt;
    }

    /** Boton de la interfaz: empezar a asimilar (tipo) o cancelar (-1). */
    public void toggleAssimilation(int kind) {
        if (kind < 0) {
            if (this.getAssimPhase() == ASSIM_WAITING) {
                this.setAssimPhase(ASSIM_CALMING);
            }
        } else if (kind <= KIND_HELMET && this.hasSkill(skillFor(kind)) && !this.isDefeated()
                && this.getAssimPhase() == ASSIM_NONE) {
            this.dropCarriedBall();
            this.setTarget(null);
            this.getNavigation().stop();
            this.entityData.set(DATA_ASSIM_KIND, kind);
            this.setAssimPhase(ASSIM_WAITING);
        }
    }

    /** true si al arma le quedan tan pocos usos que no se puede asimilar. */
    private static boolean isTooFragile(ItemStack stack) {
        return stack.isDamageableItem() && stack.getMaxDamage() - stack.getDamageValue() <= FRAGILE_USES;
    }

    /** Se queda el arma para siempre: la guarda en sus memorias y la empieza a usar. */
    private void assimilate(Player player, ItemStack stack) {
        ItemStack weapon = stack.copyWithCount(1);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        this.addMemory(this.entityData.get(DATA_ASSIM_KIND), weapon);
        this.entityData.set(DATA_ASSIM_ITEM, weapon.copy());
        this.setAssimPhase(ASSIM_PULLING);
        this.playSound(SoundEvents.SLIME_SQUISH, 1.0F, 0.7F);
        SlimeManager.saveSnapshot(this);
    }

    // ------------------------------------------------------------------
    // Lanza telababa
    // ------------------------------------------------------------------

    public int getGlovePhase() {
        return this.entityData.get(DATA_GLOVE);
    }

    public float getGloveElapsed(float partialTicks) {
        return Math.max(0.0F, this.level().getGameTime() - this.entityData.get(DATA_GLOVE_START) + partialTicks);
    }

    /** true cuando ya envuelve la mano y se puede lanzar. */
    public boolean isGloveReady() {
        return this.getGlovePhase() == GLOVE_ON && this.getGloveElapsed(0.0F) >= GLOVE_GATHER_TICKS;
    }

    public boolean isWebAttached() {
        return this.entityData.get(DATA_WEB);
    }

    public Vec3 getWebAnchor() {
        return new Vec3(this.entityData.get(DATA_WEB_POS));
    }

    public float getWebElapsed(float partialTicks) {
        return Math.max(0.0F, this.level().getGameTime() - this.entityData.get(DATA_WEB_START) + partialTicks);
    }

    private void holdForGlove(ServerPlayer player) {
        long now = this.level().getGameTime();
        if (now - this.lastHold > 8L) {   // se habia soltado: empieza de nuevo
            this.holdStart = now;
        }
        this.lastHold = now;
        this.holdStill();
        int held = (int) (now - this.holdStart);
        if (held >= GLOVE_HOLD_TICKS) {
            this.gloveSlot = player.getInventory().selected;
            this.dropCarriedBall();
            this.setTarget(null);
            this.stillUntil = 0L;
            this.entityData.set(DATA_GLOVE_START, now);
            this.entityData.set(DATA_GLOVE, GLOVE_ON);
            this.playSound(SoundEvents.SLIME_SQUISH, 1.0F, 1.2F);
        } else {
            int bars = held * 10 / GLOVE_HOLD_TICKS + 1;
            player.displayClientMessage(Component.literal("\u25A0".repeat(bars) + "\u25A1".repeat(10 - bars)), true);
        }
    }

    public void stopGlove() {
        this.entityData.set(DATA_WEB, false);
        if (this.getGlovePhase() == GLOVE_ON) {
            this.setNoGravity(false);
            this.entityData.set(DATA_GLOVE_START, this.level().getGameTime());
            this.entityData.set(DATA_GLOVE, GLOVE_RETURNING);
            this.playSound(SoundEvents.SLIME_SQUISH_SMALL, 1.0F, 0.9F);
        }
    }

    /** Enganchar (o soltar) el cable. Lo pide el cliente del dueno. */
    public void setWeb(boolean attached, Vec3 anchor) {
        if (attached && (!this.isGloveReady() || this.getOwner() == null
                || this.getOwner().position().distanceTo(anchor) > 72.0D)) {
            return;
        }
        boolean already = this.isWebAttached();
        this.entityData.set(DATA_WEB, attached);
        if (attached) {
            this.entityData.set(DATA_WEB_POS, anchor.toVector3f());
            if (!already) {   // si ya estaba enganchado solo se mueve el punto (cable que rebota)
                this.entityData.set(DATA_WEB_START, this.level().getGameTime());
                this.playSound(SoundEvents.SLIME_ATTACK, 0.8F, 1.6F);
            }
        }
    }

    private void tickGlove() {
        int phase = this.getGlovePhase();
        if (phase == GLOVE_NONE) {
            if (this.isNoGravity()) {   // por si se guardo el mundo con el guante puesto
                this.setNoGravity(false);
            }
            return;
        }
        this.setDeltaMovement(0.0D, phase == GLOVE_ON ? 0.0D : this.getDeltaMovement().y, 0.0D);
        if (phase == GLOVE_RETURNING) {
            if (this.getGloveElapsed(0.0F) >= GLOVE_RETURN_TICKS) {
                this.entityData.set(DATA_GLOVE, GLOVE_NONE);
            }
            return;
        }
        // Se cancela al cambiar de casilla (o si algo acaba en esa mano), o si el dueno ya no esta.
        if (!(this.getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.isSpectator()
                || owner.level() != this.level() || owner.getInventory().selected != this.gloveSlot
                || !owner.getMainHandItem().isEmpty() || this.distanceToSqr(owner) > 4096.0D) {
            this.stopGlove();
            return;
        }
        if (this.getGloveElapsed(0.0F) >= GLOVE_GATHER_TICKS) {
            this.setNoGravity(true);
            this.setPos(owner.getX(), owner.getY(), owner.getZ());
        }
        // Colgado, mientras el cable te frena (no caes a plomo) no se acumula caida, como con los elitros.
        // Si caes rapido hasta el suelo, o te sueltas y caes, el dano es el normal.
        if (this.isWebAttached() && owner.getY() - this.lastOwnerY > -0.5D) {
            owner.fallDistance = Math.min(owner.fallDistance, 1.0F);
        }
        this.lastOwnerY = owner.getY();
        if (this.isWebAttached() && owner.isFallFlying()) {
            owner.stopFallFlying();
        }
    }

    @Override
    public boolean isPickable() {
        return this.getGlovePhase() == GLOVE_NONE && super.isPickable();
    }

    @Override
    protected void pushEntities() {
        if (this.getGlovePhase() == GLOVE_NONE) {
            super.pushEntities();
        }
    }

    /** Cobra el requisito al momento; la animacion de "tragarselo" se ve al cerrar la interfaz. */
    public boolean learnWithRequirement(ServerPlayer player, SlimeSkill skill) {
        if (this.hasSkill(skill)) {
            return false;
        }
        Item required = skill.requirement();
        if (required != null) {
            int slot = -1;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (player.getInventory().getItem(i).is(required)) {
                    slot = i;
                    break;
                }
            }
            if (slot < 0) {
                return false;
            }
            this.pendingAbsorb = player.getInventory().getItem(slot).copyWithCount(1);
            player.getInventory().removeItem(slot, 1);
        }
        this.learnSkill(skill);
        return true;
    }

    // ------------------------------------------------------------------
    // Memorias
    // ------------------------------------------------------------------

    /** Lo guardado de un tipo (armas o cascos), en orden. */
    public List<ItemStack> getMemories(int kind) {
        ListTag items = this.entityData.get(dataFor(kind)).getList("items", Tag.TAG_COMPOUND);
        List<ItemStack> result = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            result.add(ItemStack.parseOptional(this.registryAccess(), items.getCompound(i)));
        }
        return result;
    }

    /** Posicion de lo que esta en uso, o -1. */
    public int getActiveMemory(int kind) {
        CompoundTag data = this.entityData.get(dataFor(kind));
        return data.contains("active") ? data.getInt("active") : -1;
    }

    public void loadMemories(int kind, CompoundTag data) {
        this.entityData.set(dataFor(kind), data.copy());
    }

    /** Copia de la lista, con lo que esta en uso puesto al dia (otros mods pueden cambiarle datos). */
    private ListTag memoryList(int kind) {
        ListTag items = this.entityData.get(dataFor(kind)).getList("items", Tag.TAG_COMPOUND).copy();
        int active = this.getActiveMemory(kind);
        ItemStack worn = this.getItemBySlot(slotFor(kind));
        if (active >= 0 && active < items.size() && !worn.isEmpty()) {
            items.set(active, worn.save(this.registryAccess()));
        }
        return items;
    }

    private void storeMemories(int kind, ListTag items, int active) {
        CompoundTag data = new CompoundTag();
        data.put("items", items);
        data.putInt("active", active);
        this.entityData.set(dataFor(kind), data);
    }

    private void addMemory(int kind, ItemStack item) {
        ListTag items = this.memoryList(kind);
        items.add(item.save(this.registryAccess()));
        this.storeMemories(kind, items, items.size() - 1);
        this.setItemSlot(slotFor(kind), item.copy());
    }

    /** Boton "Usar" de las memorias. */
    public void useMemory(int kind, int index) {
        ListTag items = this.memoryList(kind);
        if (index < 0 || index >= items.size() || !this.hasSkill(skillFor(kind))) {
            return;
        }
        if (index == this.getActiveMemory(kind)) {   // pulsar "En uso": se lo quita
            this.storeMemories(kind, items, -1);
            this.setItemSlot(slotFor(kind), ItemStack.EMPTY);
            return;
        }
        this.storeMemories(kind, items, index);
        this.setItemSlot(slotFor(kind), ItemStack.parseOptional(this.registryAccess(), items.getCompound(index)));
    }

    /** Boton "Borrar": olvida para siempre. */
    public void forgetMemory(int kind, int index) {
        ListTag items = this.memoryList(kind);
        int active = this.getActiveMemory(kind);
        if (index < 0 || index >= items.size()) {
            return;
        }
        items.remove(index);
        if (index == active) {
            this.setItemSlot(slotFor(kind), ItemStack.EMPTY);
        }
        this.storeMemories(kind, items, index == active ? -1 : index < active ? active - 1 : active);
    }

    /** Comando: olvida las habilidades. Las memorias se conservan, pero deja de usarlas. */
    public void resetSkills() {
        this.stopGlove();
        this.pendingAbsorb = ItemStack.EMPTY;
        this.setAssimPhase(ASSIM_NONE);
        this.setTarget(null);
        for (int kind = KIND_WEAPON; kind <= KIND_HELMET; kind++) {
            this.storeMemories(kind, this.memoryList(kind), -1);
            this.setItemSlot(slotFor(kind), ItemStack.EMPTY);
        }
        this.setSkills(0);
    }

    private void tickAssimilation() {
        int phase = this.getAssimPhase();
        if (phase == ASSIM_NONE) {
            return;
        }
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
        float elapsed = this.getAssimElapsed(0.0F);
        if (phase == ASSIM_WAITING && elapsed >= ASSIM_WAIT_TICKS) {
            this.setAssimPhase(ASSIM_CALMING);
        } else if (phase == ASSIM_PULLING && elapsed >= ASSIM_PULL_TICKS) {
            this.playSound(SoundEvents.SLIME_SQUISH_SMALL, 1.0F, 0.6F);
            this.setAssimPhase(ASSIM_CALMING);
        } else if (phase == ASSIM_CALMING && elapsed >= ASSIM_CALM_TICKS) {
            this.setAssimPhase(ASSIM_NONE);
        }
    }

    /** La interfaz esta abierta: quieto 1 segundo mas (se renueva mientras siga abierta). */
    public void holdStill() {
        this.stillUntil = this.level().getGameTime() + 20L;
        this.getNavigation().stop();
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
    }

    /** Quieto del todo mientras asimila o mientras miras su interfaz. */
    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.getAssimPhase() != ASSIM_NONE || this.getGlovePhase() != GLOVE_NONE
                || this.level().getGameTime() < this.stillUntil;
    }

    // ------------------------------------------------------------------
    // Juego de la pelota
    // ------------------------------------------------------------------

    public boolean isCarryingBall() {
        return !this.carriedBall.isEmpty();
    }

    public void setCarriedBall(ItemStack ball) {
        this.carriedBall = ball;
    }

    public UUID getIgnoredBall() {
        return this.ignoredBall;
    }

    /** Suelta la pelota que lleva (si lleva alguna) donde esta, y la ignora para no repetir el juego sin parar. */
    public void dropCarriedBall() {
        if (this.carriedBall.isEmpty() || this.level().isClientSide) {
            return;
        }
        ItemEntity drop = this.spawnAtLocation(this.carriedBall);
        this.carriedBall = ItemStack.EMPTY;
        if (drop != null) {
            this.ignoredBall = drop.getUUID();
        }
    }

    /** Le entrega la pelota a su dueno: la deja a sus pies, se pone contento y sube el afecto. */
    public void deliverBall() {
        if (this.carriedBall.isEmpty()) {
            return;
        }
        this.dropCarriedBall();
        this.needs.play();
        this.react(SlimeExpression.LOVE, 100);
        this.refreshExpression();
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HEART,
                    this.getX(), this.getY() + 0.5D, this.getZ(), 5, 0.25D, 0.2D, 0.25D, 0.02D);
        }
        this.playSound(SoundEvents.SLIME_JUMP_SMALL, 0.8F, 1.3F);
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------
}
