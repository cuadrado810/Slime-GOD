package com.slimegod.item;

import com.slimegod.manager.SlimeManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * PROVISIONAL: Orbe para invocar a tu slime y poder probar el mod.
 * Cada jugador solo puede tener un slime. Al usar el orbe:
 *  - si no tienes ninguno, aparece uno nuevo;
 *  - si estaba guardado en el orbe (por ejemplo tras morir), sale de el;
 *  - si esta lejos, descargado o en otra dimension, aparece a tu lado;
 *  - si ya esta cerca, viene a tu lado;
 *  - si lo llevas en la cabeza, te avisa.
 * El metodo definitivo de obtencion se decidira mas adelante.
 */
public class SummonOrbItem extends Item {

    public SummonOrbItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            player.getCooldowns().addCooldown(this, 20);
            SlimeManager.summonFromOrb(serverPlayer);
        }
        return InteractionResultHolder.success(stack);
    }
}
