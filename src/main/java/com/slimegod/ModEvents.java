package com.slimegod;

import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.registry.ModEntities;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

/** Eventos comunes (cliente y servidor). */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID)
public class ModEvents {

    @SubscribeEvent
    public static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.SLIME_GOD.get(), SlimeGodEntity.createAttributes().build());
    }
}
