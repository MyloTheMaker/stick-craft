package dev.stickcraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stickcraft.client.Flat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntitiesMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void stick$front(BlockEntity e, float pt, PoseStack ps, MultiBufferSource b, CallbackInfo c) { if (e.getLevel() != null && Flat.hides(e.getBlockPos().getX(), e.getBlockPos().getZ())) c.cancel(); }
}
