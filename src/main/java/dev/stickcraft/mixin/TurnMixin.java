package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In the side view the mouse moves the crosshair, not your head. */
@Mixin(Entity.class)
abstract class TurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void stick$turn(double x, double y, CallbackInfo c) { if (Flat.mouse((Entity) (Object) this, x, y)) c.cancel(); }
}
