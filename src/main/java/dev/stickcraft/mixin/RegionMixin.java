package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What the world looks like to whoever draws it: in the side view there is nothing in front of you, so the cut gets proper faces. */
@Mixin(RenderChunkRegion.class)
abstract class RegionMixin implements BlockAndTintGetter {
    @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true)
    private void stick$state(BlockPos at, CallbackInfoReturnable<BlockState> r) { if (Flat.hides(at.getX(), at.getZ())) r.setReturnValue(Blocks.AIR.defaultBlockState()); }
    @Inject(method = "getFluidState", at = @At("HEAD"), cancellable = true)
    private void stick$fluid(BlockPos at, CallbackInfoReturnable<FluidState> r) { if (Flat.hides(at.getX(), at.getZ())) r.setReturnValue(Fluids.EMPTY.defaultFluidState()); }
    @Inject(method = "getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;", at = @At("HEAD"), cancellable = true)
    private void stick$entity(BlockPos at, CallbackInfoReturnable<BlockEntity> r) { if (Flat.hides(at.getX(), at.getZ())) r.setReturnValue(null); }

    /** Solid rock has no light inside; where it is cut open there has to be some. */
    @Override public int getBrightness(LightLayer t, BlockPos at) {
        int v = getLightEngine().getLayerListener(t).getLightValue(at);
        return t == LightLayer.SKY && v < 11 && Flat.hides(at.getX(), at.getZ()) ? 11 : v;
    }
}
