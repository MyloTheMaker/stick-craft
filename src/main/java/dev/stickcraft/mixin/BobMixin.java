package dev.stickcraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stickcraft.client.Flat;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** From the side it's not your head that looks: steps and hits don't shake the whole world. */
@Mixin(GameRenderer.class)
abstract class BobMixin {
    @Inject(method = {"bobHurt", "bobView"}, at = @At("HEAD"), cancellable = true)
    private void stick$still(PoseStack ps, float pt, CallbackInfo c) { if (Flat.on()) c.cancel(); }
}
