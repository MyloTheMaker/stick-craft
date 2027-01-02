package dev.stickcraft.item;

import dev.stickcraft.Later;
import dev.stickcraft.Sticks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A staff with the core of one of the worlds in it: the Nether, the End or the sea. */
public class WorldStaff extends CommandStaff {
    public static final int NETHER = 1, END = 2, SEA = 3;
    private static final String[][] POWERS = {{}, {"flames", "ghast", "eruption", "inferno"}, {"seekers", "warpshort", "breath", "gravity"}, {"wave", "bubble", "tridents", "whirlpool"}};
    private static final int[][] WAIT = {{}, {16, 40, 80, 160}, {40, 16, 140, 120}, {50, 60, 90, 180}};
    public final int world;
    public WorldStaff(Properties p, int world) { super(p, POWERS[world]); this.world = world; }

    @Override protected InteractionResultHolder<ItemStack> act(Level l, Player p, InteractionHand h, ItemStack s) {
        int m = mode(s);
        if (l instanceof ServerLevel sl && !power(sl, p, world, m, aim(p, 32))) return InteractionResultHolder.fail(s);
        if (l instanceof ServerLevel sl && !(world == END && m == 1)) Staffs.echo(sl, p, s, () -> power(sl, p, world, m, aim(p, 32)));
        Staffs.rest(p, s, WAIT[world][m]);
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }
    public static boolean power(ServerLevel l, LivingEntity by, int world, int m, Vec3 at) {
        switch (world * 10 + m) {
            case 10 -> flames(l, by);
            case 11 -> { for (int i = -1; i <= 1; i++) { int n = i; Later.in((i + 1) * 4, () -> Spells.fireball(l, by, at.add(n * 1.2, n * 0.8, 0), 3, 8)); } l.playSound(null, by.blockPosition(), SoundEvents.GHAST_WARN, by.getSoundSource(), 0.7f, 1); }
            case 12 -> line(l, by, 11, 3, (v, hit) -> { l.sendParticles(ParticleTypes.LAVA, v.x, v.y + 0.2, v.z, 6, 0.3, 0.1, 0.3, 0); l.sendParticles(ParticleTypes.FLAME, v.x, v.y + 1, v.z, 24, 0.2, 0.9, 0.2, 0.04); l.playSound(null, BlockPos.containing(v), SoundEvents.LAVA_POP, by.getSoundSource(), 1, 0.8f); for (LivingEntity e : hit) { hurt(l, by, e, 9); e.igniteForSeconds(5); Sticks.fling(e, new Vec3(0, 0.9, 0)); } });
            case 13 -> { for (int i = 1; i <= 3; i++) { double r = i * 2.3; Later.in(i * 4, () -> { Vec3 o = by.position(); for (int k = 0; k < 40; k++) { double a = k * Math.PI / 20; l.sendParticles(ParticleTypes.FLAME, o.x + Math.cos(a) * r, o.y + 0.3, o.z + Math.sin(a) * r, 2, 0.1, 0.3, 0.1, 0.02); } for (LivingEntity e : Spells.near(l, by, o, r)) { hurt(l, by, e, 6); e.igniteForSeconds(6); } }); } l.playSound(null, by.blockPosition(), SoundEvents.FIRECHARGE_USE, by.getSoundSource(), 1, 0.6f); }
            case 20 -> seekers(l, by, at);
            case 21 -> { return by instanceof ServerPlayer p && Spells.blink(p, 30); }
            case 22 -> breath(l, by, at);
            case 23 -> CommandStaff.cast(l, by, 2, at);
            case 30 -> line(l, by, 14, 2, (v, hit) -> { for (int y = 0; y < 3; y++) l.sendParticles(ParticleTypes.SPLASH, v.x, v.y + y * 0.7 + 0.2, v.z, 14, 0.3, 0.3, 0.3, 0.1); l.sendParticles(ParticleTypes.BUBBLE_POP, v.x, v.y + 1, v.z, 14, 0.3, 0.8, 0.3, 0.05); l.playSound(null, BlockPos.containing(v), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, by.getSoundSource(), 0.5f, 1); Vec3 d = by.getLookAngle().multiply(1, 0, 1).normalize(); for (LivingEntity e : hit) { hurt(l, by, e, 6); e.clearFire(); Sticks.fling(e, d.scale(1.5).add(0, 0.45, 0)); } });
            case 31 -> bubble(l, by, at);
            case 32 -> { for (int i = 0; i < 6; i++) Later.in(i * 4, () -> { Vec3 to = at.add((l.random.nextDouble() - 0.5) * 5, 0, (l.random.nextDouble() - 0.5) * 1.5); var t = new net.minecraft.world.entity.projectile.ThrownTrident(l, by, new ItemStack(net.minecraft.world.item.Items.TRIDENT)); t.setPos(to.x, to.y + 14, to.z); t.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED; t.setDeltaMovement(0, -1.8, 0); l.addFreshEntity(t); Later.in(70, t::discard); l.playSound(null, BlockPos.containing(to), SoundEvents.TRIDENT_THROW.value(), by.getSoundSource(), 0.7f, 1); }); }
            default -> whirlpool(l, by, at);
        }
        return true;
    }
    private static void hurt(ServerLevel l, LivingEntity by, LivingEntity e, float n) { e.invulnerableTime = 0; e.hurt(l.damageSources().indirectMagic(by, by), n); }

