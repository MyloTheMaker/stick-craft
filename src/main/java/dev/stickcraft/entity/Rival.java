package dev.stickcraft.entity;

import dev.stickcraft.Net;
import dev.stickcraft.Sticks;
import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/** A stick figure that wants to fight you, and knows the same moves. */
public class Rival extends Monster implements Looks {
    private static final EntityDataAccessor<String> LOOK = SynchedEntityData.defineId(Rival.class, EntityDataSerializers.STRING);
    private int combo;

    public Rival(EntityType<? extends Rival> t, Level l) { super(t, l); xpReward = 12; }
    public static AttributeSupplier.Builder attributes() { return createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.ATTACK_DAMAGE, 3.5).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.STEP_HEIGHT, 1); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(LOOK, ""); }
    @Override public String look() { return entityData.get(LOOK); }
    protected void look(StickProfile p) { entityData.set(LOOK, p.code()); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Crew.class, true));
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor l, DifficultyInstance d, MobSpawnType why, SpawnGroupData g) {
        SpawnGroupData out = super.finalizeSpawn(l, d, why, g);
        if (look().isEmpty()) dress();
        return out;
    }
    /** However it got here. */
    @Override public void onAddedToLevel() { super.onAddedToLevel(); if (!level().isClientSide && look().isEmpty()) dress(); }
    protected void dress() {
        StickProfile p = StickProfile.of(new int[]{0x4A1F2A, 0x2E2E3A, 0x5B2330, 0x3C2A55}[random.nextInt(4)], 0xFF4D4D, random.nextInt(3), new int[]{0, 4, 5, 10}[random.nextInt(4)], random.nextInt(3), 2, random.nextInt(2));
        p.finish = random.nextInt(3) == 0 ? 4 : 0; p.item = 0xC22A2A; p.head = 90 + random.nextInt(40); p.thick = 95 + random.nextInt(50);
        look(p);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(switch (random.nextInt(5)) { case 0 -> Items.IRON_SWORD; case 1 -> Items.STONE_AXE; case 2 -> Items.GOLDEN_SWORD; default -> Items.AIR; }));
    }

    @Override public void aiStep() {
        super.aiStep();
        updateSwingTime();
        LivingEntity t = getTarget();
        if (level().isClientSide || t == null || !onGround()) return;
        double d = distanceTo(t);
        Vec3 to = t.position().subtract(position()).multiply(1, 0, 1).normalize();
        int r = random.nextInt(70);
        if (r == 0 && d > 3 && d < 9) hop(to.scale(0.75).add(0, 0.5, 0), StickRig.Move.FLIP);
        else if (r == 1 && d > 4 && d < 12) hop(to.scale(1.3).add(0, 0.12, 0), StickRig.Move.DASH);
        else if (r == 2 && d < 3) hop(to.scale(-0.7).add(0, 0.45, 0), StickRig.Move.FLIP);
    }
    protected void hop(Vec3 v, StickRig.Move m) { setDeltaMovement(v); hasImpulse = true; Net.show(this, Net.MOVE, m.ordinal()); }

    @Override public boolean doHurtTarget(Entity e) {
        boolean hit = super.doHurtTarget(e);
        if (hit && ++combo % 4 == 3 && e instanceof LivingEntity l) Sticks.fling(l, new Vec3(getLookAngle().x * 0.4, 0.55, getLookAngle().z * 0.4));
        return hit;
    }
    @Override public void setTarget(LivingEntity t) { if (!(t instanceof Rival)) super.setTarget(t); }
    @Override protected int calculateFallDamage(float d, float k) { return super.calculateFallDamage(d - 6, k); }
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource d) { return SoundEvents.PLAYER_HURT; }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return SoundEvents.PLAYER_DEATH; }
    @Override public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); t.putString("Look", look()); }
    @Override public void readAdditionalSaveData(CompoundTag t) { super.readAdditionalSaveData(t); if (t.contains("Look")) entityData.set(LOOK, t.getString("Look")); }
}
