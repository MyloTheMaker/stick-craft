package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same as RegionMixin for those who play with Sodium or Embeddium, which have their own copy of the world to draw from. Does nothing without them. */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.world.LevelSlice", "org.embeddedt.embeddium.impl.world.WorldSlice"}, remap = false)
abstract class SodiumMixin {
    @Inject(method = "getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("HEAD"), cancellable = true, require = 0)
    private void stick$state(int x, int y, int z, CallbackInfoReturnable<BlockState> r) { if (Flat.hides(x, z)) r.setReturnValue(Blocks.AIR.defaultBlockState()); }
    @Inject(method = "getBlockEntity(III)Lnet/minecraft/world/level/block/entity/BlockEntity;", at = @At("HEAD"), cancellable = true, require = 0)
    private void stick$entity(int x, int y, int z, CallbackInfoReturnable<BlockEntity> r) { if (Flat.hides(x, z)) r.setReturnValue(null); }
    @Inject(method = "getBrightness", at = @At("RETURN"), cancellable = true, require = 0)
    private void stick$light(LightLayer t, BlockPos at, CallbackInfoReturnable<Integer> r) { if (t == LightLayer.BLOCK && r.getReturnValueI() < Flat.glow() && Flat.hides(at.getX(), at.getZ())) r.setReturnValue(Flat.glow()); if (t == LightLayer.SKY && r.getReturnValueI() < Flat.light() && Flat.hides(at.getX(), at.getZ())) r.setReturnValue(Flat.light()); }
    @Inject(method = "getRawBrightness", at = @At("RETURN"), cancellable = true, require = 0)
    private void stick$raw(BlockPos at, int dark, CallbackInfoReturnable<Integer> r) { if (r.getReturnValueI() < Flat.light() - dark && Flat.hides(at.getX(), at.getZ())) r.setReturnValue(Flat.light() - dark); }
}
