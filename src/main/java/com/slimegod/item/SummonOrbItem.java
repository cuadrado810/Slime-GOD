package com.slimegod.item;

import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * PROVISIONAL: Orbe para invocar a tu slime y poder probar el mod.
 * Cada jugador solo puede tener un slime:
 *  - Si no tienes ninguno, aparece uno nuevo.
 *  - Si ya tienes uno (en tu dimension), viene a tu lado.
 * El metodo definitivo de obtencion se decidira mas adelante.
 */
public class SummonOrbItem extends Item {

    public SummonOrbItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResultHolder.success(stack);
        }

        player.getCooldowns().addCooldown(this, 20);

        SlimeGodEntity existing = SlimeGodEntity.findOwnedSlime(serverLevel.getServer(), player.getUUID());

        if (existing != null) {
            if (existing.isPerched()) {
                player.displayClientMessage(Component.translatable("message.slimegod.summon.perched"), true);
            } else if (existing.level() == serverLevel) {
                existing.getNavigation().stop();
                existing.moveTo(player.getX(), player.getY(), player.getZ(), existing.getYRot(), existing.getXRot());
                existing.setDeltaMovement(0.0D, 0.0D, 0.0D);
                player.displayClientMessage(Component.translatable("message.slimegod.summon.teleported"), true);
                splash(serverLevel, player);
            } else {
                player.displayClientMessage(Component.translatable("message.slimegod.summon.other_dimension"), true);
            }
            return InteractionResultHolder.success(stack);
        }

        SlimeGodEntity slime = ModEntities.SLIME_GOD.get().create(serverLevel);
        if (slime != null) {
            slime.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
            slime.tame(player);
            serverLevel.addFreshEntity(slime);
            player.displayClientMessage(Component.translatable("message.slimegod.summon.spawned"), true);
            splash(serverLevel, player);
        }
        return InteractionResultHolder.success(stack);
    }

    private static void splash(ServerLevel level, Player player) {
        level.sendParticles(ParticleTypes.ITEM_SLIME,
                player.getX(), player.getY() + 0.2D, player.getZ(), 15, 0.3D, 0.15D, 0.3D, 0.05D);
        level.playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 1.2F);
    }
}
