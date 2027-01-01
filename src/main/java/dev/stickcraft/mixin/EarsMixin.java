package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.client.Camera;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** You hear with your figure's ears, not from where the camera floats. */
@Mixin(SoundEngine.class)
abstract class EarsMixin {
    @Redirect(method = "updateSource", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getPosition()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 stick$ears(Camera c) { return Flat.ears(c.getPosition()); }
}