    private static void flames(ServerLevel l, LivingEntity by) {
        l.playSound(null, by.blockPosition(), SoundEvents.BLAZE_SHOOT, by.getSoundSource(), 1, 1.2f); Vec3 d = by.getLookAngle(), from = Spells.hand(by);
        for (int i = 0; i < 60; i++) { Vec3 v = d.add((l.random.nextDouble() - 0.5) * 0.45, (l.random.nextDouble() - 0.5) * 0.45, (l.random.nextDouble() - 0.5) * 0.45).scale(0.3 + l.random.nextDouble() * 0.5); l.sendParticles(i % 4 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, from.x, from.y, from.z, 0, v.x, v.y, v.z, 1); }
        for (LivingEntity e : Spells.near(l, by, by.getEyePosition().add(d.scale(4.5)), 5)) if (e.getBoundingBox().getCenter().subtract(by.getEyePosition()).normalize().dot(d) > 0.72 && by.hasLineOfSight(e)) { hurt(l, by, e, 6); e.igniteForSeconds(6); }
    }
    private interface Stop { void at(Vec3 v, List<LivingEntity> hit); }
    /** Runs over the ground, straight ahead. Everyone is hit once. */
    private static void line(ServerLevel l, LivingEntity by, int long_, int every, Stop what) {
        Vec3 way = Vec3.directionFromRotation(0, by.getYRot()), from = by.position(); int[] n = {0}; Set<Integer> done = new HashSet<>();
        Later.every(0, () -> {
            if (n[0]++ % every != 0) return false; int k = n[0] / every + 1; Vec3 v = from.add(way.scale(k * 1.1)); BlockPos at = BlockPos.containing(v.x, v.y + 0.5, v.z);
            for (int i = 0; i < 3 && l.getBlockState(at.below()).getCollisionShape(l, at.below()).isEmpty(); i++) at = at.below(); for (int i = 0; i < 2 && !l.getBlockState(at).getCollisionShape(l, at).isEmpty(); i++) at = at.above();
            what.at(new Vec3(v.x, at.getY(), v.z), l.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(0.8, 1.4, 0.8), e -> Sticks.foe(by, e) && done.add(e.getId())));
            return k >= long_ || !by.isAlive();
        });
    }
    /** Little lights that find somebody. */
    private static void seekers(ServerLevel l, LivingEntity by, Vec3 at) {
        List<LivingEntity> es = Spells.near(l, by, at, 12); l.playSound(null, by.blockPosition(), SoundEvents.SHULKER_SHOOT, by.getSoundSource(), 1, 1);
        for (int i = 0; i < 5; i++) {
            LivingEntity t = es.isEmpty() ? null : es.get(i % es.size()); double a = i * 1.26; Vec3[] q = {Spells.hand(by), by.getLookAngle().scale(0.5).add(Math.cos(a) * 0.35, 0.25 + Math.sin(a) * 0.35, 0)}; int[] n = {0};
            Later.every(i * 2, () -> {
                Vec3 to = t != null && t.isAlive() ? t.getBoundingBox().getCenter() : at; q[1] = q[1].scale(0.86).add(to.subtract(q[0]).normalize().scale(0.16)); q[0] = q[0].add(q[1]);
                l.sendParticles(ParticleTypes.END_ROD, q[0].x, q[0].y, q[0].z, 1, 0, 0, 0, 0); l.sendParticles(ParticleTypes.PORTAL, q[0].x, q[0].y, q[0].z, 2, 0.05, 0.05, 0.05, 0.1);
                if (t != null && t.isAlive() && t.getBoundingBox().inflate(0.4).contains(q[0])) { hurt(l, by, t, 5); t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 1)); l.playSound(null, t.blockPosition(), SoundEvents.SHULKER_BULLET_HIT, by.getSoundSource(), 1, 1); return true; }
                return ++n[0] > 70 || t == null && q[0].distanceTo(at) < 0.6;
            });
        }
    }
    private static void breath(ServerLevel l, LivingEntity by, Vec3 at) {
        int[] n = {0}; l.playSound(null, BlockPos.containing(at), SoundEvents.ENDER_DRAGON_GROWL, by.getSoundSource(), 0.4f, 1.6f);
        Later.every(0, () -> { l.sendParticles(ParticleTypes.DRAGON_BREATH, at.x, at.y + 0.3, at.z, 14, 1.9, 0.2, 1.9, 0.01); if (n[0] % 10 == 0) for (LivingEntity e : Spells.near(l, by, at, 3.5)) hurt(l, by, e, 4); return ++n[0] > 120; });
    }
    private static void bubble(ServerLevel l, LivingEntity by, Vec3 at) {
        List<LivingEntity> es = Spells.near(l, by, at, 3.5); int[] n = {0}; l.playSound(null, BlockPos.containing(at), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, by.getSoundSource(), 1, 1);
        Later.every(0, () -> {
            boolean end = ++n[0] > 70;
            for (LivingEntity e : es) { if (!e.isAlive() || e.level() != l) continue; if (end) { Spells.boom(l, by, e.position(), 2, 7); continue; } e.setDeltaMovement(0, n[0] < 40 ? 0.09 : 0.01, 0); e.hurtMarked = true; e.resetFallDistance(); for (int k = 0; k < 4; k++) { double a = l.random.nextDouble() * 6.28, b = l.random.nextDouble() * 3.14, r = e.getBbHeight() * 0.65; l.sendParticles(ParticleTypes.BUBBLE_POP, e.getX() + Math.cos(a) * Math.sin(b) * r, e.getY(0.5) + Math.cos(b) * r, e.getZ() + Math.sin(a) * Math.sin(b) * r, 1, 0, 0, 0, 0); } }
            return end;
        });
    }
    private static void whirlpool(ServerLevel l, LivingEntity by, Vec3 at) {
        int[] n = {0}; l.playSound(null, BlockPos.containing(at), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, by.getSoundSource(), 1.5f, 1);
        Later.every(0, () -> {
            for (int i = 0; i < 6; i++) { double a = n[0] * 0.35 + i * 1.047, r = 0.6 + (n[0] * 3 + i * 7) % 20 * 0.2; l.sendParticles(i % 2 == 0 ? ParticleTypes.SPLASH : ParticleTypes.BUBBLE_POP, at.x + Math.cos(a) * r, at.y + 0.2 + r * 0.3, at.z + Math.sin(a) * r, 2, 0.05, 0.05, 0.05, 0); }
            for (LivingEntity e : Spells.near(l, by, at, 6)) { Vec3 d = at.subtract(e.position()).multiply(1, 0, 1); double k = Math.max(0.5, d.length()); Vec3 in = d.scale(0.1 / k), round = new Vec3(-d.z, 0, d.x).scale(0.2 / k); e.setDeltaMovement(e.getDeltaMovement().scale(0.7).add(in).add(round)); e.hurtMarked = true; if (n[0] % 12 == 0) hurt(l, by, e, 3); }
            return ++n[0] > 110;
        });
    }

    @Override public void inventoryTick(ItemStack s, Level l, Entity e, int i, boolean sel) {
        if (l.isClientSide || !sel || !(e instanceof LivingEntity p)) return;
        if (world == END) { p.fallDistance = Math.min(p.fallDistance, 2); return; } if (l.getGameTime() % 20 != 0) return;
        if (world == NETHER) p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 50, 0, true, false));
        else { p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 50, 0, true, false)); p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 50, 0, true, false)); }
    }
}
