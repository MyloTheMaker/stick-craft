package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Entity Culling asks what stands between the camera and a chest or a mob. What's cut away doesn't. Does nothing without it. */
@Pseudo
@Mixin(targets = {"dev.tr7zw.entityculling.provider.SimpleCacheProvider", "dev.tr7zw.entityculling.provider.DirectProvider", "dev.tr7zw.entityculling.Provider"}, remap = false)
abstract class CullingMixin {
    @Inject(method = "isOpaqueFullCube(III)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void stick$open(int x, int y, int z, CallbackInfoReturnable<Boolean> r) { if (Flat.hides(x, z)) r.setReturnValue(false); }
}
