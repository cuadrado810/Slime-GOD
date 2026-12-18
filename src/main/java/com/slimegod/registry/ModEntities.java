package com.slimegod.registry;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.PlayBallEntity;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, SlimeGodMod.MOD_ID);

    // Tamano: 10 x 7 pixeles del modelo de Blockbench (0.62 x 0.44 bloques).
    public static final DeferredHolder<EntityType<?>, EntityType<SlimeGodEntity>> SLIME_GOD =
            ENTITY_TYPES.register("slime_god", () ->
                    EntityType.Builder.of(SlimeGodEntity::new, MobCategory.CREATURE)
                            .sized(0.62F, 0.44F)
                            .clientTrackingRange(10)
                            .build("slime_god"));

    /** La pelota cuando va volando. */
    public static final DeferredHolder<EntityType<?>, EntityType<PlayBallEntity>> PLAY_BALL =
            ENTITY_TYPES.register("play_ball", () ->
                    EntityType.Builder.<PlayBallEntity>of(PlayBallEntity::new, MobCategory.MISC)
                            .sized(0.25F, 0.25F)
                            .clientTrackingRange(4)
                            .updateInterval(10)
                            .build("play_ball"));
}
