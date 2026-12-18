package com.slimegod.pet.play;

import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.registry.ModItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;
import java.util.List;

/**
 * Juego de la pelota: si hay una pelota en el suelo cerca, el slime va a por ella, la recoge,
 * te la trae y la deja a tus pies. Eso le sube el afecto.
 *
 * Con hambre (poca energia) el slime pasa de la pelota.
 */
public class FetchBallGoal extends Goal {
    private enum Phase { TO_BALL, TO_OWNER }

    private static final double SEARCH_RADIUS = 16.0D;
    /** Si no consigue completar el juego en este tiempo, se rinde y suelta la pelota. */
    private static final int GIVE_UP_TICKS = 20 * 25;

    private final SlimeGodEntity slime;
    private ItemEntity ball;
    private Phase phase = Phase.TO_BALL;
    private int timeLeft;
    private int repath;

    public FetchBallGoal(SlimeGodEntity slime) {
        this.slime = slime;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.slime.getOwner() == null || this.slime.isOrderedToSit()
                || this.slime.getNeeds().isHungry() || this.slime.isCarryingBall()) {
            return false;
        }
        this.ball = this.findBall();
        return this.ball != null;
    }

    private ItemEntity findBall() {
        List<ItemEntity> balls = this.slime.level().getEntitiesOfClass(ItemEntity.class,
                this.slime.getBoundingBox().inflate(SEARCH_RADIUS),
                e -> e.isAlive()
                        && e.getItem().is(ModItems.PLAY_BALL.get())
                        && !e.getUUID().equals(this.slime.getIgnoredBall()));
        ItemEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (ItemEntity candidate : balls) {
            double distance = this.slime.distanceToSqr(candidate);
            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.timeLeft <= 0 || this.slime.getOwner() == null) {
            return false;
        }
        if (this.phase == Phase.TO_BALL) {
            return this.ball != null && this.ball.isAlive();
        }
        return this.slime.isCarryingBall();
    }

    @Override
    public void start() {
        this.phase = Phase.TO_BALL;
        this.timeLeft = GIVE_UP_TICKS;
        this.repath = 0;
    }

    @Override
    public void tick() {
        this.timeLeft--;
        LivingEntity owner = this.slime.getOwner();

        if (this.phase == Phase.TO_BALL) {
            this.slime.getLookControl().setLookAt(this.ball, 30.0F, 30.0F);
            if (--this.repath <= 0) {
                this.repath = 8;
                this.slime.getNavigation().moveTo(this.ball, 1.4D);
            }
            if (this.slime.distanceToSqr(this.ball) < 1.6D) {
                ItemStack stack = this.ball.getItem();
                this.slime.setCarriedBall(stack.copyWithCount(1));
                stack.shrink(1);
                if (stack.isEmpty()) {
                    this.ball.discard();
                } else {
                    this.ball.setItem(stack);
                }
                this.slime.playSound(SoundEvents.ITEM_PICKUP, 0.4F, 1.4F);
                this.phase = Phase.TO_OWNER;
                this.repath = 0;
            }
        } else if (owner != null) {
            this.slime.getLookControl().setLookAt(owner, 30.0F, 30.0F);
            if (--this.repath <= 0) {
                this.repath = 8;
                this.slime.getNavigation().moveTo(owner, 1.4D);
            }
            if (this.slime.distanceToSqr(owner) < 4.0D) {
                this.slime.deliverBall();
                this.timeLeft = 0;
            }
        }
    }

    @Override
    public void stop() {
        this.slime.getNavigation().stop();
        this.slime.dropCarriedBall(); // si se rindio con la pelota, la suelta donde esta
        this.ball = null;
    }
}
