package dev.stickcraft.mixin;

import dev.stickcraft.Lanes;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Who keeps to a lane looks for a way in that lane, and doesn't plan to walk around things the others can't see. */
@Mixin(WalkNodeEvaluator.class)
abstract class PathsMixin extends NodeEvaluator {
    @Inject(method = "getCachedPathType", at = @At("HEAD"), cancellable = true)
    private void stick$lane(int x, int y, int z, CallbackInfoReturnable<PathType> r) {
        if (mob == null) return; Lanes.Lane l = Lanes.of(mob);
        if (l != null && l.apart(mob.position(), x, z)) r.setReturnValue(PathType.BLOCKED);
    }
}
