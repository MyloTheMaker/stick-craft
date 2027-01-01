package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.client.CameraType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Some mods say you look through your own eyes, while they zoom for instance. You never do. This has the last word. */
@Mixin(value = CameraType.class, priority = 2000)
abstract class EyesMixin {
    @Inject(method = "isFirstPerson", at = @At("RETURN"), cancellable = true)
    private void stick$side(CallbackInfoReturnable<Boolean> r) { if (Flat.on() && r.getReturnValueZ()) r.setReturnValue(false); }
}
