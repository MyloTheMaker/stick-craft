package dev.stickcraft.mixin;

import dev.stickcraft.client.Flat;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create's moving parts are drawn by Flywheel, past everyone else. In front of the cut they shouldn't be. */
@Pseudo
@Mixin(targets = "dev.engine_room.flywheel.impl.visualization.storage.BlockEntityStorage", remap = false)
abstract class FlywheelMixin {
    @Inject(method = "willAccept(Lnet/minecraft/world/level/block/entity/BlockEntity;)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void stick$front(BlockEntity e, CallbackInfoReturnable<Boolean> r) { if (Flat.hides(e.getBlockPos().getX(), e.getBlockPos().getZ())) r.setReturnValue(false); }
}
