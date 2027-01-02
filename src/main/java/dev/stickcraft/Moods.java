package dev.stickcraft;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Comparator;

/** What gets into mobs: music, lessons, a bad temper, or another shape. Each is an effect, so it's kept and it ends by itself. */
@EventBusSubscriber(modid = StickCraft.ID)
public final class Moods {
    private Moods() {}
    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, StickCraft.ID);
    static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, StickCraft.ID);
    private static class Plain extends MobEffect { Plain(MobEffectCategory c, int color) { super(c, color); } }
    public static final DeferredHolder<MobEffect, MobEffect> MUSIC = EFFECTS.register("music", () -> new Plain(MobEffectCategory.NEUTRAL, 0x7A3FD0)), CALM = EFFECTS.register("calm", () -> new Plain(MobEffectCategory.NEUTRAL, 0xA8E6CF)),
        STUDENT = EFFECTS.register("student", () -> new Plain(MobEffectCategory.BENEFICIAL, 0xFFC83D)), TICKLED = EFFECTS.register("tickled", () -> new Plain(MobEffectCategory.HARMFUL, 0xF26DB0).addAttributeModifier(Attributes.MOVEMENT_SPEED, StickCraft.id("tickled"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)),
        BERSERK = EFFECTS.register("berserk", () -> new Plain(MobEffectCategory.BENEFICIAL, 0xD93A3A).addAttributeModifier(Attributes.SCALE, StickCraft.id("berserk"), 0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL).addAttributeModifier(Attributes.MOVEMENT_SPEED, StickCraft.id("berserk"), 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL).addAttributeModifier(Attributes.ATTACK_DAMAGE, StickCraft.id("berserk"), 5, AttributeModifier.Operation.ADD_VALUE).addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, StickCraft.id("berserk"), 0.5, AttributeModifier.Operation.ADD_VALUE)),
        MIXUP = EFFECTS.register("mixup", () -> new Plain(MobEffectCategory.NEUTRAL, 0xFFF2C8).addAttributeModifier(Attributes.SCALE, StickCraft.id("mixup"), -0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL).addAttributeModifier(Attributes.JUMP_STRENGTH, StickCraft.id("mixup"), 0.12, AttributeModifier.Operation.ADD_VALUE)),
        AWAKE = EFFECTS.register("awakening", () -> new Plain(MobEffectCategory.BENEFICIAL, 0x8FF0FF));
    private static DeferredHolder<Potion, Potion> potion(String n, DeferredHolder<MobEffect, MobEffect> e, int ticks) { return POTIONS.register(n, () -> new Potion("stickcraft_" + n, new MobEffectInstance(e, ticks))); }
    public static final DeferredHolder<Potion, Potion> P_MUSIC = potion("music", MUSIC, 900), P_BERSERK = potion("berserk", BERSERK, 900), P_MIXUP = potion("mixup", MIXUP, 500), P_AWAKE = potion("awakening", AWAKE, 100);
    @SubscribeEvent static void brew(RegisterBrewingRecipesEvent e) {
        var b = e.getBuilder(); b.addMix(Potions.AWKWARD, Items.NOTE_BLOCK, P_MUSIC); b.addMix(Potions.AWKWARD, Items.PORKCHOP, P_BERSERK); b.addMix(Potions.AWKWARD, Items.EGG, P_MIXUP); b.addMix(P_MIXUP, Items.AMETHYST_SHARD, P_AWAKE);
    }

    public static boolean boss(LivingEntity e) { return e.getMaxHealth() > 250 || e.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES) || e instanceof dev.stickcraft.entity.Tyrant; }
    private static boolean busy(LivingEntity e) { return e.hasEffect(MUSIC) || e.hasEffect(CALM) || e.hasEffect(TICKLED); }

    @SubscribeEvent static void target(LivingChangeTargetEvent e) {
        LivingEntity t = e.getNewAboutToBeSetTarget(), m = e.getEntity(); if (t == null) return;
        if (busy(m) || t instanceof Player && (m.hasEffect(STUDENT) || m.hasEffect(BERSERK)) || m.getFirstPassenger() == t) e.setCanceled(true);
    }
    /** Whatever it was up to, it isn't any more. */
    public static void forget(Mob m) { m.setTarget(null); m.getNavigation().stop(); if (m instanceof Warden w) { LivingEntity t = w.getTarget(); if (t != null) w.clearAnger(t); w.getEntityAngryAt().ifPresent(w::clearAnger); w.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET); w.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.DISTURBANCE_LOCATION); } }

    @SubscribeEvent static void added(MobEffectEvent.Added e) {
        if (!(e.getEntity().level() instanceof ServerLevel l) || e.getEffectInstance() == null) return; LivingEntity m = e.getEntity(); var k = e.getEffectInstance().getEffect();
        if (k.is(MIXUP.getId()) && m instanceof Mob b) { int n = e.getEffectInstance().getDuration(); Later.in(0, () -> mix(l, b, n)); }
        if (k.is(AWAKE.getId())) Later.in(0, () -> wake(l, m));
        if (m instanceof Mob b && (k.is(MUSIC.getId()) || k.is(CALM.getId()) || k.is(STUDENT.getId()) || k.is(TICKLED.getId()))) forget(b);
    }
    private static final EntityType<?>[] SHAPES = {EntityType.CHICKEN, EntityType.PIG, EntityType.RABBIT, EntityType.SHEEP, EntityType.FROG, EntityType.COW, EntityType.CAT};
    /** Into something harmless, with what it was kept inside. */
    public static Entity mix(ServerLevel l, Mob m, int ticks) {
        if (!m.isAlive() || m.isRemoved() || boss(m) || m.getPersistentData().contains("stickcraft_was") || m instanceof TamableAnimal t && t.isTame()) return null;
        m.removeEffect(MIXUP); m.stopRiding(); m.ejectPassengers(); if (m.isLeashed()) m.dropLeash(true, true);
        CompoundTag was = new CompoundTag(); if (!m.save(was)) return null;
        EntityType<?> to = SHAPES[l.random.nextInt(SHAPES.length)]; if (to == m.getType()) to = m.getType() == EntityType.CHICKEN ? EntityType.PIG : EntityType.CHICKEN;
        if (!(to.create(l) instanceof Mob n)) return null;
        n.moveTo(m.getX(), m.getY(), m.getZ(), m.getYRot(), 0); n.setPersistenceRequired(); if (m.hasCustomName()) n.setCustomName(m.getCustomName());
        n.getPersistentData().put("stickcraft_was", was); n.getPersistentData().putLong("stickcraft_back", l.getGameTime() + Math.max(40, ticks));
        m.discard(); l.addFreshEntity(n); puff(l, n); return n;
    }
    private static void back(ServerLevel l, LivingEntity n) {
        CompoundTag was = n.getPersistentData().getCompound("stickcraft_was"); n.getPersistentData().remove("stickcraft_was"); n.discard();
        Entity e = EntityType.create(was, l).orElse(null); if (e == null) return; e.moveTo(n.getX(), n.getY(), n.getZ(), n.getYRot(), 0); e.setDeltaMovement(Vec3.ZERO); l.addFreshEntity(e); puff(l, n);
    }
    private static void puff(ServerLevel l, Entity e) { l.sendParticles(ParticleTypes.POOF, e.getX(), e.getY(0.5), e.getZ(), 24, 0.4, 0.5, 0.4, 0.03); l.playSound(null, e.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.NEUTRAL, 1, 1.3f); }
    /** Everything wears off, and they get their shape back. */
    public static void wake(ServerLevel l, LivingEntity e) {
        for (var i : java.util.List.copyOf(e.getActiveEffects())) if (!i.getEffect().is(AWAKE.getId()) && i.getEffect().value().getCategory() != MobEffectCategory.BENEFICIAL) e.removeEffect(i.getEffect());
        l.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY(0.5), e.getZ(), 20, 0.3, 0.6, 0.3, 0.05); if (e.getPersistentData().contains("stickcraft_was")) back(l, e);
    }

    private static final int[] TUNE = {0, 4, 7, 12, 7, 4, 5, 9, 12, 9, 5, 2, 7, 11, 14, 11};
    public static void note(ServerLevel l, Entity e, int n, float loud) { l.playSound(null, e.blockPosition(), SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.NEUTRAL, loud, (float) Math.pow(2, (n - 12) / 12.0)); l.sendParticles(ParticleTypes.NOTE, e.getX(), e.getY(1) + 0.3, e.getZ(), 0, n / 24.0, 0, 0, 1); }

    @SubscribeEvent static void tick(EntityTickEvent.Post ev) {
        if (!(ev.getEntity() instanceof LivingEntity e) || !(e.level() instanceof ServerLevel l) || !e.isAlive()) return;
        if (e.tickCount % 10 == 0 && e.getPersistentData().contains("stickcraft_was") && l.getGameTime() >= e.getPersistentData().getLong("stickcraft_back")) { back(l, e); return; }
        if (e instanceof Mob m && m.getFirstPassenger() instanceof ServerPlayer p && p.isHolding(StickCraft.REINS.get())) { drive(l, m, p); return; }
        if (e.getActiveEffectsMap().isEmpty()) return;
        if (e.hasEffect(MUSIC) && (l.getGameTime() + e.getId()) % 6 == 0) {
            int n = (int) ((l.getGameTime() + e.getId()) / 6); if (!(e instanceof Player) || e.getDeltaMovement().horizontalDistanceSqr() + e.walkDist % 1 > 0.001) note(l, e, TUNE[n % TUNE.length] + 5, 0.5f);
            if (e instanceof Mob m) { m.getNavigation().stop(); m.setYRot(m.getYRot() + (n % 8 < 4 ? 45 : -45)); m.setYBodyRot(m.getYRot()); m.setYHeadRot(m.getYRot()); if (m.onGround() && n % 2 == 0) { m.setDeltaMovement(0, 0.28, 0); m.hurtMarked = true; } }
        }
        if (e.hasEffect(CALM) && e.tickCount % 20 == 0) l.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY(0.9), e.getZ(), 2, 0.3, 0.2, 0.3, 0);
        if (e.hasEffect(TICKLED) && e.tickCount % 6 == 0) { l.sendParticles(ParticleTypes.HEART, e.getX(), e.getY(1), e.getZ(), 1, 0.3, 0.1, 0.3, 0); if (e instanceof Mob m) { m.getNavigation().stop(); m.setYHeadRot(m.getYHeadRot() + (e.tickCount % 12 == 0 ? 35 : -35)); } }
        if (e instanceof Mob m && !busy(m) && (m.hasEffect(STUDENT) || m.hasEffect(BERSERK))) brawl(l, m);
    }
    /** Goes for monsters, whatever it is itself. */
    private static void brawl(ServerLevel l, Mob m) {
        if (m.tickCount % 10 == 0) {
            LivingEntity t = l.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(14, 5, 14), q -> q != m && q instanceof Enemy && q.isAlive() && !q.hasEffect(STUDENT) && m.hasLineOfSight(q)).stream().min(Comparator.comparingDouble(m::distanceToSqr)).orElse(null);
            if (t != m.getTarget()) m.setTarget(t); if (t != null) m.getNavigation().moveTo(t, m.hasEffect(BERSERK) ? 1.6 : 1.25);
            if (m.hasEffect(BERSERK)) l.sendParticles(ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getY(1), m.getZ(), 1, 0.3, 0.1, 0.3, 0);
        }
        LivingEntity t = m.getTarget(); if (t == null || m.tickCount % 14 != 0 || m.distanceTo(t) > 1.4 + (m.getBbWidth() + t.getBbWidth()) / 2) return;
        m.swing(net.minecraft.world.InteractionHand.MAIN_HAND); t.hurt(l.damageSources().mobAttack(m), m.hasEffect(BERSERK) ? 8 : 4); Sticks.fling(t, t.position().subtract(m.position()).multiply(1, 0, 1).normalize().scale(m.hasEffect(BERSERK) ? 0.9 : 0.35).add(0, 0.3, 0));
    }
    /** Somebody holds the reins. */
    private static void drive(ServerLevel l, Mob m, ServerPlayer p) {
        m.setTarget(null); m.getNavigation().stop(); m.resetFallDistance(); Vec3 look = p.getLookAngle(), flat = new Vec3(look.x, 0, look.z).normalize(), left = new Vec3(flat.z, 0, -flat.x), go = flat.scale(p.zza).add(left.scale(p.xxa)); double k = go.length(); if (k > 1) go = go.scale(1 / k);
        boolean flies = m instanceof FlyingMob || m instanceof FlyingAnimal || m.isNoGravity() || m instanceof net.minecraft.world.entity.ambient.Bat;
        if (k > 0.05) { m.setYRot((float) Math.toDegrees(Math.atan2(-go.x, go.z))); m.setYBodyRot(m.getYRot()); m.setYHeadRot(m.getYRot()); }
        Vec3 v = m.getDeltaMovement();
        if (flies) { double up = p.jumping ? 0.32 : k > 0.05 ? look.y * 0.4 : 0; m.setDeltaMovement(v.lerp(go.scale(0.5).add(0, up, 0), 0.25)); }
        else {
            double speed = Math.max(0.16, Math.min(0.42, m.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.1)); double y = v.y;
            if (m.isInLiquid()) y = 0.12; else if (m.onGround() && (p.jumping || m.horizontalCollision && k > 0.05)) y = 0.62;
            m.setDeltaMovement(go.x * speed, y, go.z * speed); if (m.isInLava() && !m.fireImmune()) p.stopRiding();
        }
        m.hurtMarked = true;
    }
}
