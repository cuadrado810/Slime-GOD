package com.slimegod.entity;

import com.slimegod.registry.ModEntities;
import com.slimegod.registry.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/**
 * La pelota cuando va volando (se lanza con clic derecho, como una bola de nieve).
 * No hace dano. Al chocar con algo, vuelve a ser un objeto en el suelo, que el slime va a buscar.
 */
public class PlayBallEntity extends ThrowableItemProjectile {

    public PlayBallEntity(EntityType<? extends PlayBallEntity> type, Level level) {
        super(type, level);
    }

    public PlayBallEntity(Level level, LivingEntity shooter) {
        super(ModEntities.PLAY_BALL.get(), shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.PLAY_BALL.get();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide) {
            ItemEntity drop = new ItemEntity(this.level(), this.getX(), this.getY() + 0.1D, this.getZ(),
                    new ItemStack(ModItems.PLAY_BALL.get()));
            this.level().addFreshEntity(drop);
            this.discard();
        }
    }
}
