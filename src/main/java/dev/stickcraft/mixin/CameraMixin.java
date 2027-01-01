package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The camera floats where things are cut away, so it's never under water. */
@Mixin(Camera.class)
abstract class CameraMixin {
    /** After the game has put it behind your head. */
    @Inject(method = "setup", at = @At("RETURN"))
    private void stick$aside(BlockGetter l, Entity e, boolean away, boolean mirrored, float pt, CallbackInfo c) { Flat.place((Camera) (Object) this, e, pt); }

    @Inject(method = "getFluidInCamera", at = @At("HEAD"), cancellable = true)
    private void stick$dry(CallbackInfoReturnable<FogType> r) { if (Flat.on()) r.setReturnValue(FogType.NONE); }
}
