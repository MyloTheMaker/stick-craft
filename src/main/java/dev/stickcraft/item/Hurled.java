package dev.stickcraft.item;

import dev.stickcraft.Later;
import dev.stickcraft.Sticks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A flying block that hurts and never lands: it breaks up instead, so throwing them doesn't change the world. */
final class Hurled {
    private Hurled() {}
    static void launch(ServerLevel l, LivingEntity by, BlockState s, Vec3 from, Vec3 to) { launch(l, by, s, from, to, 7, null); }
    /** there: what happens where it lands, if anything. */
    static void launch(ServerLevel l, LivingEntity by, BlockState s, Vec3 from, Vec3 to, float hurt, java.util.function.Consumer<Vec3> there) {
        FallingBlockEntity f = EntityType.FALLING_BLOCK.create(l);
        if (f == null) return;
        CompoundTag t = new CompoundTag();
        t.put("BlockState", NbtUtils.writeBlockState(s)); t.putInt("Time", 1); t.putBoolean("DropItem", false); t.putBoolean("CancelDrop", true);
        f.load(t);
        f.setPos(from);
        double time = Math.max(9, from.distanceTo(to) / 1.3);
        Vec3 v = to.subtract(from).scale(1 / time).add(0, 0.02 * time, 0);
        f.setDeltaMovement(v); f.hurtMarked = true;
        l.addFreshEntity(f);
        int[] age = {0};
        Later.every(0, () -> {
            if (f.isRemoved() && f.getRemovalReason() != net.minecraft.world.entity.Entity.RemovalReason.DISCARDED) return true; // its chunk is gone, or somebody took it away
            age[0]++;
            boolean hit = f.isRemoved() || f.onGround() || f.horizontalCollision || age[0] > 80;
            for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, f.getBoundingBox().inflate(0.35), e -> Sticks.foe(by, e))) {
                e.hurt(l.damageSources().mobProjectile(f, by), hurt); Sticks.fling(e, f.getDeltaMovement().scale(0.5).add(0, 0.25, 0)); hit = true;
            }
            if (!hit && age[0] > 2 && !l.getBlockState(BlockPos.containing(f.position().add(f.getDeltaMovement()))).getCollisionShape(l, BlockPos.containing(f.position().add(f.getDeltaMovement()))).isEmpty()) hit = true;
            if (!hit) return false;
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), f.getX(), f.getY() + 0.5, f.getZ(), 30, 0.3, 0.3, 0.3, 0.1);
            l.playSound(null, f.blockPosition(), s.getSoundType().getBreakSound(), by.getSoundSource(), 1, 0.8f);
            f.discard(); if (there != null && by.level() == l) there.accept(f.position());
            return true;
        });
    }
}
