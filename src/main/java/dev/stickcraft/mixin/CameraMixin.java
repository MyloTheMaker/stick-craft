package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The camera floats where things are cut away, so it's never under water. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Inject(method = "getFluidInCamera", at = @At("HEAD"), cancellable = true)
    private void stick$dry(CallbackInfoReturnable<FogType> r) { if (Flat.on()) r.setReturnValue(FogType.NONE); }
}
