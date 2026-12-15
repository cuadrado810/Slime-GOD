package com.slimegod.registry;

import com.slimegod.SlimeGodMod;
import com.slimegod.entity.SlimeGodEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, SlimeGodMod.MOD_ID);

    // Tamano: aproximadamente la cabeza del jugador (0.5 bloques).
    public static final DeferredHolder<EntityType<?>, EntityType<SlimeGodEntity>> SLIME_GOD =
            ENTITY_TYPES.register("slime_god", () ->
                    EntityType.Builder.of(SlimeGodEntity::new, MobCategory.CREATURE)
                            .sized(0.5F, 0.45F)
                            .clientTrackingRange(10)
                            .build("slime_god"));
}
