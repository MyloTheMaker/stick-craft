package dev.stickcraft.entity;

import dev.stickcraft.Later;
import dev.stickcraft.Net;
import dev.stickcraft.StickCraft;
import dev.stickcraft.Sticks;
import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/** Friends for hire, each with a trade: Mason builds, Flask brews, Clover has wolves, Cog makes things that shoot. And doodles, which fade. */
public class Crew extends TamableAnimal implements Looks {
    public static final int MASON = 0, FLASK = 1, CLOVER = 2, COG = 3, DOODLE = 4;
    private static final String[] NAMES = {"Mason", "Flask", "Clover", "Cog", "Doodle"};
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(Crew.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> LOOK = SynchedEntityData.defineId(Crew.class, EntityDataSerializers.STRING);
    private int left = -1, skill;

    public Crew(EntityType<? extends Crew> t, Level l) { super(t, l); setPersistenceRequired(); }
    public static AttributeSupplier.Builder attributes() { return createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.STEP_HEIGHT, 1); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(ROLE, 0); b.define(LOOK, ""); }
    public int role() { return entityData.get(ROLE); }
    @Override public String look() { return entityData.get(LOOK); }

    public void role(int r) {
        entityData.set(ROLE, r);
        entityData.set(LOOK, (switch (r) {
            case MASON -> StickProfile.of(0xD9883B, 0xFFFFFF, 0, 1, 0, 1, 0);
            case FLASK -> StickProfile.of(0xB05CE0, 0xD9FFB0, 4, 8, 1, 1, 0);
            case CLOVER -> StickProfile.of(0xE88FB4, 0x40302A, 0, 0, 3, 1, 0);
            case COG -> StickProfile.of(0x4C6B8A, 0xFF9B54, 2, 7, 0, 4, 4);
            default -> StickProfile.of(0xF5F5F5, 0x222222, 1, 0, 0, 0, 0);
        }).code());
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(switch (r) { case MASON -> Items.IRON_PICKAXE; case FLASK -> Items.BLAZE_ROD; case CLOVER -> Items.BONE; case COG -> Items.CROSSBOW; default -> Items.AIR; }));
        setDropChance(EquipmentSlot.MAINHAND, 0);
        if (r != DOODLE) { setCustomName(Component.literal(NAMES[r])); }
    }

    public static Crew doodle(ServerLevel l, Player owner, Vec3 at) {
        Crew c = new Crew(StickCraft.CREW.get(), l);
        c.role(DOODLE); c.left = 1200; c.tame(owner); c.moveTo(at.x, at.y, at.z, owner.getYRot(), 0);
        StickProfile p = StickProfile.of(Sticks.color(owner), 0xFFFFFF, l.random.nextInt(2), 0, 0, l.random.nextInt(3), l.random.nextInt(2));
        p.thick = 75 + l.random.nextInt(50); p.head = 90 + l.random.nextInt(50); p.bounce = 45;
        c.entityData.set(LOOK, p.code());
        return c;
    }
    /** Looks just like them. */
    public void copy(Player p) { StickProfile l = Sticks.look(p); if (l != null) entityData.set(LOOK, l.code()); setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)); }
    public void join(Player p) { tame(p); setOrderedToSit(false); level().broadcastEntityEvent(this, (byte) 7); emote(0); }
    private void emote(int e) { Net.show(this, Net.EMOTE, e); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.45f));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.2, 7, 3));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this));
        targetSelector.addGoal(4, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(this, Rival.class, true));
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor l, DifficultyInstance d, MobSpawnType why, SpawnGroupData g) {
        if (look().isEmpty()) role(random.nextInt(4));
        return super.finalizeSpawn(l, d, why, g);
    }

    @Override public void onAddedToLevel() { super.onAddedToLevel(); if (!level().isClientSide && look().isEmpty()) role(random.nextInt(4)); }

    @Override public InteractionResult mobInteract(Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h);
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!isTame()) {
            if (s.is(Items.GOLD_INGOT) || s.is(Items.EMERALD) || s.is(StickCraft.PIXEL.get())) { s.consume(1, p); join(p); p.displayClientMessage(Component.translatable("stickcraft.crew.joined", getDisplayName()), true); }
            else { emote(0); p.displayClientMessage(Component.translatable("stickcraft.crew.hire", getDisplayName(), Component.translatable("stickcraft.crew." + role())), true); }
            return InteractionResult.SUCCESS;
        }
        if (!isOwnedBy(p)) return InteractionResult.PASS;
        var food = s.getFoodProperties(this);
        if (food != null && getHealth() < getMaxHealth()) { heal(food.nutrition() * 2); s.consume(1, p); level().playSound(null, blockPosition(), SoundEvents.GENERIC_EAT, getSoundSource(), 1, 1); return InteractionResult.SUCCESS; }
        setOrderedToSit(!isOrderedToSit()); jumping = false; navigation.stop(); setTarget(null);
        emote(isOrderedToSit() ? 2 : -1);
        p.displayClientMessage(Component.translatable(isOrderedToSit() ? "stickcraft.crew.stay" : "stickcraft.crew.follow", getDisplayName()), true);
        return InteractionResult.SUCCESS;
    }

    @Override public void aiStep() {
        super.aiStep();
        updateSwingTime();
        if (!(level() instanceof ServerLevel l) || !isAlive()) return;
        if (left > 0 && --left == 0) { l.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 20, 0.3, 0.6, 0.3, 0.02); discard(); return; }
        if (getTarget() != null && onGround() && random.nextInt(60) == 0) { setDeltaMovement(getDeltaMovement().add(0, 0.5, 0)); hasImpulse = true; Net.show(this, Net.MOVE, StickRig.Move.FLIP.ordinal()); }
        LivingEntity owner = getOwner();
        if (owner == null || owner.level() != l || distanceToSqr(owner) > 900 || isOrderedToSit() || --skill > 0) return;
        LivingEntity t = getTarget();
        switch (role()) {
            case MASON -> { // doesn't let you fall
                if (owner.fallDistance > 6 && owner.getDeltaMovement().y < -0.5) {
                    BlockPos b = BlockPos.containing(owner.position().add(owner.getDeltaMovement().scale(3)));
                    int y = b.getY(); while (y > l.getMinBuildHeight() && y > b.getY() - 40 && l.getBlockState(b.atY(y)).canBeReplaced()) y--;
                    if (b.getY() - y < 24) { for (BlockPos q : BlockPos.betweenClosed(b.atY(y + 1).offset(-1, 0, -1), b.atY(y + 1).offset(1, 0, 1))) if (l.getBlockState(q).canBeReplaced()) { BlockPos at = q.immutable(); l.setBlock(at, net.minecraft.world.level.block.Blocks.SLIME_BLOCK.defaultBlockState(), 3); Later.in(100, () -> { if (l.getBlockState(at).is(net.minecraft.world.level.block.Blocks.SLIME_BLOCK)) l.removeBlock(at, false); }); } skill = 120; cast(); }
                } else skill = 2;
            }
            case FLASK -> {
                if (owner.getHealth() < owner.getMaxHealth() * 0.6) { owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1)); owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 0)); l.sendParticles(ParticleTypes.HAPPY_VILLAGER, owner.getX(), owner.getY(0.6), owner.getZ(), 15, 0.4, 0.5, 0.4, 0); l.playSound(null, owner.blockPosition(), SoundEvents.SPLASH_POTION_BREAK, getSoundSource(), 0.8f, 1); skill = 240; cast(); }
                else if (t != null) { owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200)); t.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1)); skill = 260; cast(); } else skill = 20;
            }
            case CLOVER -> {
                if (t != null) { for (int i = 0; i < 2; i++) { Wolf w = EntityType.WOLF.create(l); if (w == null || !(owner instanceof Player p)) break; w.moveTo(getX() + random.nextDouble() * 2 - 1, getY(), getZ() + random.nextDouble() * 2 - 1, getYRot(), 0); w.tame(p); w.setTarget(t); l.addFreshEntity(w); Later.in(500, () -> { if (!w.isRemoved()) { l.sendParticles(ParticleTypes.POOF, w.getX(), w.getY(0.5), w.getZ(), 10, 0.2, 0.2, 0.2, 0.02); w.discard(); } }); } skill = 700; cast(); } else skill = 20;
            }
            case COG -> {
                if (t != null && hasLineOfSight(t)) { for (int i = 0; i < 4; i++) Later.in(i * 4, () -> { if (!isAlive() || !t.isAlive()) return; Arrow a = new Arrow(l, this, new ItemStack(Items.ARROW), null); Vec3 v = t.getEyePosition().subtract(a.position()); a.shoot(v.x, v.y + v.horizontalDistance() * 0.08, v.z, 2, 3); a.setBaseDamage(2); a.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED; l.addFreshEntity(a); l.playSound(null, blockPosition(), SoundEvents.CROSSBOW_SHOOT, getSoundSource(), 0.7f, 1.3f); }); skill = 70; cast(); } else skill = 10;
            }
            default -> skill = 200;
        }
    }
    private void cast() { Net.show(this, Net.CAST, 0); }

    @Override public boolean doHurtTarget(net.minecraft.world.entity.Entity e) { swing(InteractionHand.MAIN_HAND); return super.doHurtTarget(e); }
    @Override public boolean wantsToAttack(LivingEntity t, LivingEntity owner) { return Sticks.foe(this, t) && !(t instanceof Player q && owner instanceof Player o && !o.canHarmPlayer(q)); }
    @Override public boolean isAlliedTo(net.minecraft.world.entity.Entity e) { return super.isAlliedTo(e) || e instanceof Crew c && c.getOwnerUUID() != null && c.getOwnerUUID().equals(getOwnerUUID()); }
    @Override public boolean isFood(ItemStack s) { return false; }
    @Override public AgeableMob getBreedOffspring(ServerLevel l, AgeableMob o) { return null; }
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource d) { return SoundEvents.PLAYER_HURT; }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return SoundEvents.PLAYER_DEATH; }
    @Override public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); t.putInt("Role", role()); t.putString("Look", look()); t.putInt("Left", left); }
    @Override public void readAdditionalSaveData(CompoundTag t) { super.readAdditionalSaveData(t); if (!t.contains("Role")) return; entityData.set(ROLE, t.getInt("Role")); entityData.set(LOOK, t.getString("Look")); left = t.getInt("Left"); }
}
