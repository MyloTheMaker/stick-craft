package dev.stickcraft.entity;

import dev.stickcraft.StickCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A note, flying. */
public class NoteShot extends ThrowableItemProjectile {
    private int pitch; private float damage = 4;
    public NoteShot(EntityType<? extends NoteShot> t, Level l) { super(t, l); }
    public NoteShot(Level l, LivingEntity by, int pitch, float damage) { super(StickCraft.NOTE.get(), by, l); this.pitch = pitch; this.damage = damage; }
    @Override protected Item getDefaultItem() { return Items.NOTE_BLOCK; }
    @Override protected double getDefaultGravity() { return 0.005; }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel l) { l.sendParticles(ParticleTypes.NOTE, getX(), getY() + 0.1, getZ(), 0, pitch / 24.0, 0, 0, 1); if (tickCount > 60) discard(); }
    }
    @Override protected void onHitEntity(EntityHitResult h) { super.onHitEntity(h); h.getEntity().invulnerableTime = 0; h.getEntity().hurt(damageSources().thrown(this, getOwner()), damage); }
    @Override protected void onHit(HitResult h) {
        super.onHit(h);
        if (!(level() instanceof ServerLevel l)) return;
        for (int i = 0; i < 6; i++) l.sendParticles(ParticleTypes.NOTE, getX() + random.nextDouble() - 0.5, getY() + random.nextDouble() * 0.6, getZ() + random.nextDouble() - 0.5, 0, (pitch + i * 4) % 25 / 24.0, 0, 0, 1);
        l.playSound(null, BlockPos.containing(position()), SoundEvents.NOTE_BLOCK_CHIME.value(), getSoundSource(), 1, (float) Math.pow(2, (pitch - 12) / 12.0));
        discard();
    }
}
