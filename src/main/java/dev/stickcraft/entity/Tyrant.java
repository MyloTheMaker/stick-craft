package dev.stickcraft.entity;

import dev.stickcraft.Net;
import dev.stickcraft.StickCraft;
import dev.stickcraft.Sticks;
import dev.stickcraft.item.CommandStaff;
import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The boss: a drawing that took the command staff for itself. Three phases, and it gets angrier. */
public class Tyrant extends Rival {
    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);
    private int wait = 60, phase, leap = -1;

    public Tyrant(EntityType<? extends Tyrant> t, Level l) { super(t, l); xpReward = 300; setPersistenceRequired(); }
    public static AttributeSupplier.Builder attributes() { return Rival.attributes().add(Attributes.MAX_HEALTH, 320).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.FOLLOW_RANGE, 60).add(Attributes.KNOCKBACK_RESISTANCE, 0.85).add(Attributes.SCALE, 2.6).add(Attributes.ARMOR, 6).add(Attributes.STEP_HEIGHT, 2.1); }

    @Override protected void dress() {
        StickProfile p = StickProfile.of(0x8C1C2B, 0xFFD23F, 1, 3, 2, 2, 4); p.thick = 130; p.finish = 4; p.item = 0xD9A521; p.bounce = 20;
        look(p);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(StickCraft.STAFF.get())); setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        ServerLevel l = (ServerLevel) level();
        int now = getHealth() > getMaxHealth() * 0.66 ? 0 : getHealth() > getMaxHealth() * 0.33 ? 1 : 2;
        if (now > phase) { phase = now; bar.setColor(now == 1 ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.WHITE); Sticks.slam(this, 8, 6); for (int i = 0; i < 1 + now; i++) { Rival r = StickCraft.RIVAL.get().spawn(l, blockPosition().offset(random.nextInt(7) - 3, 1, random.nextInt(7) - 3), MobSpawnType.REINFORCEMENT); if (r != null && getTarget() != null) r.setTarget(getTarget()); } wait = 30; }
        if (leap >= 0) { leap++; if (leap > 8 && onGround()) { leap = -1; Sticks.slam(this, 7, 9); } else if (leap == 14) { setDeltaMovement(getDeltaMovement().x, -1.8, getDeltaMovement().z); Net.show(this, Net.MOVE, StickRig.Move.POUND.ordinal()); } return; }
        LivingEntity t = getTarget();
        if (t == null || --wait > 0) return;
        wait = 75 - phase * 18 + random.nextInt(20);
        int pick = random.nextInt(4 + phase);
        switch (pick) {
            case 0, 4 -> cast(l, 0, t.position().add(0, 0.5, 0));
            case 1 -> { Vec3 at = t.position(); l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.1, at.z, 60, 1.2, 0.1, 1.2, 0.1); Net.show(this, Net.CAST, 1); dev.stickcraft.Later.in(16, () -> { if (isAlive()) CommandStaff.cast(l, this, 1, at); }); }
            case 2 -> { Vec3 v = t.position().subtract(position()).multiply(1, 0, 1); hop(v.scale(Math.min(1.6, v.length() / 14) / Math.max(1, v.length())).add(0, 1.15, 0), StickRig.Move.FLIP); leap = 0; }
            case 3 -> cast(l, distanceTo(t) < 12 ? 2 : 0, t.position());
            default -> cast(l, 3, t.position());
        }
    }
    private void cast(ServerLevel l, int mode, Vec3 at) { Net.show(this, Net.CAST, mode); CommandStaff.cast(l, this, mode, at); }

    @Override public void aiStep() { super.aiStep(); if (!level().isClientSide && tickCount == 2 && look().isEmpty()) dress(); }
    @Override protected void hop(Vec3 v, StickRig.Move m) { if (leap < 0) super.hop(v, m); }
    @Override public boolean causeFallDamage(float d, float k, DamageSource s) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }
    @Override public void setCustomName(net.minecraft.network.chat.Component c) { super.setCustomName(c); bar.setName(getDisplayName()); }
}
