package com.slimegod;

import com.mojang.logging.LogUtils;
import com.slimegod.registry.ModCreativeTabs;
import com.slimegod.registry.ModEntities;
import com.slimegod.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Punto de entrada del mod SLIME GOD.
 * Aqui solo se conectan los registros; la logica vive en sus propios paquetes.
 */
@Mod(SlimeGodMod.MOD_ID)
public class SlimeGodMod {
    public static final String MOD_ID = "slimegod";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SlimeGodMod(IEventBus modEventBus) {
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.CREATIVE_TABS.register(modEventBus);
        LOGGER.info("SLIME GOD cargado.");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
