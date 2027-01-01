package com.slimegod.mixin;

import com.slimegod.entity.WebPaths;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Para los mobs, un cable de telababa a la altura del cuerpo cuenta como un bloque. */
@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorMixin extends NodeEvaluator {
    @Inject(method = "getPathType(Lnet/minecraft/world/level/pathfinder/PathfindingContext;III)"
            + "Lnet/minecraft/world/level/pathfinder/PathType;", at = @At("HEAD"), cancellable = true)
    private void slimegod$cables(PathfindingContext context, int x, int y, int z,
                                 CallbackInfoReturnable<PathType> cir) {
        if (this.mob != null && WebPaths.blocked(this.mob.level(), x, y, z)) {
            cir.setReturnValue(PathType.BLOCKED);
        }
    }
}
