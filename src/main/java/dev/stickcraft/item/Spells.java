package dev.stickcraft.item;

import dev.stickcraft.Later;
import dev.stickcraft.Powers;
import dev.stickcraft.Sticks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What staffs do, whichever staff it is. Server side; none of it breaks blocks. */
public final class Spells {
    private Spells() {}

    static List<LivingEntity> near(ServerLevel l, LivingEntity by, Vec3 at, double r) { return l.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r), e -> e.position().distanceTo(at) <= r + 1 && Sticks.foe(by, e)); }
    /** You and yours. */
    static List<LivingEntity> friends(ServerLevel l, LivingEntity by, double r) {
        return l.getEntitiesOfClass(LivingEntity.class, by.getBoundingBox().inflate(r), e -> e == by || e instanceof Player p && !p.isSpectator() && !(by instanceof Player b && b.canHarmPlayer(p) && !b.isAlliedTo(p) && p.getLastHurtByMob() == by) || by.isAlliedTo(e) || e instanceof net.minecraft.world.entity.TamableAnimal t && by.getUUID().equals(t.getOwnerUUID()));
    }

    /** A burst that hurts foes and throws them, and leaves the ground alone. */
    static void boom(ServerLevel l, LivingEntity by, Vec3 at, double r, float hurt) {
        l.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, (int) Math.max(2, r * 2), r / 3, r / 4, r / 3, 0);
        l.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), by.getSoundSource(), 1, 1.1f);
        for (LivingEntity e : near(l, by, at, r)) { e.invulnerableTime = 0; e.hurt(l.damageSources().indirectMagic(by, by), hurt); Sticks.fling(e, e.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.7).add(0, 0.5, 0)); }
    }
    static void fireball(ServerLevel l, LivingEntity by, Vec3 at, double r, float hurt) { fireball(l, by, hand(by), at, r, hurt); }
    static void fireball(ServerLevel l, LivingEntity by, Vec3 from, Vec3 at, double r, float hurt) {
        l.playSound(null, by.blockPosition(), SoundEvents.BLAZE_SHOOT, by.getSoundSource(), 1, 0.9f);
        Hurled.launch(l, by, Blocks.MAGMA_BLOCK.defaultBlockState(), from, at, 5, v -> { boom(l, by, v, r, hurt); l.sendParticles(ParticleTypes.FLAME, v.x, v.y + 0.3, v.z, 40, 0.4, 0.4, 0.4, 0.12); for (LivingEntity e : near(l, by, v, r)) e.igniteForSeconds(4); });
    }
    /** In the color of the staff's glow, if it has one. */
    static ParticleOptions glow(LivingEntity by, ParticleOptions usual) { int c = Staffs.isAny(by.getMainHandItem()) ? Staffs.look(by.getMainHandItem()).now(2, by.tickCount / 20.0) : -1; return c < 0 ? usual : new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), 1.3f); }
    static Vec3 hand(LivingEntity e) { return e.getEyePosition().add(e.getLookAngle().scale(0.9)).subtract(0, 0.4, 0); }

    static void arrows(ServerLevel l, LivingEntity by, int n) {
        Vec3 d = by.getLookAngle();
        l.playSound(null, by.blockPosition(), SoundEvents.CROSSBOW_SHOOT, by.getSoundSource(), 1, 0.9f);
        for (int i = 0; i < n; i++) { Arrow a = new Arrow(l, by, new ItemStack(Items.ARROW), null); a.pickup = AbstractArrow.Pickup.DISALLOWED; a.setBaseDamage(2.5); a.shoot(d.x, d.y + (i - (n - 1) / 2.0) * 0.035, d.z, 2.8f, 1); l.addFreshEntity(a); }
    }

    /** Straight ahead through everyone, up to the first wall. Where it ended. */
    static Vec3 ray(ServerLevel l, LivingEntity by, double reach, float hurt, ParticleOptions dots, boolean burn) {
        Vec3 eye = by.getEyePosition(), to = l.clip(new ClipContext(eye, eye.add(by.getLookAngle().scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, by)).getLocation(), from = hand(by);
        double d = to.distanceTo(from);
        for (double x = 0.6; x < d; x += 0.4) { Vec3 v = from.lerp(to, x / d); l.sendParticles(dots, v.x, v.y, v.z, 1, 0.03, 0.03, 0.03, 0); }
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.8), e -> Sticks.foe(by, e))) {
            if (e.getBoundingBox().inflate(0.45).clip(from, to).isEmpty() && !e.getBoundingBox().inflate(0.45).contains(from)) continue;
            e.invulnerableTime = 0; e.hurt(l.damageSources().indirectMagic(by, by), hurt); if (burn) e.igniteForSeconds(3);
        }
        return to;
    }

    static void push(ServerLevel l, LivingEntity by, double r, float hurt) {
        Vec3 o = by.position();
        for (int i = 0; i < 48; i++) { double a = i * Math.PI / 24; l.sendParticles(ParticleTypes.CLOUD, o.x + Math.cos(a), o.y + 0.6, o.z + Math.sin(a), 0, Math.cos(a), 0.05, Math.sin(a), 0.9); }
        l.playSound(null, by.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), by.getSoundSource(), 1.2f, 0.8f);
        for (LivingEntity e : near(l, by, o, r)) { e.hurt(l.damageSources().indirectMagic(by, by), hurt); Sticks.fling(e, e.position().subtract(o).multiply(1, 0, 1).normalize().scale(1.7).add(0, 0.5, 0)); }
        back(l, by, r);
    }
    /** Arrows and the like fly back to where they came from. */
    private static void back(ServerLevel l, LivingEntity by, double r) {
        for (Projectile q : l.getEntitiesOfClass(Projectile.class, by.getBoundingBox().inflate(r), q -> q.getOwner() != by && q.getDeltaMovement().lengthSqr() > 0.02)) { q.setDeltaMovement(q.getDeltaMovement().scale(-1.1)); q.setOwner(by); q.hurtMarked = true; l.sendParticles(ParticleTypes.ENCHANTED_HIT, q.getX(), q.getY(), q.getZ(), 6, 0.1, 0.1, 0.1, 0.1); }
    }
    static void shield(ServerLevel l, LivingEntity by, int ticks) {
        by.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ticks, 1)); int[] t = {0};
        l.playSound(null, by.blockPosition(), SoundEvents.BEACON_ACTIVATE, by.getSoundSource(), 0.8f, 1.6f);
        Later.every(0, () -> {
            if (!by.isAlive() || by.isRemoved() || by.level() != l || ++t[0] > ticks) return true;
            back(l, by, 2.6);
            if (t[0] % 2 == 0) for (int i = 0; i < 3; i++) { double a = t[0] * 0.25 + i * Math.PI * 2 / 3; l.sendParticles(ParticleTypes.END_ROD, by.getX() + Math.cos(a) * 1.5, by.getY(0.5) + Math.sin(t[0] * 0.12 + i) * 0.7, by.getZ() + Math.sin(a) * 1.5, 1, 0, 0, 0, 0); }
            if (t[0] % 10 == 0) for (LivingEntity e : near(l, by, by.position(), 1.6)) Sticks.fling(e, e.position().subtract(by.position()).multiply(1, 0, 1).normalize().scale(0.8).add(0, 0.25, 0));
            return false;
        });
    }

    /** Across your lane, a few blocks ahead; it fades like all ink. */
    static void raise(ServerLevel l, Player p) {
        Vec3 d = Vec3.directionFromRotation(0, p.getYRot()); boolean x = Math.abs(d.x) > Math.abs(d.z);
        BlockPos o = BlockPos.containing(p.position().add(0, 0.1, 0)).offset(x ? (d.x > 0 ? 3 : -3) : 0, 0, x ? 0 : d.z > 0 ? 3 : -3);
        for (int y = 0; y < 5; y++) { int h = y; Later.in(y * 2, () -> { for (int k = -2; k <= 2; k++) Stylus.ink(l, p, o.offset(x ? 0 : k, h, x ? k : 0)); l.playSound(null, o, SoundEvents.BRUSH_GENERIC, p.getSoundSource(), 1, 0.8f + h * 0.1f); }); }
    }

    static int bless(ServerLevel l, LivingEntity by, double r, boolean all) {
        List<LivingEntity> es = friends(l, by, r);
        for (LivingEntity e : es) {
            for (MobEffectInstance i : List.copyOf(e.getActiveEffects())) if (i.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) e.removeEffect(i.getEffect());
            e.heal(all ? e.getMaxHealth() : 8); e.clearFire(); if (all && e instanceof Player p) { p.getFoodData().eat(20, 1); }
            e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1)); e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 400)); e.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 1));
            l.sendParticles(ParticleTypes.HEART, e.getX(), e.getY(1) + 0.3, e.getZ(), 5, 0.3, 0.2, 0.3, 0);
        }
        l.playSound(null, by.blockPosition(), SoundEvents.PLAYER_LEVELUP, by.getSoundSource(), 0.7f, 1.5f);
        return es.size();
    }
    /** They flicker to and fro and can't do much. */
    static void glitch(ServerLevel l, LivingEntity by, Vec3 at) {
        List<LivingEntity> es = near(l, by, at, 6); int[] t = {0};
        for (LivingEntity e : es) for (net.minecraft.core.Holder<MobEffect> m : List.of(MobEffects.CONFUSION, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS, MobEffects.GLOWING)) e.addEffect(new MobEffectInstance(m, 140, 1));
        l.playSound(null, BlockPos.containing(at), SoundEvents.ILLUSIONER_CAST_SPELL, by.getSoundSource(), 1, 0.6f);
        Later.every(0, () -> {
            if (++t[0] % 7 == 0) for (LivingEntity e : es) {
                if (!e.isAlive() || e.level() != l || e instanceof Player) continue;
                Vec3 v = new Vec3((l.random.nextDouble() - 0.5) * 2.4, 0, 0).yRot(l.random.nextBoolean() ? 0 : Mth90);
                if (l.noCollision(e, e.getBoundingBox().move(v))) e.teleportTo(e.getX() + v.x, e.getY(), e.getZ() + v.z);
                e.invulnerableTime = 0; e.hurt(l.damageSources().indirectMagic(by, by), 1); l.sendParticles(ParticleTypes.WITCH, e.getX(), e.getY(0.5), e.getZ(), 10, 0.3, 0.6, 0.3, 0);
            }
            return t[0] > 120;
        });
    }
    private static final float Mth90 = (float) (Math.PI / 2);

    /** Where somebody points: whoever can be lifted there. */
    static LivingEntity target(ServerLevel l, LivingEntity by, double reach) {
        Vec3 eye = by.getEyePosition(), to = l.clip(new ClipContext(eye, eye.add(by.getLookAngle().scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, by)).getLocation();
        var h = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(l, by, eye, to, by.getBoundingBox().expandTowards(to.subtract(eye)).inflate(1), q -> q instanceof LivingEntity && q.isPickable() && !q.isSpectator(), 0.4f);
        return h != null && h.getEntity() instanceof LivingEntity e ? e : null;
    }
    /** As long as the staff is held up, they hang in the air where you point. Then they fly. */
    static boolean hold(ServerLevel l, Player p) {
        LivingEntity e = target(l, p, 24);
        if (e == null || !Sticks.foe(p, e) && !(e instanceof Mob) || e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon || e.getMaxHealth() > 250 || e.isPassenger()) return false;
        double far = Math.max(3, Math.min(10, e.distanceTo(p))); int[] t = {0};
        l.playSound(null, p.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, p.getSoundSource(), 0.6f, 1.6f);
        Later.every(0, () -> {
            if (!e.isAlive() || e.level() != l || p.level() != l || p.isRemoved()) return true;
            boolean up = p.isAlive() && p.isUsingItem() && p.getUseItem().getItem() instanceof CommandStaff && ++t[0] < 200;
            Vec3 look = p.getLookAngle(); e.resetFallDistance();
            if (up) {
                Vec3 to = p.getEyePosition().add(look.scale(far)).subtract(0, e.getBbHeight() / 2, 0), d = to.subtract(e.position());
                e.setDeltaMovement(d.scale(0.35).add(0, 0.04, 0)); e.hurtMarked = true; l.sendParticles(ParticleTypes.ENCHANT, e.getX(), e.getY(0.5), e.getZ(), 4, 0.4, 0.6, 0.4, 0.1); return false;
            }
            e.setDeltaMovement(look.scale(1.9).add(0, 0.25, 0)); e.hurtMarked = true; int[] n = {0};
            l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, p.getSoundSource(), 1, 0.7f);
            Later.every(3, () -> { if (!e.isAlive() || ++n[0] > 60) return true; if (!e.onGround() && !e.horizontalCollision) return false; if (Sticks.foe(p, e)) e.hurt(l.damageSources().indirectMagic(p, p), 8); boom(l, p, e.position(), 2.5, 5); return true; });
            return true;
        });
        return true;
    }

    /** Everyone in reach falls towards it, until it bursts. */
    static void hole(ServerLevel l, LivingEntity by, Vec3 where) {
        Vec3 at = where.add(0, 1.6, 0); int[] t = {0};
        l.playSound(null, BlockPos.containing(at), SoundEvents.END_PORTAL_SPAWN, by.getSoundSource(), 0.6f, 1.6f);
        Later.every(0, () -> {
            l.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 6, 0.35, 0.35, 0.35, 0.01); l.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 14, 1.2, 1.2, 1.2, 0.05);
            for (LivingEntity e : near(l, by, at, 12)) { Vec3 d = at.subtract(e.getBoundingBox().getCenter()); double k = d.length(); if (k > 0.6) { e.setDeltaMovement(e.getDeltaMovement().scale(0.75).add(d.scale(0.16 / k)).add(0, 0.05, 0)); e.hurtMarked = true; } e.resetFallDistance(); if (t[0] % 10 == 0 && k < 2.5) { e.invulnerableTime = 0; e.hurt(l.damageSources().indirectMagic(by, by), 3); } }
            if (++t[0] < 80) return false;
            boom(l, by, at, 6, 16); l.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0); return true;
        });
    }
    static void meteors(ServerLevel l, LivingEntity by, Vec3 at) {
        for (int i = 0; i < 9; i++) Later.in(i * 5, () -> {
            Vec3 to = at.add((l.random.nextDouble() - 0.5) * 9, 0, (l.random.nextDouble() - 0.5) * 2.5), from = to.add((l.random.nextDouble() - 0.5) * 8, 16, 0);
            BlockState s = (l.random.nextBoolean() ? Blocks.MAGMA_BLOCK : Blocks.NETHERRACK).defaultBlockState();
            Hurled.launch(l, by, s, from, to, 8, v -> { boom(l, by, v, 3.2, 9); l.sendParticles(ParticleTypes.LAVA, v.x, v.y + 0.3, v.z, 8, 0.3, 0.2, 0.3, 0); });
        });
    }
    private static final Block[] WORLDS = {Blocks.GRASS_BLOCK, Blocks.NETHERRACK, Blocks.END_STONE, Blocks.STONE, Blocks.CRIMSON_NYLIUM, Blocks.PURPUR_BLOCK, Blocks.BLUE_ICE, Blocks.MAGMA_BLOCK, Blocks.OBSIDIAN};
    static void worlds(ServerLevel l, LivingEntity by) {
        for (int i = 0; i < 18; i++) { int n = i; Later.in(i * 2, () -> {
            if (!by.isAlive() || by.level() != l) return;
            Vec3 at = CommandStaff.aim(by, 40).add((l.random.nextDouble() - 0.5) * 2, 0.5, (l.random.nextDouble() - 0.5)), from = by.getEyePosition().add(Math.cos(n * 1.3) * 1.6, 1 + Math.sin(n * 1.3) * 0.9, 0);
            Hurled.launch(l, by, WORLDS[n % WORLDS.length].defaultBlockState(), from, at, 9, null); l.playSound(null, by.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, by.getSoundSource(), 0.5f, 1.3f);
        }); }
    }
    /** Mobs and whatever flies hang where they are. Players just get very slow. */
    static void stop(ServerLevel l, LivingEntity by, int ticks) {
        Map<Entity, Vec3[]> was = new HashMap<>(); int[] t = {0};
        l.playSound(null, by.blockPosition(), SoundEvents.BELL_RESONATE, by.getSoundSource(), 1, 0.6f);
        Later.every(0, () -> {
            boolean end = ++t[0] > ticks || !by.isAlive() || by.level() != l;
            if (!end && t[0] % 5 == 1) for (Entity e : l.getEntities(by, by.getBoundingBox().inflate(32), q -> q instanceof LivingEntity e ? Sticks.foe(by, e) : q instanceof Projectile p && p.getOwner() != by)) was.computeIfAbsent(e, k -> new Vec3[]{k.position(), k.getDeltaMovement()});
            for (var q : new ArrayList<>(was.entrySet())) {
                Entity e = q.getKey(); if (e.isRemoved()) { was.remove(e); continue; }
                if (e instanceof Player p) { if (t[0] % 10 == 1) { p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 6)); p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 15, 4)); } continue; }
                if (end) { e.setDeltaMovement(q.getValue()[1]); e.hurtMarked = true; continue; }
                Vec3 v = q.getValue()[0]; e.setPos(v); e.setDeltaMovement(Vec3.ZERO); e.hurtMarked = true; if (e instanceof LivingEntity m && t[0] % 10 == 1) { m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 15, 9, false, false)); l.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getY(0.7), m.getZ(), 2, 0.3, 0.5, 0.3, 0); }
            }
            return end;
        });
    }
    static boolean blink(ServerPlayer p, double far) { return Powers.blink(p, far); }
}
