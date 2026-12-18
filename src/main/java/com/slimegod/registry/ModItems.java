package com.slimegod.registry;

import com.slimegod.SlimeGodMod;
import com.slimegod.item.PlayBallItem;
import com.slimegod.item.SummonOrbItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SlimeGodMod.MOD_ID);

    // PROVISIONAL: sirve solo para probar. Se sustituira por el metodo definitivo de obtencion.
    public static final DeferredHolder<Item, SummonOrbItem> SUMMON_ORB =
            ITEMS.register("summon_orb", () -> new SummonOrbItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    // Pelota para jugar con el slime. Receta: bola de slime rodeada de 8 bloques de lana blanca.
    public static final DeferredHolder<Item, PlayBallItem> PLAY_BALL =
            ITEMS.register("play_ball", () -> new PlayBallItem(new Item.Properties().stacksTo(16)));
}
