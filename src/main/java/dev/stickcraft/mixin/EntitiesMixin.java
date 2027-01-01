package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class EntitiesMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void stick$front(Entity e, Frustum f, double x, double y, double z, CallbackInfoReturnable<Boolean> r) { if (Flat.hides(e.getBlockX(), e.getBlockZ())) r.setReturnValue(false); }
}
