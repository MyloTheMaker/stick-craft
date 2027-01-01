package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.client.CameraType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Some mods say you look through your own eyes, while they zoom for instance. You never do. This has the first word: of those who ask at the start, the lowest number comes first. */
@Mixin(value = CameraType.class, priority = 1)
abstract class EyesMixin {
    @Inject(method = "isFirstPerson", at = @At("HEAD"), cancellable = true)
    private void stick$side(CallbackInfoReturnable<Boolean> r) { if (Flat.on()) r.setReturnValue(false); }
}
